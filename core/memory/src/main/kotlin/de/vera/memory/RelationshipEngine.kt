package de.vera.memory

import de.vera.core.model.CharacterId
import de.vera.relationship.domain.EventProposal
import de.vera.relationship.domain.EventSource
import de.vera.relationship.domain.EventType
import de.vera.relationship.domain.LegacyBridge
import de.vera.relationship.domain.RelationshipContext
import de.vera.relationship.domain.RelationshipKind
import de.vera.relationship.domain.RelationshipModel
import de.vera.relationship.domain.RuleDetector
import de.vera.relationship.domain.StageMapping
import de.vera.relationship.domain.StateUpdater
import de.vera.relationship.domain.TurnContext
import de.vera.relationship.domain.Dimensions
import de.vera.relationship.domain.Dimension
import de.vera.relationship.domain.DimensionValue
import de.vera.relationship.domain.Confidence
import de.vera.relationship.state.RelationshipState
import de.vera.relationship.state.Stage
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Gesprächssteuerung der Beziehung (Phase 4, ADR-042). Verbindet Regeln (`de.vera.relationship.domain`) und Speicher
 * ([RelationshipStore]). Ersetzt im Chat das alte Punktesystem (W3: kein Verfall, Wachstum nur durch geprüfte
 * Ereignisse) und schreibt für die bisherige Anzeige eine Projektion in `relationship_state` ([LegacyBridge]).
 * Ein Aufruf = eine Transaktion.
 */
