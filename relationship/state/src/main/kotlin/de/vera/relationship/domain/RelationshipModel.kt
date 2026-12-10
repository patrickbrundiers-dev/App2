package de.vera.relationship.domain

import java.time.LocalDate

/**
 * Gesamtzustand einer Beziehung zu genau einem Charakter (und einem Story-Branch, sobald es Branches gibt).
 * Unveränderlich; jede Änderung läuft über [StateUpdater].
 */
data class RelationshipModel(
    val characterId: String,
    val branchId: String? = null,
    val kind: RelationshipKind = RelationshipKind.FRIENDSHIP,
    val phase: Phase = Phase.GETTING_TO_KNOW,
    /** Gesprächstag, an dem die aktuelle Phase begann. */
    val phaseSinceDay: Int = 0,
    val dims: Dimensions = Dimensions.initial(),
    /** Nur Zeitbedingung für Phasen (W3): zählt Tage mit Gespräch, bringt selbst keine Punkte. */
    val conversationDays: Int = 0,
    val lastDay: LocalDate? = null,
    /** Positiver Zuwachs heute je Dimension in Schritten (Tagesdeckel gegen Punktejagd, §3.2). */
    val gainedToday: Map<Dimension, Int> = emptyMap(),
    val emotions: List<EmotionalState> = emptyList(),
    val conflicts: List<Conflict> = emptyList(),
    val threads: List<OpenThread> = emptyList(),
    /** Von der Figur angesprochene Beziehungsart; gesetzt wird sie nur durch [StateUpdater.acceptKind]. */
    val proposedKind: RelationshipKind? = null,
    val kindQuietUntil: LocalDate? = null,
) {
    /** Die Figur ist gerade vorsichtiger (offener Konflikt, wenig Geborgenheit), ohne dass die Beziehung zurückfällt (§4). */
    val isGuarded: Boolean
        get() = dims[Dimension.CONFLICT_LOAD] >= 20 || dims[Dimension.SECURITY] < 25 || conflicts.any { it.isOpen && it.severity >= 2 }
}

/** Ergebnis eines Turns: neuer Zustand plus angenommene und abgelehnte Vorschläge (für Speicher und Protokoll). */
data class TurnResult(
    val model: RelationshipModel,
    val accepted: List<RelEvent>,
    val rejected: List<Validation.Rejected>,
)

/**
 * Deterministische Zustandsänderung (Auftrag §12.1). Werte ändern sich nur durch geprüfte Ereignisse.
 * Es gibt bewusst keine Funktion, die Werte über die Zeit verringert (W3, Test H).
 */
object StateUpdater {
    /** Höchstens so viele positive Schritte je Dimension und Tag. Negative Wirkungen sind nicht gedeckelt. */
    const val DAILY_CAP_STEPS = 2

