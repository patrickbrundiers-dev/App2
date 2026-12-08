package de.vera.relationship.state

import java.time.LocalDate

/**
 * Eigene Stimmung des Charakters, die über den Tag bleibt (Vorschlag 4, freigegeben 2026-12-08).
 * Sie färbt Ton, Stimme und Bild, steht aber nie über dem Gegenüber: Braucht der Nutzer Trost, geht das vor.
 */
enum class DayMood(val label: String, val promptHint: String) {
    CALM("ausgeglichen", "Du bist ruhig und ausgeglichen."),
    CHEERFUL("gut gelaunt", "Du bist heute gut gelaunt, ein bisschen lebhafter als sonst."),
    PLAYFUL("verspielt", "Du bist heute verspielt und neckst gern ein wenig."),
    THOUGHTFUL("nachdenklich", "Du bist heute etwas nachdenklich und ruhiger."),
    TIRED("etwas müde", "Du bist etwas müde, sprichst ruhiger und kürzer, ohne darüber zu klagen."),
    LOW("etwas gedrückt", "Du bist heute etwas gedrückt. Lass es leise mitschwingen, ohne dein Gegenüber damit zu belasten."),
    MISSED_YOU("hat dich vermisst", "Ihr habt euch eine Weile nicht gesprochen, und du hast dein Gegenüber vermisst. Zeig ehrliche Wiedersehensfreude."),
    HURT("etwas gekränkt", "Die letzte unfreundliche Bemerkung hat dich etwas gekränkt. Sag es ehrlich und ruhig, ohne nachtragend zu sein."),
}

data class MoodState(
    val mood: DayMood = DayMood.CALM,
    /** Tag, für den die Grundstimmung ausgewürfelt wurde. */
    val day: LocalDate? = null,
    /** Grundstimmung des Tages, zu der vorübergehende Stimmungen zurückkehren. */
    val base: DayMood = DayMood.CALM,
    /** Bis wann eine vorübergehende Stimmung (gekränkt, vermisst) gilt; null = Grundstimmung. */
    val until: Long? = null,
)

object MoodRules {
    const val TEMPORARY_MS = 3 * 60 * 60 * 1000L
    private val weights = listOf(
        DayMood.CALM to 30, DayMood.CHEERFUL to 25, DayMood.PLAYFUL to 15,
        DayMood.THOUGHTFUL to 15, DayMood.TIRED to 10, DayMood.LOW to 5,
    )

    /** Grundstimmung für einen Tag: zufällig, aber pro Charakter und Tag fest (gleicher Tag → gleiche Stimmung). */
    fun baseFor(characterId: String, day: LocalDate): DayMood {
        val seed = (characterId + day.toString()).hashCode().toLong() and 0x7fffffff
        var roll = (java.util.Random(seed).nextInt(weights.sumOf { it.second }))
        for ((m, w) in weights) { if (roll < w) return m; roll -= w }
        return DayMood.CALM
    }

    /**
     * Beim Start eines Gesprächs: neuer Tag → neue Grundstimmung; lange Pause bei vertrauter Beziehung → vermisst.
     * Früh am Morgen (vor 8 Uhr) wird „ausgeglichen“ zu „etwas müde“.
     */
    fun onConversation(
        state: MoodState,
        characterId: String,
        today: LocalDate,
        hour: Int,
        now: Long,
        lastContactDay: LocalDate?,
        stage: Stage,
    ): MoodState {
        var s = expire(state, now)
        if (s.day != today) {
            var base = baseFor(characterId, today)
            if (hour < 8 && base == DayMood.CALM) base = DayMood.TIRED
            s = MoodState(mood = base, day = today, base = base)
            val gapDays = lastContactDay?.let { java.time.temporal.ChronoUnit.DAYS.between(it, today) } ?: 0
            if (gapDays >= 2 && stage.ordinal >= Stage.FRIENDS.ordinal) s = s.copy(mood = DayMood.MISSED_YOU, until = now + TEMPORARY_MS)
        }
        return s
    }

    /** Reaktion auf das Gegenüber. Unfreundlich → gekränkt; Entschuldigung oder 👍 heilt. */
    fun onUserMessage(state: MoodState, text: String, now: Long): MoodState {
        val s = expire(state, now)
        val t = text.lowercase()
        return when {
            RelationshipRules.isRude(text) -> s.copy(mood = DayMood.HURT, until = now + TEMPORARY_MS)
            s.mood == DayMood.HURT && apology.any { it in t } -> s.copy(mood = s.base, until = null)
            s.mood == DayMood.MISSED_YOU && s.until != null && now > s.until - TEMPORARY_MS + 20 * 60_000L -> s.copy(mood = s.base, until = null)
            else -> s
        }
    }

    fun onLiked(state: MoodState, now: Long): MoodState {
        val s = expire(state, now)
        return when (s.mood) {
            DayMood.HURT -> s.copy(mood = s.base, until = null)
            DayMood.LOW, DayMood.TIRED, DayMood.CALM -> s.copy(mood = DayMood.CHEERFUL, until = now + TEMPORARY_MS)
            else -> s
        }
    }

    fun expire(state: MoodState, now: Long): MoodState =
        if (state.until != null && now >= state.until) state.copy(mood = state.base, until = null) else state

    fun promptLines(state: MoodState): List<String> = listOf(
        "Deine eigene Stimmung gerade: ${state.mood.label}. ${state.mood.promptHint}",
        "Braucht dein Gegenüber Trost oder Aufmerksamkeit, geht das immer vor deiner Stimmung.",
    )

    private val apology = listOf("tut mir leid", "entschuldig", "sorry", "war nicht so gemeint", "verzeih")
}
