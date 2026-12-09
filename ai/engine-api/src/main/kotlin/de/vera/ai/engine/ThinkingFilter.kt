package de.vera.ai.engine

/**
 * Entfernt Denk-Kanäle aus der Modellausgabe (Gerätebefund 2026-12-09, großes Gemma-4-GGUF über llama.cpp:
 * Antworten begannen mit `<|channel>thought` … `<channel|>`). Laut Google-Doku geben Gemma 4 12B/26B/31B auch ohne
 * Denkmodus einen leeren Denk-Kanal aus; im Verlauf darf nur die eigentliche Antwort stehen.
 *
 * Arbeitet im Strom: Text, der der Anfang einer Marke sein könnte, wird zurückgehalten, bis klar ist, was er ist.
 * Inhalt innerhalb eines Kanals wird nie gezeigt.
 */
class ThinkingFilter {
    private val buffer = StringBuilder()
    private var inside = false

    /** Nimmt einen Abschnitt auf und gibt zurück, was davon sicher angezeigt werden darf. */
    fun push(chunk: String): String {
        buffer.append(chunk)
        val out = StringBuilder()
        while (true) {
            if (inside) {
                val end = buffer.indexOf(CLOSE)
                if (end < 0) {
                    // Nur das mögliche Ende einer Schlussmarke behalten, den Gedankeninhalt verwerfen.
                    val keep = partialSuffix(buffer, CLOSE)
                    buffer.delete(0, buffer.length - keep)
                    break
                }
                buffer.delete(0, end + CLOSE.length)
                inside = false
                // Zeilenumbrüche direkt nach dem Kanal gehören nicht zur Antwort.
                while (buffer.isNotEmpty() && buffer[0] == '\n') buffer.deleteCharAt(0)
            } else {
                val start = buffer.indexOf(OPEN)
                if (start >= 0) {
                    out.append(buffer, 0, start)
                    buffer.delete(0, start + OPEN.length)
                    inside = true
                    continue
                }
                val keep = maxOf(partialSuffix(buffer, OPEN), partialSuffix(buffer, CLOSE))
                out.append(buffer, 0, buffer.length - keep)
                buffer.delete(0, buffer.length - keep)
                break
            }
        }
        return clean(out.toString())
    }

    /** Am Ende: zurückgehaltenen Rest ausgeben (nie Inhalt eines offenen Kanals). */
    fun flush(): String {
        val rest = if (inside) "" else buffer.toString()
        buffer.setLength(0)
        inside = false
        return clean(rest)
    }

    companion object {
        const val OPEN = "<|channel>"
        const val CLOSE = "<channel|>"
        private val STRAY = Regex("""<\|?(?:channel|turn|think)\|?>""")

        /** Ganzer Text auf einmal, z. B. für gespeicherten Verlauf. */
        fun strip(text: String): String = ThinkingFilter().let { it.push(text) + it.flush() }.trim()

        private fun clean(s: String) = s.replace(STRAY, "")

        /** Länge des längsten Endes von [b], das ein echter Anfang von [marker] ist. */
        private fun partialSuffix(b: CharSequence, marker: String): Int {
            for (n in minOf(marker.length - 1, b.length) downTo 1) {
                if (b.subSequence(b.length - n, b.length).toString() == marker.substring(0, n)) return n
            }
            return 0
        }
    }
}
