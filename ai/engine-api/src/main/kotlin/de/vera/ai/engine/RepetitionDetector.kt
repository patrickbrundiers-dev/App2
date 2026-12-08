package de.vera.ai.engine

/**
 * Erkennt Endlosschleifen in der Modellausgabe („gerade gerade gerade …“, Befund Patrick 2026-12-08).
 *
 * Unabhängig von der Laufzeit: auch wenn Sampler-Strafen greifen, bricht die App eine Schleife ab und
 * kürzt die Antwort auf den Teil vor der Wiederholung. Geprüft wird nur das Ende des Textes.
 */
object RepetitionDetector {
    private const val TAIL_WORDS = 120
    private const val MAX_PERIOD = 12
    private const val MIN_LOOP_WORDS = 12
    private const val SAME_CHAR_RUN = 40

    /**
     * Liefert die Länge des Textes, auf die gekürzt werden soll (vor der ersten Wiederholung), oder null,
     * wenn keine Schleife vorliegt.
     */
    fun loopCut(text: String): Int? {
        sameCharRun(text)?.let { return it }
        val words = Regex("\\S+").findAll(text).toList().takeLast(TAIL_WORDS)
        if (words.size < MIN_LOOP_WORDS) return null
        val norm = words.map { w -> w.value.lowercase().trim { !it.isLetterOrDigit() } }
        for (period in 1..MAX_PERIOD) {
            if (period * 2 > norm.size) break
            val unit = norm.subList(norm.size - period, norm.size)
            if (unit.all { it.isEmpty() }) continue
            var repeats = 1
            var start = norm.size - period
            while (start - period >= 0 && norm.subList(start - period, start) == unit) {
                repeats++
                start -= period
            }
            // Auch die angeschnittene Wiederholung am Ende zählt nicht; volle Einheiten genügen.
            val minRepeats = if (period == 1) 6 else 4
            if (repeats >= minRepeats && repeats * period >= MIN_LOOP_WORDS.coerceAtMost(minRepeats * period)) {
                // Eine Wiederholung behalten, ab der zweiten abschneiden.
                val keepUntilWord = start + period
                return words[keepUntilWord].range.first.let { cut -> text.substring(0, cut).trimEnd().length }
            }
        }
        return null
    }

    private fun sameCharRun(text: String): Int? {
        if (text.length < SAME_CHAR_RUN) return null
        val last = text.last()
        if (last.isWhitespace()) return null
        var i = text.length - 1
        while (i >= 0 && text[i] == last) i--
        val run = text.length - 1 - i
        return if (run >= SAME_CHAR_RUN) (i + 2).coerceAtMost(text.length) else null
    }
}
