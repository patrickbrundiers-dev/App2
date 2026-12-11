package de.vera.ai.parser

/**
 * Menschlicher Ton (Wunsch Patrick 2026-12-08): erkennt typische Maschinen- und Service-Floskeln und
 * entfernt, was sich sicher entfernen lässt (Markdown, Service-Schlusssätze). Inhalte werden nie umgeschrieben.
 * Der Prompt verhindert die meisten Floskeln; das hier ist das Netz darunter und die Messgröße im Benchmark.
 */
object HumanStyle {
    private val opt = setOf(RegexOption.IGNORE_CASE)

    /** Floskeln, die nach Maschine oder Kundenservice klingen (für Messung und Rückmeldung). */
    val MACHINE_PATTERNS: List<Pair<String, Regex>> = listOf(
        "als KI" to Regex("""\bals (?:eine )?(?:ki|künstliche intelligenz|sprachmodell|ki-modell|assistent(?:in)?)\b""", opt),
        "Programm/Modell" to Regex("""\bich bin (?:nur )?(?:ein|eine) (?:programm|sprachmodell|ki-modell|computerprogramm|chatbot)\b""", opt),
        "keine Gefühle" to Regex("""\bich (?:habe|hab) keine (?:echten |eigenen )?(?:gefühle|emotionen)\b""", opt),
        "Wie kann ich helfen" to Regex("""\bwie kann ich (?:dir|ihnen) (?:heute |sonst |noch |weiter )*(?:helfen|behilflich sein)""", opt),
        "Ich bin hier, um" to Regex("""\bich bin (?:immer )?(?:hier|da),? um (?:dir |ihnen )?(?:zu helfen|zuzuhören|dich zu unterstützen)""", opt),
        "tolle Frage" to Regex("""\b(?:das ist eine|was für eine) (?:tolle|gute|großartige|interessante|spannende) frage\b""", opt),
        "Ich hoffe, das hilft" to Regex("""\bich hoffe,? (?:das|dies|es) (?:hilft|hat (?:dir )?geholfen)""", opt),
        "Sonst noch etwas" to Regex("""\b(?:gibt es|hast du) (?:sonst |noch )+(?:etwas|was|fragen)""", opt),
        "Zögere nicht" to Regex("""\b(?:zögere|zögern sie) nicht""", opt),
        "Lass mich wissen" to Regex("""\blass (?:es )?mich wissen,? (?:ob|wenn|falls)""", opt),
        "Markdown" to Regex("""(?m)^\s*(?:#{1,6}\s|[-•]\s|\d+\.\s)|\*\*[^*]+\*\*"""),
    )

    fun findMachinePhrases(text: String): List<String> = MACHINE_PATTERNS.filter { it.second.containsMatchIn(text) }.map { it.first }

    private val CLOSING = Regex(
        """(?:^|(?<=[.!?…]))\s*[^.!?…]*(?:gibt es (?:sonst |noch )+(?:etwas|was)|wie kann ich (?:dir )?(?:sonst |noch |weiter )*helfen|ich hoffe,? (?:das|dies|es) hilft|zögere nicht|lass (?:es )?mich wissen,? (?:ob|wenn|falls))[^.!?…]*[.!?…]*\s*$""",
        opt,
    )

    /**
     * Entfernt Markdown-Fettschrift, Überschriften und Service-Schlusssätze. Sternchen für Handlungen
     * (*lächelt*) bleiben erhalten (ADR-023). Bleibt nichts übrig, wird der Text unverändert zurückgegeben.
     */
    fun polish(text: String): String {
        var t = text
        t = t.replace(Regex("""\*\*([^*]+)\*\*"""), "$1")
        t = t.replace(Regex("""(?m)^\s*#{1,6}\s+"""), "")
        t = limitEmojiRuns(t)
        repeat(2) {
            val m = CLOSING.find(t) ?: return@repeat
            val rest = t.substring(0, m.range.first).trimEnd()
            if (rest.length >= 2) t = rest
        }
        return t.trim().ifEmpty { text }
    }

    /** Ein Emoji samt Hautfarbe, Variationszeichen und Verbindungen (z. B. Familien- oder Berufs-Emojis). */
    internal const val EMOJI_UNIT =
        "[\\x{1F000}-\\x{1FAFF}\\x{2600}-\\x{27BF}](?:\\x{FE0F}|[\\x{1F3FB}-\\x{1F3FF}])*(?:\\x{200D}[\\x{1F000}-\\x{1FAFF}\\x{2600}-\\x{27BF}](?:\\x{FE0F}|[\\x{1F3FB}-\\x{1F3FF}])*)*"
    private val EMOJI = Regex(EMOJI_UNIT)
    private val EMOJI_RUN = Regex("(?:$EMOJI_UNIT[ ]?){4,}")

    /** Szenario 1.1: Mehr Emojis ja, lange Ketten nein. Mehr als drei direkt hintereinander werden auf drei gekürzt. */
    fun limitEmojiRuns(text: String): String = EMOJI_RUN.replace(text) { m ->
        val trailingSpace = if (m.value.endsWith(" ")) " " else ""
        EMOJI.findAll(m.value).take(3).joinToString("") { it.value } + trailingSpace
    }
}
