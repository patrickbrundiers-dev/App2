package de.vera.relationship.consent

/**
 * Erwachsenenmodus 2.0 M7: Wiederholte Formulierungen erkennen. Zählt Wortgruppen (4 Wörter) in den letzten Antworten
 * der Figur; was in mehreren Antworten vorkommt, nennt die App im nächsten Prompt mit der Bitte um andere Worte.
 * Nur Text, kein Modell, deterministisch. Die Antworten kommen aus demselben Bereich wie der Prompt (normales Gespräch
 * oder die laufende Szene), damit nichts aus einer Szene ins normale Gespräch rutscht.
 */
object RepeatGuard {
    const val WINDOW = 20
    const val N = 4
    const val MIN_ANSWERS = 3
    const val MAX_PHRASES = 4

    private fun words(text: String): List<String> =
        text.lowercase().replace(Regex("\\(\\(.*?\\)\\)|\\*"), " ").split(Regex("[^\\p{L}\\p{N}']+")).filter { it.isNotBlank() }

    /** Wortgruppen, die in mindestens [MIN_ANSWERS] der letzten [WINDOW] Antworten vorkommen, häufigste zuerst. */
    fun repeatedPhrases(answers: List<String>): List<String> {
        val counts = HashMap<String, Int>()
        for (a in answers.takeLast(WINDOW)) {
            val w = words(a)
            if (w.size < N) continue
            (0..w.size - N).map { w.subList(it, it + N).joinToString(" ") }.toSet().forEach { counts[it] = (counts[it] ?: 0) + 1 }
        }
        val grams = counts.filter { (p, c) -> c >= MIN_ANSWERS && p.split(' ').count { it.length >= 4 } >= 2 }
            .entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).map { it.key.split(' ') }
        // Überlappende Wortgruppen zu einer längeren Formulierung zusammenfügen („ich freue mich so“ + „freue mich so sehr“).
        val chains = mutableListOf<MutableList<String>>()
        for (g in grams) {
            val c = chains.firstOrNull { it.takeLast(N - 1) == g.take(N - 1) || it.take(N - 1) == g.takeLast(N - 1) || it.windowed(N).contains(g) }
            when {
                c == null -> chains += g.toMutableList()
                c.windowed(N).contains(g) -> Unit
                c.takeLast(N - 1) == g.take(N - 1) -> c += g.last()
                else -> c.add(0, g.first())
            }
        }
        // Ketten, die sich nach dem Wachsen berühren, noch einmal zusammenführen.
        var merged = true
        while (merged) {
            merged = false
            loop@ for (a in chains) for (b in chains) if (a !== b && a.takeLast(N - 1) == b.take(N - 1)) {
                a += b.drop(N - 1); chains.remove(b); merged = true; break@loop
            }
        }
        val chosen = chains.take(MAX_PHRASES).map { it.joinToString(" ") }
        return chosen
    }

    /** Promptzeile oder null, wenn nichts auffällt. */
    fun line(answers: List<String>): String? = repeatedPhrases(answers).takeIf { it.isNotEmpty() }?.let { ps ->
        "Diese Formulierungen hast du zuletzt mehrmals benutzt, sag es diesmal mit anderen Worten: " + ps.joinToString(", ") { "„$it“" } + "."
    }
}
