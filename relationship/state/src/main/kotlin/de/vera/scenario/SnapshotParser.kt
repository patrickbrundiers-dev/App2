package de.vera.scenario

/**
 * Liest den Szenenstand, den das lokale Modell im Hintergrund schreibt (Konzept §4.2). Erwartet höchstens diese Zeilen:
 * `Ort: …`, `Situation: …`, `Phase: …`, `Offen: a; b`, bis zu zwei `Ereignis: …`. Alles andere wird ignoriert.
 * Streng: ohne Ort und ohne Situation gibt es keinen Stand; bei einem Alters- oder Familientreffer wird alles verworfen
 * (der alte Stand bleibt). Gedanken `((…))` und Handlungsmarken werden vorher entfernt, Gedanken sind nie Fakten (1.1).
 */
object SnapshotParser {
    const val MAX_EVENTS = 2
    const val MAX_EVENT = 200

    data class Parsed(val snapshot: ScenarioSnapshot, val events: List<String>)

    /** Auftrag an das Modell. Bewusst kurz, damit auch ein kleines Modell das Format hält. */
    const val INSTRUCTION =
        "Halte den Stand eurer erfundenen gemeinsamen Szene fest. Schreib genau diese Zeilen und sonst nichts:\n" +
            "Ort: (wo ihr gerade seid)\nSituation: (was gerade passiert, ein Satz)\nPhase: (Anfang, Mittendrin oder Abschluss)\n" +
            "Offen: (offene Punkte, mit Semikolon getrennt, oder leer)\nEreignis: (höchstens zwei wichtige neue Ereignisse, je eine Zeile)\n" +
            "Nur was in der Szene wirklich vorkam. Nichts erfinden, keine Gedanken, keine Körperbeschreibungen, keine Markierungen."

    fun parse(raw: String, allowedPhases: List<ScenarioPhase> = ScenarioPhase.entries): Parsed? {
        val cleaned = raw.replace(Regex("""\(\([^)]*\)\)"""), " ").replace(Regex("""\[\[[^\]]*]]"""), " ")
        var location = ""
        var situation = ""
        var phase: ScenarioPhase? = null
        var open = emptyList<String>()
        val events = mutableListOf<String>()
        for (line in cleaned.lines()) {
            val t = line.trim().trimStart('-', '•', '*', ' ').replace("**", "")
            val idx = t.indexOf(':')
            if (idx <= 0) continue
            val key = t.substring(0, idx).trim().lowercase()
            val value = t.substring(idx + 1).trim().trim('"', '„', '“').trim()
            when (key) {
                "ort" -> location = cut(value, ScenarioSnapshot.MAX_LOCATION)
                "situation" -> situation = cut(value, ScenarioSnapshot.MAX_SITUATION)
                "phase" -> phase = ScenarioPhase.parse(value)?.takeIf { it in allowedPhases }
                "offen" -> open = value.split(';').map { cut(it.trim(), ScenarioSnapshot.MAX_OPEN_POINT) }
                    .filter { it.isNotBlank() && it.lowercase() !in EMPTY }.take(ScenarioSnapshot.MAX_OPEN_POINTS)
                "ereignis" -> if (events.size < MAX_EVENTS && value.isNotBlank() && value.lowercase() !in EMPTY) events += cut(value, MAX_EVENT)
            }
        }
        if (location.lowercase() in EMPTY) location = ""
        if (situation.lowercase() in EMPTY) situation = ""
        if (location.isBlank() && situation.isBlank()) return null
        val all = listOf(location, situation) + open + events
        if (ScenarioGuards.blocksNearness(all)) return null
        return Parsed(ScenarioSnapshot(location, situation, phase, open), events)
    }

    private val EMPTY = setOf("", "-", "leer", "keine", "keiner", "nichts", "(leer)", "—")

    /** Kürzt an einer Wortgrenze. */
    internal fun cut(s: String, max: Int): String {
        val t = s.replace(Regex("\\s+"), " ").trim()
        if (t.length <= max) return t
        val head = t.take(max - 1)
        val sp = head.lastIndexOf(' ')
        return (if (sp > max / 2) head.take(sp) else head).trimEnd(',', ';', ' ') + "…"
    }
}