    /** Wirkungstabelle in 5er-Schritten (Bericht Phase 1 §5.5, vollständig). */
    fun effects(type: EventType): Map<Dimension, Int> = when (type) {
        EventType.PERSONAL_SHARE -> mapOf(Dimension.FAMILIARITY to 1, Dimension.CLOSENESS to 1, Dimension.COMMUNICATION to 1)
        EventType.SHARED_EXPERIENCE -> mapOf(Dimension.SHARED_HISTORY to 1, Dimension.AFFECTION to 1, Dimension.FAMILIARITY to 1)
        EventType.HONEST_TALK -> mapOf(Dimension.TRUST to 1, Dimension.COMMUNICATION to 1, Dimension.CLOSENESS to 1)
        EventType.PROMISE_MADE -> emptyMap()
        EventType.PROMISE_KEPT -> mapOf(Dimension.TRUST to 1, Dimension.SECURITY to 1)
        EventType.PROMISE_BROKEN -> mapOf(Dimension.TRUST to -1, Dimension.CONFLICT_LOAD to 1)
        EventType.BOUNDARY_RESPECTED -> mapOf(Dimension.RESPECT to 1, Dimension.SECURITY to 1, Dimension.TRUST to 1)
        EventType.BOUNDARY_CROSSED -> mapOf(Dimension.RESPECT to -2, Dimension.SECURITY to -2, Dimension.TRUST to -1, Dimension.CONFLICT_LOAD to 3)
        EventType.RUDE -> mapOf(Dimension.SECURITY to -1, Dimension.TRUST to -1, Dimension.CONFLICT_LOAD to 2)
        EventType.MISUNDERSTANDING -> mapOf(Dimension.CONFLICT_LOAD to 1)
        // Versöhnungsschritte wirken nur, wenn sie den Konflikt wirklich weiterbringen (siehe apply).
        EventType.APOLOGY, EventType.EXPLANATION, EventType.PERSPECTIVE_SHARED -> mapOf(Dimension.CONFLICT_LOAD to -1)
        EventType.SOLUTION_FOUND -> mapOf(Dimension.CONFLICT_LOAD to -2, Dimension.TRUST to 1, Dimension.SECURITY to 1)
        // Widerspruch ist erlaubt (§9): Respekt wächst, Vertrauen bleibt unverändert.
        EventType.DISAGREEMENT_RESPECTFUL -> mapOf(Dimension.RESPECT to 1)
        EventType.INSIDE_JOKE -> mapOf(Dimension.PLAYFULNESS to 1)
        EventType.RITUAL_CANDIDATE -> emptyMap()
        EventType.MILESTONE -> mapOf(Dimension.SHARED_HISTORY to 1)
        // Gleiche Wirkung wie bisher das Rollenspiel als SHARED_EXPERIENCE: die gemeinsame Geschichte wächst trotzdem.
        EventType.FICTIONAL_SCENE -> mapOf(Dimension.SHARED_HISTORY to 1, Dimension.AFFECTION to 1, Dimension.FAMILIARITY to 1)
        EventType.FLIRT -> mapOf(Dimension.ATTRACTION to 1)
    }

    /** Ein neuer Gesprächstag: nur der Zähler und der Tagesdeckel, keine Werte (W3, §3.2: keine Serien, kein Verfall). */
    fun onDay(m: RelationshipModel, day: LocalDate): RelationshipModel =
        if (m.lastDay != null && !day.isAfter(m.lastDay)) m
        else m.copy(lastDay = day, conversationDays = m.conversationDays + 1, gainedToday = emptyMap())

    /** Vorschläge prüfen und anwenden, alles für einen Turn (eine Transaktion im Speicher, Phase 3). */
    fun turn(m: RelationshipModel, proposals: List<EventProposal>, ctx: TurnContext): TurnResult {
        require(ctx.characterId == m.characterId) { "Ereignis für einen anderen Charakter" }
        val results = EventValidator.validate(proposals, ctx, m)
        val accepted = results.filterIsInstance<Validation.Accepted>().map { it.event }
        var s = m
        for (e in accepted) if (e.isActive) s = apply(s, e)
        s = s.copy(emotions = EmotionRules.prune(s.emotions, ctx.now, s.conflicts))
        return TurnResult(PhaseRules.advance(s), accepted, results.filterIsInstance<Validation.Rejected>())
    }

    /** Nutzer bestätigt ein vorgeschlagenes Erlebnis, Ritual oder einen Meilenstein; erst dann wirkt es. */
    fun confirm(m: RelationshipModel, pending: RelEvent): Pair<RelationshipModel, RelEvent> {
        require(pending.status == ValidationStatus.PENDING_CONFIRMATION && pending.characterId == m.characterId)
        val e = pending.copy(status = ValidationStatus.ACCEPTED, source = EventSource.USER)
        return PhaseRules.advance(apply(m, e)) to e
    }

