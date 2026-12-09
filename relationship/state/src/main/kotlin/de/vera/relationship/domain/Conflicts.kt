package de.vera.relationship.domain

/** Konfliktstatus (Auftrag §8.1). */
enum class ConflictStatus { OPEN, ACKNOWLEDGED, DISCUSSING, REPAIR_IN_PROGRESS, RESOLVED, CLOSED_WITHOUT_RESOLUTION }

data class Conflict(
    val id: String,
    val triggerEventId: String,
    val characterId: String,
    val description: String,
    /** 1 leicht, 2 deutlich, 3 schwer. */
    val severity: Int,
    val affectedDimensions: Set<Dimension>,
    val openedAt: Long,
    val lastDiscussedAt: Long,
    val status: ConflictStatus = ConflictStatus.OPEN,
    val resolution: String? = null,
    val resolvedAt: Long? = null,
    /** Nachricht, die den letzten Schritt ausgelöst hat: dieselbe Nachricht bewegt nie zwei Schritte. */
    val lastStepMessageId: String? = null,
) {
    val isOpen: Boolean get() = status != ConflictStatus.RESOLVED && status != ConflictStatus.CLOSED_WITHOUT_RESOLUTION
}

/**
 * Versöhnung in Schritten (Auftrag §8.2). Jeder Schritt braucht ein zum Status passendes Ereignis, und eine Nachricht
 * bewegt höchstens einen Schritt. Eine Entschuldigung bringt einen Konflikt nur vom Wahrnehmen ins Anerkennen; danach
 * braucht es Erklärung oder Sichtweise. Ein einzelnes „Sorry“ löst also nie einen Konflikt (W5). Gelöst ist er erst mit
 * [EventType.SOLUTION_FOUND] nach der Reparaturphase.
 */
object ConflictRules {
    private val steps: Map<ConflictStatus, Pair<Set<EventType>, ConflictStatus>> = mapOf(
        ConflictStatus.OPEN to (setOf(EventType.APOLOGY, EventType.EXPLANATION, EventType.HONEST_TALK) to ConflictStatus.ACKNOWLEDGED),
        ConflictStatus.ACKNOWLEDGED to (setOf(EventType.EXPLANATION, EventType.PERSPECTIVE_SHARED, EventType.HONEST_TALK) to ConflictStatus.DISCUSSING),
        ConflictStatus.DISCUSSING to (setOf(EventType.APOLOGY, EventType.PERSPECTIVE_SHARED) to ConflictStatus.REPAIR_IN_PROGRESS),
        ConflictStatus.REPAIR_IN_PROGRESS to (setOf(EventType.SOLUTION_FOUND) to ConflictStatus.RESOLVED),
    )

    fun open(e: RelEvent): Conflict? {
        val (severity, dims) = when (e.type) {
            EventType.MISUNDERSTANDING -> 1 to setOf(Dimension.COMMUNICATION)
            EventType.PROMISE_BROKEN -> 1 to setOf(Dimension.TRUST)
            EventType.RUDE -> 2 to setOf(Dimension.SECURITY, Dimension.TRUST)
            EventType.BOUNDARY_CROSSED -> 3 to setOf(Dimension.RESPECT, Dimension.SECURITY, Dimension.TRUST)
            else -> return null
        }
        return Conflict("c:${e.id}", e.id, e.characterId, e.description.ifBlank { e.type.label }, severity, dims, e.createdAt, e.createdAt)
    }

    /** Ein Schritt weiter, falls Ereignis und Nachricht passen; sonst unverändert (nur „zuletzt besprochen“ wird gesetzt). */
    fun advance(c: Conflict, e: RelEvent): Conflict {
        if (!c.isOpen) return c
        val touched = c.copy(lastDiscussedAt = e.createdAt)
        if (c.lastStepMessageId == e.sourceMessageId) return touched
        val (allowed, target) = steps[c.status] ?: return touched
        if (e.type !in allowed) return touched
        return touched.copy(
            status = target,
            lastStepMessageId = e.sourceMessageId,
            resolution = if (target == ConflictStatus.RESOLVED) e.description.ifBlank { "gemeinsam geklärt" } else c.resolution,
            resolvedAt = if (target == ConflictStatus.RESOLVED) e.createdAt else null,
        )
    }

    /** Ein ungelöster Punkt darf bestehen bleiben (§8.2): ausdrücklich, nicht automatisch. */
    fun closeWithoutResolution(c: Conflict, note: String, at: Long): Conflict =
        if (!c.isOpen) c else c.copy(status = ConflictStatus.CLOSED_WITHOUT_RESOLUTION, resolution = note, resolvedAt = at)
}

/** Offene Themen und Versprechen (§7, Gedächtnisplan „Open Threads“). */
enum class ThreadKind { PROMISE, TOPIC }
enum class ThreadStatus { OPEN, DONE, DROPPED }

data class OpenThread(
    val id: String,
    val kind: ThreadKind,
    val description: String,
    val sourceEventId: String,
    val openedAt: Long,
    val status: ThreadStatus = ThreadStatus.OPEN,
) {
    val isOpen: Boolean get() = status == ThreadStatus.OPEN
}
