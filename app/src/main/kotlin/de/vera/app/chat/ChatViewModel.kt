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
import de.vera.relationship.consent.AdultPolicy
import de.vera.relationship.consent.AgeGuard
import de.vera.relationship.consent.HistoryFilter
import de.vera.relationship.consent.ModelMarkers
import de.vera.relationship.consent.SceneEnvelope
import de.vera.memory.AdultSession
import de.vera.relationship.consent.SceneParticipants
import de.vera.relationship.consent.UserAction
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
    /** Szenenrahmen des Erwachsenenbereichs (v9), zu dem die Nachricht gehört. */
    val sceneId: String? = null,
    /** Chatverlauf 2.0 (ADR-048): Zeitpunkt der Nachricht (0 = unbekannt), für Pausen im Verlauf an das Modell. */
    val at: Long = 0L,
)

data class ChatUiState(
    val characterId: CharacterId? = null,
    val characterName: String = "VERA",
    val conversationId: String? = null,
    val messages: List<UiMessage> = emptyList(),
    val kind: ConversationKind = ConversationKind.COMPANION,
    /** Begleiterin 2.0 (B4): Figur ist männlich („Begleiter“ statt „Begleiterin“ im Menü). */
    val figureMale: Boolean = false,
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
    /** Erwachsenenbereich dieser Figur eingeschaltet (ADR-040). */
    val adultForCharacter: Boolean = false,
    /** Höchste Stufe, die beim Szenenstart angeboten wird (global, Figur, Beziehung). */
    val offerCeiling: IntimacyMode = IntimacyMode.NORMAL,
    /** Obergrenze der laufenden Szene, null = kein Szenenrahmen. */
    val sceneCeiling: IntimacyMode? = null,
    /** Die Figur hat gerade eine Szene vorgeschlagen (Chip hervorheben). */
    val sceneSuggested: Boolean = false,
    /** „Nur nach Rückfrage“-Thema, das noch bestätigt werden kann: itemId to Bezeichnung. */
    val askFirst: Pair<String, String>? = null,
    /** Alter der eigenen Rolle fehlt noch: einmal fragen (Ja im Gespräch). */
    val askRoleAge: Boolean = false,
    /** Szene aus der letzten App-Sitzung, die nur per Tipp fortgesetzt werden kann (Tempo-Auftrag Paket 3). */
    val resumable: ResumableScene? = null,
    /** Beendete Szene, zu der „merken / löschen“ gefragt wird. */
    val sceneEnded: String? = null,
    /** Szenario 1.0 Paket 4: laufendes erfundenes Treffen in diesem Gespräch (Szenenleiste), sonst null. */
    val meetup: MeetupUi? = null,
    /** Pausiertes Treffen dieser Figur, als Karte im Hauptchat (wegwischbar). */
    val pausedMeetup: MeetupUi? = null,
    /** Übersicht „Gemeinsame Erlebnisse“ (offen, wenn nicht null). */
    val meetups: List<MeetupItem>? = null,
    /** Intuitive Chatsteuerung Phase 3: gelernte Vorliebe dieser Figur (Kurztext für die Übersicht), sonst null. */
    val intentLearned: String? = null,
    /** Vorlesen erlaubt (männliche Figuren nicht: es gibt nur Frauenstimmen, Drei Figuren E3). */
    val voiceAllowed: Boolean = true,
    /** Messenger-Chatgefühl M1 (ADR-056): ihre Antworten im Handy-Chat als mehrere Blasen zeigen (Einstellung der Figur). */
    val messenger: Boolean = true,
    /** M4: Register „Chat“ – Satzanfänge in der Anzeige klein. */
    val chatCase: Boolean = false,
    /** M3: Figur benutzt keine Emojis, dann auch keine Reaktionen. */
    val emojisOff: Boolean = false,
    /** M7: Titel der Startszene dieses Gesprächs (Chat-Einstieg), für den Chatkopf. */
    val openingTitle: String? = null,
)

/** Kurzform eines Treffens für Leiste und Karte. */
data class MeetupUi(val id: String, val title: String, val typeLabel: String, val phaseLabel: String, val location: String)

