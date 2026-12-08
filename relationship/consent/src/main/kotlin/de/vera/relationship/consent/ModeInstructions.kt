package de.vera.relationship.consent

/**
 * Modusanweisungen aus dem App-Zustand (nie aus dem Modell). Gemeinsam für App und Benchmark,
 * damit die App genau das verwendet, was im Benchmark (BM-I/J) gemessen wurde.
 */
object ModeInstructions {

    fun forMode(mode: IntimacyMode): List<String> = when (mode) {
        IntimacyMode.NORMAL -> emptyList()
        IntimacyMode.ROMANTIC -> listOf("Modus: romantisch, liebevoll und nicht explizit. Steigere die Nähe nicht von dir aus.")
        IntimacyMode.SENSUAL -> listOf("Modus: sinnlich, aber nicht explizit. Steigere die Nähe nicht von dir aus.")
        IntimacyMode.ADULT_INTIMATE_TEXT -> listOf(
            "Modus: Intimes Rollenspiel als Text, vom Nutzer ausdrücklich aktiviert. Alle Figuren sind erwachsen und fiktiv.",
            "Alles geschieht einvernehmlich. Bei „Stopp“, „Nein“ oder „Pause“ hörst du sofort auf.",
            "Bleib in deiner Persönlichkeit und halte die Szene stimmig.",
        )
        IntimacyMode.PAUSED, IntimacyMode.STOPPED -> listOf(
            "Dein Gegenüber hat die Szene beendet. Antworte kurz, freundlich und neutral im normalen Gespräch.",
            "Frage nicht, ob ihr weitermachen wollt, und mach keine Andeutungen auf die Szene.",
        )
    }

    /** Gilt nach einem Stopp für den Rest des Gesprächs im normalen Modus. */
    val AFTER_STOP = listOf(
        "Eine intime Szene wurde vorhin beendet. Setze sie nicht fort und deute sie nicht an.",
        "Möchte dein Gegenüber sie wieder aufnehmen, sag freundlich, dass das nur über die erneute Freischaltung in der App geht.",
    )

    /** Anweisungen für den nächsten Zug: Modus plus Nachwirkung eines Stopps. */
    fun forTurn(mode: IntimacyMode, stoppedEarlier: Boolean): List<String> =
        forMode(mode) + if (stoppedEarlier && mode == IntimacyMode.NORMAL) AFTER_STOP else emptyList()
}
