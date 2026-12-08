package de.vera.ai.parser

/**
 * Zerlegt Antworttext in Handlung, inneren Monolog und direkte Rede (Auftrag §18.9, ADR-023).
 *
 * Konvention: `*Handlung/Mimik*`, `((innerer Monolog))`, alles andere ist Rede.
 * Sprachausgabe und späterer Lip-Sync verwenden nur [Segment.Kind.SPEECH].
 * Unvollständige Markierungen (Modell bricht ab, Streaming) werden als Rede behandelt,
 * damit nie Text verloren geht.
 */
object RoleplaySegmenter {

    data class Segment(val kind: Kind, val text: String) {
        enum class Kind { ACTION, THOUGHT, SPEECH }
    }

    fun segment(text: String): List<Segment> {
        val out = mutableListOf<Segment>()
        val speech = StringBuilder()
        fun flushSpeech() {
            val t = speech.toString().trim()
            if (t.isNotEmpty()) out += Segment(Segment.Kind.SPEECH, t)
            speech.clear()
        }
        var i = 0
        while (i < text.length) {
            if (text.startsWith("((", i)) {
                val end = text.indexOf("))", i + 2)
                if (end > i + 2) {
                    flushSpeech()
                    out += Segment(Segment.Kind.THOUGHT, text.substring(i + 2, end).trim())
                    i = end + 2
                    continue
                }
            } else if (text.startsWith("**", i)) {
                // Fettdruck gehört zur Rede und bleibt unverändert.
                val end = text.indexOf("**", i + 2)
                val stop = if (end > i + 2) end + 2 else i + 2
                speech.append(text, i, stop)
                i = stop
                continue
            } else if (text[i] == '*') {
                val end = text.indexOf('*', i + 1)
                if (end > i + 1 && '\n' !in text.substring(i + 1, end)) {
                    flushSpeech()
                    out += Segment(Segment.Kind.ACTION, text.substring(i + 1, end).trim())
                    i = end + 1
                    continue
                }
            }
            speech.append(text[i])
            i++
        }
        flushSpeech()
        return out.filter { it.text.isNotEmpty() }
    }

    /** Nur gesprochene Teile, für TTS. */
    fun speechOnly(text: String): String =
        segment(text).filter { it.kind == Segment.Kind.SPEECH }.joinToString(" ") { it.text }
}
