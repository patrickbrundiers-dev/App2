package de.vera.relationship.consent

/** Einfache, deterministische Textnormalisierung für Wortprüfungen (klein, ß→ss, Umlaute gefaltet). */
internal object TextMatch {
    fun normalize(text: String): String = text.lowercase()
        .replace("ß", "ss").replace("ä", "ae").replace("ö", "oe").replace("ü", "ue")
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

    /** Steht [term] (ein oder mehrere Wörter) als ganze Wortfolge in [normalizedText]? */
    fun containsTerm(normalizedText: String, term: String): Boolean {
        val t = normalize(term)
        if (t.isEmpty()) return false
        return " $normalizedText ".contains(" $t ")
    }

    /** Wie [containsTerm], aber der letzte Begriff darf weitergehen (Wortstamm, z. B. „schüler“ → „schülerin“). */
    fun containsStem(normalizedText: String, stem: String): Boolean {
        val t = normalize(stem)
        if (t.isEmpty()) return false
        return " $normalizedText".contains(" $t")
    }

    fun splitTerms(csv: String): List<String> = csv.split(',', ';', '\n').map { it.trim() }.filter { it.isNotEmpty() }
}
