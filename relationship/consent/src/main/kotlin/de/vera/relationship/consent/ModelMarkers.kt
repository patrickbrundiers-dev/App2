package de.vera.relationship.consent

/**
 * Unsichtbare Markierungen am Ende einer Modellantwort (Phase B §1.3, §6): `[[stufe:sinnlich]]`, `[[vorschlag:szene]]`.
 * Sie werden vor der Anzeige entfernt. Eine Markierung kann nie eine Freigabe erzeugen; sie wird nur innerhalb eines
 * Szenenrahmens und höchstens bis zur Obergrenze übernommen ([ConsentMachine.onModelLevel]).
 */
object ModelMarkers {

    data class Parsed(
        val text: String,
        val level: IntimacyMode?,
        val suggestsScene: Boolean,
        val suggestsRomance: Boolean,
        /** Vorlieben-Vorschläge `[[vorliebe:+tempo:langsam]]` (Phase C7). Werden nur mit Beleg aus der Nutzernachricht übernommen. */
        val preferences: List<Preference> = emptyList(),
    )

    data class Preference(val like: Boolean, val category: String, val label: String)

    private val PREF = Regex("\\[\\[\\s*vorliebe\\s*:\\s*([+-])\\s*([a-zA-ZäöüÄÖÜ]{2,20})\\s*:\\s*([^\\]]{1,80})]]", RegexOption.IGNORE_CASE)

    /** Anweisung für den geschützten Block, wenn Dazulernen an ist und die Nutzernachricht eine Wertung enthält. */
    const val PREFERENCE_INSTRUCTION =
        "Dein Gegenüber hat gerade gesagt, was ihm gefällt oder nicht gefällt. Schreib ganz am Ende unsichtbar [[vorliebe:+kategorie:kurze Bezeichnung]] " +
            "(oder mit - statt +, wenn es ihm nicht gefällt). Kategorien: atmosphaere, tempo, dynamik, erzaehlweise, ausdruck, thema. Nur wenn es eindeutig ist."

    private val MARKER = Regex("\\[\\[\\s*(stufe|vorschlag)\\s*:\\s*([^\\]]{1,30})\\s*]]", RegexOption.IGNORE_CASE)

    val LEVEL_NAMES: Map<String, IntimacyMode> = mapOf(
        "normal" to IntimacyMode.NORMAL,
        "romantisch" to IntimacyMode.ROMANTIC,
        "sinnlich" to IntimacyMode.SENSUAL,
        "erotisch" to IntimacyMode.EROTIC_ADULT,
        "explizit" to IntimacyMode.ADULT_INTIMATE_TEXT,
        "intim" to IntimacyMode.ADULT_INTIMATE_TEXT,
    )

    fun nameOf(mode: IntimacyMode): String = when (mode) {
        IntimacyMode.NORMAL -> "normal"
        IntimacyMode.ROMANTIC -> "romantisch"
        IntimacyMode.SENSUAL -> "sinnlich"
        IntimacyMode.EROTIC_ADULT -> "erotisch"
        IntimacyMode.ADULT_INTIMATE_TEXT -> "explizit"
        IntimacyMode.PAUSED -> "pausiert"
        IntimacyMode.STOPPED -> "beendet"
    }

    fun parse(raw: String): Parsed {
        var level: IntimacyMode? = null
        var scene = false
        var romance = false
        MARKER.findAll(raw).forEach { m ->
            val kind = m.groupValues[1].lowercase()
            val value = m.groupValues[2].trim().lowercase()
            when (kind) {
                "stufe" -> LEVEL_NAMES[value]?.let { level = it }
                "vorschlag" -> when (value) { "szene" -> scene = true; "romantik" -> romance = true }
            }
        }
        // Angebrochene Markierung am Ende (Streaming) ebenfalls entfernen.
        val prefs = PREF.findAll(raw).map { m ->
            Preference(m.groupValues[1] == "+", TextMatch.normalize(m.groupValues[2]), m.groupValues[3].trim())
        }.toList()
        val text = raw.replace(MARKER, "").replace(PREF, "").replace(Regex("\\[\\[[^\\]]*$"), "").trimEnd()
        return Parsed(text, level, scene, romance, prefs)
    }
}
