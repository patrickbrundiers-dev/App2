package de.vera.conversation

import de.vera.relationship.consent.RepeatGuard

/**
 * Natürlichere Sprache (Chatverlauf 2.0 Phase C, ADR-048). Schaut auf die letzten eigenen Antworten der Figur und gibt
 * für die nächste Antwort höchstens wenige, kurze Hinweise in den Zugkontext:
 * - nicht schon wieder mit einer Frage enden,
 * - nicht schon wieder gleich anfangen,
 * - Bestätigungsfloskeln nicht ständig wiederholen,
 * - Länge passend zur Nachricht,
 * - wiederholte Wortgruppen (bisher `RepeatGuard`, unverändert eingebunden).
 *
 * Die App ändert nie Wörter in einer Antwort und ersetzt nichts zufällig; sie gibt nur Hinweise (Auftrag §3.3).
 */
object StyleController {

    /** Fragen-Einstellung der Figur („sprache.fragen“): wenige, normal, viele. */
    enum class Questions { FEW, NORMAL, MANY;
        companion object {
            fun of(v: String?) = when (v) { "wenige" -> FEW; "viele" -> MANY; else -> NORMAL }
        }
    }

    data class Input(
        /** Letzte eigene Antworten der Figur, älteste zuerst (nur aus demselben Bereich: normal oder dieselbe Szene). */
        val answers: List<String>,
        val userText: String,
        val intent: DialogueStateTracker.Intent? = null,
        val questions: Questions = Questions.NORMAL,
        /** Figur hat eine feste Längeneinstellung: dann keinen Längenhinweis geben. */
        val fixedLength: Boolean = false,
        val serious: Boolean = false,
    )

    /** Bestätigungs- und Mitgefühlsfloskeln, die schnell maschinenhaft wirken, wenn sie sich häufen. */
    val STOCK_PHRASES: List<Pair<String, Regex>> = listOf(
        "das klingt …" to Regex("""\b(?:oh,? )?das klingt (?:ja |echt |wirklich |total |so |sehr )?\p{L}+""", RegexOption.IGNORE_CASE),
        "das verstehe ich" to Regex("""\bdas (?:verstehe|versteh) ich (?:gut|total|voll|so gut)?""", RegexOption.IGNORE_CASE),
        "wie schön, dass" to Regex("""\bwie schön,? dass\b""", RegexOption.IGNORE_CASE),
        "das freut mich" to Regex("""\bdas freut mich\b""", RegexOption.IGNORE_CASE),
        "erzähl mal" to Regex("""\berzähl (?:mal|mir|doch)\b""", RegexOption.IGNORE_CASE),
        "magst du erzählen" to Regex("""\b(?:magst|willst|möchtest) du (?:mir )?(?:mehr )?(?:davon )?erzählen\b""", RegexOption.IGNORE_CASE),
        "ich bin für dich da" to Regex("""\bich bin (?:immer )?(?:für dich )?da\b""", RegexOption.IGNORE_CASE),
    )

    private fun speech(text: String) = text.replace(Regex("""\(\(.*?\)\)|\*[^*]*\*"""), " ").replace(Regex("\\s+"), " ").trim()

    /** Endet die gesprochene Antwort mit einer Frage (auch mit Emojis dahinter)? */
    fun endsWithQuestion(text: String): Boolean = QUESTION_END.containsMatchIn(speech(text))

    private val QUESTION_END = Regex("""\?[\s\p{So}\p{Sk}\x{200D}\x{FE0F}\x{1F3FB}-\x{1F3FF}]*$""")

    fun opener(text: String): String = speech(text).lowercase().split(Regex("[^\\p{L}\\p{N}']+")).filter { it.isNotBlank() }.take(2).joinToString(" ")

    fun words(text: String): Int = speech(text).split(Regex("\\s+")).count { it.any(Char::isLetterOrDigit) }

    /** Höchstens [MAX_LINES] Hinweise, wichtigste zuerst, plus der Hinweis des `RepeatGuard`. */
    fun lines(i: Input): List<String> {
        val recent = i.answers.filter { it.isNotBlank() }
        val out = mutableListOf<String>()
        // 1. Frage am Ende: Schwelle nach Einstellung der Figur.
        val window = recent.takeLast(4)
        val asked = window.count(::endsWithQuestion)
        val limit = when (i.questions) { Questions.FEW -> 1; Questions.NORMAL -> 2; Questions.MANY -> 3 }
        if (window.size >= 2 && asked >= limit && endsWithQuestion(window.last())) {
            out += "Beende diese Antwort ohne Frage: reagier, erzähl etwas oder sag einfach, was du denkst."
        }
        // 2. Gleicher Anfang.
        val openers = recent.takeLast(5).map(::opener).filter { it.isNotEmpty() }
        openers.groupingBy { it }.eachCount().filter { it.value >= 2 }.maxByOrNull { it.value }?.let { (o, _) ->
            out += "Fang nicht wieder mit „${o.replaceFirstChar { it.uppercase() }}“ an."
        }
        // 3. Floskeln, die in mehreren der letzten Antworten stehen.
        val last6 = recent.takeLast(6)
        STOCK_PHRASES.map { (label, rx) -> label to last6.count { rx.containsMatchIn(it) } }.filter { it.second >= 2 }
            .maxByOrNull { it.second }?.let { (label, _) -> out += "Lass Wendungen wie „$label“ diesmal weg." }
        // 4. Länge: kurze Nachricht = kurze Antwort; nur ohne feste Einstellung der Figur.
        if (!i.fixedLength) lengthLine(i)?.let { out += it }
        // Wiederholte Wortgruppen (Erwachsenenmodus 2.0 M7) kommen wie bisher immer dazu.
        return out.take(MAX_LINES) + listOfNotNull(RepeatGuard.line(recent.takeLast(RepeatGuard.WINDOW)))
    }

    private fun lengthLine(i: Input): String? {
        val n = words(i.userText)
        return when {
            i.serious -> null
            i.intent == DialogueStateTracker.Intent.FAREWELL -> "Kurz verabschieden, ein bis zwei Sätze."
            n <= 4 && i.intent != DialogueStateTracker.Intent.ASK && i.intent != DialogueStateTracker.Intent.CONTINUE ->
                "Die Nachricht ist kurz: Antworte kurz, ein bis zwei Sätze reichen."
            else -> null
        }
    }

    const val MAX_LINES = 3
    const val WINDOW = 10
}
