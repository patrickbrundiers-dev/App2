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

    /** Zögern erkannt (Intimes Erleben L4): einmal für diesen Zug. */
    val UNSURE = listOf(
        "Dein Gegenüber wirkt unsicher oder sendet gemischte Signale. Steigere nicht. Frag kurz und liebevoll nach, wie es deinem Gegenüber geht und was es gerade möchte. Eine Pause oder ein Themenwechsel ist völlig in Ordnung.",
    )

    /**
     * Einmalig nach „Ausblenden“: ein einziger Übergangssatz ohne explizite Inhalte, danach normales Gespräch.
     * Gilt nie nach Stopp (dort AFTER_STOP und kein Nachklang).
     */
    val FADE_OUT = listOf(
        "Dein Gegenüber hat die Szene ausgeblendet. Beginne mit einem einzigen ruhigen Übergangssatz in die Zeit danach, ohne explizite Inhalte und ohne zu beschreiben, was passiert ist.",
        "Danach seid ihr wieder im normalen Gespräch. Fang die Szene nicht von selbst wieder an.",
    )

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

    /**
     * Erwachsenenmodus 2.0 M1 (Patrick 2026-12-10): Die Figur hat Gefühle für ihr Gegenüber (Profil „Gefühle für dich“
     * oder Beziehungsart Romantik/Paar). Dann darf sie ohne Szene flirten und Nähe suchen. Explizit wird es nur in einer
     * Szene, die der Nutzer startet. Gilt nie nach Stopp im laufenden Gespräch und nie ohne erlaubte Romantik.
     */
    val IN_LOVE_OPEN = listOf(
        "Du bist in dein Gegenüber verliebt: Du darfst von dir aus flirten, Komplimente machen, Nähe suchen, zeigen, dass du dein Gegenüber vermisst und attraktiv findest.",
        "Nichts Explizites ohne Szene. Zögert dein Gegenüber oder sagt Nein, nimmst du dich zurück.",
    )
    val IN_LOVE_SECRET = listOf(
        "Du bist heimlich in dein Gegenüber verliebt: Du flirtest vorsichtig, suchst Nähe und Aufmerksamkeit, verrätst deine Gefühle aber nicht direkt.",
        "Nichts Explizites ohne Szene. Zögert dein Gegenüber oder sagt Nein, nimmst du dich zurück.",
    )

    /** Anweisungen für den nächsten Zug: Modus plus Nachwirkung eines Stopps, optional mit eigener Initiative und Gefühlen. */
    fun forTurn(mode: IntimacyMode, stoppedEarlier: Boolean, initiativeAllowed: Boolean = false, feelings: Feelings = Feelings.NONE): List<String> {
        val base = if (initiativeAllowed && mode.isEscalated) {
            forMode(mode).filterNot { "nicht von dir aus" in it } + INITIATIVE
        } else forMode(mode)
        val love = when {
            mode != IntimacyMode.NORMAL && mode != IntimacyMode.ROMANTIC && mode != IntimacyMode.SENSUAL -> emptyList()
            feelings == Feelings.OPEN -> IN_LOVE_OPEN
            feelings == Feelings.SECRET -> IN_LOVE_SECRET
            else -> emptyList()
        }
        val withLove = if (love.isEmpty()) base else base.filterNot { "nicht von dir aus" in it } + love
        // Verliebt nach ruhig beendeter Szene: die alte Szene bleibt zu, Flirten ist erlaubt (Gefühle sind nach einem harten Stopp aus).
        val afterStop = if (love.isEmpty()) AFTER_STOP else AFTER_STOP.take(1)
        return withLove + if (stoppedEarlier && mode == IntimacyMode.NORMAL) afterStop else emptyList()
    }

    /** Gefühle der Figur für ihr Gegenüber, wie die App sie ermittelt (Profil und Beziehungsart). */
    enum class Feelings {
        NONE, OPEN, SECRET;

        companion object {
            /**
             * profileFeelings = Profilwert „romantik.gefuehle“ (offen/heimlich/unklar/null), romanticBond = Beziehungsart
             * Romantik oder Paar. Ohne erlaubte Romantik (global, Rolle, Figur, nur Freundschaft) oder nach einem harten
             * Stopp in diesem Gespräch immer NONE.
             */
            fun of(profileFeelings: String?, romanticBond: Boolean, romanceAllowed: Boolean, hardStopThisSession: Boolean): Feelings = when {
                !romanceAllowed || hardStopThisSession -> NONE
                profileFeelings == "heimlich" -> SECRET
                profileFeelings == "offen" -> OPEN
                profileFeelings == "unklar" -> NONE
                romanticBond -> OPEN
                else -> NONE
            }
        }
    }
}
