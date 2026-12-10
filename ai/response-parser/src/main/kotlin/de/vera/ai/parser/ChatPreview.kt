package de.vera.ai.parser

/**
 * Vorschauzeile der Chatübersicht (docs/NAVIGATION_2_PHASE_A_B.md §4): echte letzte Nachricht, ohne *Handlung*
 * und ((Gedanken)), Zeilenumbrüche zu Leerzeichen, gekürzt. Intime Nachrichten bleiben verdeckt, solange der
 * 18+-Bereich gesperrt ist.
 */
object ChatPreview {
    const val MAX_LENGTH = 140
    const val PRIVATE = "🔒 Privater Moment"
    const val EMPTY = "Noch keine Nachrichten"

    /**
     * @param fromUser letzte Nachricht stammt vom Nutzer (bekommt „Du: “)
     * @param intimate Nachricht entstand in einer Nähe-Stufe über „normal“
     * @param unlocked 18+-Bereich ist gerade entsperrt
     */
    fun of(text: String?, fromUser: Boolean, intimate: Boolean, unlocked: Boolean): String {
        if (text == null) return EMPTY
        if (intimate && !unlocked) return PRIVATE
        val body = if (fromUser) text else RoleplaySegmenter.speechOnly(text).ifBlank { actionsOnly(text) }
        val flat = body.replace(Regex("\\s+"), " ").trim()
        if (flat.isEmpty()) return EMPTY
        val clipped = if (flat.length <= MAX_LENGTH) flat else flat.take(MAX_LENGTH - 1).trimEnd() + "…"
        return if (fromUser) "Du: $clipped" else clipped
    }

    /** Antwort nur aus Handlung: dann die Handlung kursiv-frei zeigen statt einer leeren Zeile. */
    private fun actionsOnly(text: String): String =
        RoleplaySegmenter.segment(text).filter { it.kind == RoleplaySegmenter.Segment.Kind.ACTION }.joinToString(" ") { it.text }
}
