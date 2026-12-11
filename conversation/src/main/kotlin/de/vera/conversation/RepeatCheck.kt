package de.vera.conversation

/**
 * Conversation Integrity P2 (Befund K3, Lena-Fall 2026-12-10): erkennt nach einer Antwort, ob sie (fast) wörtlich schon
 * einmal da war. Dann erzeugt der Chat sie einmal neu. Kurze Antworten („Super, danke!“) dürfen sich wiederholen.
 *
 * Maß: Anteil der Dreiwortfolgen der neuen Antwort, die schon in einer früheren Antwort stehen (0 bis 1).
 */
object RepeatCheck {
    /** Ab hier gilt eine Antwort als Wiederholung (Auftrag: „≥ 80 % gleich“). */
    const val THRESHOLD = 0.8
    /** Kürzere Antworten werden nie als Wiederholung gewertet. */
    const val MIN_WORDS = 8

    /** Zusatz für den zweiten Versuch (Zugkontext, nicht Systemprompt). */
    const val HINT = "Deine letzte Antwort war fast gleich wie eine frühere. Antworte jetzt neu und nur auf die letzte Nachricht deines Gegenübers, mit anderen Worten."

    private fun words(text: String): List<String> =
        text.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }

    private fun shingles(w: List<String>): Set<String> = w.windowed(3).map { it.joinToString(" ") }.toSet()

    /** Höchste Ähnlichkeit der Antwort zu einer der früheren Antworten. 0, wenn die Antwort zu kurz ist. */
    fun similarity(answer: String, earlier: List<String>): Double {
        val w = words(answer)
        if (w.size < MIN_WORDS) return 0.0
        val mine = shingles(w)
        if (mine.isEmpty()) return 0.0
        return earlier.maxOfOrNull { e -> mine.count { it in shingles(words(e)) }.toDouble() / mine.size } ?: 0.0
    }

    fun isRepeat(answer: String, earlier: List<String>): Boolean = similarity(answer, earlier) >= THRESHOLD

    // ---- Anschlussfragen R2 (Mara-Fall „ja und du“): Antwort beginnt mit der letzten Antwort und hängt nur etwas an. ----

    /** Kürzere letzte Antworten werden für die Anfangs-Prüfung nicht betrachtet. */
    const val PREFIX_MIN_WORDS = 5
    /** So viele Wörter muss der Rest nach dem Abschneiden mindestens haben, sonst wird neu erzeugt. */
    const val REST_MIN_WORDS = 3

    /** Ergebnis der Anfangs-Prüfung: [rest] ist die Antwort ohne die Wiederholung, oder null, wenn nichts Eigenes bleibt. */
    data class Prefix(val rest: String?)

    private val SENTENCE = Regex("""[^.!?…\n]+(?:[.!?…]+|\n|$)""")

    private val REPEAT_ASKED = Regex(
        listOf("""\bwiederhol""", """\bnoch ?mal (?:sagen|schreiben)\b""", """\bsag (?:das|es) noch ?mal\b""", """\bwas hast du (?:gerade |eben )?(?:gesagt|geschrieben)\b""")
            .joinToString("|") { "(?:$it)" },
        RegexOption.IGNORE_CASE,
    )

    /** Hat dein Gegenüber ausdrücklich um eine Wiederholung gebeten? Dann ist sie gewollt. */
    fun repetitionAsked(userText: String): Boolean = REPEAT_ASKED.containsMatchIn(userText)

    /**
     * Beginnt [answer] mit (fast) der ganzen [last] Antwort? Gesucht wird der kürzeste Satzanfang, der mindestens [THRESHOLD]
     * der Dreiwortfolgen von [last] enthält und selbst zu mindestens [THRESHOLD] aus ihnen besteht. Null, wenn nicht.
     */
    fun repeatedPrefix(answer: String, last: String?): Prefix? {
        val lw = words(last ?: return null)
        if (lw.size < PREFIX_MIN_WORDS) return null
        val ls = shingles(lw)
        var end = 0
        for (m in SENTENCE.findAll(answer)) {
            end = m.range.last + 1
            val pw = words(answer.substring(0, end))
            if (pw.size < 3) continue
            val ps = shingles(pw)
            val coverage = ls.count { it in ps }.toDouble() / ls.size
            val purity = ps.count { it in ls }.toDouble() / ps.size
            if (coverage >= THRESHOLD && purity >= THRESHOLD) {
                val rest = answer.substring(end).trimStart { !it.isLetterOrDigit() && it !in "*(„\"" }.trim()
                return Prefix(rest.takeIf { words(it).size >= REST_MIN_WORDS })
            }
            if (purity < THRESHOLD) return null
        }
        return null
    }
}
