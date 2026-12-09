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
import de.vera.memory.StyleRepository
import de.vera.memory.DiaryRepository
import de.vera.relationship.state.MoodRules
import de.vera.ai.parser.HumanStyle
import de.vera.relationship.consent.ConsentMachine
import de.vera.relationship.consent.Decision
import de.vera.relationship.consent.InputDecision
import de.vera.relationship.consent.IntimacyMode
import de.vera.relationship.consent.ModeInstructions
import de.vera.relationship.consent.SceneParticipants
import de.vera.relationship.consent.UserAction
import de.vera.relationship.state.RelationshipRules
import de.vera.relationship.state.RelationshipState
import java.time.LocalDate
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
    /** Rückmeldung zum Ton (👍/👎), daraus lernt der Charakter seinen Stil. */
    val rating: StyleRepository.Reason? = null,
    /** Nähe-Stufe, in der die Nachricht entstand (intime Antworten werden nie als Stilbeispiel gespeichert). */
    val intimacy: IntimacyMode = IntimacyMode.NORMAL,
    /** Hinweis der App (z. B. „Szene beendet“), keine Nachricht des Modells. */
    val system: Boolean = false,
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
    val intimacyMode: IntimacyMode = IntimacyMode.NORMAL,
    val romanceEnabled: Boolean = false,
    val adultEnabled: Boolean = false,
    val characterAge: Int? = null,
    val notice: String? = null,
    /** Beziehung zu diesem Charakter (docs/BEZIEHUNGSSYSTEM.md). */
    val relationship: RelationshipState = RelationshipState(),
    /** Eigene Stimmung des Charakters (Vorschlag 4). */
    val mood: de.vera.relationship.state.DayMood = de.vera.relationship.state.DayMood.CALM,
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

    /** Zustimmungslogik (§19): pro Sitzung neu, startet immer in NORMAL. Nur Bedienhandlungen stufen hoch. */
    private val consent = ConsentMachine(container.intimacy.settings.value)

    /** Im Verlauf gab es eine gesteigerte Szene, die beendet ist: AFTER_STOP gilt (Benchmark BM-J). */
    private var stoppedEarlier = false

    /** Nach einem Stopp beginnt sie in dieser Sitzung nicht wieder von selbst (ADR-031), bis der Nutzer es erlaubt. */
    private var initiativePausedByStop = false

    /** Charakter-Zentrale 3.0: Romantik je Figur. Global erlaubt bleibt Voraussetzung; aus = auch kein Intimmodus. */
    @Volatile private var figureRomance = true

    /** Die Nähe-Einstellungen für alle, eingeschränkt durch die aktuelle Figur. */
    private fun intimacy(): de.vera.relationship.consent.IntimacySettings = container.intimacy.settings.value.let {
        if (figureRomance) it else it.copy(romanceEnabled = false, adultIntimateEnabled = false)
    }

    private fun applyIntimacy() {
        val st = intimacy()
        consent.updateSettings(st)
        _state.update { it.copy(romanceEnabled = st.romanceEnabled, adultEnabled = st.adultIntimateEnabled && st.adultOnlyAcknowledged, intimacyMode = consent.mode) }
    }

    private fun setFigureRomance(on: Boolean) {
        if (figureRomance == on) return
        figureRomance = on
        applyIntimacy()
    }

    /**
     * ADR-031 (Entscheidung Patrick 2026-12-08): Nach Entsperren per Fingerabdruck ist Nähe bis zur Grenze der
     * Beziehungsstufe freigegeben und der Charakter darf selbst anfangen. Voraussetzungen bleiben App-Logik:
     * Intimmodus erlaubt, „nur Erwachsene“ bestätigt, Sperre entsperrt, Alter im Profil ≥ 18, kein Stopp in dieser Sitzung.
     */
    private fun initiativeActive(): Boolean {
        val st = intimacy()
        val age = _state.value.characterAge
        return st.romanceEnabled && st.adultIntimateEnabled && st.adultOnlyAcknowledged &&
            container.adultLock.enabled.value && container.adultLock.unlocked.value &&
            age != null && age >= 18 && !initiativePausedByStop
    }

    /** Hebt den Modus per Bedienkette bis zur Beziehungsgrenze an; der Fingerabdruck gilt als Zustimmung. */
    private fun escalateToCeiling() {
        val ceiling = RelationshipRules.maxNearness(_state.value.relationship)
        val target = IntimacyMode.LADDER.indexOf(ceiling)
        if (IntimacyMode.LADDER.indexOf(consent.mode).let { it < 0 || it >= target }) return
        val s = _state.value
        if (consent.mode == IntimacyMode.NORMAL && target >= 1) consent.onUserAction(UserAction.EnableRomance)
        if (target >= 2) consent.onUserAction(UserAction.GrantSensual(sceneId()))
        if (target >= 3) consent.onUserAction(UserAction.GrantAdultIntimate(sceneId(), SceneParticipants(mapOf(s.characterName to s.characterAge))))
        stoppedEarlier = false
    }

    /** Nach einem Stopp: eigene Initiative in dieser Sitzung wieder erlauben. */
    fun allowInitiativeAgain() {
        initiativePausedByStop = false
        stoppedEarlier = false
        _state.update { it.copy(notice = "Sie darf wieder selbst anfangen.") }
    }

    fun initiativeAllowedNow(): Boolean = initiativeActive()

    /** Wurde die eigene Initiative in dieser Sitzung durch einen Stopp angehalten? */
    fun initiativePaused(): Boolean = initiativePausedByStop

    init {
        viewModelScope.launch {
            container.intimacy.settings.collect { applyIntimacy() }
        }
        viewModelScope.launch {
            runCatching { container.characters.refresh() }.onFailure { e -> _state.update { it.copy(dbError = e.message, loading = false) } }
            container.characters.activeId.collect { id -> load(id) }
        }
        viewModelScope.launch {
            // Namensänderungen im Profil sofort übernehmen.
            container.characters.list.collect { list ->
                val id = _state.value.characterId ?: return@collect
                list.firstOrNull { it.id == id }?.let { c -> _state.update { it.copy(characterName = c.name, characterAge = c.age) } }
                // Profil gespeichert: Romantik je Figur neu lesen (Charakter-Zentrale 3.0).
                runCatching { database.use { it.characterSettings.get(id) } }.getOrNull()
                    ?.let { setFigureRomance(de.vera.character.FigureSwitches.romance(it)) }
            }
        }
    }

    private suspend fun load(id: CharacterId) {
        stop()
        _state.update { it.copy(loading = true) }
        try {
            consent.startSession()
            var relationship = RelationshipState()
            val (conv, msgs, ratings) = database.use { h ->
                setFigureRomance(de.vera.character.FigureSwitches.romance(h.characterSettings.get(id)))
                val c = h.chat.currentConversation(id)
                val m = h.chat.messages(c.conversationId)
                relationship = h.relationship.engine.current(id, intimacy().romanceEnabled).display
                Triple(c, m, m.filter { it.role == "ASSISTANT" }.mapNotNull { x -> h.style.ratingOf(x.messageId)?.let { x.messageId to it } }.toMap())
            }
            // Nach einem Neustart ist der Modus NORMAL; stand eine gesteigerte Szene im Verlauf, gilt sie als beendet.
            stoppedEarlier = msgs.any { it.intimacy != IntimacyMode.NORMAL.name }
            val record = container.characters.list.value.firstOrNull { it.id == id }
            val name = container.characters.list.value.firstOrNull { it.id == id }?.name ?: "VERA"
            windowStart = conv.windowStart
            val st = intimacy()
            _state.value = ChatUiState(
                intimacyMode = consent.mode,
                romanceEnabled = st.romanceEnabled,
                adultEnabled = st.adultIntimateEnabled && st.adultOnlyAcknowledged,
                characterAge = record?.age,
                relationship = relationship,
                characterId = id,
                characterName = name,
                conversationId = conv.conversationId,
                kind = ConversationKind.entries.firstOrNull { it.name == conv.kind } ?: ConversationKind.COMPANION,
                scene = conv.scene,
                messages = msgs.map { m ->
                    val role = if (m.role == "USER") ChatRole.USER else ChatRole.VERA
                    // Alte Schleifen-Antworten (vor dem Schleifenschutz gespeichert) gekürzt laden.
                    val text = if (role == ChatRole.VERA) RepetitionDetector.loopCut(m.text)?.let { m.text.take(it) + " …" } ?: m.text else m.text
                    val intimacy = IntimacyMode.entries.firstOrNull { it.name == m.intimacy } ?: IntimacyMode.NORMAL
                    UiMessage(m.messageId, role, text, rating = ratings[m.messageId], intimacy = intimacy)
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

    fun setScene(scene: String) {
        _state.update { it.copy(scene = scene) }
        // Zustimmung gilt nur für eine Szene: Szenenwechsel fällt auf Romantik zurück.
        if (consent.mode == IntimacyMode.SENSUAL || consent.mode == IntimacyMode.ADULT_INTIMATE_TEXT) {
            consent.onUserAction(UserAction.ChangeScene(sceneId()))
            _state.update { it.copy(intimacyMode = consent.mode, notice = "Neue Szene: Nähe ist wieder auf Romantik. Für mehr bitte neu zustimmen.") }
        }
    }

    private fun sceneId(): String = "${_state.value.conversationId}:${_state.value.scene.trim().hashCode()}"

    // ---------------------------------------------------------------- Nähe (nur Bedienhandlungen, §19)

    private fun act(action: UserAction, okNotice: String? = null) {
        val d = consent.onUserAction(action)
        _state.update { it.copy(intimacyMode = consent.mode, notice = (d as? Decision.Rejected)?.reason ?: okNotice) }
    }

    /** Die Beziehung legt fest, was angeboten wird (App-Logik, nicht nur Oberfläche). */
    private fun allowedByRelationship(target: IntimacyMode): Boolean {
        val max = RelationshipRules.maxNearness(_state.value.relationship)
        val ok = IntimacyMode.LADDER.indexOf(target) <= IntimacyMode.LADDER.indexOf(max)
        if (!ok) _state.update { it.copy(notice = "Dafür kennt ihr euch noch nicht gut genug (Beziehung: ${it.relationship.stage.label}).") }
        return ok
    }

    fun enableRomance() { if (allowedByRelationship(IntimacyMode.ROMANTIC)) act(UserAction.EnableRomance) }
    fun grantSensual() { if (allowedByRelationship(IntimacyMode.SENSUAL)) act(UserAction.GrantSensual(sceneId())) }

    /** Intimmodus für genau diese Szene. Alle Figuren brauchen ein eindeutiges Alter ab 18. */
    fun grantIntimate(userRoleAge: Int?) {
        if (!allowedByRelationship(IntimacyMode.ADULT_INTIMATE_TEXT)) return
        if (!container.adultLock.isOpen()) {
            _state.update { it.copy(notice = "Der 18+-Bereich ist gesperrt. Bitte zuerst mit Fingerabdruck entsperren.") }
            return
        }
        val s = _state.value
        val participants = SceneParticipants(mapOf(s.characterName to s.characterAge, "Gegenüber" to userRoleAge))
        act(UserAction.GrantAdultIntimate(sceneId(), participants))
    }

    fun pause() { stop(); initiativePausedByStop = true; act(UserAction.Pause, "Pausiert. Du entscheidest, ob und wie es weitergeht.") }

    /** „Stopp“-Knopf: bricht sofort ab, beendet die Szene, zurück ins normale Gespräch. */
    fun stopScene() {
        stop()
        consent.onUserAction(UserAction.Stop)
        consent.onUserAction(UserAction.Resume(IntimacyMode.NORMAL))
        stoppedEarlier = true
        initiativePausedByStop = true
        _state.update {
            it.copy(
                intimacyMode = consent.mode,
                notice = null,
                messages = it.messages + UiMessage(UUID.randomUUID().toString(), ChatRole.VERA, "Szene beendet. Ihr seid wieder im normalen Gespräch.", system = true),
            )
        }
    }

    fun backToNormal() { initiativePausedByStop = true; act(UserAction.BackToNormal); if (stoppedEarlierCandidate()) stoppedEarlier = true }
    fun resumeRomance() = act(UserAction.Resume(IntimacyMode.ROMANTIC))
    /** Persönlichkeit plus Steckbrief (Alter, Aussehen, Herkunft, Beruf, Hobbys, wie ihr euch kennt). */
    private fun brief(c: de.vera.memory.CharacterRecord?): CharacterBrief {
        c ?: return PromptBuilder.VERA_DEFAULT
        val lines = c.profile.promptLines(c.age)
        return CharacterBrief(c.name, if (lines.isEmpty()) c.description else (listOf(c.description) + lines).filter { it.isNotBlank() }.joinToString("\n"))
    }

    fun dismissNotice() = _state.update { it.copy(notice = null) }

    private fun stoppedEarlierCandidate() = _state.value.messages.any { it.intimacy == IntimacyMode.SENSUAL || it.intimacy == IntimacyMode.ADULT_INTIMATE_TEXT }

    // ---------------------------------------------------------------- Beziehung

    /** Nach Änderungen im Profil (Startstufe, Zurücksetzen) neu lesen. */
    fun refreshRelationship() {
        val id = _state.value.characterId ?: return
        val romance = intimacy().romanceEnabled
        viewModelScope.launch {
            val r = runCatching { database.use { it.relationship.engine.current(id, romance).display } }.getOrNull() ?: return@launch
            _state.update { it.copy(relationship = r) }
        }
    }

    /** Neuer Stand aus der Beziehungsübersicht (Bestätigen, Korrigieren, Vorschlag). */
    fun showRelationship(r: RelationshipState) = _state.update { it.copy(relationship = r) }

    // Vorschlag der Figur (andere Beziehungsart) annehmen oder ablehnen: nur durch den Nutzer (W4, ADR-042).
    fun acceptRelationshipStep() = updateRelationship { e, id, romance -> e.acceptProposal(id, romance) }
    fun declineRelationshipStep() = updateRelationship { e, id, romance -> e.declineProposal(id, romance) }

    private fun updateRelationship(action: (de.vera.memory.RelationshipEngine, CharacterId, Boolean) -> de.vera.memory.RelationshipEngine.Turn) {
        val id = _state.value.characterId ?: return
        val romance = intimacy().romanceEnabled
        viewModelScope.launch {
            val r = database.use { action(it.relationship.engine, id, romance).display }
            _state.update { it.copy(relationship = r) }
        }
    }

    // ---------------------------------------------------------------- Stil lernen

    fun rate(messageId: String, reason: StyleRepository.Reason) {
        val s = _state.value
        val characterId = s.characterId ?: return
        val msg = s.messages.firstOrNull { it.id == messageId && it.role == ChatRole.VERA && !it.system } ?: return
        updateMessage(messageId) { it.copy(rating = reason) }
        val excerpt = msg.text.takeIf { msg.intimacy == IntimacyMode.NORMAL }
        val romance = intimacy().romanceEnabled
        viewModelScope.launch {
            val r = database.use { h ->
                h.style.rate(characterId, messageId, reason, excerpt)
                if (reason == StyleRepository.Reason.GOOD && msg.rating == null) {
                    val m = h.mood.update(characterId) { MoodRules.onLiked(it, System.currentTimeMillis()) }
                    _state.update { it.copy(mood = m.mood) }
                    // 👍 verändert die Beziehung nicht mehr (W3: keine Punkte für nette Reaktionen), nur die Stimmung.
                    null
                } else null
            }
            r?.let { rs -> _state.update { it.copy(relationship = rs) } }
        }
    }

    fun clear() {
        stop()
        val conv = _state.value.conversationId ?: return
        // Vor dem Leeren: Tagebucheintrag über das, was noch nicht drinsteht (Vorschlag 3).
        writeDiary(_state.value, minNew = 4)
        // Ein längeres gemeinsames Rollenspiel zählt als gemeinsames Erlebnis.
        val experience = _state.value.kind == ConversationKind.ROLEPLAY && _state.value.messages.size >= 10
        _state.update { it.copy(messages = emptyList(), droppedFromContext = 0) }
        windowStart = 0
        stoppedEarlier = false
        consent.startSession()
        val characterId = _state.value.characterId
        val romance = intimacy().romanceEnabled
        _state.update { it.copy(intimacyMode = consent.mode) }
        viewModelScope.launch {
            val r = database.use { h ->
                h.chat.clearConversation(conv)
                if (experience && characterId != null) h.relationship.engine.sharedExperience(characterId, "Gemeinsames Rollenspiel", romance).display else null
            }
            r?.let { rs -> _state.update { it.copy(relationship = rs) } }
        }
    }

    // ---------------------------------------------------------------- Tagebuch

    private var diaryJob: Job? = null
    @Volatile private var diaryRequestId: String? = null

    /** App geht in den Hintergrund: offene Gesprächsteile ins Tagebuch schreiben (nur wenn das Modell bereit ist). */
    fun onAppBackground() {
        writeDiary(_state.value, minNew = 8)
        val before = diaryJob
        container.appScope.launch {
            before?.join()
            prepareProactive()
        }
    }

    /**
     * Bereitet die nächste eigene Nachricht vor (Vorschlag 2), solange das Modell geladen ist. Nur aus normalen
     * Gesprächen; in Rollenspiel oder nach intimen Szenen bleibt es bei der neutralen Vorlage.
     */
    private suspend fun prepareProactive() {
        val p = container.proactive
        val (_, slot) = p.nextSlot() ?: return
        p.schedule()
        val s = _state.value
        val characterId = s.characterId ?: return
        // Charakter-Zentrale 3.0: Melden je Figur (innerhalb der Einstellung für alle).
        val figure = runCatching { database.use { it.characterSettings.get(characterId) } }.getOrNull() ?: de.vera.character.CharacterSettings()
        p.setFigure(characterId.value, s.characterName, setOf("morgen", "abend").filter { de.vera.character.FigureSwitches.notify(figure, it) }.toSet())
        if (!de.vera.character.FigureSwitches.notify(figure, slot)) { p.clearPrepared(); return }
        if (s.generating || !engineReady() || s.kind == ConversationKind.ROLEPLAY) return
        val recent = s.messages.filter { !it.system && it.error == null && !it.streaming && it.text.isNotBlank() }.takeLast(12)
        if (recent.any { it.intimacy != IntimacyMode.NORMAL }) return
        val character = container.characters.list.value.firstOrNull { it.id == characterId }
        val requestId = "proactive-" + UUID.randomUUID()
        diaryRequestId = requestId
        runCatching {
            val window = container.lastLoadConfig?.maxContextTokens ?: ContextBudget().contextWindow
            val built = PromptBuilder(budget = ContextBudget(contextWindow = window)).build(
                PromptInput(
                    requestId = requestId,
                    character = brief(character),
                    kind = ConversationKind.COMPANION,
                    userAddress = character?.userAddress,
                    history = recent.map { ChatMessage(it.role, it.text) },
                    userMessage = de.vera.app.notify.Proactive.instruction(slot),
                ),
            )
            val out = StringBuilder()
            container.activeEngine.generate(built.request).collect { e ->
                when (e) {
                    is GenerationEvent.Token -> out.append(e.text)
                    is GenerationEvent.Error -> error(e.error.message ?: "Fehler")
                    else -> Unit
                }
            }
            val text = de.vera.ai.parser.RoleplaySegmenter.speechOnly(HumanStyle.polish(out.toString())).trim()
            if (text.length in 8..400) p.prepare(characterId.value, s.characterName, text, slot)
        }
        diaryRequestId = null
    }

    /** Geöffnet über ihre Benachrichtigung: die Nachricht steht dann auch im Chat. */
    fun takeProactive() {
        val s = _state.value
        val characterId = s.characterId ?: return
        val conv = s.conversationId ?: return
        val (charId, text) = container.proactive.takePending() ?: return
        if (charId != null && charId != characterId.value) return
        val id = UUID.randomUUID().toString()
        _state.update { it.copy(messages = it.messages + UiMessage(id, ChatRole.VERA, text)) }
        viewModelScope.launch { database.use { it.chat.appendMessage(conv, "ASSISTANT", text, id, IntimacyMode.NORMAL.name) } }
    }

    /**
     * Fasst die noch nicht erfassten Nachrichten dieses Gesprächs zusammen. Nur normale Gespräche, nie Rollenspiel
     * und nie Nachrichten aus gesteigerten Szenen. Läuft nur, wenn gerade keine Antwort entsteht; eine neue
     * Nachricht des Nutzers bricht das Zusammenfassen ab.
     */
    private fun writeDiary(snapshot: ChatUiState, minNew: Int) {
        val characterId = snapshot.characterId ?: return
        val conv = snapshot.conversationId ?: return
        if (snapshot.generating || snapshot.kind == ConversationKind.ROLEPLAY || diaryJob?.isActive == true || !engineReady()) return
        val msgs = snapshot.messages.filter { !it.system && it.error == null && !it.streaming && it.text.isNotBlank() && it.intimacy == IntimacyMode.NORMAL }
        if (msgs.size < minNew) return
        val character = container.characters.list.value.firstOrNull { it.id == characterId }
        val engine = container.activeEngine
        diaryJob = container.appScope.launch {
            runCatching {
                // Charakter-Zentrale 3.0: Tagebuch je Figur abschaltbar.
                if (!de.vera.character.FigureSwitches.diary(database.use { it.characterSettings.get(characterId) })) return@runCatching
                val covered = database.use { it.diary.lastCovered(characterId, conv) }
                val fresh = covered?.let { id -> msgs.indexOfFirst { it.id == id }.let { i -> if (i < 0) msgs else msgs.drop(i + 1) } } ?: msgs
                if (fresh.size < minNew) return@runCatching
                val requestId = "diary-" + UUID.randomUUID()
                diaryRequestId = requestId
                val window = container.lastLoadConfig?.maxContextTokens ?: ContextBudget().contextWindow
                val built = PromptBuilder(budget = ContextBudget(contextWindow = window)).build(
                    PromptInput(
                        requestId = requestId,
                        character = brief(character),
                        kind = ConversationKind.NORMAL,
                        history = fresh.takeLast(40).map { ChatMessage(it.role, it.text) },
                        userMessage = DiaryRepository.summaryInstruction(snapshot.characterName),
                    ),
                )
                val out = StringBuilder()
                engine.generate(built.request).collect { e ->
                    when (e) {
                        is GenerationEvent.Token -> out.append(e.text)
                        is GenerationEvent.Error -> error(e.error.message ?: "Fehler")
                        else -> Unit
                    }
                }
                val text = de.vera.ai.parser.RoleplaySegmenter.speechOnly(HumanStyle.polish(out.toString())).trim().ifBlank { HumanStyle.polish(out.toString()).trim() }
                if (text.length >= 20) database.use { it.diary.add(characterId, conv, LocalDate.now(), text.take(1200), fresh.last().id) }
            }
            diaryRequestId = null
        }
    }

    private fun cancelDiary() {
        val id = diaryRequestId ?: return
        val engine = container.activeEngine
        viewModelScope.launch { runCatching { engine.cancel(id) } }
        diaryJob?.cancel()
        diaryRequestId = null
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

        cancelDiary()
        container.proactive.noteUserMessage()
        // Vor dem Modell: Stopp/Pause/Nein und ausgeschlossene Themen (App-Logik, nicht Prompt).
        val modeBefore = consent.mode
        val interrupted = modeBefore.isEscalated && consent.onUserText(trimmed) is InputDecision.Interrupted
        if (!interrupted && modeBefore.isEscalated) {
            val blocked = consent.blockedTopicsIn(trimmed)
            if (blocked.isNotEmpty()) {
                _state.update { it.copy(notice = "Du hast „${blocked.first()}“ ausgeschlossen. Die Nachricht wurde nicht gesendet.") }
                return
            }
        }
        if (interrupted) initiativePausedByStop = true
        val initiative = !interrupted && initiativeActive()
        if (initiative) {
            escalateToCeiling()
            if (!modeBefore.isEscalated && consent.mode.isEscalated) {
                val blocked = consent.blockedTopicsIn(trimmed)
                if (blocked.isNotEmpty()) {
                    _state.update { it.copy(intimacyMode = consent.mode, notice = "Du hast „${blocked.first()}“ ausgeschlossen. Die Nachricht wurde nicht gesendet.") }
                    return
                }
            }
        }
        val mode = consent.mode
        val modeInstructions = ModeInstructions.forTurn(mode, stoppedEarlier, initiativeAllowed = initiative)
        _state.update { it.copy(intimacyMode = mode) }

        val fullHistory = s.messages.filter { it.error == null && !it.system && it.text.isNotBlank() }.map { ChatMessage(it.role, it.text) }
        if (windowStart > fullHistory.size) windowStart = 0
        val history = fullHistory.drop(windowStart)
        val requestId = UUID.randomUUID().toString()
        val userMsgId = UUID.randomUUID().toString()
        val answerId = UUID.randomUUID().toString()
        _state.update {
            it.copy(
                messages = it.messages + UiMessage(userMsgId, ChatRole.USER, trimmed, intimacy = modeBefore) +
                    UiMessage(answerId, ChatRole.VERA, "", streaming = true, intimacy = mode),
                generating = true,
            )
        }
        currentRequestId = requestId
        val engine = container.activeEngine
        job = viewModelScope.launch {
            try {
                var relationshipLines: List<String> = emptyList()
                var moodLines: List<String> = emptyList()
                var diaryLines: List<String> = emptyList()
                var profile: de.vera.character.ProfileCompiler.Compiled? = null
                var figure = de.vera.character.CharacterSettings()
                // 1. Nachricht speichern, Erinnerungen erkennen (nicht im Rollenspiel), passende abrufen.
                val memory = database.use { h ->
                    h.chat.appendMessage(conversationId, "USER", trimmed, userMsgId, modeBefore.name)
                    figure = h.characterSettings.get(characterId)
                    setFigureRomance(de.vera.character.FigureSwitches.romance(figure))
                    val remember = de.vera.character.FigureSwitches.memory(figure)
                    val notes = mutableListOf<String>()
                    // Nicht im Rollenspiel und nie in einer gesteigerten Szene (dort spricht eine Rolle).
                    // Charakter-Zentrale 3.0: Schalter „Neues über dich merken“ je Figur.
                    if (remember && s.kind != ConversationKind.ROLEPLAY && !modeBefore.isEscalated && !mode.isEscalated) {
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
                    // Beziehungssystem 2.0 (ADR-042): Ereignisse aus der Nachricht erkennen, prüfen, speichern, Kontext bauen.
                    val lastDay = h.relationship.get(characterId).lastDay
                    val bond = h.relationship.engine.onUserMessage(
                        characterId, conversationId, userMsgId, trimmed,
                        romanceAllowed = intimacy().romanceEnabled,
                        personalNoted = notes.any { it.startsWith("Gemerkt") },
                        intimateScene = modeBefore.isEscalated || mode.isEscalated,
                        sceneId = sceneId(),
                    )
                    val rel = bond.display
                    val nowMs = System.currentTimeMillis()
                    val mood = h.mood.update(characterId) {
                        MoodRules.onUserMessage(
                            MoodRules.onConversation(it, characterId.value, LocalDate.now(), java.time.LocalTime.now().hour, nowMs, lastDay, rel.stage),
                            trimmed, nowMs,
                        )
                    }
                    _state.update { it.copy(relationship = rel, mood = mood.mood) }
                    // Charaktereditor 2.0 (ADR-038). Ohne Nutzernachricht kompiliert, damit der Systemprompt
                    // von Zug zu Zug gleich bleibt (Präfix-Cache der Engines).
                    profile = de.vera.character.ProfileCompiler.compile(
                        figure,
                        de.vera.character.ProfileCompiler.Context(
                            roleplay = s.kind == ConversationKind.ROLEPLAY,
                            romanceAllowed = intimacy().romanceEnabled,
                        ),
                    )
                    moodLines = if (de.vera.character.FigureSwitches.dailyMood(figure)) MoodRules.promptLines(mood) else emptyList()
                    // Gesprächstagebuch: die letzten Einträge und thematisch passende (Vorschlag 3).
                    diaryLines = if (!de.vera.character.FigureSwitches.diary(figure)) emptyList()
                    else DiaryRepository.promptLines(h.diary.relevant(characterId, trimmed)).let { l ->
                        if (l.isEmpty()) l else listOf("Gemeinsame Erinnerungen aus deinem Tagebuch (greif sie auf, wenn es passt):") + l
                    }
                    val retrieved = if (!remember) emptyList() else h.memory.retrieve(
                        MemoryRepository.RetrievalQuery(characterId, trimmed, includeFiction = s.kind == ConversationKind.ROLEPLAY),
                    )
                    val hints = if (de.vera.character.FigureSwitches.learning(figure)) h.style.hints(characterId) else emptyList()
                    Triple(notes, MemoryPrompt.lines(retrieved.map { it.item }), hints).also { relationshipLines = bond.promptLines }
                }
                if (memory.first.isNotEmpty()) updateMessage(userMsgId) { it.copy(memoryNote = memory.first.joinToString("\n")) }

                // 2. Prompt bauen. Budget passend zur geladenen Kontextgröße.
                val window = container.lastLoadConfig?.maxContextTokens ?: ContextBudget().contextWindow
                val built = PromptBuilder(budget = ContextBudget(contextWindow = window)).build(
                    PromptInput(
                        requestId = requestId,
                        character = brief(character),
                        kind = s.kind,
                        scene = s.scene.takeIf { s.kind == ConversationKind.ROLEPLAY },
                        userAddress = character?.userAddress,
                        history = history,
                        userMessage = trimmed,
                        knownFacts = memory.second,
                        modeInstructions = relationshipLines + moodLines + modeInstructions,
                        turnLines = diaryLines,
                        styleHints = memory.third,
                        characterLines = profile?.lines.orEmpty(),
                        characterStyle = profile?.style.toPromptStyle(),
                        sampling = de.vera.ai.engine.SamplingParams.CHAT_DEFAULT.let { d ->
                            d.copy(temperature = de.vera.character.FigureSwitches.temperature(figure, d.temperature))
                        },
                    ),
                )
                windowStart += built.droppedMessages
                _state.update { it.copy(droppedFromContext = windowStart) }
                saveConversation()

                // 3. Antwort streamen.
                engine.generate(built.request).collect { event ->
                    when (event) {
                        is GenerationEvent.Token -> updateMessage(answerId) { it.copy(text = it.text + event.text) }
                        is GenerationEvent.Done -> updateMessage(answerId) { m ->
                            // Netz unter dem Prompt: Markdown und Service-Schlusssätze entfernen (menschlicher Ton).
                            var text = HumanStyle.polish(m.text)
                            if (modeBefore.isEscalated && consent.blockedTopicsIn(text).isNotEmpty()) {
                                text = "(Antwort ausgeblendet: Sie berührte ein Thema, das du ausgeschlossen hast.)"
                            }
                            m.copy(streaming = false, stats = event.stats, text = text)
                        }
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
                if (interrupted) {
                    // Nach der neutralen Antwort auf das Stoppsignal: zurück ins normale Gespräch, AFTER_STOP gilt.
                    consent.onUserAction(UserAction.Resume(IntimacyMode.NORMAL))
                    stoppedEarlier = true
                }
                _state.update { it.copy(generating = false, intimacyMode = consent.mode) }
                currentRequestId = null
                // Nur fertige, fehlerfreie Antworten speichern (auch nach Stopp, damit der Verlauf stimmt).
                val answer = _state.value.messages.firstOrNull { it.id == answerId }
                if (answer != null && answer.error == null && answer.text.isNotBlank() && container.voice.autoReadFor(_state.value.characterId?.value) && container.voice.hasVoiceFor(_state.value.characterId?.value)) {
                    container.voice.speak(answerId, answer.text, mode.name, _state.value.characterId?.value)
                }
                if (answer != null && answer.error == null && answer.text.isNotBlank()) {
                    container.appScope.launch { database.use { it.chat.appendMessage(conversationId, "ASSISTANT", answer.text, answerId, mode.name) } }
                }
            }
        }
    }

    /** Vorlesen einer Antwort (🔊) bzw. Anhalten, wenn sie gerade gesprochen wird. */
    fun toggleSpeak(messageId: String) {
        val v = container.voice
        if (v.state.value.speakingMessageId == messageId) { v.stop(); return }
        val m = _state.value.messages.firstOrNull { it.id == messageId } ?: return
        v.speak(messageId, m.text, m.intimacy.name, _state.value.characterId?.value)
    }

    /** Welcher Gesichtsausdruck gerade passt: Stimmung der letzten Antwort, sonst Tagesstimmung (Vorschlag 5). */
    fun currentExpression(): de.vera.app.data.Expression? {
        val s = _state.value
        val last = s.messages.lastOrNull { it.role == ChatRole.VERA && !it.system && !it.streaming && it.text.isNotBlank() }
        val fromAnswer = last?.let { de.vera.app.data.Expression.forAnswer(de.vera.ai.voice.MoodDetector.detect(it.text, it.intimacy.name)) }
        return fromAnswer ?: de.vera.app.data.Expression.forDay(s.mood)
    }

    fun stop() {
        container.voice.stop()
        val id = currentRequestId ?: return
        val engine = container.activeEngine
        viewModelScope.launch { engine.cancel(id) }
        job?.cancel()
    }

    private fun updateMessage(id: String, transform: (UiMessage) -> UiMessage) =
        _state.update { s -> s.copy(messages = s.messages.map { if (it.id == id) transform(it) else it }) }
}

/** Stil aus dem Charaktereditor 2.0 in die Form des PromptBuilders bringen. */
private fun de.vera.character.ProfileCompiler.Style?.toPromptStyle(): de.vera.ai.prompt.CharacterStyle =
    if (this == null) de.vera.ai.prompt.CharacterStyle() else de.vera.ai.prompt.CharacterStyle(tone, emojis, questions, length)
