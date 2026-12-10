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
}
