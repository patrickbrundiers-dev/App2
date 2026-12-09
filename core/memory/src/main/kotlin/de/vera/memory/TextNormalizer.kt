package de.vera.memory

/** Normalisierung für Suche und Dubletten. Umlaute faltet FTS selbst, ß nicht (Spike ADR-028). */
object TextNormalizer {
    private val NON_WORD = Regex("[^\\p{L}\\p{N}]+")

    /** Kleinbuchstaben, ß→ss, Satzzeichen zu Leerzeichen. */
    fun searchText(text: String): String =
        text.lowercase().replace("ß", "ss").replace(NON_WORD, " ").trim().replace(Regex(" +"), " ")

    /** Wie [searchText], zusätzlich Umlaute ausgeschrieben gefaltet; für Schlüssel und Vergleiche. */
    fun key(text: String): String = searchText(text)
        .replace("ä", "a").replace("ö", "o").replace("ü", "u")
        .replace('é', 'e').replace('è', 'e').replace('à', 'a')

    private val STOPWORDS = setOf(
        "der", "die", "das", "den", "dem", "des", "ein", "eine", "einer", "einen", "einem", "und", "oder", "aber",
        "ich", "du", "er", "sie", "es", "wir", "ihr", "mich", "dich", "mir", "dir", "uns", "euch", "mein", "meine",
        "dein", "deine", "ist", "bin", "bist", "sind", "war", "hast", "habe", "hat", "haben", "wie", "was", "wer",
        "wo", "wann", "warum", "nicht", "noch", "schon", "auch", "nur", "mal", "ja", "nein", "doch", "so", "zu",
        "mit", "von", "für", "fur", "auf", "in", "im", "an", "am", "bei", "nach", "aus", "um", "denn", "dann", "kann",
        "kannst", "weisst", "weißt", "heute", "gerade", "sehr", "gut", "hallo", "hi", "hey", "na", "okay", "ok",
        "eigentlich", "wirklich", "etwas", "was", "dass", "wenn", "als", "über", "uber", "vom", "zum", "zur",
    )

    /** Suchbegriffe aus einer Nachricht: ohne Füllwörter, mindestens 3 Zeichen, höchstens 8. */
    fun terms(text: String): List<String> =
        searchText(text).split(' ').filter { it.length >= 3 && it !in STOPWORDS }.map(::stem).distinct().take(8)

    private val ENDINGS = listOf("ern", "en", "er", "es", "st", "e", "s", "n", "t")

    /**
     * Sehr leichte Stammbildung für die Präfixsuche: „heiße“ → „heiss“ trifft auch „heißt“.
     * Nur bei längeren Wörtern und nie kürzer als 4 Zeichen, damit die Suche nicht beliebig wird.
     */
    internal fun stem(word: String): String {
        if (word.length < 5) return word
        val e = ENDINGS.firstOrNull { word.endsWith(it) && word.length - it.length >= 4 } ?: return word
        return word.dropLast(e.length)
    }

    /**
     * FTS5-Abfrage als ODER-Präfixsuche. Begriffe werden in Anführungszeichen gesetzt, damit Eingaben
     * wie AND, NOT oder Sonderzeichen nie als FTS-Syntax wirken.
     */
    fun ftsQuery(terms: List<String>): String? =
        terms.filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }
            ?.joinToString(" OR ") { "\"" + it.replace("\"", "") + "\"*" }
}
