package de.vera.relationship.domain

/**
 * Natürliche Eigeninitiative (Auftrag §11, Test G): Wann greift die Figur ein offenes Thema von sich aus auf?
 * Höchstens eines pro Antwort und nur, wenn es passt:
 * - beim ersten Gespräch eines neuen Tages (das Versprechen ist mindestens einen Tag alt), oder
 * - wenn die Nachricht das Thema selbst berührt (gemeinsame Wörter).
 * Sonst nicht. So fragt sie nach, ohne in jeder Antwort daran zu erinnern.
 */
object InitiativePlanner {
    private const val DAY = 24 * 60 * 60 * 1000L
    private val STOP = setOf(
        "ich", "du", "dir", "dich", "mir", "mich", "und", "oder", "aber", "dass", "das", "die", "der", "den", "dem", "ein", "eine",
        "einen", "morgen", "heute", "später", "verspreche", "versprochen", "erzähle", "erzähl", "mehr", "noch", "auch", "mit",
        "von", "über", "wie", "was", "ist", "bin", "hab", "habe", "mal", "nicht", "sich", "wir", "uns",
    )

    fun pick(threads: List<OpenThread>, userText: String, gapDays: Long, now: Long): OpenThread? {
        val open = threads.filter { it.isOpen }
        if (open.isEmpty()) return null
        val words = words(userText)
        open.lastOrNull { t -> words(t.description).any { it in words } }?.let { return it }
        if (gapDays >= 1) return open.firstOrNull { now - it.openedAt >= DAY / 2 }
        return null
    }

    private fun words(s: String): Set<String> =
        s.lowercase().split(Regex("[^\\p{L}]+")).filter { it.length >= 4 && it !in STOP }.toSet()
}
