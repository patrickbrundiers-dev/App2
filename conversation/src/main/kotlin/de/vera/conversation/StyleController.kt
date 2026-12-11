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
        /** Rollenspiel oder Treffen: erzählerisch, dort keine Situationszeile (Natural Chat N1). */
        val story: Boolean = false,
        /** Kontextlogik K3/K5: deine Nachrichten des laufenden Abschnitts, älteste zuerst, die aktuelle zuletzt. Leer = aus. */
        val userTexts: List<String> = emptyList(),
        val now: Long = 0,
        val zone: java.time.ZoneId = java.time.ZoneId.systemDefault(),
        /** Messenger-Chatgefühl (ADR-056): Antwort als mehrere Blasen (nur Handy-Chat). */
        val messenger: Boolean = false,
    )

    /** Bestätigungs- und Mitgefühlsfloskeln, die schnell maschinenhaft wirken, wenn sie sich häufen. */
    val STOCK_PHRASES: List<Pair<String, Regex>> = listOf(
        "das klingt …" to Regex("""\b(?:oh,? )?das klingt (?:ja |echt |wirklich |total |so |sehr )?\p{L}+""", RegexOption.IGNORE_CASE),
        "das verstehe ich" to Regex("""\bdas (?:verstehe|versteh) ich (?:gut|total|voll|so gut)?""", RegexOption.IGNORE_CASE),
        "wie schön, dass" to Regex("""\bwie schön,? dass\b""", RegexOption.IGNORE_CASE),
        "das freut mich" to Regex("""\bdas freut mich\b""", RegexOption.IGNORE_CASE),
        "erzähl mal" to Regex("""\berzähl (?:mal|mir|doch)\b""", RegexOption.IGNORE_CASE),
        "magst du erzählen" to Regex("""\b(?:magst|willst|möchtest) du (?:mir )?(?:mehr )?(?:davon )?erzählen\b""", RegexOption.IGNORE_CASE),
        // Natural Chat (Akkuschrauber-Fall): überschwängliche Kurzreaktionen.
        "oh, echt?" to Regex("""\boh,? (?:echt|wirklich)\?""", RegexOption.IGNORE_CASE),
        "mega lieb" to Regex("""\b(?:mega|voll|total|so|super|echt) lieb(?: von dir)?\b""", RegexOption.IGNORE_CASE),
        "wie süß" to Regex("""\bwie (?:süß|cool|toll|schön)(?: von dir)?!""", RegexOption.IGNORE_CASE),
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
        // 0. Natural Chat (N1): Art des Moments, Länge und Ton; steht vorn, weil sie am meisten bewirkt.
        if (!i.story) SituationLens.read(SituationLens.Input(i.userText, recent.lastOrNull(), i.intent, i.serious, i.fixedLength, messenger = i.messenger)).line?.let { out += it }
        // 0b. Kontextlogik K5/K3: erst der Hinweis nach einer doppelten Rückfrage, dann was schon gesagt ist (je höchstens eine Zeile).
        if (!i.story && i.userTexts.isNotEmpty()) {
            val before = i.userTexts.dropLast(1)
            val beforeFacts = KnownFacts.facts(before, i.now, i.zone)
            recent.lastOrNull()?.let { last ->
                // K7 vor K5: eine falsch wiedergegebene Uhrzeit ist schlimmer als eine doppelte Rückfrage.
                KnownFacts.misstatedTime(last, beforeFacts)?.let { said -> out += KnownFacts.misstatedHint(said, beforeFacts.first { it.slot == KnownFacts.Slot.TIME }) }
                    ?: KnownFacts.reasked(last, beforeFacts)?.let { out += KnownFacts.reaskHint(it) }
            }
            KnownFacts.line(i.userTexts, i.now, i.zone)?.let { out += it }
        }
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
        // Wiederholte Wortgruppen (Erwachsenenmodus 2.0 M7) kommen wie bisher immer dazu.
        return out.take(MAX_LINES) + listOfNotNull(RepeatGuard.line(recent.takeLast(RepeatGuard.WINDOW)))
    }

    /**
     * Intimes Erleben L6: In einer laufenden Szene nur die Länge mischen (keine Fragenquote, keine Floskelregeln),
     * ausgehend von der Szenenlänge der Figur („kurz“, „mittel“, „lang“, null = mittel). Höchstens ein Hinweis.
     * Der Hinweis nennt nur die Länge, nie einen Inhalt.
     */
    fun sceneLengthLine(answers: List<String>, sceneLength: String?): String? {
        val counts = answers.filter { it.isNotBlank() }.takeLast(3).map(::words)
        if (counts.isEmpty()) return null
        val target = SCENE_TARGET[sceneLength] ?: SCENE_TARGET.getValue("mittel")
        if (counts.last() > target * 8 / 5) return "Halte diese Antwort kürzer als die letzte, etwa ${target} Wörter."
        if (counts.size < 3) return null
        val min = counts.min(); val max = counts.max()
        if (max - min > max / 4) return null
        return if (min >= target) "Die letzten Antworten waren gleich lang: Diese darf deutlich kürzer sein, ein paar Sätze."
        else if (sceneLength != "kurz") "Die letzten Antworten waren gleich lang: Diese darf etwas ausführlicher sein."
        else null
    }

    /** Ungefähre Wortzahl je Szenenlänge. */
    val SCENE_TARGET = mapOf("kurz" to 40, "mittel" to 90, "lang" to 160)

    const val MAX_LINES = 3
    const val WINDOW = 10
}
