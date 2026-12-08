package de.vera.app.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.vera.ai.engine.EngineState
import de.vera.ai.engine.GenerationEvent
import de.vera.ai.engine.GenerationStats
import de.vera.ai.engine.RepetitionDetector
import de.vera.ai.prompt.ContextBudget
import de.vera.ai.prompt.PromptBuilder
import de.vera.ai.prompt.PromptInput
import de.vera.app.AppContainer
import de.vera.core.model.ChatMessage
import de.vera.core.model.ChatRole
import de.vera.core.model.ConversationKind
import de.vera.core.storage.ChatHistoryCodec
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
)

data class ChatUiState(
    val messages: List<UiMessage> = emptyList(),
    val kind: ConversationKind = ConversationKind.COMPANION,
    val scene: String = "",
    val generating: Boolean = false,
    val droppedFromContext: Int = 0,
)

/**
 * Chat in Phase 2: Verlauf als JSON-Datei im App-Speicher (Datenbank folgt in Gedächtnis Phase B).
 * Fehler der Engine werden an der Nachricht angezeigt, die Unterhaltung bricht nie ab.
 */
class ChatViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(ChatUiState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    private var job: Job? = null
    private var currentRequestId: String? = null
    private val store = container.chatStore

    /** Index der ältesten Nachricht, die noch an das Modell geht (stabil, damit das Gespräch fortgesetzt werden kann). */
    private var windowStart = 0

    init {
        viewModelScope.launch {
            val stored = store.load() ?: return@launch
            val kind = ConversationKind.entries.firstOrNull { it.name == stored.kind } ?: ConversationKind.COMPANION
            _state.update { s ->
                if (s.messages.isNotEmpty()) s else s.copy(
                    kind = kind,
                    scene = stored.scene,
                    // Alte Schleifen-Antworten (vor dem Schleifenschutz gespeichert) gekürzt laden, sonst lernt das Modell sie mit.
                    messages = stored.messages.map { m ->
                        val text = if (m.role == ChatRole.VERA) RepetitionDetector.loopCut(m.text)?.let { m.text.take(it) + " …" } ?: m.text else m.text
                        UiMessage(UUID.randomUUID().toString(), m.role, text)
                    },
                )
            }
        }
    }

    fun setKind(kind: ConversationKind) { _state.update { it.copy(kind = kind) }; persist() }
    fun setScene(scene: String) = _state.update { it.copy(scene = scene) }

    fun clear() {
        stop()
        _state.update { it.copy(messages = emptyList(), droppedFromContext = 0) }
        windowStart = 0
        persist()
    }

    /** Speichert nur fertige, fehlerfreie Nachrichten. */
    private fun persist() {
        val s = _state.value
        val messages = s.messages.filter { !it.streaming && it.error == null && it.text.isNotBlank() }.map { ChatMessage(it.role, it.text) }
        container.appScope.launch { store.save(ChatHistoryCodec.Stored(s.kind.name, s.scene, messages)) }
    }

    fun engineReady(): Boolean = container.activeEngine.state.value.let { it is EngineState.Ready || it is EngineState.Generating }

    fun send(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || _state.value.generating) return
        val s = _state.value
        val fullHistory = s.messages.filter { it.error == null && it.text.isNotBlank() }.map { ChatMessage(it.role, it.text) }
        if (windowStart > fullHistory.size) windowStart = 0
        val history = fullHistory.drop(windowStart)
        val requestId = UUID.randomUUID().toString()
        // Budget passend zur geladenen Kontextgröße (vorher fest 4096, auch wenn 2048 geladen war).
        val window = container.lastLoadConfig?.maxContextTokens ?: ContextBudget().contextWindow
        val built = PromptBuilder(budget = ContextBudget(contextWindow = window)).build(
            PromptInput(
                requestId = requestId,
                character = PromptBuilder.VERA_DEFAULT,
                kind = s.kind,
                scene = s.scene.takeIf { s.kind == ConversationKind.ROLEPLAY },
                history = history,
                userMessage = trimmed,
            ),
        )
        val answerId = UUID.randomUUID().toString()
        _state.update {
            it.copy(
                messages = it.messages + UiMessage(UUID.randomUUID().toString(), ChatRole.USER, trimmed) +
                    UiMessage(answerId, ChatRole.VERA, "", streaming = true),
                generating = true,
                droppedFromContext = windowStart + built.droppedMessages,
            )
        }
        currentRequestId = requestId
        windowStart += built.droppedMessages
        val engine = container.activeEngine
        job = viewModelScope.launch {
            try {
                engine.generate(built.request).collect { event ->
                    when (event) {
                        is GenerationEvent.Token -> updateAnswer(answerId) { it.copy(text = it.text + event.text) }
                        is GenerationEvent.Done -> updateAnswer(answerId) { it.copy(streaming = false, stats = event.stats) }
                        is GenerationEvent.Error -> updateAnswer(answerId) { it.copy(streaming = false, error = event.error.message) }
                        is GenerationEvent.Truncate -> updateAnswer(answerId) { it.copy(text = it.text.take(event.keepChars).trimEnd() + " …") }
                    }
                }
            } finally {
                updateAnswer(answerId) { it.copy(streaming = false) }
                _state.update { it.copy(generating = false) }
                currentRequestId = null
                persist()
            }
        }
    }

    fun stop() {
        val id = currentRequestId ?: return
        val engine = container.activeEngine
        viewModelScope.launch { engine.cancel(id) }
        job?.cancel()
    }

    private fun updateAnswer(id: String, transform: (UiMessage) -> UiMessage) =
        _state.update { s -> s.copy(messages = s.messages.map { if (it.id == id) transform(it) else it }) }
}
