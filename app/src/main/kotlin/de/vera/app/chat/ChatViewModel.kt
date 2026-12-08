package de.vera.app.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.vera.ai.engine.EngineState
import de.vera.ai.engine.GenerationEvent
import de.vera.ai.engine.GenerationStats
import de.vera.ai.engine.RepetitionDetector
import de.vera.ai.prompt.CharacterBrief
import de.vera.ai.prompt.ContextBudget
import de.vera.ai.prompt.PromptBuilder
import de.vera.ai.prompt.PromptInput
import de.vera.app.AppContainer
import de.vera.core.model.CharacterId
import de.vera.core.model.ChatMessage
import de.vera.core.model.ChatRole
import de.vera.core.model.ConversationKind
import de.vera.memory.FactExtractor
import de.vera.memory.MemoryPrompt
import de.vera.memory.MemoryRepository
import de.vera.memory.ProposalResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class UiMessage(
    val id: String,
    val role: ChatRole,
    val text: String,
    val streaming: Boolean = false,
    val error: String? = null,
    val stats: GenerationStats? = null,
    /** Was sich VERA aus dieser Nachricht gemerkt oder vergessen hat (Transparenz, Detailplan §12). */
    val memoryNote: String? = null,
)

data class ChatUiState(
    val characterId: CharacterId? = null,
    val characterName: String = "VERA",
    val conversationId: String? = null,
    val messages: List<UiMessage> = emptyList(),
    val kind: ConversationKind = ConversationKind.COMPANION,
    val scene: String = "",
    val generating: Boolean = false,
    val droppedFromContext: Int = 0,
    val loading: Boolean = true,
    val dbError: String? = null,
)

/**
 * Chat mit dem aktiven Charakter. Verlauf und Gedächtnis liegen in der verschlüsselten Datenbank
 * (ADR-028). Fehler der Engine werden an der Nachricht angezeigt, die Unterhaltung bricht nie ab.
 */
class ChatViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(ChatUiState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    private var job: Job? = null
    private var currentRequestId: String? = null
    private val database = container.database

    /** Index der ältesten Nachricht, die noch an das Modell geht (stabil, damit das Gespräch fortgesetzt werden kann). */
    private var windowStart = 0

    init {
        viewModelScope.launch {
            runCatching { container.characters.refresh() }.onFailure { e -> _state.update { it.copy(dbError = e.message, loading = false) } }
            container.characters.activeId.collect { id -> load(id) }
        }
        viewModelScope.launch {
            // Namensänderungen im Profil sofort übernehmen.
            container.characters.list.collect { list ->
                val id = _state.value.characterId ?: return@collect
                list.firstOrNull { it.id == id }?.let { c -> _state.update { it.copy(characterName = c.name) } }
            }
        }
    }

    private suspend fun load(id: CharacterId) {
        stop()
        _state.update { it.copy(loading = true) }
        try {
            val (conv, msgs) = database.use { h ->
                val c = h.chat.currentConversation(id)
                c to h.chat.messages(c.conversationId)
            }
            val name = container.characters.list.value.firstOrNull { it.id == id }?.name ?: "VERA"
            windowStart = conv.windowStart
            _state.value = ChatUiState(
                characterId = id,
                characterName = name,
                conversationId = conv.conversationId,
                kind = ConversationKind.entries.firstOrNull { it.name == conv.kind } ?: ConversationKind.COMPANION,
                scene = conv.scene,
                messages = msgs.map { m ->
                    val role = if (m.role == "USER") ChatRole.USER else ChatRole.VERA
                    // Alte Schleifen-Antworten (vor dem Schleifenschutz gespeichert) gekürzt laden.
                    val text = if (role == ChatRole.VERA) RepetitionDetector.loopCut(m.text)?.let { m.text.take(it) + " …" } ?: m.text else m.text
                    UiMessage(m.messageId, role, text)
                },
                droppedFromContext = windowStart,
                loading = false,
            )
        } catch (t: Throwable) {
            _state.update { it.copy(loading = false, dbError = "Datenbank: ${t.message ?: t.javaClass.simpleName}") }
        }
    }

    fun setKind(kind: ConversationKind) {
        _state.update { it.copy(kind = kind) }
        saveConversation()
    }

    fun setScene(scene: String) = _state.update { it.copy(scene = scene) }

    fun clear() {
        stop()
        val conv = _state.value.conversationId ?: return
        _state.update { it.copy(messages = emptyList(), droppedFromContext = 0) }
        windowStart = 0
        viewModelScope.launch { database.use { it.chat.clearConversation(conv) } }
    }

    private fun saveConversation() {
        val s = _state.value
        val conv = s.conversationId ?: return
        val ws = windowStart
        viewModelScope.launch { database.use { it.chat.updateConversation(conv, s.kind.name, s.scene, ws) } }
    }

    fun engineReady(): Boolean = container.activeEngine.state.value.let { it is EngineState.Ready || it is EngineState.Generating }

    fun send(text: String) {
        val trimmed = text.trim()
        val s = _state.value
        val characterId = s.characterId ?: return
        val conversationId = s.conversationId ?: return
        if (trimmed.isEmpty() || s.generating) return
        val character = container.characters.list.value.firstOrNull { it.id == characterId }
        val fullHistory = s.messages.filter { it.error == null && it.text.isNotBlank() }.map { ChatMessage(it.role, it.text) }
        if (windowStart > fullHistory.size) windowStart = 0
        val history = fullHistory.drop(windowStart)
        val requestId = UUID.randomUUID().toString()
        val userMsgId = UUID.randomUUID().toString()
        val answerId = UUID.randomUUID().toString()
        _state.update {
            it.copy(
                messages = it.messages + UiMessage(userMsgId, ChatRole.USER, trimmed) + UiMessage(answerId, ChatRole.VERA, "", streaming = true),
                generating = true,
            )
        }
        currentRequestId = requestId
        val engine = container.activeEngine
        job = viewModelScope.launch {
            try {
                // 1. Nachricht speichern, Erinnerungen erkennen (nicht im Rollenspiel), passende abrufen.
                val memory = database.use { h ->
                    h.chat.appendMessage(conversationId, "USER", trimmed, userMsgId)
                    val notes = mutableListOf<String>()
                    if (s.kind != ConversationKind.ROLEPLAY) {
                        val found = FactExtractor.extract(characterId, trimmed, conversationId, userMsgId)
                        found.forget.forEach { q -> h.memory.forgetMatching(characterId, q).forEach { notes += "Vergessen: $it" } }
                        found.candidates.forEach { c ->
                            when (h.memory.propose(c)) {
                                is ProposalResult.Inserted -> notes += "Gemerkt: ${c.content}"
                                is ProposalResult.Superseded -> notes += "Korrigiert: ${c.content}"
                                else -> Unit
                            }
                        }
                    }
                    val retrieved = h.memory.retrieve(
                        MemoryRepository.RetrievalQuery(characterId, trimmed, includeFiction = s.kind == ConversationKind.ROLEPLAY),
                    )
                    notes to MemoryPrompt.lines(retrieved.map { it.item })
                }
                if (memory.first.isNotEmpty()) updateMessage(userMsgId) { it.copy(memoryNote = memory.first.joinToString("\n")) }

                // 2. Prompt bauen. Budget passend zur geladenen Kontextgröße.
                val window = container.lastLoadConfig?.maxContextTokens ?: ContextBudget().contextWindow
                val built = PromptBuilder(budget = ContextBudget(contextWindow = window)).build(
                    PromptInput(
                        requestId = requestId,
                        character = character?.let { CharacterBrief(it.name, it.description) } ?: PromptBuilder.VERA_DEFAULT,
                        kind = s.kind,
                        scene = s.scene.takeIf { s.kind == ConversationKind.ROLEPLAY },
                        userAddress = character?.userAddress,
                        history = history,
                        userMessage = trimmed,
                        knownFacts = memory.second,
                    ),
                )
                windowStart += built.droppedMessages
                _state.update { it.copy(droppedFromContext = windowStart) }
                saveConversation()

                // 3. Antwort streamen.
                engine.generate(built.request).collect { event ->
                    when (event) {
                        is GenerationEvent.Token -> updateMessage(answerId) { it.copy(text = it.text + event.text) }
                        is GenerationEvent.Done -> updateMessage(answerId) { it.copy(streaming = false, stats = event.stats) }
                        is GenerationEvent.Error -> updateMessage(answerId) { it.copy(streaming = false, error = event.error.message) }
                        is GenerationEvent.Truncate -> updateMessage(answerId) { it.copy(text = it.text.take(event.keepChars).trimEnd() + " …") }
                    }
                }
            } catch (c: kotlinx.coroutines.CancellationException) {
                throw c
            } catch (t: Throwable) {
                updateMessage(answerId) { it.copy(streaming = false, error = t.message ?: t.javaClass.simpleName) }
            } finally {
                updateMessage(answerId) { it.copy(streaming = false) }
                _state.update { it.copy(generating = false) }
                currentRequestId = null
                // Nur fertige, fehlerfreie Antworten speichern (auch nach Stopp, damit der Verlauf stimmt).
                val answer = _state.value.messages.firstOrNull { it.id == answerId }
                if (answer != null && answer.error == null && answer.text.isNotBlank()) {
                    container.appScope.launch { database.use { it.chat.appendMessage(conversationId, "ASSISTANT", answer.text, answerId) } }
                }
            }
        }
    }

    fun stop() {
        val id = currentRequestId ?: return
        val engine = container.activeEngine
        viewModelScope.launch { engine.cancel(id) }
        job?.cancel()
    }

    private fun updateMessage(id: String, transform: (UiMessage) -> UiMessage) =
        _state.update { s -> s.copy(messages = s.messages.map { if (it.id == id) transform(it) else it }) }
}
