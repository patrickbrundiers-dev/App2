package de.vera.memory

/**
 * Zusätzliche Suchwörter je Fakt-Art (WP1 G1, `docs/WP1_GEDAECHTNIS_2_KONZEPT.md`).
 *
 * Die Volltextsuche findet einen Fakt nur, wenn die Frage dasselbe Wort enthält. „Was arbeite ich?“ traf
 * „Beruf: Elektriker“ nicht. Deshalb bekommt jeder Fakt feste Suchwörter in `search_text` (nie im angezeigten Text):
 * nach seinem Schlüssel (`user.beruf`, `user.liebling.essen` …) und nach einer kleinen Wortliste für häufige
 * Bereiche (Musik, Essen, Sport, Filme). Deterministisch, offline, ohne Modell.
 */
object SearchTerms {

    private val BY_KEY = linkedMapOf(
        "user.name" to "name heisse heisst nennen",
        "user.wohnort" to "wohnort wohne wohnen lebe leben stadt zuhause",
        "user.beruf" to "beruf arbeit arbeite arbeiten job mache",
        "user.alter" to "alter alt jahre geburtstag",
        "user.haustier." to "haustier tier",
        "user.liebling." to "liebsten lieblings gern mag",
        "user.mag_nicht." to "mag nicht abneigung",
        "user.mag." to "mag gern",
    )

    private val LIEBLING = mapOf(
        "essen" to "esse essen gericht", "gericht" to "esse essen gericht", "speise" to "esse essen",
        "getrank" to "trinke trinken", "farbe" to "farbe", "film" to "film filme schaue", "serie" to "serie serien schaue",
        "buch" to "buch bucher lese lesen", "band" to "musik hore horen", "lied" to "musik lied hore horen",
        "song" to "musik lied hore horen", "musik" to "musik hore horen", "sport" to "sport", "tier" to "tier",
        "spiel" to "spiel spiele spiele", "stadt" to "stadt ort", "land" to "land reise",
    )

    private val DOMAINS: List<Pair<Set<String>, String>> = listOf(
        setOf(
            "jazz", "rock", "pop", "klassik", "klassische", "techno", "rap", "hiphop", "hip", "metal", "schlager", "blues",
            "soul", "punk", "reggae", "elektro", "house", "indie", "musik", "konzert", "konzerte", "oper", "gitarre", "klavier",
        ) to "musik hore horen",
        setOf(
            "pizza", "pasta", "nudeln", "sushi", "burger", "schokolade", "eis", "kuchen", "salat", "suppe", "curry", "steak",
            "spatzle", "kasespatzle", "lasagne", "doner", "pommes", "tacos", "kaffee", "tee", "wein", "bier", "kochen", "backen",
        ) to "esse essen trinke",
        setOf(
            "fussball", "wandern", "joggen", "laufen", "schwimmen", "yoga", "tennis", "radfahren", "fahrrad", "klettern",
            "fitness", "tanzen", "handball", "basketball", "skifahren", "boxen", "sport",
        ) to "sport hobby freizeit",
        setOf("filme", "film", "serien", "serie", "kino", "netflix", "horrorfilme", "krimis", "anime") to "film filme serie schaue",
        setOf("lesen", "bucher", "buch", "romane", "fantasy", "krimi") to "buch lese lesen",
        setOf("zocken", "gaming", "videospiele", "spiele", "brettspiele") to "spiele spielen hobby",
    )

    /** Suchwörter für einen Fakt, als Zusatz zu `TextNormalizer.searchText(content)`. Leer, wenn nichts passt. */
    fun extra(key: String, content: String): String {
        if (!key.startsWith("user.")) return ""
        val out = LinkedHashSet<String>()
        BY_KEY.entries.firstOrNull { (prefix, _) -> key == prefix || key.startsWith(prefix) }?.let { out += it.value.split(' ') }
        if (key.startsWith("user.liebling.")) {
            val what = key.removePrefix("user.liebling.")
            out += what
            LIEBLING[what]?.let { out += it.split(' ') }
        }
        val words = TextNormalizer.key(content).split(' ').toSet()
        DOMAINS.forEach { (set, terms) -> if (words.any { it in set }) out += terms.split(' ') }
        val own = TextNormalizer.searchText(content).split(' ').toSet()
        return out.filter { it.isNotBlank() && it !in own }.joinToString(" ")
    }

    /** Vollständiger `search_text` eines Fakts. */
    fun searchText(key: String, content: String): String {
        val base = TextNormalizer.searchText(content)
        val extra = extra(key, content)
        return if (extra.isEmpty()) base else "$base $extra"
    }
}