class RelationshipEngine(
    private val db: SqlDb,
    private val legacy: RelationshipRepository,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: ZoneId = ZoneId.systemDefault(),
) {
    val store = RelationshipStore(db, clock, zone)

    data class Turn(val model: RelationshipModel, val display: RelationshipState, val promptLines: List<String>)

    /** Aktueller Stand für Anzeige und Kontext (ohne Ereignis). */
    fun current(characterId: CharacterId, romanceAllowed: Boolean, today: LocalDate = LocalDate.now(zone)): Turn = db.transaction {
        val m = store.load(characterId)
        finish(characterId, m, romanceAllowed, today, gapDays(m.lastDay, today), save = false)
    }

    /**
     * Eine Nachricht des Nutzers: Ereignisse erkennen, prüfen, anwenden, speichern, Kontext bauen.
     * [intimateScene]: in Szenen mit Nähe entstehen nur Grenz- und Konfliktereignisse, ohne Inhalt (§19.5).
     */
    fun onUserMessage(
        characterId: CharacterId,
        conversationId: String?,
        messageId: String,
        text: String,
        romanceAllowed: Boolean,
        personalNoted: Boolean = false,
        intimateScene: Boolean = false,
        sceneId: String? = null,
        today: LocalDate = LocalDate.now(zone),
        /** Tagesstimmung (Audit T03): wird mit den Gefühlen zu einer Prompt-Zeile verschmolzen. Null = nicht verwenden. */
        dayMood: de.vera.relationship.state.MoodState? = null,
    ): Turn = db.transaction {
        val loaded = store.load(characterId)
        val gap = gapDays(loaded.lastDay, today)
        val m0 = StateUpdater.onDay(loaded, today)
        val ctx = TurnContext(characterId.value, messageId, text, clock(), conversationId, sceneId, null, intimateScene)
        // Flirt zählt nur bei erlaubter Romantik (Rolle, Figur, global); sonst wird er gar nicht erst vorgeschlagen.
        val proposals = RuleDetector.detect(text, personalNoted).filter { romanceAllowed || it.type != EventType.FLIRT }
        val r = StateUpdater.turn(m0, proposals, ctx)
        val m = StateUpdater.maybeProposeKind(r.model, romanceAllowed, today)
        store.saveTurn(m, r.accepted)
        finish(characterId, m, romanceAllowed, today, gap, save = true, userText = text, dayMood = dayMood)
    }

    /**
     * Ein gemeinsames Erlebnis, vom Nutzer eingetragen. [fiction] = es war eine erfundene Szene (Rollenspiel, Treffen):
     * dann [EventType.FICTIONAL_SCENE], das nie als reales Erlebnis im Prompt steht (Szenario 1.0, Fix R1).
     * [sceneId] verbindet das Ereignis mit seinem Szenario (Löschen ohne Reste).
     */
    fun sharedExperience(
        characterId: CharacterId, description: String, romanceAllowed: Boolean, today: LocalDate = LocalDate.now(zone),
        fiction: Boolean = false, sceneId: String? = null,
    ): Turn = db.transaction {
        val m0 = StateUpdater.onDay(store.load(characterId), today)
        val id = "exp-${clock()}"
        val type = if (fiction) EventType.FICTIONAL_SCENE else EventType.SHARED_EXPERIENCE
        val r = StateUpdater.turn(
            m0, listOf(EventProposal(type, description, EventSource.USER, description)),
            TurnContext(characterId.value, id, description, clock(), sceneId = sceneId),
        )
        store.saveTurn(r.model, r.accepted)
        finish(characterId, r.model, romanceAllowed, today, 0, save = true)
    }

    /** Alles für die Übersicht (Phase 5): Zustand, Timeline, Vorschläge zum Bestätigen, offene Versprechen. */
    data class Overview(
        val model: RelationshipModel,
        val display: RelationshipState,
        val timeline: List<de.vera.relationship.domain.RelEvent>,
        val pending: List<de.vera.relationship.domain.RelEvent>,
        val promises: List<de.vera.relationship.domain.OpenThread>,
    )

    fun overview(characterId: CharacterId, romanceAllowed: Boolean): Overview = db.transaction {
        val m = store.load(characterId)
        Overview(
            m, LegacyBridge.toState(m, romanceAllowed), store.timeline(characterId, limit = 100), store.pending(characterId),
            m.threads.filter { it.isOpen && it.kind == de.vera.relationship.domain.ThreadKind.PROMISE },
        )
    }

    /** Vorschlag bestätigen (Erlebnis, Ritual, Meilenstein). */
    fun confirm(characterId: CharacterId, eventId: String, romanceAllowed: Boolean): Turn = db.transaction {
        val m = store.confirm(characterId, eventId)
        finish(characterId, m, romanceAllowed, LocalDate.now(zone), 0, save = true)
    }

    /** „Stimmt nicht“ (korrigiert) oder „Löschen“: Eintrag gilt nie wieder, Werte werden neu berechnet (Test M). */
    fun correct(characterId: CharacterId, eventId: String, delete: Boolean, romanceAllowed: Boolean): Turn = db.transaction {
        val status = if (delete) de.vera.relationship.domain.ValidationStatus.DELETED else de.vera.relationship.domain.ValidationStatus.CORRECTED
        val m = store.setStatus(characterId, eventId, status)
        finish(characterId, m, romanceAllowed, LocalDate.now(zone), 0, save = true)
    }

    fun acceptProposal(characterId: CharacterId, romanceAllowed: Boolean): Turn = update(characterId, romanceAllowed) { StateUpdater.acceptKind(it) }

    fun declineProposal(characterId: CharacterId, romanceAllowed: Boolean, today: LocalDate = LocalDate.now(zone)): Turn =
        update(characterId, romanceAllowed) { StateUpdater.declineKind(it, today) }

    /** Startstufe aus dem Profil (oder null = zurücksetzen): Phase, Beziehungsart und Grundwerte neu setzen. */
    fun startAt(characterId: CharacterId, stage: Stage?, romanceAllowed: Boolean, feelings: String? = null): Turn = db.transaction {
        store.reset(characterId)
        legacy.reset(characterId)
        if (stage != null) {
            val (phase, kind) = StageMapping.fromStage(stage)
            val effectiveKind = if (romanceAllowed) kind else RelationshipKind.FRIENDSHIP
            store.initialize(
                RelationshipModel(
                    characterId = characterId.value,
                    kind = effectiveKind,
                    phase = phase,
                    phaseSinceDay = stage.days,
                    dims = Dimensions.fromLegacy(stage.familiarity, stage.trust, stage.affection, phase).let { d ->
                        d.copy(values = d.values + (Dimension.ATTRACTION to DimensionValue(Dimensions.clamp(Dimension.attractionStart(effectiveKind, feelings.takeIf { romanceAllowed })), Confidence.MEDIUM)))
                    },
                    conversationDays = stage.days,
                ),
            )
        }
        val m = store.load(characterId)
        finish(characterId, m, romanceAllowed, LocalDate.now(zone), 0, save = true)
    }

    private fun update(characterId: CharacterId, romanceAllowed: Boolean, f: (RelationshipModel) -> RelationshipModel): Turn = db.transaction {
        val m = f(store.load(characterId))
        store.saveTurn(m, emptyList())
        finish(characterId, m, romanceAllowed, LocalDate.now(zone), 0, save = true)
    }

    private fun finish(characterId: CharacterId, m: RelationshipModel, romanceAllowed: Boolean, today: LocalDate, gap: Long, save: Boolean, userText: String = "", dayMood: de.vera.relationship.state.MoodState? = null): Turn {
        val display = LegacyBridge.toState(m, romanceAllowed)
        if (save) legacy.save(characterId, display)
        val lines = RelationshipContext.lines(
            RelationshipContext.Input(m, clock(), today, gap, romanceAllowed, store.timeline(characterId, limit = 10), zone, userText, dayMood),
        )
        return Turn(m, display, lines)
    }

    private fun gapDays(last: LocalDate?, today: LocalDate): Long = last?.let { ChronoUnit.DAYS.between(it, today) } ?: 0
}
