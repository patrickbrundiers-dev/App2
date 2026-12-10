package de.vera.relationship.domain

import de.vera.relationship.state.DayMood
import de.vera.relationship.state.MoodState

/**
 * Eine einzige Gefühlszeile für den Prompt (Audit T03, WP3, ADR-049).
 *
 * Vorher standen zwei Zeilen im Prompt: die Tagesstimmung („Deine eigene Stimmung gerade: gut gelaunt“, `MoodRules`)
 * und die Gefühle aus Beziehungsereignissen („Deine Gefühle gerade: Kränkung“, [EmotionRules]). Das konnte sich
 * widersprechen. Jetzt gilt: Gefühle mit Auslöser gehen vor, die Tagesstimmung ist der Hintergrund.
 * - „gekränkt“ aus der Tagesstimmung ist dasselbe wie das Gefühl „Kränkung“ und erscheint nur einmal.
 * - Eine fröhliche Tagesstimmung neben einem belastenden Gefühl wird zum Hintergrund („eigentlich … gerade überwiegt …“).
 * - Der Vorrang des Gegenübers (Trost geht vor) steht in derselben Zeile.
 */
object FeelingLine {
    const val PREFIX = "Deine Stimmung gerade:"
    private const val COMFORT_FIRST = "Braucht dein Gegenüber Trost oder Aufmerksamkeit, geht das immer vor deiner Stimmung."

    private val HEAVY = setOf(
        EmotionType.HURT, EmotionType.DISAPPOINTMENT, EmotionType.WISH_TO_TALK, EmotionType.FEAR_OF_CONFLICT,
        EmotionType.RESERVE, EmotionType.INSECURITY,
    )
    private val LIGHT_MOODS = setOf(DayMood.CHEERFUL, DayMood.PLAYFUL)

    /**
     * [mood]: Tagesstimmung, null wenn der Schalter „Tagesstimmung“ der Figur aus ist.
     * [emotions]: aktive Gefühle, stärkste zuerst (aus [EmotionRules.active]); höchstens drei werden genannt.
     * Leer, wenn es nichts zu sagen gibt.
     */
    fun compose(mood: MoodState?, emotions: List<EmotionalState>): List<String> {
        val types = emotions.map { it.type }.distinct().toMutableList()
        var m = mood?.mood
        if (m == DayMood.HURT) {
            if (EmotionType.HURT !in types) types.add(0, EmotionType.HURT)
            m = mood?.base?.takeIf { it != DayMood.HURT && it != DayMood.CALM }
        }
        val shown = types.take(3)
        val labels = shown.joinToString(", ") { it.label }
        val heavy = shown.any { it in HEAVY }
        val mixed = if (shown.size > 1) "Sie dürfen gemischt sein. " else ""
        val line = when {
            m == null && shown.isEmpty() -> return emptyList()
            m == null -> "$PREFIX $labels. ${mixed}Du musst nicht alles aussprechen."
            shown.isEmpty() -> "$PREFIX ${m.label}. ${m.promptHint}"
            heavy && m in LIGHT_MOODS ->
                "$PREFIX Eigentlich bist du heute ${m.label}, aber gerade überwiegt: $labels. ${mixed}Du musst nicht alles aussprechen."
            else -> "$PREFIX ${m.label}, dazu $labels. ${m.promptHint} ${mixed}Du musst nicht alles aussprechen."
        }
        return listOf(if (mood != null) "$line $COMFORT_FIRST" else line)
    }

    /**
     * Für den Chat, wenn die Tagesstimmung erst nach dem Beziehungskontext feststeht: ersetzt die Gefühlszeile in
     * [lines] (aus [RelationshipContext.lines]) durch die verschmolzene Zeile, an derselben Stelle. Fehlt sie, kommt
     * die neue Zeile hinter Beziehungsrahmen, Vorsicht und offenen Konflikt.
     */
    fun replaceIn(lines: List<String>, mood: MoodState?, model: RelationshipModel, now: Long): List<String> {
        val composed = compose(mood, EmotionRules.active(model.emotions, now, model.conflicts))
        val rest = lines.filterNot { it.startsWith(PREFIX) }
        val at = lines.indexOfFirst { it.startsWith(PREFIX) }.takeIf { it >= 0 }
            ?: (rest.indexOfLast { it.startsWith("Offen zwischen euch") || it.startsWith("Gerade bist du") }.takeIf { it >= 0 }?.plus(1) ?: minOf(2, rest.size))
        return rest.take(at) + composed + rest.drop(at)
    }
}
