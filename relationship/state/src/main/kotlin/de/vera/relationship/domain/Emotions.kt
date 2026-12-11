package de.vera.relationship.domain

/**
 * Kurzfristige Gefühle (Auftrag §6), getrennt von der stabilen Persönlichkeit und von der Tagesstimmung (Mood.kt).
 * Mehrere können gleichzeitig gelten, auch widersprüchliche. Jedes braucht ein auslösendes Ereignis.
 */
enum class EmotionType(val label: String) {
    JOY("Freude"),
    INSECURITY("Unsicherheit"),
    AFFECTION("Zuneigung"),
    DISAPPOINTMENT("Enttäuschung"),
    CURIOSITY("Neugier"),
    RESERVE("Zurückhaltung"),
    WISH_TO_TALK("Wunsch nach Aussprache"),
    FEAR_OF_CONFLICT("Angst vor Streit"),
    PRIDE("Stolz auf die eigene Sicht"),
    HURT("Kränkung"),
    RELIEF("Erleichterung"),
    GRATITUDE("Dankbarkeit"),
}

sealed interface DecayPolicy {
    data class Hours(val hours: Int) : DecayPolicy
    /** Gilt, bis der verknüpfte Konflikt gelöst oder geschlossen ist. */
    data class UntilResolved(val conflictId: String) : DecayPolicy
}

data class EmotionalState(
    val emotionId: String,
    val type: EmotionType,
    /** 1 leicht, 2 deutlich, 3 stark. */
    val intensity: Int,
    val triggerEventId: String,
    val relatedCharacterId: String,
    val startedAt: Long,
    val lastUpdatedAt: Long,
    val decay: DecayPolicy,
    val confidence: Confidence,
    val isResolved: Boolean = false,
) {
    init {
        require(triggerEventId.isNotBlank()) { "Gefühl ohne Auslöser" }
        require(intensity in 1..3)
    }

    fun activeAt(now: Long, conflicts: List<Conflict>): Boolean = !isResolved && when (decay) {
        is DecayPolicy.Hours -> now < lastUpdatedAt + decay.hours * HOUR
        is DecayPolicy.UntilResolved -> conflicts.any { it.id == decay.conflictId && it.isOpen }
    }

    companion object { const val HOUR = 3_600_000L }
}

object EmotionRules {
    const val MAX_ACTIVE = 4

    /** Gefühle, die ein geprüftes Ereignis auslöst. [conflictId] ist gesetzt, wenn das Ereignis einen Konflikt betrifft. */
    fun onEvent(e: RelEvent, conflictId: String?, resolvedConflict: Boolean): List<EmotionalState> {
        fun em(t: EmotionType, i: Int, d: DecayPolicy, c: Confidence = Confidence.MEDIUM) = EmotionalState(
            "${e.id}:${t.name}", t, i, e.id, e.characterId, e.createdAt, e.createdAt, d, c,
        )
        val h = { n: Int -> DecayPolicy.Hours(n) }
        return when (e.type) {
            EventType.PERSONAL_SHARE -> listOf(em(EmotionType.AFFECTION, 1, h(12)), em(EmotionType.CURIOSITY, 1, h(6)))
            EventType.SHARED_EXPERIENCE, EventType.FICTIONAL_SCENE -> listOf(em(EmotionType.JOY, 2, h(24)))
            EventType.HONEST_TALK -> listOf(em(EmotionType.GRATITUDE, 1, h(12)))
            EventType.PROMISE_KEPT -> listOf(em(EmotionType.JOY, 1, h(12)))
            EventType.BOUNDARY_RESPECTED -> listOf(em(EmotionType.RELIEF, 1, h(6)))
            EventType.RUDE, EventType.BOUNDARY_CROSSED, EventType.PROMISE_BROKEN, EventType.MISUNDERSTANDING -> listOfNotNull(
                conflictId?.let { em(EmotionType.HURT, if (e.type == EventType.MISUNDERSTANDING) 1 else 2, DecayPolicy.UntilResolved(it)) },
                em(EmotionType.DISAPPOINTMENT, 1, h(24)),
                conflictId?.let { em(EmotionType.WISH_TO_TALK, 1, DecayPolicy.UntilResolved(it)) },
            )
            // Versöhnung: Erleichterung und zugleich Vorsicht, bis der Konflikt wirklich gelöst ist (§6: widersprüchlich).
            EventType.APOLOGY, EventType.EXPLANATION, EventType.PERSPECTIVE_SHARED -> listOfNotNull(
                em(EmotionType.RELIEF, 1, h(6)),
                conflictId?.let { em(EmotionType.INSECURITY, 1, DecayPolicy.UntilResolved(it)) },
            )
            EventType.SOLUTION_FOUND -> if (resolvedConflict) listOf(em(EmotionType.RELIEF, 2, h(24))) else emptyList()
            EventType.DISAGREEMENT_RESPECTFUL -> listOf(em(EmotionType.PRIDE, 1, h(6)), em(EmotionType.CURIOSITY, 1, h(6)))
            EventType.INSIDE_JOKE, EventType.FLIRT -> listOf(em(EmotionType.JOY, 1, h(6)))
            EventType.PROMISE_MADE, EventType.RITUAL_CANDIDATE, EventType.MILESTONE -> emptyList()
        }
    }

    /** Aktive Gefühle, stärkste zuerst, höchstens [MAX_ACTIVE]; gleiche Art nur einmal (die neueste). */
    fun active(all: List<EmotionalState>, now: Long, conflicts: List<Conflict>): List<EmotionalState> =
        all.filter { it.activeAt(now, conflicts) }
            .sortedByDescending { it.lastUpdatedAt }
            .distinctBy { it.type }
            .sortedWith(compareByDescending<EmotionalState> { it.intensity }.thenByDescending { it.lastUpdatedAt })
            .take(MAX_ACTIVE)

    /** Abgelaufene oder erledigte Gefühle entfernen (Speicher klein halten). */
    fun prune(all: List<EmotionalState>, now: Long, conflicts: List<Conflict>): List<EmotionalState> =
        all.filter { it.activeAt(now, conflicts) }
}