    fun apply(m: RelationshipModel, e: RelEvent): RelationshipModel {
        require(e.isActive && e.characterId == m.characterId)
        var s = m
        var conflictId: String? = null
        var resolved = false
        var advanced = false

        // Konflikte: neue öffnen oder den neuesten offenen einen Schritt weiterbringen.
        ConflictRules.open(e)?.let { c -> s = s.copy(conflicts = s.conflicts + c); conflictId = c.id }
        if (e.type.repairsConflict || e.type == EventType.HONEST_TALK) {
            val target = s.conflicts.lastOrNull { it.isOpen }
            if (target != null) {
                val next = ConflictRules.advance(target, e)
                advanced = next.status != target.status
                resolved = next.status == ConflictStatus.RESOLVED
                conflictId = target.id
                s = s.copy(conflicts = s.conflicts.map { if (it.id == target.id) next else it })
            }
        }

        // Versprechen und offene Themen.
        when (e.type) {
            EventType.PROMISE_MADE -> s = s.copy(threads = s.threads + OpenThread("t:${e.id}", ThreadKind.PROMISE, e.description, e.id, e.createdAt))
            EventType.PROMISE_KEPT, EventType.PROMISE_BROKEN -> {
                val t = s.threads.lastOrNull { it.isOpen && it.kind == ThreadKind.PROMISE }
                if (t != null) s = s.copy(threads = s.threads.map {
                    if (it.id == t.id) it.copy(status = if (e.type == EventType.PROMISE_KEPT) ThreadStatus.DONE else ThreadStatus.DROPPED) else it
                })
            }
            else -> Unit
        }

        // Wirkung auf die Dimensionen. Versöhnungsschritte, die nichts bewegen, wirken nicht (kein „Sorry“-Spam).
        val effective = if (e.type.repairsConflict && !advanced) emptyMap() else effects(e.type)
        var dims = s.dims
        val gained = s.gainedToday.toMutableMap()
        for ((d, steps) in effective) {
            val applied = if (steps > 0 && d != Dimension.CONFLICT_LOAD) {
                val room = (DAILY_CAP_STEPS - (gained[d] ?: 0)).coerceAtLeast(0)
                steps.coerceAtMost(room).also { gained[d] = (gained[d] ?: 0) + it }
            } else steps
            dims = dims.change(d, applied, e.id, e.createdAt)
        }
        s = s.copy(dims = dims, gainedToday = gained)

        return s.copy(emotions = s.emotions + EmotionRules.onEvent(e, conflictId, resolved))
    }

    /** Ein Ereignis wurde korrigiert oder gelöscht: Zustand aus den verbleibenden Ereignissen neu aufbauen (Test M, Phase 3). */
    fun rebuild(start: RelationshipModel, events: List<RelEvent>, days: List<Pair<LocalDate, List<RelEvent>>>? = null): RelationshipModel {
        var s = start
        if (days == null) { for (e in events.filter { it.isActive }.sortedBy { it.createdAt }) s = PhaseRules.advance(apply(s, e)); return s }
        for ((day, list) in days) {
            s = onDay(s, day)
            for (e in list.filter { it.isActive }.sortedBy { it.createdAt }) s = PhaseRules.advance(apply(s, e))
        }
        return s
    }

    /**
     * Beziehungsart: Die Figur darf einen Wechsel nur ansprechen, wenn die Romantik erlaubt ist, die Beziehung nah genug
     * ist und gerade kein Konflikt offen ist. Gesetzt wird er nie hier, sondern nur über [acceptKind].
     */
    fun maybeProposeKind(m: RelationshipModel, romanceAllowed: Boolean, today: LocalDate): RelationshipModel {
        if (!romanceAllowed || m.proposedKind != null || m.isGuarded) return m
        if (m.kindQuietUntil != null && today.isBefore(m.kindQuietUntil)) return m
        val next = when (m.kind) {
            RelationshipKind.FRIENDSHIP -> RelationshipKind.ROMANCE.takeIf { m.phase >= Phase.EMOTIONAL_CLOSENESS && m.dims[Dimension.AFFECTION] >= 50 }
            RelationshipKind.ROMANCE -> RelationshipKind.COUPLE.takeIf { m.phase >= Phase.EMOTIONAL_CLOSENESS && m.dims[Dimension.AFFECTION] >= 70 && m.dims[Dimension.TRUST] >= 60 }
            RelationshipKind.COUPLE -> null
        }
        return if (next != null) m.copy(proposedKind = next) else m
    }

    fun acceptKind(m: RelationshipModel): RelationshipModel = m.proposedKind?.let { m.copy(kind = it, proposedKind = null, kindQuietUntil = null) } ?: m

    fun declineKind(m: RelationshipModel, today: LocalDate): RelationshipModel = m.copy(proposedKind = null, kindQuietUntil = today.plusDays(7))

    /** Einstellung durch den Nutzer (Startwahl oder Profil). Ohne Romantik nur Freundschaft. */
    fun setKind(m: RelationshipModel, kind: RelationshipKind, romanceAllowed: Boolean): RelationshipModel =
        m.copy(kind = if (romanceAllowed) kind else RelationshipKind.FRIENDSHIP, proposedKind = null)
}
