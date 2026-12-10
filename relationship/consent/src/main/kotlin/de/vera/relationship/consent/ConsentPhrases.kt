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

    /** Nähe beginnen, ohne dass die Figur gefragt hat: nur diese engen, eindeutigen Wendungen (Tempo-Auftrag §3.2). */
    private val START_PHRASES = listOf("mehr nähe", "komm näher", "komm her zu mir", "küss mich", "lass uns näher kommen", "ich will dir näher sein", "ich möchte dir näher sein")

    /** In einer laufenden Szene: eine Stufe mehr. Zusätzlich zu [START_PHRASES]. */
    private val MORE_PHRASES = listOf("noch mehr", "ich will mehr", "ich möchte mehr", "mehr davon", "lass uns weitergehen", "lass uns weiter gehen", "geh weiter", "mach weiter")

    private fun clearWish(text: String, phrases: List<String>): Boolean {
        val n = TextMatch.normalize(text)
        if (n.isEmpty() || n.length > 160 || n.split(' ').size > 25) return false
        if (NO_WORDS.any { TextMatch.containsTerm(n, it) }) return false
        return phrases.any { TextMatch.containsTerm(n, it) }
    }

    /** Eindeutiger eigener Wunsch nach Nähe (startet wie der Tipp „Mehr Nähe“, mit allen Prüfungen). */
    fun wantsToStart(text: String): Boolean = clearWish(text, START_PHRASES)

    /** Eindeutiger eigener Wunsch nach „mehr“ in einer laufenden Szene. Zögern, Nein oder Stopp zählen nie. */
    fun wantsMore(text: String): Boolean = clearWish(text, START_PHRASES + MORE_PHRASES)
}

/**
 * Intimes Erleben L7: „heute bitte kein …“, „diesmal nicht …“ in einer laufenden Szene. Liefert das ausgeschlossene
 * Thema (höchstens 3 Wörter) oder null. Gilt nur für diese Szene; dauerhaft wird es nur über die Grenzen-Seite.
 */
object SceneLimitPhrase {
    private val RX = Regex(
        "\\b(?:heute|diesmal|dieses mal|jetzt|gerade)\\s+(?:bitte\\s+)?(?:lieber\\s+)?(?:kein|keine|keinen|nichts mit)\\s+([\\p{L}-]+(?:\\s+[\\p{L}-]+){0,2})",
        RegexOption.IGNORE_CASE,
    )
    private val TAIL_STOP = setOf("bitte", "okay", "ok", "ja", "mehr", "heute", "jetzt")

    fun of(text: String): String? {
        val m = RX.find(text) ?: return null
        val words = m.groupValues[1].split(Regex("\\s+")).takeWhile { it.lowercase() !in TAIL_STOP }
        return words.joinToString(" ").takeIf { it.length >= 3 }
    }
}

/**
 * Tempo-Profil je Figur (Tempo-Auftrag §3.1), gespeichert in [AdultSceneStyle.pace]. Nur eine Vorliebe für den Ablauf:
 * Es ist nie Zustimmung, hebt keine Grenze an und ändert keine Sperre.
 */
enum class Tempo(val label: String, val about: String) {
    SLOW("Langsam", "Mehr Gespräch und Spannung, Nähe nur über den Knopf oder dein Ja."),
    BALANCED("Ausgewogen", "Natürlicher Wechsel. Dein klarer Wunsch zählt, die Figur fragt nicht doppelt."),
    DIRECT("Direkt", "Wenig Vorlauf: Nähe beginnt gleich sinnlich (wenn die Grenze das erlaubt), dein klarer Wunsch zählt sofort, die Figur darf von Anfang an selbst fragen.");

    /** Wert für [AdultSceneStyle.pace]. */
    val pace: String? get() = when (this) { SLOW -> "langsam"; BALANCED -> null; DIRECT -> "zuegig" }

    /** Zählt ein eigener Wunsch im Text (Start oder +1)? Bei „Langsam“ nur Knopf und Ja auf eine Frage. */
    val userWishCounts: Boolean get() = this != SLOW

    companion object {
        fun of(style: AdultSceneStyle?): Tempo = when (style?.pace) { "langsam" -> SLOW; "zuegig" -> DIRECT; else -> BALANCED }
    }
}
