package de.vera.relationship.consent

/**
 * Unsichtbare Markierungen am Ende einer Modellantwort (Phase B §1.3, §6): `[[stufe:sinnlich]]`, `[[vorschlag:szene]]`.
 * Sie werden vor der Anzeige entfernt. Eine Markierung kann nie eine Freigabe erzeugen; sie wird nur innerhalb eines
 * Szenenrahmens und höchstens bis zur Obergrenze übernommen ([ConsentMachine.onModelLevel]).
 */
object ModelMarkers {

    data class Parsed(val text: String, val level: IntimacyMode?, val suggestsScene: Boolean, val suggestsRomance: Boolean)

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
        val text = raw.replace(MARKER, "").replace(Regex("\\[\\[[^\\]]*$"), "").trimEnd()
        return Parsed(text, level, scene, romance)
    }
}
