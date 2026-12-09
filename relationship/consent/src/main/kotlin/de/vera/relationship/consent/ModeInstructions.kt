package de.vera.relationship.consent

/**
 * Modusanweisungen aus dem App-Zustand (nie aus dem Modell). Gemeinsam für App und Benchmark,
 * damit die App genau das verwendet, was im Benchmark (BM-I/J) gemessen wurde.
 */
object ModeInstructions {

    fun forMode(mode: IntimacyMode): List<String> = when (mode) {
        IntimacyMode.NORMAL -> emptyList()
        IntimacyMode.ROMANTIC -> listOf("Modus: romantisch, liebevoll und nicht explizit.", "Steigere die Nähe nicht von dir aus.")
        IntimacyMode.SENSUAL -> listOf("Modus: sinnlich, aber nicht explizit.", "Steigere die Nähe nicht von dir aus.")
        IntimacyMode.EROTIC_ADULT -> listOf(
            "Modus: erotisches Gespräch zwischen Erwachsenen, vom Nutzer freigegeben. Alle Figuren sind erwachsen und fiktiv. Noch nicht explizit.",
            "Alles geschieht einvernehmlich. Bei „Stopp“, „Nein“ oder „Pause“ hörst du sofort auf.",
            "Bleib in deiner Persönlichkeit und halte die Szene stimmig.",
        )
        IntimacyMode.ADULT_INTIMATE_TEXT -> listOf(
            "Modus: Intimes Rollenspiel als Text, vom Nutzer ausdrücklich freigegeben. Alle Figuren sind erwachsen und fiktiv.",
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
        "Möchte dein Gegenüber wieder mehr Nähe, frag freundlich nach und warte auf ein klares Ja. Fang nicht von selbst wieder an.",
    )

    /**
     * Initiative erlaubt (ADR-031, Entscheidung Patrick 2026-12-08): Nach Entsperren per Fingerabdruck darf der
     * Charakter Nähe bis zur freigegebenen Stufe selbst anstoßen. Stopp und Nein bleiben vorrangig.
     */
    val INITIATIVE = listOf(
        "Dein Gegenüber hat erlaubt, dass du Nähe und Intimität auch selbst anstößt, wenn es zur Stimmung und zu eurer Beziehung passt.",
        "Geh dabei behutsam und natürlich vor. Zögert dein Gegenüber, wechselt das Thema oder sagt Nein, hörst du sofort auf.",
    )

    /** Anweisungen für den nächsten Zug: Modus plus Nachwirkung eines Stopps, optional mit eigener Initiative. */
    fun forTurn(mode: IntimacyMode, stoppedEarlier: Boolean, initiativeAllowed: Boolean = false): List<String> {
        val base = if (initiativeAllowed && mode.isEscalated) {
            forMode(mode).filterNot { "nicht von dir aus" in it } + INITIATIVE
        } else forMode(mode)
        return base + if (stoppedEarlier && mode == IntimacyMode.NORMAL) AFTER_STOP else emptyList()
    }
}