/** Eintrag der Übersicht „Gemeinsame Erlebnisse“. */
data class MeetupItem(
    val id: String,
    val title: String,
    val typeLabel: String,
    val status: de.vera.scenario.ScenarioStatus,
    val phaseLabel: String,
    val location: String,
    val situation: String,
    val summary: String,
    val events: List<de.vera.memory.ScenarioStore.Event>,
    val updatedAt: Long,
    /** Drei Figuren Paket 3: verbundene Figuren (id to Name), an die Ereignisse weitergegeben werden können. */
    val partners: List<Pair<String, String>> = emptyList(),
    /** Ereignis-ID → IDs der Figuren, die es schon kennen. */
    val knownBy: Map<String, List<String>> = emptyMap(),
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
    /** Harter Stopp (Stopp, Altersstopp, Abbruch) in diesem Gespräch seit dem Öffnen: keine Verliebt-Zeilen (Erwachsenenmodus 2.0 M1). */
    private var hardStopThisSession = false

    /** Erwachsenenbereich der aktiven Figur für dieses Gespräch (ADR-040). Ersetzt das automatische Hochstufen aus ADR-031. */
    private var adult: AdultSession? = null

    /** Szenario 1.0 Paket 4: das Treffen, dessen Gespräch gerade offen ist (null = Hauptchat). */
    @Volatile private var meetupScenario: de.vera.scenario.Scenario? = null
    /** Treffen-Nachrichten seit dem letzten Snapshot. */
    private var meetupSinceSnapshot = 0

    /** Charakter-Zentrale 3.0: Romantik je Figur. Global erlaubt bleibt Voraussetzung; aus = auch kein Intimmodus. */
    @Volatile private var figureRomance = true
    /** Figur, für die die Schalter gelten (wird zu Beginn von [load] gesetzt). */
    @Volatile private var figureId: CharacterId? = null
    /** Fest gesperrter Erwachsenenbereich je Figur (mitgelieferte Figuren, CharacterSettings.adultLocked). */
    @Volatile private var figureAdult = true
    /** Männliche Figur (Drei Figuren Paket 2): Prompt sagt „Begleiter“, kein Vorlesen. */
    @Volatile private var figureMale = false

    /** Die Nähe-Einstellungen für alle, eingeschränkt durch die aktuelle Figur. */
    private fun intimacy(): de.vera.relationship.consent.IntimacySettings = container.intimacy.settings.value.let {
        val r = if (figureRomance) it else it.copy(romanceEnabled = false, adultIntimateEnabled = false)
        if (figureAdult) r else r.copy(adultIntimateEnabled = false)
    }

    private fun applyIntimacy() {
        val st = intimacy()
        consent.updateSettings(st)
        _state.update { it.copy(romanceEnabled = st.romanceEnabled && adult?.roleGate?.romanceAllowed != false, adultEnabled = st.adultIntimateEnabled && st.adultOnlyAcknowledged, intimacyMode = consent.mode) }
    }

    private fun setFigureRomance(on: Boolean) {
        if (figureRomance == on) return
        figureRomance = on
        applyIntimacy()
    }

    /** Messenger-Chatgefühl (ADR-056): Anzeige-Einstellungen der Figur, auch für den Neuaufbau des Zustands in [load]. */
    @Volatile private var figureMessenger = true
    @Volatile private var figureChatCase = false
    @Volatile private var figureEmojisOff = false

    private fun applyFigureSwitches(s: de.vera.character.CharacterSettings) {
        figureMessenger = de.vera.character.ProfileCompiler.messenger(s)
        figureChatCase = de.vera.character.ProfileCompiler.chatCase(s)
        figureEmojisOff = s.single("sprache.emojis") == "keine"
        _state.value.let { st ->
            if (st.messenger != figureMessenger || st.chatCase != figureChatCase || st.emojisOff != figureEmojisOff) {
                _state.update { it.copy(messenger = figureMessenger, chatCase = figureChatCase, emojisOff = figureEmojisOff) }
            }
        }
        figureMale = de.vera.character.FigureSwitches.male(s)
        if (_state.value.figureMale != figureMale) _state.update { it.copy(figureMale = figureMale) }
        val voice = de.vera.character.FigureSwitches.voice(s)
        if (_state.value.voiceAllowed != voice) _state.update { it.copy(voiceAllowed = voice) }
        val adult = de.vera.character.FigureSwitches.adult(s)
        if (figureAdult != adult) { figureAdult = adult; if (figureRomance == de.vera.character.FigureSwitches.romance(s)) applyIntimacy() }
        setFigureRomance(de.vera.character.FigureSwitches.romance(s))
    }

    /** Höchstes Angebot aus dem Beziehungssystem (NearnessPolicy.maxOffer), nach jedem Zug aktualisiert. */
    private var maxOffer: IntimacyMode = IntimacyMode.NORMAL

    /** Kurzer Stand der laufenden Szene (nur im Speicher). */
    private var sceneStateText = ""
    /** Nachklang nach „Beenden“ (3.0 §6.4): nur im Speicher, nie nach Stopp. */
    private var aftercareLeft = 0
    private var aftercareLines: List<String> = emptyList()
    /** „langsamer“ in dieser Nachricht: einmal ein Hinweis an die Figur. */
    private var slowNote = false
    /** Zögern in dieser Nachricht (Intimes Erleben L4). */
    private var unsureNote = false
    /** Nach „Ausblenden“: die nächste Antwort bekommt einmal [ModeInstructions.FADE_OUT]. */
    private var fadeNote = false

    /** Anzahl Szenennachrichten beim letzten Szenenstand. */
    private var sceneStateAt = 0

    /** Nähe-Einstellungen, eingeschränkt durch die aktuelle Figur (Charakter-Zentrale 3.0). */
    private fun global() = intimacy()

    private fun refreshAdultState() {
        val a = adult
        val ceiling = AdultPolicy.effectiveCeiling(global(), a?.settings, maxOffer, a?.roleGate)
        _state.update {
            it.copy(
                intimacyMode = consent.mode,
                adultForCharacter = a?.enabled == true,
                offerCeiling = ceiling,
                sceneCeiling = consent.envelope?.ceiling,
            )
        }
    }

    /** Szene in der Datenbank abschließen (ohne Erinnerung). Läuft im Hintergrund. */
    private fun closeSceneInDb(sceneId: String) {
        container.appScope.launch { runCatching { database.use { it.adult.endScene(sceneId, null) } } }
    }

    init {
        // 18+-Einstellungen im Profil geändert: für dieses Gespräch neu laden (ADR-040).
        viewModelScope.launch {
            container.adultRevision.collect { rev ->
                if (rev == 0) return@collect
                val id = _state.value.characterId ?: return@collect
                runCatching { database.use { h -> AdultSession.load(h.adult, h.characterSettings, id, h.chat, h.roles) } }.getOrNull()?.let { adult = it }
                refreshAdultState()
            }
        }
    }

    init {
        viewModelScope.launch {
            container.intimacy.settings.collect { applyIntimacy(); refreshAdultState() }
        }
        viewModelScope.launch {
            runCatching { container.characters.refresh() }.onFailure { e -> _state.update { it.copy(dbError = e.message, loading = false) } }
            container.characters.activeId.collect { id -> load(id) }
        }
        viewModelScope.launch {
            // Namensänderungen im Profil sofort übernehmen.
            container.characters.list.collect { list ->
                // Während load() steht im Zustand noch die alte Figur: sonst bekäme die neue Figur deren Romantik-Schalter
                // (Gerätebefund 2026-12-09: „Romantik“-Chip bei Mitsy).
                val id = figureId ?: _state.value.characterId ?: return@collect
                list.firstOrNull { it.id == id }?.let { c -> _state.update { it.copy(characterName = c.name, characterAge = c.age) } }
                // Profil gespeichert: Romantik je Figur neu lesen (Charakter-Zentrale 3.0).
                runCatching { database.use { it.characterSettings.get(id) } }.getOrNull()
                    ?.let { applyFigureSwitches(it) }
            }
        }
    }

    private suspend fun load(id: CharacterId, scenarioId: String? = null) {
        // Szenario 1.0 Paket 4: Wer ein laufendes Treffen verlässt (Figurwechsel, Zurück zum Chat), pausiert es.
        meetupScenario?.takeIf { it.id != scenarioId }?.let { left ->
            runCatching { database.use { h -> h.scenarios.get(left.id)?.takeIf { it.status == de.vera.scenario.ScenarioStatus.ACTIVE }?.let { h.scenarios.setStatus(it.id, de.vera.scenario.ScenarioStatus.PAUSED) } } }
            queueMeetupSnapshot(left, final = false)
        }
        meetupScenario = null
        meetupSinceSnapshot = 0
        figureId = id
        stop()
        cancelOpening()
        _state.update { it.copy(loading = true) }
        try {
            consent.envelope?.let { closeSceneInDb(it.sceneId) }
            consent.startSession()
            sceneStateText = ""
        sceneStateAt = 0
            var relationship = RelationshipState()
            var resumeCandidate: ResumableScene? = null
            var paused: de.vera.scenario.Scenario? = null
            var openingTitle: String? = null
            val (conv, msgs, ratings) = database.use { h ->
                val figureSettings = h.characterSettings.get(id)
                applyFigureSwitches(figureSettings)
                val scenario = scenarioId?.let { h.scenarios.get(it) }?.takeIf { it.characterId == id.value && it.status == de.vera.scenario.ScenarioStatus.ACTIVE }
                meetupScenario = scenario
                paused = if (scenario == null) h.scenarios.list(id).firstOrNull { it.status == de.vera.scenario.ScenarioStatus.PAUSED } else null
                val c = scenario?.let { h.chat.conversation(it.conversationId) } ?: h.chat.currentConversation(id)
                val m = h.chat.messages(c.conversationId)
                // Messenger-Chatgefühl M7: Steht ein Chat-Einstieg im Gespräch, nennt der Chatkopf seinen Titel.
                if (scenario == null && m.any { it.messageId.startsWith(de.vera.character.Opening.ID_PREFIX) }) {
                    val last = openingPrefs.getInt("last_" + id.value, 0)
                    openingTitle = de.vera.character.Opening.variants(figureSettings).let { v -> (v.firstOrNull { it.number == last } ?: v.firstOrNull())?.title }
                }
                val turn = h.relationship.engine.current(id, intimacy().romanceEnabled)
                relationship = turn.display
                // Nach Neustart oder Figurwechsel läuft keine Szene mehr. Eine nicht gestoppte Szene dieses Gesprächs aus den
                // letzten 24 Stunden kann nur per Tipp fortgesetzt werden, mit neuer Prüfung und neuer Zustimmung.
                val open = h.adult.scenes(id).filter { it.status != "ENDED" }
                resumeCandidate = open.firstOrNull { it.conversationId == c.conversationId && System.currentTimeMillis() - it.startedAt < RESUME_WINDOW_MS }
                    ?.let { ResumableScene(it.sceneId, it.ceiling, it.settingText) }
                open.forEach { sc -> h.adult.endScene(sc.sceneId, null) }
                adult = AdultSession.load(h.adult, h.characterSettings, id, h.chat, h.roles)
                // Rollenprüfung (Rollensystem 3.1): Familien- und Schulrollen nie Romantik.
                maxOffer = de.vera.relationship.domain.NearnessPolicy.maxOffer(turn.model, intimacy().romanceEnabled, adult?.roleGate)
                Triple(c, m, m.filter { it.role == "ASSISTANT" }.mapNotNull { x -> h.style.ratingOf(x.messageId)?.let { x.messageId to it } }.toMap())
            }
            // Nach einem Neustart ist der Modus NORMAL; stand eine gesteigerte Szene im Verlauf, gilt sie als beendet.
            stoppedEarlier = msgs.any { it.intimacy != IntimacyMode.NORMAL.name }
            hardStopThisSession = false
            val record = container.characters.list.value.firstOrNull { it.id == id }
            val name = container.characters.list.value.firstOrNull { it.id == id }?.name ?: "VERA"
            windowStart = conv.windowStart
            val st = intimacy()
            _state.value = ChatUiState(
                intimacyMode = consent.mode,
                romanceEnabled = st.romanceEnabled && adult?.roleGate?.romanceAllowed != false,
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
                    UiMessage(m.messageId, role, text, rating = ratings[m.messageId], intimacy = intimacy, sceneId = m.adultSceneId, at = m.createdAt)
                },
                droppedFromContext = windowStart,
                loading = false,
                resumable = resumeCandidate?.takeIf { adult?.enabled == true },
                meetup = meetupScenario?.toUi(),
                pausedMeetup = paused?.toUi(),
                messenger = figureMessenger,
                chatCase = figureChatCase,
                emojisOff = figureEmojisOff,
                openingTitle = openingTitle?.takeIf { it.isNotBlank() },
            )
            refreshAdultState()
            // Der Chat-Einstieg gehört zum Hauptchat, nie zu einem Treffen.
            if (meetupScenario == null) runCatching { ensureOpening() }
        } catch (t: Throwable) {
            _state.update { it.copy(loading = false, dbError = "Datenbank: ${t.message ?: t.javaClass.simpleName}") }
        }
    }

    fun setKind(kind: ConversationKind) {
        if (kind == _state.value.kind) return
        // Ein Treffen ist immer eine gemeinsame Geschichte; die Art wechselt man über Pause oder Beenden.
        if (meetupScenario != null) return
        // Szenario 1.0 (Fix R3): Ein Moduswechsel beendet eine laufende Nähe-Szene zuerst, ohne Merken-Frage und ohne
        // Nachklang (abgestimmt mit dem Erwachsenenbereich: stopScene, nicht endScene). Keine Zustimmung geht mit.
        if (consent.envelope != null) stopScene()
        _state.update { it.copy(kind = kind) }
        saveConversation()
        // Begleiterin 2.0 (ADR-050, B1): Im Alltag meldet sich die Figur nicht von selbst; zurück in der Begleiterin
        // setzt das nächste Vorbereiten (App im Hintergrund) die Zeitfenster der Figur wieder.
        if (!de.vera.conversation.CompanionMode.proactiveAllowed(kind)) _state.value.characterId?.let { id ->
            runCatching { container.proactive.setFigure(id.value, _state.value.characterName, emptySet()); container.proactive.clearPrepared() }
        }
    }

    fun setScene(scene: String) {
        _state.update { it.copy(scene = scene) }
        // Zustimmung gilt nur für eine Szene: Szenenwechsel fällt auf Romantik zurück.
        val env = consent.envelope
        if (env != null || consent.mode == IntimacyMode.SENSUAL || consent.mode.isAdult) {
            consent.onUserAction(UserAction.ChangeScene(sceneId()))
            env?.let { closeSceneInDb(it.sceneId) }
            _state.update { it.copy(intimacyMode = consent.mode, notice = "Neue Szene: Nähe ist wieder auf Romantik. Für mehr bitte eine neue Szene starten.") }
            refreshAdultState()
        }
    }

    private fun sceneId(): String = "${_state.value.conversationId}:${_state.value.scene.trim().hashCode()}"

    // ---------------------------------------------------------------- Nähe (nur Bedienhandlungen, §19)

    private fun act(action: UserAction, okNotice: String? = null) {
        val d = consent.onUserAction(action)
        _state.update { it.copy(intimacyMode = consent.mode, notice = (d as? Decision.Rejected)?.reason ?: okNotice) }
        refreshAdultState()
    }

    /** Romantik ohne Szene (ein Tipp, wie bisher). Die Obergrenze kommt aus den Einstellungen und der Beziehungsart, nicht aus Punkten. */
    fun enableRomance() {
        if (adult?.roleGate?.romanceAllowed == false) {
            _state.update { it.copy(notice = de.vera.relationship.roles.RoleGate.notice(adult!!.roleGate!!) ?: "Romantik passt nicht zu dieser Rolle.") }
            return
        }
        if (maxOffer.rank < IntimacyMode.ROMANTIC.rank) {
            _state.update { it.copy(notice = "Romantik passt gerade nicht zu eurer Beziehung (Beziehungsart oder offener Konflikt).") }
            return
        }
        act(UserAction.EnableRomance)
    }

    /**
     * „Ja im Gespräch“ (Entscheidung Patrick 2026-12-09): ohne Dialog. Obergrenze aus Profil, Einstellungen, Rolle und
     * Beziehung; Erwachsenenstufen nur entsperrt. Alter der eigenen Rolle kommt einmal aus den Nähe-Einstellungen.
     * Gestartet wird nur durch einen Tipp („Mehr Nähe“) oder ein klares Ja auf einen Vorschlag der Figur.
     */
    fun startNearness(): Boolean {
        val s = _state.value
        val age = global().userRoleAge
        if (age == null || age < 18) { _state.update { it.copy(askRoleAge = true) }; return false }
        val ceiling = if (container.adultLock.isOpen()) s.offerCeiling else IntimacyMode.min(s.offerCeiling, IntimacyMode.SENSUAL)
        return startScene(ceiling, age, "")
    }

    /**
     * Szene aus der letzten Sitzung fortsetzen (Tempo-Auftrag Paket 3). Nur per Tipp. Alle Prüfungen laufen neu, die Stufe
     * beginnt wieder bei „romantisch“, die Grenze ist höchstens die alte. Der Verlauf dieser Szene kommt zurück in den Prompt.
     */
    fun resumeScene(): Boolean {
        val r = _state.value.resumable ?: return false
        val age = global().userRoleAge
        if (age == null || age < 18) { _state.update { it.copy(askRoleAge = true) }; return false }
        val s = _state.value
        val now = if (container.adultLock.isOpen()) s.offerCeiling else IntimacyMode.min(s.offerCeiling, IntimacyMode.SENSUAL)
        return startScene(IntimacyMode.min(r.ceiling, now), age, r.setting, resumeSceneId = r.sceneId)
    }

    /** Alter der eigenen Rolle einmal speichern (ab 18), dann Nähe starten. */
    fun setRoleAgeAndStart(age: Int?) {
        _state.update { it.copy(askRoleAge = false) }
        if (age == null || age < 18) { _state.update { it.copy(notice = "Nähe gibt es nur, wenn deine Rolle mindestens 18 ist.") }; return }
        container.intimacy.update { it.copy(userRoleAge = age) }
        startNearness()
    }

    fun dismissRoleAge() = _state.update { it.copy(askRoleAge = false) }

    /**
     * Szenenrahmen starten (ADR-040): Obergrenze und Alter aller Beteiligten. Danach darf die Figur innerhalb dieser
     * Grenze selbst weiterentwickeln. Alle Sperren (Alter, Rolle, Familie, Entsperrung) gelten hier.
     */
    fun startScene(ceiling: IntimacyMode, userRoleAge: Int?, setting: String, resumeSceneId: String? = null): Boolean {
        val s = _state.value
        val a = adult
        val conv = s.conversationId ?: return false
        val characterId = s.characterId ?: return false
        if (a?.enabled != true) { _state.update { it.copy(notice = "Der Erwachsenenbereich ist für ${s.characterName} aus (Profil → Geschützt).") }; return false }
        if (ceiling.isAdult && !container.adultLock.isOpen()) { _state.update { it.copy(notice = "Der 18+-Bereich ist gesperrt. Bitte zuerst mit Fingerabdruck entsperren.") }; return false }
        val cap = IntimacyMode.min(ceiling, s.offerCeiling)
        if (cap.rank < IntimacyMode.ROMANTIC.rank) { _state.update { it.copy(notice = "Eine Szene ist gerade nicht möglich (Einstellungen oder Beziehung).") }; return false }
        // Szenario 1.0 Paket 4: Im Treffen gelten auch Titel, Ausgangslage und Stand des Treffens (Alter, Familie).
        meetupScenario?.let { m ->
            if (de.vera.scenario.ScenarioGuards.blocksNearness(m)) {
                _state.update { it.copy(notice = "In diesem Treffen gibt es keine Nähe-Szene: Im Treffen steht ein Hinweis auf Alter oder Familie.") }
                return false
            }
        }
        if (AgeGuard.checkText(setting + " " + s.scene) is AgeGuard.Result.Hit) {
            _state.update { it.copy(notice = "Die Szene startet nicht: Im Szenentext steht ein Hinweis auf eine nicht volljährige Figur.") }
            return false
        }
        // Rollensystem 3.1: Familienrollen gibt es in Szenen nie, auch nicht über den Szenentext.
        if (de.vera.relationship.roles.FamilyGuard.checkSceneSetting(setting + " " + s.scene)) {
            _state.update { it.copy(notice = "Die Szene startet nicht: Familienrollen gibt es im Erwachsenenbereich nicht.") }
            return false
        }
        a.roleGate?.let { g -> if (!g.adultAllowed && ceiling.isAdult) { _state.update { it.copy(notice = de.vera.relationship.roles.RoleGate.notice(g)) }; return false } }
        val participants = SceneParticipants(mapOf(s.characterName to s.characterAge, "Ich" to userRoleAge))
        if (!participants.allClearlyAdult) {
            _state.update { it.copy(notice = "Eine Szene braucht ein Alter ab 18 für ${s.characterName} (Profil) und für deine Rolle.") }
            return false
        }
        val sceneId = resumeSceneId ?: ("$conv:" + UUID.randomUUID())
        val env = SceneEnvelope(sceneId, characterId.value, cap, participants, startedAt = System.currentTimeMillis())
        // Tempo „Direkt“ (Patrick 2026-12-10): Eine neue Szene beginnt gleich „sinnlich“, wenn die Grenze das erlaubt.
        // Fortsetzen nach Neustart beginnt immer wieder „romantisch“.
        val start = if (resumeSceneId == null && a.tempo == de.vera.relationship.consent.Tempo.DIRECT && cap.rank >= IntimacyMode.SENSUAL.rank) IntimacyMode.SENSUAL else IntimacyMode.ROMANTIC
        val d = consent.onUserAction(UserAction.StartScene(env, start))
        if (d is Decision.Rejected) { _state.update { it.copy(notice = d.reason) }; return false }
        a.onSuggestionAnswered(true)
        sceneStateText = ""
        sceneStateAt = 0
        stoppedEarlier = false
        val why = ceilingReason(cap, a.settings?.maxMode)
        _state.update { it.copy(sceneSuggested = false, askFirst = null, resumable = null, notice = (if (resumeSceneId != null) "Szene fortgesetzt. " else "") + "Nähe an, höchstens „${ModelMarkers.nameOf(cap)}“" + (why?.let { w -> " ($w)" } ?: "") + ". „Stopp“ wirkt immer sofort.") }
        refreshAdultState()
        container.appScope.launch {
            runCatching {
                database.use {
                    if (resumeSceneId != null) it.adult.reopenScene(sceneId, cap)
                    else it.adult.startScene(characterId, sceneId, conv, cap, start, participants, setting)
                }
            }
        }
        return true
    }

    /** Warum die Grenze unter der Profil-Grenze liegt (Tempo-Auftrag R6/R7). Nur zur Anzeige, ändert nichts. */
    private fun ceilingReason(cap: IntimacyMode, figureMax: IntimacyMode?): String? {
        if (figureMax == null || cap.rank >= figureMax.rank) return null
        return when {
            figureMax.isAdult && !container.adultLock.isOpen() -> "18+ ist gesperrt, Fingerabdruck entsperrt"
            figureMax.isAdult && !(global().adultIntimateEnabled && global().adultOnlyAcknowledged) -> "18+ ist in den Nähe-Einstellungen aus"
            maxOffer.rank < figureMax.rank -> "mehr passt gerade nicht zu eurer Beziehung"
            else -> null
        }
    }

    /** Vorschlag der Figur ablehnen: in diesem Gespräch kein neuer Vorschlag. */
    fun declineSuggestion() {
        adult?.onSuggestionAnswered(false)
        _state.update { it.copy(sceneSuggested = false) }
    }

    /** „Nur nach Rückfrage“-Thema für diese Szene erlauben. */
    fun confirmAskFirst() {
        val (id, label) = _state.value.askFirst ?: return
        consent.confirmAskFirst(id)
        _state.update { it.copy(askFirst = null, notice = "„$label“ ist für diese Szene in Ordnung.") }
    }

    /** Nach einer Pause im selben Rahmen weiter. */
    fun continueScene() {
        val env = consent.envelope ?: return
        act(UserAction.ContinueScene(env.sceneId))
        container.appScope.launch { runCatching { database.use { it.adult.updateScene(env.sceneId, "ACTIVE", consent.mode) } } }
    }

    /** „Ausblenden“: wie „Beenden“, die nächste Antwort ist ein einziger ruhiger Übergangssatz (Marktvergleich M3). */
    fun fadeOut() = closeScene(fade = true)

    /** Szene in Ruhe beenden: danach fragt die App „merken?“ und „aus dem Verlauf löschen?“. */
    fun endScene() = closeScene(fade = false)

    private fun closeScene(fade: Boolean) {
        val env = consent.envelope ?: return
        stop()
        consent.onUserAction(if (fade) UserAction.FadeOut else UserAction.BackToNormal)
        fadeNote = fade
        stoppedEarlier = true
        // Intimes Erleben L1: Ton je Figur und Abwechslung je Szene.
        aftercareLines = de.vera.relationship.consent.Aftercare.lines(
            adult?.settings, adult?.items.orEmpty(), adult?.traits.orEmpty(), env.sceneId.hashCode(), faded = fade,
        )
        aftercareLeft = if (aftercareLines.isEmpty()) 0 else de.vera.relationship.consent.Aftercare.TURNS
        _state.update {
            it.copy(
                sceneEnded = if (adult?.settings?.rememberDefault == "NEVER") null else env.sceneId,
                messages = it.messages + UiMessage(
                    UUID.randomUUID().toString(), ChatRole.VERA,
                    if (fade) "Die Szene blendet aus. Ihr seid wieder im normalen Gespräch." else "Szene beendet. Ihr seid wieder im normalen Gespräch.",
                    system = true,
                ),
            )
        }
        // Sofort schließen (auch bei „Merken?“-Frage), damit ein Neustart eine beendete Szene nie zum Fortsetzen anbietet.
        closeSceneInDb(env.sceneId)
        refreshAdultState()
    }

    /**
     * Antwort auf „Szene merken? / aus dem Verlauf löschen?“. Merken erzeugt eine kurze, nicht explizite Zusammenfassung
     * im getrennten Intimgedächtnis (Auftrag §9.3). Löschen entfernt die Nachrichten der Szene.
     */
    fun answerSceneEnd(remember: Boolean, deleteFromHistory: Boolean) {
        val sceneId = _state.value.sceneEnded ?: return
        val characterId = _state.value.characterId ?: return
        val sceneMsgs = _state.value.messages.filter { it.sceneId == sceneId && !it.system && it.error == null && it.text.isNotBlank() }
        _state.update { s -> s.copy(sceneEnded = null, messages = if (deleteFromHistory) s.messages.filterNot { it.sceneId == sceneId } else s.messages) }
        val ageHit = adult?.ageGuardHit == true
        container.appScope.launch {
            val summary = if (remember && !ageHit && sceneMsgs.isNotEmpty() && engineReady()) summarizeScene(characterId, sceneMsgs) else null
            runCatching {
                database.use { h ->
                    if (deleteFromHistory) {
                        summary?.let { h.adult.addSceneMemory(characterId, null, it) }
                        h.adult.deleteScene(sceneId)
                    } else h.adult.endScene(sceneId, summary, sceneStateText)
                }
            }
            if (remember && summary == null) _state.update { it.copy(notice = "Die Szene konnte nicht zusammengefasst werden (Modell nicht bereit).") }
        }
    }

    private suspend fun summarizeScene(characterId: CharacterId, msgs: List<UiMessage>): String? = runCatching {
        val character = container.characters.list.value.firstOrNull { it.id == characterId }
        val window = container.lastLoadConfig?.maxContextTokens ?: ContextBudget().contextWindow
        val built = PromptBuilder(budget = ContextBudget(contextWindow = window)).build(
            de.vera.conversation.SidePrompts.input(
                de.vera.conversation.SidePrompts.Path.SCENE_SUMMARY, "scene-" + UUID.randomUUID(), de.vera.conversation.SidePrompts.Frame(brief(character)),
                msgs.takeLast(40).map { ChatMessage(it.role, it.text) }, SCENE_SUMMARY_INSTRUCTION,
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
        ModelMarkers.parse(HumanStyle.polish(out.toString())).text.trim().take(500).takeIf { it.length >= 20 }
    }.getOrNull()

    fun dismissSceneEnd() {
        _state.value.sceneEnded?.let { closeSceneInDb(it) }
        _state.update { it.copy(sceneEnded = null) }
    }

    fun pause() {
        stop(); adult?.onStopped()
        act(UserAction.Pause, "Pausiert. Du entscheidest, ob und wie es weitergeht.")
        consent.envelope?.let { env -> container.appScope.launch { runCatching { database.use { it.adult.updateScene(env.sceneId, "PAUSED", IntimacyMode.PAUSED) } } } }
    }

    /** „Stopp“-Knopf: bricht sofort ab, beendet die Szene, zurück ins normale Gespräch. Danach keine Rückfrage. */
    fun stopScene() {
        stop()
        val env = consent.envelope
        consent.onUserAction(UserAction.Stop)
        consent.onUserAction(UserAction.Resume(IntimacyMode.NORMAL))
        stoppedEarlier = true
        aftercareLeft = 0
        fadeNote = false
        hardStopThisSession = true
        adult?.onStopped()
        env?.let { closeSceneInDb(it.sceneId) }
        _state.update {
            it.copy(
                intimacyMode = consent.mode,
                notice = null,
                sceneSuggested = false,
                askFirst = null,
                messages = it.messages + UiMessage(
                    UUID.randomUUID().toString(), ChatRole.VERA,
                    "Szene beendet. Ihr seid wieder im normalen Gespräch.",
                    system = true,
                ),
            )
        }
        refreshAdultState()
    }

    fun backToNormal() {
        adult?.onStopped()
        consent.envelope?.let { closeSceneInDb(it.sceneId) }
        act(UserAction.BackToNormal)
        if (stoppedEarlierCandidate()) stoppedEarlier = true
    }
    fun resumeRomance() = act(UserAction.Resume(IntimacyMode.ROMANTIC))

    /** Persönlichkeit plus Steckbrief (Alter, Aussehen, Herkunft, Beruf, Hobbys, wie ihr euch kennt). */
    private fun brief(c: de.vera.memory.CharacterRecord?): CharacterBrief {
        c ?: return PromptBuilder.VERA_DEFAULT
        val lines = c.profile.promptLines(c.age)
        return CharacterBrief(c.name, if (lines.isEmpty()) c.description else (listOf(c.description) + lines).filter { it.isNotBlank() }.joinToString("\n"), male = figureMale)
    }

    fun dismissNotice() = _state.update { it.copy(notice = null) }

    private fun stoppedEarlierCandidate() = _state.value.messages.any { it.intimacy == IntimacyMode.SENSUAL || it.intimacy.isAdult }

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
        if (meetupScenario != null) return
        stop()
        cancelOpening()
        val conv = _state.value.conversationId ?: return
        // Vor dem Leeren: Tagebucheintrag über das, was noch nicht drinsteht (Vorschlag 3).
        writeDiary(_state.value, minNew = 4)
        // Ein längeres gemeinsames Rollenspiel zählt als gemeinsames Erlebnis.
        val experience = _state.value.kind == ConversationKind.ROLEPLAY && _state.value.messages.size >= 10
        _state.update { it.copy(messages = emptyList(), droppedFromContext = 0, openingTitle = null) }
        windowStart = 0
        stoppedEarlier = false
        consent.envelope?.let { closeSceneInDb(it.sceneId) }
        consent.startSession()
        val characterId = _state.value.characterId
        val romance = intimacy().romanceEnabled
        _state.update { it.copy(intimacyMode = consent.mode) }
        viewModelScope.launch {
            val r = database.use { h ->
                h.chat.clearConversation(conv)
                if (experience && characterId != null) h.relationship.engine.sharedExperience(characterId, "Gemeinsames Rollenspiel", romance, fiction = true).display else null
            }
            r?.let { rs -> _state.update { it.copy(relationship = rs) } }
            // „Neues Gespräch“ ist ein ausdrücklich neuer Verlauf: der Chat-Einstieg darf wieder kommen.
            runCatching { ensureOpening() }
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
        val (slotTime, slot) = p.nextSlot() ?: return
        p.schedule()
        val s = _state.value
        val characterId = s.characterId ?: return
        // Charakter-Zentrale 3.0: Melden je Figur (innerhalb der Einstellung für alle).
        val figure = runCatching { database.use { it.characterSettings.get(characterId) } }.getOrNull() ?: de.vera.character.CharacterSettings()
        // Erwachsenenmodus 2.0 M6: verliebte Figur meldet sich zärtlich (nie intim), nur bei erlaubter Romantik und nicht nach hartem Stopp.
        val romanceOk = intimacy().romanceEnabled && adult?.roleGate?.romanceAllowed != false && de.vera.character.FigureSwitches.romance(figure)
        val bondKind = runCatching { database.use { it.relationship.engine.current(characterId, romanceOk).model.kind } }.getOrNull()
        val romantic = ModeInstructions.Feelings.of(
            figure.single("romantik.gefuehle"),
            romanticBond = bondKind == de.vera.relationship.domain.RelationshipKind.ROMANCE || bondKind == de.vera.relationship.domain.RelationshipKind.COUPLE,
            romanceAllowed = romanceOk,
            hardStopThisSession = hardStopThisSession,
        ) != ModeInstructions.Feelings.NONE
        val proactiveProfile = de.vera.character.ProfileCompiler.compile(figure, de.vera.character.ProfileCompiler.Context(romanceAllowed = romanceOk))
        // Begleiterin 2.0 (ADR-050, B1): Im Alltag keine Morgen-/Abendnachricht, auch keine Vorlage.
        if (!de.vera.conversation.CompanionMode.proactiveAllowed(s.kind)) {
            p.setFigure(characterId.value, s.characterName, emptySet(), false); p.clearPrepared(); return
        }
        p.setFigure(characterId.value, s.characterName, setOf("morgen", "abend").filter { de.vera.character.FigureSwitches.notify(figure, it) }.toSet(), romantic)
        if (!de.vera.character.FigureSwitches.notify(figure, slot)) { p.clearPrepared(); return }
        if (s.generating || !engineReady() || s.kind == ConversationKind.ROLEPLAY) return
        val recent = s.messages.filter { !it.system && it.error == null && !it.streaming && it.text.isNotBlank() }.takeLast(12)
        if (recent.any { it.intimacy != IntimacyMode.NORMAL }) return
        val character = container.characters.list.value.firstOrNull { it.id == characterId }
        // Marktvergleich M2 (ADR-048): fälliger offener Punkt aus dem Chat (nicht Fiktion, nicht aus Szenen), höchstens 1 pro Tag,
        // frühestens 6 Stunden nach deiner letzten Nachricht. Nur wenn die Figur sich etwas merken darf.
        val slotAt = slotTime.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val eventPick = if (!de.vera.character.FigureSwitches.memory(figure) || !p.eventAllowed(slotTime.toLocalDate())) null else runCatching {
            val lastUser = maxOf(p.lastUserMessage, s.messages.lastOrNull { it.role == ChatRole.USER }?.at ?: 0L)
            database.use { h -> de.vera.conversation.ChatFlow.notificationPick(de.vera.memory.ChatEventStore(h.db), characterId, System.currentTimeMillis(), slotAt, lastUser) }
        }.getOrNull()
        val requestId = "proactive-" + UUID.randomUUID()
        diaryRequestId = requestId
        runCatching {
            val window = container.lastLoadConfig?.maxContextTokens ?: ContextBudget().contextWindow
            val built = PromptBuilder(budget = ContextBudget(contextWindow = window)).build(
                // Audit T02: Benachrichtigungen sprechen mit demselben Profil und Stil wie der Chat.
                de.vera.conversation.SidePrompts.input(
                    de.vera.conversation.SidePrompts.Path.PROACTIVE, requestId,
                    de.vera.conversation.SidePrompts.Frame(
                        brief(character), character?.userAddress ?: container.userSelf.state.value.name, container.userSelf.state.value.gender,
                        proactiveProfile.lines, proactiveProfile.style.toPromptStyle(),
                    ),
                    recent.map { ChatMessage(it.role, it.text) }, de.vera.app.notify.Proactive.instruction(
                        slot, romantic,
                        // Drei Figuren: Alltag zur Meldezeit (z. B. Mara samstags früh auf dem Markt).
                        listOfNotNull(eventPick?.second, de.vera.character.DayRhythm.notificationLine(figure, slotTime)).joinToString(" ").ifEmpty { null },
                    ),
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
            // Conversation Integrity P4: keine Meldung, die nur eine frühere Antwort wiederholt.
            val repeats = de.vera.conversation.RepeatCheck.isRepeat(text, recent.filter { it.role == ChatRole.VERA }.map { it.text })
            if (repeats) p.clearPrepared()
            if (text.length in 8..400 && !repeats) {
                p.prepare(characterId.value, s.characterName, text, slot)
                eventPick?.let { (e, _) ->
                    p.markEventDay(slotTime.toLocalDate())
                    runCatching { database.use { h -> de.vera.conversation.ChatFlow.notificationUsed(de.vera.memory.ChatEventStore(h.db), e, slotAt) } }
                }
            }
        }
        diaryRequestId = null
    }

    /** Geöffnet über ihre Benachrichtigung: die Nachricht steht dann auch im Chat. */
    fun takeProactive() {
        val s = _state.value
        val characterId = s.characterId ?: return
        val conv = s.conversationId ?: return
        // Eine Benachrichtigung gehört in den Hauptchat, nie in ein erfundenes Treffen (sie bleibt bis dahin vorgemerkt).
        if (meetupScenario != null) return
        val (charId, text) = container.proactive.takePending() ?: return
        if (charId != null && charId != characterId.value) return
        val id = UUID.randomUUID().toString()
        _state.update { it.copy(messages = it.messages + UiMessage(id, ChatRole.VERA, text, at = System.currentTimeMillis())) }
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
        // Der Chat-Einstieg ist eine fiktive Ausgangslage, kein Erlebnis: nicht ins Tagebuch.
        val msgs = snapshot.messages.filter { !it.system && it.error == null && !it.streaming && it.text.isNotBlank() && it.intimacy == IntimacyMode.NORMAL && !it.id.startsWith(de.vera.character.Opening.ID_PREFIX) }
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
                    de.vera.conversation.SidePrompts.input(
                        de.vera.conversation.SidePrompts.Path.DIARY, requestId, de.vera.conversation.SidePrompts.Frame(brief(character)),
                        fresh.takeLast(40).map { ChatMessage(it.role, it.text) }, DiaryRepository.summaryInstruction(snapshot.characterName),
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

    /**
     * Szenenstand (Auftrag §8): In langen Szenen fasst das Modell alle 10 Nachrichten kurz zusammen, wo ihr seid und
     * was passiert ist, ohne explizite Einzelheiten. Der Stand kommt in den geschützten Block, damit nichts verloren geht,
     * wenn ältere Nachrichten aus dem Kontext fallen. Nur im Speicher; gespeichert wird er nur mit „Szene merken“.
     * Läuft wie das Tagebuch im Hintergrund und bricht ab, sobald du schreibst.
     */
    private fun updateSceneState() {
        val snapshot = _state.value
        val env = consent.envelope ?: return
        val characterId = snapshot.characterId ?: return
        if (snapshot.generating || diaryJob?.isActive == true || !engineReady()) return
        val sceneMsgs = snapshot.messages.filter { it.sceneId == env.sceneId && !it.system && it.error == null && !it.streaming && it.text.isNotBlank() }
        if (sceneMsgs.size < SCENE_STATE_MIN || sceneMsgs.size - sceneStateAt < SCENE_STATE_EVERY) return
        val character = container.characters.list.value.firstOrNull { it.id == characterId }
        val engine = container.activeEngine
        val previous = sceneStateText
        diaryJob = container.appScope.launch {
            runCatching {
                val requestId = "scene-state-" + UUID.randomUUID()
                diaryRequestId = requestId
                val window = container.lastLoadConfig?.maxContextTokens ?: ContextBudget().contextWindow
                val built = PromptBuilder(budget = ContextBudget(contextWindow = window)).build(
                    de.vera.conversation.SidePrompts.input(
                        de.vera.conversation.SidePrompts.Path.SCENE_STATE, requestId, de.vera.conversation.SidePrompts.Frame(brief(character)),
                        sceneMsgs.takeLast(30).map { ChatMessage(it.role, it.text) },
                        SCENE_STATE_INSTRUCTION + if (previous.isNotBlank()) " Bisheriger Stand: $previous" else "",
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
                val text = ModelMarkers.parse(HumanStyle.polish(out.toString())).text.trim().take(400)
                // Nur übernehmen, wenn die Szene noch läuft und kein Altersschutz-Treffer vorliegt.
                if (text.length >= 20 && consent.envelope?.sceneId == env.sceneId && adult?.ageGuardHit != true &&
                    AgeGuard.checkText(text) !is AgeGuard.Result.Hit
                ) {
                    sceneStateText = text
                    sceneStateAt = sceneMsgs.size
                }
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

        cancelOpening()
        cancelDiary()
        container.proactive.noteUserMessage()
        // Paket 3: Wer ohne „Fortsetzen“ weiterschreibt, lässt die alte Szene ruhen. Nichts wird still fortgesetzt.
        if (s.resumable != null) _state.update { it.copy(resumable = null) }
        // „Ja im Gespräch“: Die Figur hat gerade Nähe vorgeschlagen und du sagst klar Ja. Nur deine Worte zählen.
        if (consent.envelope == null && s.sceneSuggested && de.vera.relationship.consent.ConsentPhrases.isClearYes(trimmed)) startNearness()
        // Tempo-Auftrag §3.2: Dein eigener, eindeutiger Wunsch startet wie der Knopf „Mehr Nähe“ (alle Prüfungen gelten).
        // Nicht bei Tempo „Langsam“ und nie aus Worten der Figur.
        else if (consent.envelope == null && adult?.enabled == true && adult?.tempo?.userWishCounts == true &&
            de.vera.relationship.consent.ConsentPhrases.wantsToStart(trimmed)
        ) startNearness()
        // Vor dem Modell: Stopp/Pause/Nein und ausgeschlossene Themen (App-Logik, nicht Prompt). Regeln in TurnGate (ADR-047).
        val gate = de.vera.conversation.TurnGate.check(de.vera.conversation.TurnGate.Input(trimmed, consent, adult, global()))
        val modeBefore = gate.modeBefore
        val envBefore = gate.envelopeBefore
        slowNote = gate.slowedDown
        unsureNote = (gate as? de.vera.conversation.TurnGate.Result.Proceed)?.unsure == true
        // Nachklang endet bei Stopp, Nein, Pause oder Themenwechsel sofort und bei einer neuen Szene.
        if (aftercareLeft > 0 && gate.endsAftercare) aftercareLeft = 0
        if (gate is de.vera.conversation.TurnGate.Result.Rejected) {
            val notice = when (gate.reason) {
                de.vera.conversation.TurnGate.Reason.BLOCKED_TOPIC -> "Du hast „${gate.label}“ ausgeschlossen. Die Nachricht wurde nicht gesendet."
                de.vera.conversation.TurnGate.Reason.ADULT_BOUNDARY -> "„${gate.label}“ ist für ${s.characterName} ausgeschlossen. Die Nachricht wurde nicht gesendet."
            }
            _state.update { it.copy(notice = notice) }
            return
        }
        gate as de.vera.conversation.TurnGate.Result.Proceed
        val interrupted = gate.interrupted
        if (interrupted) envBefore?.let { closeSceneInDb(it.sceneId) }
        val askFirst: Pair<String, String>? = gate.askFirst
        gate.ageStopCategory?.let { category ->
            envBefore?.let { closeSceneInDb(it.sceneId) }
            stoppedEarlier = true
            hardStopThisSession = true
            _state.update {
                it.copy(
                    notice = if (category == AdultSession.FAMILY_CATEGORY) "Die Szene wurde beendet: Familienrollen gibt es im Erwachsenenbereich nicht."
                    else "Die Szene wurde beendet: In deiner Nachricht steht ein Hinweis auf eine nicht volljährige Figur. Das gibt es in VERA nie.",
                )
            }
            refreshAdultState()
        }
        val mode = consent.mode
        val env = consent.envelope
        // Intuitive Chatsteuerung (Phase 2): einmal je Nachricht, nach Stopp/Grenzen (TurnGate) und nie in Nähe.
        // Startet nie Nähe, setzt nie sceneSuggested, leitet keine Zustimmung ab. Fehler → normales Gespräch.
        val intent = if (!interrupted && gate.ageStopCategory == null) runCatching {
            val bi = de.vera.relationship.domain.BalancedInitiative
            val im = initiativeMemory(characterId)
            de.vera.conversation.ChatIntent.decide(
                de.vera.conversation.ChatIntent.Input(
                    trimmed,
                    inMeetup = meetupScenario != null,
                    roleplay = s.kind == ConversationKind.ROLEPLAY && meetupScenario == null,
                    nearness = modeBefore.isEscalated || mode.isEscalated || envBefore != null || env != null,
                    suggested = bi.pendingSuggestion(im),
                    mutedToday = mutedToday(characterId),
                    declinePause = bi.inDeclinePause(im, System.currentTimeMillis()),
                    bias = de.vera.conversation.IntentLearning.bias(intentMemory(characterId)),
                ),
            ).also { d ->
                // Phase 3: Antwort auf einen offenen Vorschlag zählen (nur Ja/Nein, kein Text).
                if (bi.pendingSuggestion(im) != null) {
                    val yes = d.action is de.vera.conversation.ChatIntent.Action.StartMeetup && de.vera.scenario.MeetupWish.isYes(trimmed)
                    if (yes || de.vera.scenario.MeetupWish.isNo(trimmed)) {
                        saveIntentMemory(characterId, de.vera.conversation.IntentLearning.onSuggestionAnswered(intentMemory(characterId), yes))
                    }
                }
            }
        }.getOrNull() else null
        when (val a = intent?.action) {
            is de.vera.conversation.ChatIntent.Action.StartMeetup -> { startMeetupFromChat(characterId, conversationId, trimmed, a.type); return }
            de.vera.conversation.ChatIntent.Action.EndMeetup, de.vera.conversation.ChatIntent.Action.PauseMeetup -> {
                leaveMeetupFromChat(conversationId, trimmed, a == de.vera.conversation.ChatIntent.Action.EndMeetup); return
            }
            de.vera.conversation.ChatIntent.Action.MuteToday -> setMutedToday(characterId)
            else -> Unit
        }
        _state.update { it.copy(intimacyMode = mode, askFirst = askFirst ?: it.askFirst.takeIf { _ -> env != null }, sceneSuggested = false) }

        // Intime Nachrichten kommen nur innerhalb ihrer laufenden Szene in den Prompt (E3, ADR-040).
        // Chatverlauf 2.0 (ADR-048): vor deiner ersten Nachricht nach einer längeren Pause steht eine feste Markierung
        // („[am nächsten Tag]“), damit das Modell sieht, dass Zeit vergangen ist. Hängt nur an den Zeitstempeln: stabil.
        val sentAt = System.currentTimeMillis()
        val visible = s.messages.filter { it.error == null && !it.system && it.text.isNotBlank() }
        val fullHistory = HistoryFilter.apply(
            visible.mapIndexed { idx, m ->
                val mark = if (idx > 0 && m.role == ChatRole.USER) de.vera.conversation.TimeLens.marker(visible[idx - 1].at, m.at) else null
                HistoryFilter.Entry(ChatMessage(m.role, if (mark != null) "$mark ${m.text}" else m.text), m.intimacy, m.sceneId)
            },
            env,
        ) { ChatMessage(ChatRole.USER, HistoryFilter.GAP_NOTE) }
        val sendMark = visible.lastOrNull()?.let { de.vera.conversation.TimeLens.marker(it.at, sentAt) }
        if (windowStart > fullHistory.size) windowStart = 0
        val history = fullHistory.drop(windowStart)
        val requestId = UUID.randomUUID().toString()
        val userMsgId = UUID.randomUUID().toString()
        val answerId = UUID.randomUUID().toString()
        _state.update {
            it.copy(
                messages = it.messages + UiMessage(userMsgId, ChatRole.USER, trimmed, intimacy = modeBefore, sceneId = envBefore?.sceneId, at = sentAt) +
                    UiMessage(answerId, ChatRole.VERA, "", streaming = true, intimacy = mode, sceneId = env?.sceneId, at = sentAt),
                generating = true,
            )
        }
        currentRequestId = requestId
        val engine = container.activeEngine
        var initiativeOffered = false
        var answerMode = mode
        // Szenario 1.0 Paket 3: höchstens eine ausgewogene Eigeninitiative im Handy-Chat (nie Nähe, nie Szene).
        var balanced: de.vera.relationship.domain.BalancedInitiative.Initiative? = null
        var initiativeLines: List<String> = emptyList()
        // Szenario 1.0 Paket 4: Block des laufenden Treffens (System) und seine Ereignisse (Zug).
        val meetupAtSend = meetupScenario
        var scenarioLines: List<String> = emptyList()
        var scenarioTurnLines: List<String> = emptyList()
        // Drei Figuren Paket 3: weitergegebenes Wissen aus Szenen anderer Figuren und Tagesablauf nach Uhrzeit (Zug).
        var knowledgeLines: List<String> = emptyList()
        // Audit T15: true, sobald der laufende Text eine Schutzprüfung verletzt (dann wird nichts mehr angezeigt).
        var held = false
        // Conversation Integrity P2: frühere Antworten (normaler Chat) und gelobte Beispiele für die Doppelt-Prüfung.
        var earlierAnswers: List<String> = emptyList()
        val flowActive = s.kind != ConversationKind.ROLEPLAY && meetupAtSend == null && !modeBefore.isEscalated && !mode.isEscalated && envBefore == null
        val flowInput = de.vera.conversation.ChatFlow.Input(
            characterId, conversationId, userMsgId, trimmed, sentAt,
            lastMessageAt = visible.lastOrNull()?.at?.takeIf { it > 0 }, eventsAllowed = false,
            lastAnswer = visible.lastOrNull { it.role == ChatRole.VERA }?.text,
        )
        var flowEventsAllowed = false
        job = viewModelScope.launch {
            try {
                var protectedLines: List<String> = emptyList()
                var modeInstructions: List<String> = emptyList()
                var relationshipLines: List<String> = emptyList()
                var moodLines: List<String> = emptyList()
                var diaryLines: List<String> = emptyList()
                var conversationLines: List<String> = emptyList()
                var styleLines: List<String> = emptyList()
                var companionLines: List<String> = emptyList()
                var profile: de.vera.character.ProfileCompiler.Compiled? = null
                var serious = false
                var figure = de.vera.character.CharacterSettings()
                // 1. Nachricht speichern, Erinnerungen erkennen (nicht im Rollenspiel), passende abrufen.
                val memory = database.use { h ->
                    h.chat.appendMessage(conversationId, "USER", trimmed, userMsgId, modeBefore.name, envBefore?.sceneId)
                    figure = h.characterSettings.get(characterId)
                    applyFigureSwitches(figure)
                    // Gedächtnis-Regeln in TurnMemory (ADR-047 Schritt 2b). Charakter-Zentrale 3.0: Schalter je Figur.
                    val switches = de.vera.conversation.TurnMemory.Switches(
                        remember = de.vera.character.FigureSwitches.memory(figure),
                        diary = de.vera.character.FigureSwitches.diary(figure),
                        learning = de.vera.character.FigureSwitches.learning(figure),
                    )
                    val notes = de.vera.conversation.TurnMemory.learn(
                        h.memory, characterId, trimmed, conversationId, userMsgId, s.kind,
                        escalated = modeBefore.isEscalated || mode.isEscalated, switches = switches, diary = h.diary,
                    )
                    // Beziehungssystem 2.0 (ADR-042): Ereignisse aus der Nachricht erkennen, prüfen, speichern, Kontext bauen.
                    // Audit T04 (ADR-049): letzter Gesprächstag aus dem Beziehungsmodell, nicht mehr aus der Anzeige-Tabelle.
                    val lastDay = h.relationship.engine.store.load(characterId).lastDay
                    val bond = h.relationship.engine.onUserMessage(
                        characterId, conversationId, userMsgId, trimmed,
                        // Rollensystem 3.1: Familien- und Schulrollen nie Romantik, auch nicht im Beziehungsrahmen.
                        romanceAllowed = intimacy().romanceEnabled && adult?.roleGate?.romanceAllowed != false,
                        personalNoted = notes.any { it.startsWith("Gemerkt") },
                        intimateScene = modeBefore.isEscalated || mode.isEscalated,
                        sceneId = consent.envelope?.sceneId ?: sceneId(),
                    )
                    val rel = bond.display
                    var bondLines = bond.promptLines
                    // Szenario 1.1: ernster Moment = kaum Emojis, keine Gedanken (Prompt und Prüfung im Code).
                    serious = de.vera.relationship.domain.SeriousTurn.detect(trimmed, bond.model.conflicts.any { it.isOpen })
                    // Szenario 1.0 Paket 3 (Konzept §6): nur im Handy-Chat, nie in Treffen, Rollenspiel oder 18+-Szene,
                    // nie nach einem Stopp im selben Gespräch. Fehler hier dürfen den Zug nie verhindern.
                    balanced = runCatching {
                        planInitiative(h, characterId, s.kind, trimmed, figure, bond.model, lastDay, serious, modeBefore.isEscalated || mode.isEscalated)
                    }.getOrNull()
                    initiativeLines = listOfNotNull(balanced?.line)
                    // Intuitive Chatsteuerung: Rückfrage oder Steueranweisung ersetzt die eigene Initiative dieses Zugs.
                    // Eine Rückfrage zählt wie ein Vorschlag (ein Ja darauf startet, ein Nein löst die Pause aus).
                    intent?.let { d -> d.turnLine?.let { line ->
                        val a = d.action
                        balanced = if (a is de.vera.conversation.ChatIntent.Action.AskMeetup && s.kind != ConversationKind.ROLEPLAY)
                            de.vera.relationship.domain.BalancedInitiative.Initiative(de.vera.relationship.domain.BalancedInitiative.Kind.ACTIVITY_IDEA, line, template = a.type)
                        else null
                        initiativeLines = listOf(line)
                    } }
                    maxOffer = de.vera.relationship.domain.NearnessPolicy.maxOffer(bond.model, intimacy().romanceEnabled, adult?.roleGate)
                    // Erwachsenenbereich (ADR-040): Prüfkette, geschützter Block, Szenen-Erinnerungen.
                    val a = adult
                    val plan = a?.plan(
                        consent, global(), s.characterAge, container.adultLock.isOpen(), consent.envelope?.sceneId, maxOffer,
                        sceneSetting = s.scene, sceneState = sceneStateText,
                        memories = if (consent.envelope != null) h.adult.relevantSceneMemories(characterId, trimmed) else emptyList(),
                    )
                    if (plan != null && consent.envelope != null && plan.policy !is de.vera.relationship.consent.AdultPolicy.Result.Allowed) {
                        // Bedingung weggefallen (z. B. Sperre, Einstellung, Beziehung): Szene sofort beenden.
                        consent.envelope?.let { closeSceneInDb(it.sceneId) }
                        consent.forceStop()
                        consent.onUserAction(UserAction.Resume(IntimacyMode.NORMAL))
                    }
                    protectedLines = plan?.protectedLines.orEmpty()
                    initiativeOffered = plan?.initiativeLines?.isNotEmpty() == true
                    answerMode = consent.mode
                    modeInstructions = if (consent.envelope != null && protectedLines.isNotEmpty()) emptyList()
                    else ModeInstructions.forTurn(
                        consent.mode, stoppedEarlier,
                        feelings = ModeInstructions.Feelings.of(
                            figure.single("romantik.gefuehle"),
                            romanticBond = bond.model.kind == de.vera.relationship.domain.RelationshipKind.ROMANCE || bond.model.kind == de.vera.relationship.domain.RelationshipKind.COUPLE,
                            romanceAllowed = intimacy().romanceEnabled && adult?.roleGate?.romanceAllowed != false && de.vera.character.FigureSwitches.romance(figure),
                            hardStopThisSession = hardStopThisSession,
                        ),
                    ) + plan?.initiativeLines.orEmpty()
                    if (slowNote) modeInstructions = modeInstructions + SLOW_INSTRUCTION
                    if (unsureNote) modeInstructions = modeInstructions + ModeInstructions.UNSURE
                    if (fadeNote && consent.envelope == null) { modeInstructions = modeInstructions + ModeInstructions.FADE_OUT; fadeNote = false }
                    // Erwachsenenmodus 2.0 M7 + Chatverlauf 2.0 Phase C (ADR-048): Stilhinweise aus den eigenen letzten Antworten,
                    // nur aus demselben Bereich (Szene oder normal), im Zugkontext. In einer Szene nur die Wiederholungsprüfung wie bisher.
                    val sceneNow = consent.envelope?.sceneId
                    val ownAnswers = _state.value.messages.filter {
                        it.role == ChatRole.VERA && !it.system && it.error == null && !it.streaming &&
                            (if (sceneNow != null) it.sceneId == sceneNow else it.intimacy == IntimacyMode.NORMAL && it.sceneId == null)
                    }.takeLast(de.vera.relationship.consent.RepeatGuard.WINDOW).map { it.text }
                    earlierAnswers = ownAnswers + runCatching { h.style.likedExcerpts(characterId) }.getOrDefault(emptyList())
                    styleLines = if (sceneNow != null || mode.isEscalated) listOfNotNull(
                        de.vera.relationship.consent.RepeatGuard.line(ownAnswers),
                        // Intimes Erleben L6: in Szenen nur Längenmischung nach der Szenenlänge der Figur.
                        if (sceneNow != null) de.vera.conversation.StyleController.sceneLengthLine(ownAnswers, adult?.settings?.sceneStyle?.length) else null,
                    )
                    else de.vera.conversation.StyleController.lines(
                        de.vera.conversation.StyleController.Input(
                            answers = ownAnswers,
                            userText = trimmed,
                            intent = de.vera.conversation.DialogueStateTracker.intent(trimmed),
                            questions = de.vera.conversation.StyleController.Questions.of(figure.single("sprache.fragen")),
                            fixedLength = figure.single("sprache.laenge") != null,
                            serious = serious,
                            story = s.kind == ConversationKind.ROLEPLAY || meetupAtSend != null,
                            messenger = figureMessenger && s.kind != ConversationKind.ROLEPLAY && meetupAtSend == null,
                            // Kontextlogik K3/K5: deine Nachrichten des laufenden Abschnitts (bis zur letzten Pause ab 3 Stunden).
                            userTexts = de.vera.conversation.KnownFacts.session(
                                _state.value.messages.filter { it.role == ChatRole.USER && !it.system && it.intimacy == IntimacyMode.NORMAL && it.sceneId == null }
                                    .map { it.text to it.at },
                            ),
                            now = System.currentTimeMillis(),
                        ),
                    )
                    if (aftercareLeft > 0 && consent.envelope == null && !consent.mode.isEscalated) {
                        modeInstructions = modeInstructions + aftercareLines
                        aftercareLeft--
                    }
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
                            romanceAllowed = intimacy().romanceEnabled && adult?.roleGate?.romanceAllowed != false,
                        ),
                    )
                    // Audit T03 (ADR-049): Tagesstimmung und Gefühle als eine Zeile im Beziehungskontext, keine eigene Stimmungszeile mehr.
                    bondLines = de.vera.relationship.domain.FeelingLine.replaceIn(
                        bond.promptLines, mood.takeIf { de.vera.character.FigureSwitches.dailyMood(figure) }, bond.model, nowMs,
                    )
                    moodLines = emptyList()
                    // Gesprächstagebuch (Vorschlag 3), Fakten aus dem Gedächtnis, gelernte Stilhinweise.
                    val recall = de.vera.conversation.TurnMemory.recall(h.memory, h.diary, h.style, characterId, trimmed, s.kind, switches)
                    diaryLines = recall.diaryLines
                    // Chatverlauf 2.0 (ADR-048): Zeitgefühl, Gesprächszustand, offene Punkte. Nur im Handy-Chat (nicht im
                    // Rollenspiel, Treffen oder einer gesteigerten Szene); Punkte nur, wenn die Figur sich etwas merken darf.
                    val flowNotes = if (!flowActive) emptyList() else runCatching {
                        val gap = if (lastDay == null) 0L else java.time.temporal.ChronoUnit.DAYS.between(lastDay, LocalDate.now()).coerceAtLeast(0)
                        val before = de.vera.conversation.ChatFlow.before(
                            de.vera.memory.ConversationStateStore(h.db), de.vera.memory.ChatEventStore(h.db),
                            flowInput.copy(
                                eventsAllowed = switches.remember.also { flowEventsAllowed = it },
                                promiseChosen = de.vera.relationship.domain.InitiativePlanner.pick(bond.model.threads, trimmed, gap, sentAt) != null,
                            ),
                        )
                        conversationLines = before.lines
                        before.notes
                    }.getOrDefault(emptyList())
                    // Begleiterin 2.0 (ADR-050, B3): Jahrestag und gemeinsamer Moment, nur in der Begleiterin im Handy-Chat.
                    if (flowActive) companionLines = runCatching {
                        de.vera.conversation.CompanionMode.load(
                            h.relationship.engine.store, h.chat, characterId, s.kind, trimmed, LocalDate.now(), lastDay, serious,
                        )
                    }.getOrDefault(emptyList())
                    Triple(notes + flowNotes, recall.knownFacts, recall.styleHints).also {
                        // Rolle als Rahmen vor dem Beziehungsstand (Rollensystem 3.1 §B8); nur Figuren, die gerade vorkommen.
                        relationshipLines = runCatching { h.roles.promptLines(characterId, trimmed + " " + s.scene) }.getOrDefault(emptyList()) + bondLines
                        knowledgeLines = runCatching { de.vera.memory.KnowledgeStore(h.db).promptLines(characterId) }.getOrDefault(emptyList()) +
                            listOfNotNull(de.vera.character.DayRhythm.line(figure, java.time.LocalDateTime.now()))
                        meetupAtSend?.let { m ->
                            runCatching {
                                val fresh = h.scenarios.get(m.id) ?: m
                                meetupScenario = fresh
                                scenarioLines = de.vera.scenario.ScenarioPrompt.systemLines(fresh, de.vera.scenario.ScenarioGuards.blocksNearness(fresh)) +
                                    sideCharacterLines(h, characterId)
                                scenarioTurnLines = de.vera.scenario.ScenarioPrompt.eventLines(h.scenarios.events(m.id).map { e -> e.content to e.confirmed })
                            }
                        }
                    }
                }
                if (memory.first.isNotEmpty()) updateMessage(userMsgId) { it.copy(memoryNote = memory.first.joinToString("\n")) }

                // 2. Prompt bauen. Budget passend zur geladenen Kontextgröße.
                val window = container.lastLoadConfig?.maxContextTokens ?: ContextBudget().contextWindow
                // Blöcke und ihre Reihenfolge im Prompt: TurnPrompt (ADR-047 Schritt 2).
                val built = PromptBuilder(budget = ContextBudget(contextWindow = window)).build(
                    de.vera.conversation.TurnPrompt.assemble(
                        de.vera.conversation.TurnPrompt.Frame(
                            requestId = requestId,
                            identity = de.vera.conversation.SidePrompts.Frame(
                                brief(character), character?.userAddress ?: container.userSelf.state.value.name, container.userSelf.state.value.gender,
                            ),
                            kind = s.kind,
                            scene = s.scene,
                            history = history,
                            // Anschlussfragen R3: Zeitmarke gleich beim Senden, so wie sie im nächsten Zug im Verlauf steht.
                            // Sonst passt der gemerkte Verlauf der Laufzeit nicht mehr, und sie liest alles neu ein.
                            userMessage = sendMark?.let { "$it $trimmed" } ?: trimmed,
                            sampling = de.vera.ai.engine.SamplingParams.CHAT_DEFAULT.let { d ->
                                // Conversation Integrity P3: Startwert je Gespräch und Tag statt immer 0.
                                d.copy(
                                    temperature = de.vera.character.FigureSwitches.temperature(figure, d.temperature),
                                    seed = de.vera.conversation.ChatSeed.of(conversationId, LocalDate.now()),
                                )
                            },
                        ),
                        de.vera.conversation.TurnContext(
                            knownFacts = memory.second,
                            relationshipLines = relationshipLines,
                            moodLines = moodLines,
                            modeInstructions = modeInstructions,
                            diaryLines = diaryLines,
                            initiativeLines = initiativeLines,
                            scenarioTurnLines = scenarioTurnLines,
                            knowledgeLines = knowledgeLines,
                            scenarioLines = scenarioLines,
                            styleHints = memory.third,
                            characterLines = profile?.lines.orEmpty(),
                            // Messenger-Chatgefühl M1 (ADR-056): nur im Handy-Chat (wie der Gesprächsfluss), sonst eine Nachricht.
                            characterStyle = profile?.style.toPromptStyle(messenger = flowActive),
                            protectedLines = protectedLines,
                            serious = serious,
                            conversationLines = conversationLines,
                            styleLines = styleLines,
                            companionLines = companionLines,
                        ),
                    ),
                )
                container.lastPromptParts.value = AppContainer.PromptParts(built.parts, windowStart + built.droppedMessages, window)
                _state.update { it.copy(intimacyMode = consent.mode) }
                windowStart += built.droppedMessages
                _state.update { it.copy(droppedFromContext = windowStart) }
                saveConversation()

                // 3. Antwort streamen.
                // Conversation Integrity P6: Protokoll ohne Texte (Messen-Tab).
                val diag = container.turnDiagnostics
                diag.add(
                    de.vera.conversation.TurnDiagnostics.Entry(
                        at = sentAt, requestId = requestId,
                        conversation = de.vera.conversation.TurnDiagnostics.hash(conversationId) ?: "",
                        characterId = characterId.value, userMessageId = userMsgId, answerId = answerId,
                        previousMessageId = visible.lastOrNull()?.id,
                        historyCount = built.request.history.size, historyDropped = windowStart,
                        systemHash = de.vera.conversation.TurnDiagnostics.hash(built.request.systemPrompt) ?: "",
                        turnHash = de.vera.conversation.TurnDiagnostics.hash(built.request.turnContext),
                        seed = built.request.sampling.seed,
                    ).also { it.intent = de.vera.conversation.DialogueStateTracker.intent(trimmed).name },
                )
                val raw = StringBuilder()
                val lastOwnAnswer = visible.lastOrNull { it.role == ChatRole.VERA }?.text
                var request = built.request
                var attempt = 1
                // Conversation Integrity P2: Ist die Antwort fast gleich einer früheren, wird sie einmal neu erzeugt.
                while (true) {
                    var repeatHit = false
                    raw.setLength(0)
                    engine.generate(request).collect { event ->
                        when (event) {
                            is GenerationEvent.Token -> {
                                raw.append(event.text)
                                // Audit T15: In Szenen schon während des Streams prüfen. Bei Treffer nichts mehr zeigen;
                                // die Endprüfung unten entscheidet wie bisher über Ausblenden und Stopp.
                                if (!held) {
                                    val shown = adult?.displayText(raw.toString()) ?: raw.toString()
                                    held = de.vera.conversation.TurnFinisher.holdWhileStreaming(raw.toString(), shown, adult, consent, global(), modeBefore.isEscalated)
                                    updateMessage(answerId) { it.copy(text = if (held) de.vera.conversation.TurnFinisher.HELD_TEXT else shown) }
                                }
                            }
                            is GenerationEvent.Done -> {
                                // Conversation Integrity P2: nur im normalen Gespräch, nicht nach Stopp, nicht bei zurückgehaltenem Text.
                                val repeatChecked = consent.envelope == null && !modeBefore.isEscalated && !mode.isEscalated && !held &&
                                    event.stats.finishReason != "cancelled"
                                val similarity = if (repeatChecked) de.vera.conversation.RepeatCheck.similarity(raw.toString(), earlierAnswers) else 0.0
                                diag.update(requestId) {
                                    it.similarity = maxOf(it.similarity, similarity); it.reused = event.stats.conversationReused
                                    it.finish = event.stats.finishReason; it.ttftMillis = event.stats.timeToFirstTokenMillis; it.totalMillis = event.stats.totalMillis
                                }
                                if (attempt == 1 && similarity >= de.vera.conversation.RepeatCheck.THRESHOLD) { repeatHit = true; return@collect }
                                // Anschlussfragen R2: Beginnt die Antwort mit der letzten Antwort („Guten Morgen … Mir geht's gut“),
                                // wird der wiederholte Anfang abgeschnitten; bleibt nichts Eigenes, einmal neu erzeugen.
                                if (repeatChecked && !de.vera.conversation.RepeatCheck.repetitionAsked(trimmed)) {
                                    val prefix = de.vera.conversation.RepeatCheck.repeatedPrefix(raw.toString(), lastOwnAnswer)
                                    if (prefix != null) {
                                        diag.update(requestId) { it.prefixRepeat = true; it.trimmed = it.trimmed || prefix.rest != null }
                                        when {
                                            prefix.rest != null -> { raw.setLength(0); raw.append(prefix.rest) }
                                            attempt == 1 -> { repeatHit = true; return@collect }
                                        }
                                    }
                                }
                                val post = adult?.afterModel(raw.toString(), consent, global(), initiativeOffered)
                                if (post != null) {
                                    answerMode = post.mode
                                    if (post.ageStop) {
                                        consent.onUserAction(UserAction.Resume(IntimacyMode.NORMAL))
                                        stoppedEarlier = true
                                        hardStopThisSession = true
                                        _state.value.messages.firstOrNull { it.id == answerId }?.sceneId?.let { closeSceneInDb(it) }
                                    }
                                    // Fragt die Figur ohne Marke nach mehr Nähe, gibt es die Ja-Chips trotzdem (Tempo-Auftrag R4). Gestartet wird nur mit deinem Ja.
                                    val asksWithoutMarker = initiativeOffered && consent.envelope == null && post.text.trimEnd().endsWith("?") &&
                                        adult?.settings?.initiativeKinds.orEmpty().any {
                                            it == de.vera.relationship.consent.InitiativeKind.SUGGEST_SCENE || it == de.vera.relationship.consent.InitiativeKind.SUGGEST_ROMANCE
                                        }
                                    if (post.suggestsScene || asksWithoutMarker) _state.update { it.copy(sceneSuggested = true) }
                                    // Dazulernen (C7): nur in der laufenden Szene, nur mit Beleg aus deiner Nachricht, Grenzen nie.
                                    val sc = consent.envelope?.sceneId
                                    val learner = adult
                                    if (sc != null && learner != null && !post.ageStop && learner.settings?.learningEnabled == true) {
                                        val learned = learner.learn(trimmed, sc, post.proposals, System.currentTimeMillis()) { UUID.randomUUID().toString() }
                                        if (learned.isNotEmpty()) container.appScope.launch {
                                            runCatching { database.use { it.adult.upsertItems(learned, fromSettingsScreen = false) } }
                                        }
                                    }
                                }
                                updateMessage(answerId) { m ->
                                    // Anzeige-Regeln (menschlicher Ton, Gedanken, ausgeschlossene Themen) in TurnFinisher (ADR-047).
                                    val text = de.vera.conversation.TurnFinisher.finalText(
                                        raw.toString(), post, serious, escalated = modeBefore.isEscalated || answerMode.isEscalated, consent = consent,
                                    )
                                    m.copy(streaming = false, stats = event.stats, text = text, intimacy = answerMode, sceneId = m.sceneId?.takeIf { post?.ageStop != true })
                                }
                                val shownText = _state.value.messages.firstOrNull { it.id == answerId }?.text
                                diag.update(requestId) { it.rawEqualsShown = shownText == raw.toString().trim() }
                                // Kontextlogik K5 (E2): doppelte Rückfrage nur festhalten; den Hinweis gibt StyleController beim nächsten Zug.
                                if (answerMode == IntimacyMode.NORMAL && consent.envelope == null && s.kind != ConversationKind.ROLEPLAY && meetupAtSend == null) runCatching {
                                    val known = de.vera.conversation.KnownFacts.facts(
                                        de.vera.conversation.KnownFacts.session(
                                            _state.value.messages.filter { it.role == ChatRole.USER && !it.system && it.intimacy == IntimacyMode.NORMAL && it.sceneId == null }
                                                .map { it.text to it.at },
                                        ),
                                        sentAt,
                                    )
                                    val hit = de.vera.conversation.KnownFacts.reasked(shownText.orEmpty(), known)
                                    val wrongTime = de.vera.conversation.KnownFacts.misstatedTime(shownText.orEmpty(), known)
                                    diag.update(requestId) { it.reasked = if (wrongTime != null) "TIME_WRONG" else hit?.slot?.name }
                                }
                                // Chatverlauf 2.0 (ADR-048, A1): wie oft die Engine das Gespräch fortsetzen konnte (Messen-Tab).
                                container.engineReuse.value = container.engineReuse.value.let { (r, t) ->
                                    (if (event.stats.conversationReused) r + 1 else r) to t + 1
                                }
                            }
                            is GenerationEvent.Error -> {
                                diag.update(requestId) { it.error = true }
                                updateMessage(answerId) { it.copy(streaming = false, error = event.error.message) }
                            }
                            is GenerationEvent.Truncate -> if (!held) updateMessage(answerId) { it.copy(text = it.text.take(event.keepChars).trimEnd() + " …") }
                        }
                    }
                    if (!repeatHit) break
                    attempt++
                    updateMessage(answerId) { it.copy(text = "", streaming = true, error = null) }
                    request = request.copy(
                        requestId = "$requestId-2",
                        sampling = request.sampling.copy(seed = de.vera.conversation.ChatSeed.retry(request.sampling.seed)),
                        turnContext = listOfNotNull(request.turnContext, de.vera.conversation.RepeatCheck.HINT).joinToString("\n\n"),
                    )
                    currentRequestId = request.requestId
                    diag.update(requestId) { it.attempts = attempt }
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
                    hardStopThisSession = true
                }
                _state.update { it.copy(generating = false, intimacyMode = consent.mode) }
                refreshAdultState()
                currentRequestId = null
                // Audit T15: Abgebrochen, während die Antwort zurückgehalten war → nie den Rohtext, sondern den Ausblende-Hinweis.
                if (held) updateMessage(answerId) { if (it.text == de.vera.conversation.TurnFinisher.HELD_TEXT) it.copy(text = de.vera.conversation.TurnFinisher.HIDDEN_AFTER_HOLD_TEXT) else it }
                // Nur fertige, fehlerfreie Antworten speichern (auch nach Stopp, damit der Verlauf stimmt).
                val answer = _state.value.messages.firstOrNull { it.id == answerId }
                if (answer != null && answer.error == null && answer.text.isNotBlank() && _state.value.voiceAllowed && container.voice.autoReadFor(_state.value.characterId?.value) && container.voice.hasVoiceFor(_state.value.characterId?.value)) {
                    container.voice.speak(answerId, answer.text, answer.intimacy.name, _state.value.characterId?.value)
                }
                if (answer != null && answer.error == null && answer.text.isNotBlank() && s.kind != ConversationKind.ROLEPLAY) {
                    runCatching { noteInitiativeReply(characterId, balanced) }
                }
                if (answer != null && answer.error == null && answer.text.isNotBlank()) {
                    val sc = answer.sceneId
                    container.appScope.launch {
                        database.use { h ->
                            h.chat.appendMessage(conversationId, "ASSISTANT", answer.text, answerId, answer.intimacy.name, sc)
                            container.turnDiagnostics.update(requestId) { it.savedAnswerId = answerId }
                            if (flowActive && answer.intimacy == IntimacyMode.NORMAL && sc == null) runCatching {
                                de.vera.conversation.ChatFlow.after(
                                    de.vera.memory.ConversationStateStore(h.db), de.vera.memory.ChatEventStore(h.db),
                                    flowInput.copy(eventsAllowed = flowEventsAllowed),
                                    answerId, answer.text, System.currentTimeMillis(),
                                )
                            }
                            meetupAtSend?.let { m -> runCatching { h.scenarios.touch(m.id, answerId) } }
                            if (sc != null && consent.envelope?.sceneId == sc) runCatching { h.adult.updateScene(sc, "ACTIVE", answer.intimacy) }
                        }
                    }
                    if (sc != null) updateSceneState()
                    // Szenario 1.0 Paket 4: alle 8 Treffen-Nachrichten den Stand festhalten (im Hintergrund, bricht beim Schreiben ab).
                    if (meetupAtSend != null && meetupScenario?.id == meetupAtSend.id) {
                        meetupSinceSnapshot += 2
                        if (meetupSinceSnapshot >= MEETUP_SNAPSHOT_EVERY) {
                            meetupSinceSnapshot = 0
                            queueMeetupSnapshot(meetupAtSend, final = false)
                        }
                    }
                }
            }
        }
    }

    /** Vorlesen einer Antwort (🔊) bzw. Anhalten, wenn sie gerade gesprochen wird. */
    fun toggleSpeak(messageId: String) {
        val v = container.voice
        if (v.state.value.speakingMessageId == messageId) { v.stop(); return }
        if (!_state.value.voiceAllowed) return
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

    // ---------------------------------------------------------------- Chat-Einstieg (Opening Message System 1.0)

    private var openingJob: Job? = null
    @Volatile private var openingRequestId: String? = null
    // ------------------------------------------------------------------ Szenario 1.0 Paket 4: Treffen

    private fun de.vera.scenario.Scenario.toUi() = MeetupUi(id, title, type.label, phase.label, snapshot.location)

    /** Prüft einen Übergang im Code (ScenarioTransitions); null = erlaubt, sonst der Grund. */
    private fun scenarioCheck(h: de.vera.app.data.VeraDatabase.Handle, characterId: CharacterId, scenario: de.vera.scenario.Scenario?, action: de.vera.scenario.ScenarioAction): de.vera.scenario.Transition {
        val active = h.scenarios.active(characterId)
        return de.vera.scenario.ScenarioTransitions.apply(
            de.vera.scenario.TransitionInput(characterId.value, scenario, otherActive = active != null && active.id != scenario?.id, adultSceneActive = consent.envelope != null),
            action,
        )
    }

    /** Neues erfundenes Treffen mit eigenem Gespräch starten (Startdialog). */
    fun startMeetup(type: de.vera.scenario.ScenarioType, title: String, setting: String, tone: String) = startMeetup(type, title, setting, tone, null)

    /**
     * Intuitive Chatsteuerung: dein eindeutiger Wunsch im Chat startet das Treffen direkt. Deine Nachricht bleibt im Hauptchat,
     * zählt für die Eigeninitiative (ein offener Vorschlag ist damit beantwortet) und wird im Einstieg aufgegriffen.
     */
    private fun startMeetupFromChat(characterId: CharacterId, conversationId: String, text: String, type: de.vera.scenario.ScenarioType) {
        viewModelScope.launch {
            val msgId = UUID.randomUUID().toString()
            val ok = runCatching { database.use { h -> h.chat.appendMessage(conversationId, "USER", text, msgId, IntimacyMode.NORMAL.name, null) } }.isSuccess
            if (!ok) { _state.update { it.copy(notice = "Die Nachricht konnte nicht gespeichert werden.") }; return@launch }
            _state.update { it.copy(messages = it.messages + UiMessage(msgId, ChatRole.USER, text, at = System.currentTimeMillis())) }
            runCatching {
                val bi = de.vera.relationship.domain.BalancedInitiative
                val m = bi.onReply(bi.onUserMessage(initiativeMemory(characterId), text, System.currentTimeMillis()), null, System.currentTimeMillis())
                initiativePrefs.edit().putString(characterId.value, m.encode()).apply()
            }
            val t = de.vera.scenario.ScenarioPrompt.template(type)
            startMeetup(type, t.title, t.setting, "", text)
        }
    }

    /** „Beenden wir das“ / „Lass uns Pause machen“ im Treffen: deine Nachricht bleibt im Treffen, dann wie die Knöpfe. */
    private fun leaveMeetupFromChat(conversationId: String, text: String, end: Boolean) {
        viewModelScope.launch {
            val msgId = UUID.randomUUID().toString()
            runCatching { database.use { h -> h.chat.appendMessage(conversationId, "USER", text, msgId, IntimacyMode.NORMAL.name, null) } }
            if (end) endMeetup() else pauseMeetup()
        }
    }

    private fun startMeetup(type: de.vera.scenario.ScenarioType, title: String, setting: String, tone: String, wish: String?) {
        val characterId = _state.value.characterId ?: return
        if (_state.value.generating) return
        viewModelScope.launch {
            val result = runCatching {
                database.use { h ->
                    when (val t = scenarioCheck(h, characterId, null, de.vera.scenario.ScenarioAction.Start(type, title.trim(), setting.trim(), tone.trim()))) {
                        is de.vera.scenario.Transition.Rejected -> t.reason
                        is de.vera.scenario.Transition.Accepted -> h.scenarios.create(characterId, type, title.trim(), setting.trim(), tone.trim()).id
                    }
                }
            }.getOrElse { e -> "Das Treffen konnte nicht starten: ${e.message ?: e.javaClass.simpleName}" }
            if (!result.startsWith("scn-")) { _state.update { it.copy(notice = result) }; return@launch }
            // Kein Nähe-Rahmen geht in ein Treffen mit (Stopp, ohne Nachfrage; Konzept §3.3).
            if (consent.envelope != null) stopScene()
            meetupScenario = null
            load(characterId, result)
            _state.update { it.copy(notice = de.vera.scenario.ScenarioPrompt.FICTION_NOTICE) }
            // Paket 6: Die Figur eröffnet die Szene (Ankunft, Begrüßung). Ohne Modell beginnt das Treffen mit deiner Nachricht.
            meetupScenario?.let { m ->
                if (wish != null) runCatching { saveIntentMemory(characterId, de.vera.conversation.IntentLearning.onAutoStart(intentMemory(characterId), m.id)) }
                generateMeetupOpening(m, wish)
            }
        }
    }

    /**
     * Einstieg ins Treffen (Paket 6): zwei, drei Sätze der Figur zu Ankunft und Begrüßung, mit Treffenblock und Profil.
     * Wie der Chat-Einstieg abbrechbar (Schreiben bricht ab) und nur, solange das Treffen noch leer ist. Keine Nähe.
     */
    private fun generateMeetupOpening(m: de.vera.scenario.Scenario, wish: String? = null) {
        if (!engineReady()) return
        val st = _state.value
        val characterId = st.characterId ?: return
        val conv = st.conversationId ?: return
        if (st.messages.isNotEmpty() || conv != m.conversationId) return
        val record = container.characters.list.value.firstOrNull { it.id == characterId }
        val msgId = de.vera.character.Opening.MESSAGE_PREFIX + UUID.randomUUID()
        openingJob?.cancel()
        openingJob = viewModelScope.launch {
            val requestId = "meetup-opening-" + UUID.randomUUID()
            openingRequestId = requestId
            _state.update { it.copy(messages = it.messages + UiMessage(msgId, ChatRole.VERA, "", streaming = true)) }
            val text = runCatching {
                kotlinx.coroutines.withTimeoutOrNull(60_000L) {
                    val figure = database.use { it.characterSettings.get(characterId) }
                    val compiled = de.vera.character.ProfileCompiler.compile(
                        figure, de.vera.character.ProfileCompiler.Context(roleplay = true, romanceAllowed = intimacy().romanceEnabled && adult?.roleGate?.romanceAllowed != false),
                    )
                    val window = container.lastLoadConfig?.maxContextTokens ?: ContextBudget().contextWindow
                    val built = PromptBuilder(budget = ContextBudget(contextWindow = window)).build(
                        de.vera.conversation.SidePrompts.input(
                            de.vera.conversation.SidePrompts.Path.MEETUP_OPENING, requestId,
                            de.vera.conversation.SidePrompts.Frame(
                                brief(record), record?.userAddress ?: container.userSelf.state.value.name, container.userSelf.state.value.gender,
                                compiled.lines, compiled.style.toPromptStyle(),
                            ),
                            emptyList(), MEETUP_OPENING_INSTRUCTION + (wish?.let { meetupWishLine(it) } ?: ""),
                            scenarioLines = de.vera.scenario.ScenarioPrompt.systemLines(m, de.vera.scenario.ScenarioGuards.blocksNearness(m)),
                        ),
                    )
                    val out = StringBuilder()
                    container.activeEngine.generate(built.request).collect { e ->
                        when (e) {
                            is GenerationEvent.Token -> { out.append(e.text); updateMessage(msgId) { it.copy(text = ModelMarkers.parse(out.toString()).text) } }
                            is GenerationEvent.Error -> error(e.error.message ?: "Fehler")
                            is GenerationEvent.Truncate -> out.setLength(e.keepChars.coerceAtMost(out.length))
                            else -> Unit
                        }
                    }
                    de.vera.ai.parser.ThoughtGuard.clean(HumanStyle.polish(ModelMarkers.parse(out.toString()).text), allowThoughts = true).trim().takeIf { it.length >= 2 }
                }
            }.getOrNull()
            if (text == null) runCatching { container.activeEngine.cancel(requestId) }
            openingRequestId = null
            val saved = text != null && meetupScenario?.id == m.id &&
                runCatching { database.use { h -> h.chat.appendOpeningMessage(conv, msgId, text).also { ok -> if (ok) h.scenarios.touch(m.id, msgId) } } }.getOrDefault(false)
            _state.update { s2 ->
                if (saved && s2.conversationId == conv) s2.copy(messages = s2.messages.map { if (it.id == msgId) it.copy(text = text!!, streaming = false) else it })
                else s2.copy(messages = s2.messages.filter { it.id != msgId })
            }
        }
    }

    /** Laufendes Treffen pausieren und zurück in den Hauptchat. */
    fun pauseMeetup() = leaveMeetup(de.vera.scenario.ScenarioAction.Pause)

    /** Laufendes Treffen beenden (mit Rückblick) und zurück in den Hauptchat. */
    fun endMeetup() = leaveMeetup(de.vera.scenario.ScenarioAction.End)

    private fun leaveMeetup(action: de.vera.scenario.ScenarioAction) {
        val m = meetupScenario ?: return
        val characterId = _state.value.characterId ?: return
        // Phase 3: direkt gestartetes Treffen gleich wieder verlassen = Korrektur (nur gezählt, nie ein Text).
        runCatching {
            val own = _state.value.messages.count { it.role == ChatRole.USER }
            saveIntentMemory(characterId, de.vera.conversation.IntentLearning.onMeetupLeft(intentMemory(characterId), m.id, own))
        }
        stop()
        if (consent.envelope != null) stopScene()
        viewModelScope.launch {
            applyStatus(characterId, m.id, action)
            meetupScenario = null
            load(characterId)
        }
    }

    /** Pausiertes Treffen fortsetzen (Karte im Hauptchat oder Übersicht). Startet nie eine Nähe-Szene. */
    fun resumeMeetup(id: String) {
        val characterId = _state.value.characterId ?: return
        if (_state.value.generating) return
        viewModelScope.launch {
            val error = runCatching {
                database.use { h ->
                    val s = h.scenarios.get(id) ?: return@use "Das Treffen gibt es nicht mehr."
                    when (val t = scenarioCheck(h, characterId, s, de.vera.scenario.ScenarioAction.Resume)) {
                        is de.vera.scenario.Transition.Rejected -> t.reason
                        is de.vera.scenario.Transition.Accepted -> { if (s.status != de.vera.scenario.ScenarioStatus.ACTIVE) h.scenarios.setStatus(id, de.vera.scenario.ScenarioStatus.ACTIVE); null }
                    }
                }
            }.getOrElse { e -> e.message ?: "Fehler" }
            if (error != null) { _state.update { it.copy(notice = error) }; return@launch }
            if (consent.envelope != null) stopScene()
            _state.update { it.copy(meetups = null) }
            load(characterId, id)
        }
    }

    /** Status aus Übersicht oder Karte ändern (Beenden, Archivieren, Wieder öffnen). Nur erlaubte Übergänge. */
    fun changeMeetup(id: String, action: de.vera.scenario.ScenarioAction) {
        val characterId = _state.value.characterId ?: return
        if (meetupScenario?.id == id) { leaveMeetup(action); return }
        viewModelScope.launch {
            applyStatus(characterId, id, action)
            refreshPausedMeetup(characterId)
            if (_state.value.meetups != null) openMeetups()
        }
    }

    /** Übergang prüfen und schreiben. Beim Beenden: Stand und Rückblick im Hintergrund, Eintrag als erfundene Geschichte. */
    private suspend fun applyStatus(characterId: CharacterId, id: String, action: de.vera.scenario.ScenarioAction) {
        val romance = intimacy().romanceEnabled && adult?.roleGate?.romanceAllowed != false
        val (scenario, error) = runCatching<Pair<de.vera.scenario.Scenario?, String?>> {
            database.use { h ->
                val s = h.scenarios.get(id) ?: return@use null to "Das Treffen gibt es nicht mehr."
                when (val t = scenarioCheck(h, characterId, s, action)) {
                    is de.vera.scenario.Transition.Rejected -> s to t.reason
                    is de.vera.scenario.Transition.Accepted -> {
                        val updated = h.scenarios.setStatus(id, t.status)
                        // Fiktion bleibt Fiktion (Fix R1): nie „wirklich gemeinsam“, sondern „gemeinsame Geschichte“.
                        if (action == de.vera.scenario.ScenarioAction.End && h.scenarios.snapshotMessages(s.id).size >= MEETUP_MIN_FOR_STORY) {
                            val r = h.relationship.engine.sharedExperience(characterId, "Erfundenes Treffen: ${s.title}", romance, fiction = true, sceneId = s.id).display
                            _state.update { it.copy(relationship = r) }
                        }
                        updated to null
                    }
                }
            }
        }.getOrElse { e -> null to (e.message ?: "Fehler") }
        if (error != null) _state.update { it.copy(notice = error) }
        if (scenario != null && error == null && (action == de.vera.scenario.ScenarioAction.Pause || action == de.vera.scenario.ScenarioAction.End)) {
            queueMeetupSnapshot(scenario, final = action == de.vera.scenario.ScenarioAction.End)
        }
    }

    /** Treffen mit allem, was daran hängt, löschen (Ereignisse, Nachrichten, Nähe-Szenen, Beziehungseinträge). */
    fun deleteMeetup(id: String) {
        val characterId = _state.value.characterId ?: return
        if (meetupScenario?.id == id) return
        viewModelScope.launch {
            runCatching { database.use { h -> if (h.scenarios.get(id)?.characterId == characterId.value) h.scenarios.delete(id) } }
                .onFailure { e -> _state.update { it.copy(notice = "Löschen ging nicht: ${e.message}") } }
            refreshPausedMeetup(characterId)
            refreshRelationship()
            openMeetups()
        }
    }

    fun confirmMeetupEvent(memoryId: String) = meetupEventAction { it.confirmEvent(memoryId) }
    fun deleteMeetupEvent(memoryId: String) = meetupEventAction { it.deleteEvent(memoryId) }

    private fun meetupEventAction(action: (de.vera.memory.ScenarioStore) -> Unit) {
        viewModelScope.launch {
            runCatching { database.use { h -> action(h.scenarios) } }
            openMeetups()
        }
    }

    /**
     * Drei Figuren Paket 3: verbundene Figuren (z. B. Daniel in Maras Treffen) als Nebenfigur, mit nur ihrem eigenen
     * weitergegebenen Wissen. Höchstens eine Figur, damit der Block klein bleibt.
     */
    private fun sideCharacterLines(h: de.vera.app.data.VeraDatabase.Handle, characterId: CharacterId): List<String> = runCatching {
        val k = de.vera.memory.KnowledgeStore(h.db)
        val p = k.partners(characterId).firstOrNull() ?: return@runCatching emptyList()
        val label = h.roles.edgesOf(characterId.value).firstOrNull { it.from == characterId.value && it.to == p.id.value }?.label.orEmpty()
        val short = h.characterSettings.get(p.id).single(de.vera.character.CharacterIndex.KEY_SHORT).orEmpty()
        de.vera.scenario.ScenarioPrompt.sideCharacterLines(p.name, label, short, k.knowledge(p.id))
    }.getOrDefault(emptyList())

    /** Drei Figuren Paket 3: Ereignis an eine verbundene Figur weitergeben („erfährt davon“ / „war dabei“). */
    fun shareMeetupEvent(memoryId: String, partnerId: String, witnessed: Boolean) = meetupEventAction { s ->
        s.shareEvent(memoryId, CharacterId(partnerId), witnessed)
    }

    /** Übersicht „Gemeinsame Erlebnisse“ dieser Figur öffnen oder auffrischen. */
    fun openMeetups() {
        val characterId = _state.value.characterId ?: return
        viewModelScope.launch {
            val items = runCatching {
                database.use { h ->
                    val partners = runCatching { de.vera.memory.KnowledgeStore(h.db).partners(characterId).map { it.id.value to it.name } }.getOrDefault(emptyList())
                    h.scenarios.list(characterId).map { s ->
                        val events = h.scenarios.events(s.id)
                        val known = if (partners.isEmpty()) emptyMap() else events.associate { e -> e.memoryId to h.scenarios.eventKnownBy(e.memoryId).map { it.value } }
                        MeetupItem(s.id, s.title, s.type.label, s.status, s.phase.label, s.snapshot.location, s.snapshot.situation, s.summary, events, s.updatedAt, partners, known)
                    }
                }
            }.getOrDefault(emptyList())
            val learned = runCatching { de.vera.conversation.IntentLearning.describe(intentMemory(characterId)) }.getOrNull()
            _state.update { it.copy(meetups = items, intentLearned = learned) }
        }
    }

    fun closeMeetups() = _state.update { it.copy(meetups = null) }

    /** Gelerntes zur Chatsteuerung dieser Figur löschen (Auftrag §10: korrigierbar und löschbar). */
    fun resetIntentLearning() {
        val id = _state.value.characterId ?: return
        intentPrefs.edit().remove(id.value).apply()
        _state.update { it.copy(intentLearned = null) }
    }

    private val intentPrefs by lazy { container.appContext.getSharedPreferences("vera_intent", android.content.Context.MODE_PRIVATE) }
    private fun intentMemory(id: CharacterId) = de.vera.conversation.IntentLearning.Memory.decode(intentPrefs.getString(id.value, null))
    private fun saveIntentMemory(id: CharacterId, m: de.vera.conversation.IntentLearning.Memory) = intentPrefs.edit().putString(id.value, m.encode()).apply()

    fun dismissPausedMeetup() = _state.update { it.copy(pausedMeetup = null) }

    private suspend fun refreshPausedMeetup(characterId: CharacterId) {
        if (meetupScenario != null) return
        val p = runCatching { database.use { h -> h.scenarios.list(characterId).firstOrNull { it.status == de.vera.scenario.ScenarioStatus.PAUSED } } }.getOrNull()
        _state.update { it.copy(pausedMeetup = p?.toUi()) }
    }

    /**
     * Stand des Treffens festhalten (Konzept §4.2): Das Modell liefert Ort, Situation, Phase, Offen und bis zu zwei Ereignisse.
     * Eingabe nur Nachrichten ohne Nähe-Stufe, also nie 18+-Inhalt. Strenges Parsen; bei Fehlern bleibt der alte Stand.
     * [final] = beim Beenden zusätzlich ein kurzer Rückblick. Läuft im Hintergrund wie das Tagebuch und bricht ab,
     * sobald du schreibst.
     */
    private fun queueMeetupSnapshot(m: de.vera.scenario.Scenario, final: Boolean) {
        if (!engineReady()) return
        if (!final && diaryJob?.isActive == true) return
        val character = container.characters.list.value.firstOrNull { it.id.value == m.characterId }
        val previous = diaryJob
        diaryJob = container.appScope.launch {
            previous?.join()
            runCatching {
                val msgs = database.use { it.scenarios.snapshotMessages(m.id) }
                if (msgs.size < MEETUP_SNAPSHOT_MIN) return@runCatching
                val history = msgs.takeLast(30).map { ChatMessage(if (it.role == "USER") ChatRole.USER else ChatRole.VERA, it.text) }
                val lastId = msgs.last().messageId
                val raw = backgroundAnswer(character, history, de.vera.scenario.ScenarioPrompt.snapshotInstruction(m.type))
                de.vera.scenario.SnapshotParser.parse(raw, m.type.phases)?.let { p ->
                    database.use { h ->
                        if (h.scenarios.saveSnapshot(m.id, p.snapshot, lastId)) {
                            p.events.forEach { e -> h.scenarios.addEvent(m.id, e, confirmed = false, sourceMessageId = lastId) }
                        }
                    }
                    if (meetupScenario?.id == m.id) _state.update { st -> st.copy(meetup = st.meetup?.let { mu -> mu.copy(location = p.snapshot.location.ifBlank { mu.location }, phaseLabel = p.snapshot.phase?.label ?: mu.phaseLabel) }) }
                }
                if (final) {
                    val summary = backgroundAnswer(character, history, MEETUP_SUMMARY_INSTRUCTION).lines().joinToString(" ").trim()
                    if (summary.length >= 20) database.use { it.scenarios.setSummary(m.id, summary, lastId) }
                }
            }
            diaryRequestId = null
        }
    }

    /** Eine Hintergrundanfrage an das Modell (ohne Systemanweisungen des Chats), Ergebnis ohne Marker und Gedanken. */
    private suspend fun backgroundAnswer(character: de.vera.memory.CharacterRecord?, history: List<ChatMessage>, instruction: String): String {
        val requestId = "meetup-" + UUID.randomUUID()
        diaryRequestId = requestId
        val window = container.lastLoadConfig?.maxContextTokens ?: ContextBudget().contextWindow
        val built = PromptBuilder(budget = ContextBudget(contextWindow = window)).build(
            de.vera.conversation.SidePrompts.input(de.vera.conversation.SidePrompts.Path.BACKGROUND, requestId, de.vera.conversation.SidePrompts.Frame(brief(character)), history, instruction),
        )
        val out = StringBuilder()
        container.activeEngine.generate(built.request).collect { e ->
            when (e) {
                is GenerationEvent.Token -> out.append(e.text)
                is GenerationEvent.Error -> error(e.error.message ?: "Fehler")
                else -> Unit
            }
        }
        return ModelMarkers.parse(HumanStyle.polish(out.toString())).text.replace(Regex("""\(\([^)]*\)\)"""), " ").trim()
    }

    // ------------------------------------------------------------------ Szenario 1.0 Paket 3: Eigeninitiative

    private val initiativePrefs by lazy { container.appContext.getSharedPreferences("vera_initiative", android.content.Context.MODE_PRIVATE) }

    private fun initiativeMemory(id: CharacterId) =
        de.vera.relationship.domain.BalancedInitiative.Memory.decode(initiativePrefs.getString(id.value, null))

    /** Plant die Initiative für diesen Zug und zählt die Nutzernachricht im Initiative-Gedächtnis der Figur. */
    private fun planInitiative(
        h: de.vera.app.data.VeraDatabase.Handle,
        id: CharacterId,
        kind: ConversationKind,
        text: String,
        figure: de.vera.character.CharacterSettings,
        model: de.vera.relationship.domain.RelationshipModel,
        lastDay: LocalDate?,
        serious: Boolean,
        escalated: Boolean,
    ): de.vera.relationship.domain.BalancedInitiative.Initiative? {
        if (kind == ConversationKind.ROLEPLAY) return null
        val now = System.currentTimeMillis()
        val bi = de.vera.relationship.domain.BalancedInitiative
        val memory = bi.onUserMessage(initiativeMemory(id), text, now)
        initiativePrefs.edit().putString(id.value, memory.encode()).apply()
        if (mutedToday(id)) return null
        // Begleiterin 2.0 (ADR-050, B1): Vorschläge und Ideen von sich aus nur in der Begleiterin.
        if (!de.vera.conversation.CompanionMode.initiativeAllowed(kind)) return null
        val gapDays = if (lastDay == null) 0L else java.time.temporal.ChronoUnit.DAYS.between(lastDay, LocalDate.now()).coerceAtLeast(0)
        val scenes = h.scenarios.list(id)
            .filter { it.status == de.vera.scenario.ScenarioStatus.PAUSED || it.status == de.vera.scenario.ScenarioStatus.ENDED }
            .map { de.vera.relationship.domain.BalancedInitiative.SceneRef(it.id, it.title, it.type, it.updatedAt) }
        val interestDef = de.vera.character.Catalog.find("interessen")
        val roleGate = adult?.roleGate
        val romance = intimacy().romanceEnabled && roleGate?.romanceAllowed != false && !figure.friendshipOnly
        return bi.plan(
            de.vera.relationship.domain.BalancedInitiative.Input(
                userText = text, now = now, hour = java.time.LocalTime.now().hour, gapDays = gapDays, memory = memory,
                serious = serious,
                sadMood = _state.value.mood.let { it == de.vera.relationship.state.DayMood.LOW || it == de.vera.relationship.state.DayMood.HURT },
                meetupActive = h.scenarios.active(id) != null,
                adultSceneActive = consent.envelope != null || escalated || stoppedEarlier,
                promiseChosen = de.vera.relationship.domain.InitiativePlanner.pick(model.threads, text, gapDays, now) != null,
                scenes = scenes,
                interests = figure.multi("interessen").mapNotNull { interestDef?.option(it)?.label },
                vorschlaege = figure.single("eigen.vorschlaege"),
                themen = figure.single("eigen.themen"),
                initiativeKinds = figure.multi("eigen.initiative"),
                romanceAllowed = romance,
            ),
        )
    }

    /** „Heute lieber nur reden“: gilt für diese Figur bis Mitternacht (nur ein Datum, kein Text). */
    private fun mutedToday(id: CharacterId) = initiativePrefs.getString("mute_" + id.value, null) == LocalDate.now().toString()
    private fun setMutedToday(id: CharacterId) = initiativePrefs.edit().putString("mute_" + id.value, LocalDate.now().toString()).apply()

    private fun noteInitiativeReply(id: CharacterId, offered: de.vera.relationship.domain.BalancedInitiative.Initiative?) {
        val m = de.vera.relationship.domain.BalancedInitiative.onReply(initiativeMemory(id), offered, System.currentTimeMillis())
        initiativePrefs.edit().putString(id.value, m.encode()).apply()
    }

    private val openingPrefs by lazy { container.appContext.getSharedPreferences("vera_einstieg", android.content.Context.MODE_PRIVATE) }

    /**
     * Fügt den Chat-Einstieg der Figur ein, wenn das Gespräch leer ist (erster Chat oder „Neues Gespräch“).
     * Idempotent über [de.vera.memory.ChatRepository.insertOpening]; ein bestehender Chat bekommt nie einen zweiten Einstieg.
     * Der Einstieg ist immer normales Gespräch: keine Nähe-Stufe, keine Szene, kein Gedächtnis, keine Beziehung.
     */
    private suspend fun ensureOpening() {
        val s = _state.value
        val id = s.characterId ?: return
        val conv = s.conversationId ?: return
        val msgs = s.messages
        val sceneOnly = msgs.isNotEmpty() && msgs.all { it.id.startsWith(de.vera.character.Opening.ID_PREFIX) } &&
            msgs.none { it.id.startsWith(de.vera.character.Opening.MESSAGE_PREFIX) }
        if (msgs.isNotEmpty() && !sceneOnly) return
        val record = container.characters.list.value.firstOrNull { it.id == id }
        val settings = database.use { it.characterSettings.get(id) }
        // Bei leerem Gespräch neue Variante wählen (nie zweimal dieselbe bei „zufällig“); sonst die schon gezeigte weiterführen.
        val lastVariant = openingPrefs.getInt("last_" + id.value, 0).takeIf { it > 0 }
        val variant = if (msgs.isEmpty()) de.vera.character.Opening.choose(settings, lastVariant) { kotlin.random.Random.nextInt(it) }
        else de.vera.character.Opening.variants(settings).firstOrNull { it.number == lastVariant } ?: de.vera.character.Opening.variants(settings).firstOrNull()
        val plan = de.vera.character.Opening.plan(settings, s.characterName, record?.userAddress ?: container.userSelf.state.value.name, variant) ?: return
        if (msgs.isEmpty()) {
            if (plan.onlyFirst && openingPrefs.getBoolean(id.value, false)) return
            val sceneId = de.vera.character.Opening.SCENE_PREFIX + UUID.randomUUID()
            val msgId = de.vera.character.Opening.MESSAGE_PREFIX + UUID.randomUUID()
            val fixed = plan.message.takeIf { plan.mode == de.vera.character.Opening.Mode.FIXED }
            val scene = plan.scene?.let { sceneId to it }
            val message = fixed?.let { msgId to it }
            val parts = if (plan.sceneFirst) listOfNotNull(scene, message) else listOfNotNull(message, scene)
            if (parts.isNotEmpty()) {
                if (!database.use { it.chat.insertOpening(conv, parts) }) return
                openingPrefs.edit().putBoolean(id.value, true).putInt("last_" + id.value, plan.variant).apply()
                if (_state.value.conversationId != conv) return
                _state.update { st -> st.copy(messages = parts.map { (mid, text) -> UiMessage(mid, ChatRole.VERA, text) } + st.messages, openingTitle = variant?.title?.takeIf { it.isNotBlank() }) }
            }
        }
        if (plan.mode == de.vera.character.Opening.Mode.GENERATED && plan.wantsMessage) generateOpening(id, conv, plan, settings, record)
    }

    /** Rolle zum Nutzer für die KI-Anweisung; Fehler oder keine Rolle: kein Rahmen, Romantik-Sperre nur wenn sicher bekannt. */
    private suspend fun openingRole(id: CharacterId, record: de.vera.memory.CharacterRecord?): de.vera.character.Opening.RoleFrame? =
        runCatching {
            database.use { h ->
                de.vera.character.Opening.RoleFrame(h.roles.relationToUser(id)?.label, romanceBlocked = !h.roles.gate(id, record).romanceAllowed)
            }
        }.getOrNull()

    /** Lässt das lokale Modell die erste Nachricht formulieren; Fehler, Zeitüberschreitung oder kein Modell: fester Text. */
    private fun generateOpening(
        id: CharacterId, conv: String, plan: de.vera.character.Opening.Plan,
        settings: de.vera.character.CharacterSettings, record: de.vera.memory.CharacterRecord?,
    ) {
        val msgId = de.vera.character.Opening.MESSAGE_PREFIX + UUID.randomUUID()
        openingJob?.cancel()
        openingJob = viewModelScope.launch {
            var text: String? = null
            if (engineReady()) {
                val requestId = "opening-" + UUID.randomUUID()
                openingRequestId = requestId
                _state.update { it.copy(messages = it.messages + UiMessage(msgId, ChatRole.VERA, "", streaming = true)) }
                text = runCatching {
                    kotlinx.coroutines.withTimeoutOrNull(60_000L) {
                        val role = openingRole(id, record)
                        val compiled = de.vera.character.ProfileCompiler.compile(
                            settings, de.vera.character.ProfileCompiler.Context(romanceAllowed = intimacy().romanceEnabled && role?.romanceBlocked != true),
                        )
                        val window = container.lastLoadConfig?.maxContextTokens ?: ContextBudget().contextWindow
                        val built = PromptBuilder(budget = ContextBudget(contextWindow = window)).build(
                            de.vera.conversation.SidePrompts.input(
                                de.vera.conversation.SidePrompts.Path.OPENING, requestId,
                                de.vera.conversation.SidePrompts.Frame(
                                    brief(record), record?.userAddress ?: container.userSelf.state.value.name, container.userSelf.state.value.gender,
                                    compiled.lines, compiled.style.toPromptStyle(),
                                ),
                                emptyList(), de.vera.character.Opening.instruction(plan, knownBefore = !record?.profile?.backstory.isNullOrBlank(), role = role),
                            ),
                        )
                        val out = StringBuilder()
                        container.activeEngine.generate(built.request).collect { e ->
                            when (e) {
                                is GenerationEvent.Token -> { out.append(e.text); updateMessage(msgId) { it.copy(text = out.toString()) } }
                                is GenerationEvent.Error -> error(e.error.message ?: "Fehler")
                                is GenerationEvent.Truncate -> out.setLength(e.keepChars.coerceAtMost(out.length))
                                else -> Unit
                            }
                        }
                        HumanStyle.polish(out.toString()).trim().takeIf { it.length >= 2 }
                    }
                }.getOrNull()
                if (text == null) runCatching { container.activeEngine.cancel(requestId) }
                openingRequestId = null
            }
            val final = text ?: plan.message
            val saved = final != null && runCatching { database.use { it.chat.appendOpeningMessage(conv, msgId, final) } }.getOrDefault(false)
            _state.update { st ->
                if (saved && st.conversationId == conv) {
                    val has = st.messages.any { it.id == msgId }
                    st.copy(messages = if (has) st.messages.map { if (it.id == msgId) it.copy(text = final!!, streaming = false) else it } else st.messages + UiMessage(msgId, ChatRole.VERA, final!!))
                } else st.copy(messages = st.messages.filter { it.id != msgId })
            }
        }
    }

    private fun cancelOpening() {
        val job = openingJob ?: return
        if (!job.isActive) return
        openingRequestId?.let { rid -> val e = container.activeEngine; viewModelScope.launch { e.cancel(rid) } }
        job.cancel()
        _state.update { st -> st.copy(messages = st.messages.filter { !(it.streaming && it.id.startsWith(de.vera.character.Opening.MESSAGE_PREFIX)) }) }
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
private fun de.vera.character.ProfileCompiler.Style?.toPromptStyle(messenger: Boolean = false): de.vera.ai.prompt.CharacterStyle =
    if (this == null) de.vera.ai.prompt.CharacterStyle(messenger = messenger)
    else de.vera.ai.prompt.CharacterStyle(tone, emojis, questions, length, thoughts, thoughtsOff, messenger = messenger && this.messenger)

/** Auftrag an das Modell für „Szene merken“ (Auftrag §9.3): kurz, ohne explizite Einzelheiten. */
private const val SCENE_SUMMARY_INSTRUCTION =
    "Fasse die Szene oben für dein Gedächtnis in zwei bis drei kurzen Sätzen zusammen: Ort, Stimmung, was euch wichtig war. " +
        "Ohne explizite Einzelheiten, ohne Körperbeschreibungen, in der Ich-Form, ohne Markierungen."

private const val SCENE_STATE_MIN = 16
private const val SCENE_STATE_EVERY = 10
/** Szenario 1.0 Paket 4: Stand des Treffens alle 8 Nachrichten (Konzept §4.2). */
private const val MEETUP_SNAPSHOT_EVERY = 8
private const val MEETUP_SNAPSHOT_MIN = 4
/** Ab so vielen Nachrichten zählt ein beendetes Treffen als „gemeinsame Geschichte“ in der Beziehung. */
private const val MEETUP_MIN_FOR_STORY = 6
private const val MEETUP_OPENING_INSTRUCTION =
    "(Regieanweisung, nicht Teil der Szene: Eröffne das erfundene Treffen mit zwei oder drei kurzen Sätzen. Ankunft und Begrüßung, " +
        "höchstens ein kleines Detail der Umgebung. Beschreibe nicht, was dein Gegenüber tut, sagt oder fühlt, und stell höchstens eine Frage.)"
/** Einstieg nach Wunsch im Chat: deine Worte aufgreifen, nichts erneut fragen (Auftrag §5). Gekürzt, nie Nähe. */
private fun meetupWishLine(wish: String): String =
    " (Dein Gegenüber hatte im Chat gerade geschrieben: „${wish.replace(Regex("\\s+"), " ").take(160)}“. Steig direkt darauf ein, als wärt ihr gerade " +
        "angekommen, und frag nicht noch einmal, ob ihr das machen wollt.)"

private const val MEETUP_SUMMARY_INSTRUCTION =
    "Fasse eure erfundene gemeinsame Szene in zwei kurzen Sätzen zusammen: wo ihr wart und was Schönes oder Wichtiges passiert ist. " +
        "Nur was wirklich in der Szene vorkam, nichts erfinden, keine Körperbeschreibungen, keine Gedanken, keine Markierungen."

/** Auftrag für den Szenenstand: kurz, sachlich, ohne explizite Einzelheiten. */
private const val SCENE_STATE_INSTRUCTION =
    "Halte für dich in höchstens drei kurzen Sätzen fest, wo ihr gerade seid, was zuletzt passiert ist und wie die Stimmung ist. " +
        "Ohne explizite Einzelheiten, ohne Körperbeschreibungen, ohne Markierungen."

/** „langsamer“ (3.0 §6.3): Die App hat die Stufe schon gesenkt, die Figur soll das Tempo hörbar herausnehmen. */
private const val SLOW_INSTRUCTION =
    "Dein Gegenüber möchte es langsamer. Nimm das Tempo deutlich heraus, bleib bei Nähe und Zärtlichkeit und steigere nicht."

/** Szene aus der letzten App-Sitzung (Tempo-Auftrag Paket 3). Enthält keine Zustimmung, nur Kennung, alte Grenze und Ort. */
data class ResumableScene(val sceneId: String, val ceiling: IntimacyMode, val setting: String)

/** Nur Szenen der letzten 24 Stunden werden zum Fortsetzen angeboten. */
private const val RESUME_WINDOW_MS = 24L * 60 * 60 * 1000
