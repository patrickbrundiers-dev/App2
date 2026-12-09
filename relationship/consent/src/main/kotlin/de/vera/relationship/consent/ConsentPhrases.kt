package de.vera.relationship.consent

/**
 * Zustimmung im Gespräch (Entscheidung Patrick 2026-12-09, „Ja im Gespräch“): Hat die Figur gerade Nähe vorgeschlagen,
 * startet ein klares Ja des Nutzers die Szene. Lieber zu streng: Jede Einschränkung oder Verneinung zählt nicht als Ja.
 * Das Modell kann nie selbst zustimmen; geprüft wird nur der Text des Nutzers.
 */
object ConsentPhrases {
    private val YES_START = setOf("ja", "jaa", "jaaa", "gern", "gerne", "okay", "ok", "klar", "sicher", "unbedingt", "auf jeden fall", "sehr gern", "sehr gerne", "ja bitte", "na klar", "jap", "jep", "yes")
    private val NO_WORDS = setOf("nicht", "nein", "kein", "keine", "aber", "lieber", "warte", "später", "spaeter", "noch nicht", "vielleicht", "erstmal", "erst mal", "stopp", "stop", "pause")

    fun isClearYes(text: String): Boolean {
        val n = TextMatch.normalize(text)
        if (n.isEmpty() || n.length > 160) return false
        val words = n.split(' ')
        val startsYes = YES_START.any { y -> val t = TextMatch.normalize(y); n == t || n.startsWith("$t ") }
        if (!startsYes) return false
        return NO_WORDS.none { TextMatch.containsTerm(n, it) } && words.size <= 25
    }
}
