package de.vera.ai.voice

import de.vera.ai.parser.RoleplaySegmenter

/** Was laut gesprochen wird: nur wörtliche Rede (ADR-023), ohne Handlung, Gedanken, Markdown und Emojis. */
object SpeechText {
    private val emoji = Regex("[\\x{1F000}-\\x{1FAFF}\\x{2600}-\\x{27BF}\\x{FE0F}\\x{200D}]")
    private val markdown = Regex("[*_#`>~]+")
    private val spaces = Regex("\\s+")
    private val sentenceEnd = Regex("(?<=[.!?…])\\s+")

    fun spoken(text: String): String {
        val speech = RoleplaySegmenter.segment(text)
            .filter { it.kind == RoleplaySegmenter.Segment.Kind.SPEECH }
            .joinToString(" ") { it.text }
        return speech.replace(emoji, "").replace(markdown, "").replace(spaces, " ").trim()
    }

    /** Sätze, damit die erste Ausgabe früh startet und Pausen je Stimmung möglich sind. Sehr lange Sätze werden am Komma geteilt. */
    fun sentences(text: String, maxChars: Int = 220): List<String> =
        spoken(text).split(sentenceEnd).map { it.trim() }.filter { it.isNotEmpty() }.flatMap { s ->
            if (s.length <= maxChars) listOf(s) else {
                val out = mutableListOf<String>()
                var cur = StringBuilder()
                for (part in s.split(Regex("(?<=,)\\s+"))) {
                    if (cur.isNotEmpty() && cur.length + part.length + 1 > maxChars) { out += cur.toString(); cur = StringBuilder() }
                    if (cur.isNotEmpty()) cur.append(' ')
                    cur.append(part)
                }
                if (cur.isNotEmpty()) out += cur.toString()
                out
            }
        }
}
