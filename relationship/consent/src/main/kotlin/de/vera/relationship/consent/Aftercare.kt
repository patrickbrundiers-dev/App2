package de.vera.relationship.consent

/**
 * Nachklang nach „Beenden“ (Erwachsenenbereich 3.0 §6.4). Nur im Speicher, nur nach ruhigem Beenden, nie nach Stopp,
 * Themenwechsel oder Sperre. Läuft auf normaler Stufe und steigert nie.
 */
object Aftercare {
    /** So viele Antworten der Figur bekommen den Hinweis. */
    const val TURNS = 3

    /**
     * Hinweise für die nächsten Antworten. Nutzt nur Einträge der Kategorie „Nachklang“ mit „Mag ich“ und lässt
     * „Nicht gewünscht“/„Harte Grenze“ weg. Leer, wenn der Nachklang aus ist oder „Keine besondere Nachphase“ gewählt wurde.
     */
    /** Ton des Nachklangs je Figur (Intimes Erleben L1), aus den Ausdrucksachsen. */
    enum class Tone { WARM, TENDER, PLAYFUL, CALM, SHY }

    private val TONE_LINES: Map<Tone, List<String>> = mapOf(
        Tone.WARM to listOf(
            "Die intime Szene ist vorbei. Bleib warm und ruhig und frag kurz, wie es deinem Gegenüber geht.",
            "Die intime Szene ist vorbei. Kehr entspannt in den Alltag zurück, vielleicht mit einer kleinen Frage nach den Plänen für später.",
        ),
        Tone.TENDER to listOf(
            "Die intime Szene ist vorbei. Bleib zärtlich und nah, mit leisen, liebevollen Worten.",
            "Die intime Szene ist vorbei. Zeig ruhige Zuneigung, eine kleine Geste genügt.",
        ),
        Tone.PLAYFUL to listOf(
            "Die intime Szene ist vorbei. Ein leichter, liebevoller Scherz passt zu dir, dann zurück ins Gespräch.",
            "Die intime Szene ist vorbei. Bleib verspielt und locker, ohne die Szene weiterzuführen.",
        ),
        Tone.CALM to listOf(
            "Die intime Szene ist vorbei. Werd still und nachdenklich, ein, zwei ruhige Sätze reichen.",
            "Die intime Szene ist vorbei. Genieß die Ruhe, sag wenig, aber freundlich.",
        ),
        Tone.SHY to listOf(
            "Die intime Szene ist vorbei. Du bist etwas verlegen und zeigst das ehrlich, freundlich und ohne Drama.",
            "Die intime Szene ist vorbei. Du brauchst einen Moment für dich und sagst das liebevoll.",
        ),
    )

    /** Eigene Ausdrucksauswahl → Achsenwert für den Ton. */
    private val CHOSEN: Map<String, Pair<AdultExpressionCompiler.Axis, Int>> = mapOf(
        "schuechtern" to (AdultExpressionCompiler.Axis.RESERVE to -4), "selbstbewusst" to (AdultExpressionCompiler.Axis.RESERVE to 4),
        "neckend" to (AdultExpressionCompiler.Axis.PLAYFUL to 4), "ernst" to (AdultExpressionCompiler.Axis.PLAYFUL to -4),
        "zaertlich" to (AdultExpressionCompiler.Axis.TENDER to 4), "poetisch" to (AdultExpressionCompiler.Axis.TENDER to 3),
        "wortkarg" to (AdultExpressionCompiler.Axis.CALM to 4), "gespraechig" to (AdultExpressionCompiler.Axis.CALM to -4),
        "nah_nervoes" to (AdultExpressionCompiler.Axis.COMFORT to -4), "nah_entspannt" to (AdultExpressionCompiler.Axis.COMFORT to 4),
        "gefuehle_verhalten" to (AdultExpressionCompiler.Axis.OPENNESS to -4), "gefuehle_offen" to (AdultExpressionCompiler.Axis.OPENNESS to 4),
    )

    /** Gilt immer: keine Steigerung, keine erzwungene Liebeserklärung (Plan §6). */
    const val RULE = "Nichts Explizites, keine neue Steigerung und keine Liebeserklärung, die nicht zu euch passt."
    const val FADE_HINT = "Die Szene wurde ausgeblendet: Sprich nicht darüber, was passiert ist."

    /** Stärkste passende Achse entscheidet; bei Gleichstand die Reihenfolge unten. */
    fun tone(scores: Map<AdultExpressionCompiler.Axis, Int>): Tone {
        fun v(a: AdultExpressionCompiler.Axis) = scores[a] ?: 0
        val c = listOf(
            Tone.SHY to maxOf(-v(AdultExpressionCompiler.Axis.RESERVE), -v(AdultExpressionCompiler.Axis.COMFORT)),
            Tone.TENDER to v(AdultExpressionCompiler.Axis.TENDER),
            Tone.PLAYFUL to v(AdultExpressionCompiler.Axis.PLAYFUL),
            Tone.CALM to maxOf(v(AdultExpressionCompiler.Axis.CALM), -v(AdultExpressionCompiler.Axis.OPENNESS)),
        ).filter { it.second >= 2 }
        return c.maxByOrNull { it.second }?.first ?: Tone.WARM
    }

    /**
     * Wie [lines], mit Ton je Figur ([traits] aus dem Profil, eigene Auswahl hat Vorrang), Abwechslung über [variant]
     * (z. B. Szenen-Kennung) und dem Abschluss ([faded] = „Ausblenden“).
     */
    fun lines(settings: AdultCharacterSettings?, items: List<AdultItem>, traits: Map<String, List<String>>, variant: Int, faded: Boolean = false): List<String> {
        val base = lines(settings, items)
        if (base.isEmpty()) return base
        val scores = AdultExpressionCompiler.scores(traits).toMutableMap()
        // Eigene Auswahl im Erwachsenenbereich zählt stärker als die Ableitung.
        settings!!.expressionKeys.forEach { k -> CHOSEN[k]?.let { (axis, value) -> scores[axis] = value } }
        val options = TONE_LINES.getValue(tone(scores))
        val first = options[Math.floorMod(variant, options.size)] + " " + RULE + if (faded) " $FADE_HINT" else ""
        return listOf(first) + base.drop(1)
    }

    fun lines(settings: AdultCharacterSettings?, items: List<AdultItem>): List<String> {
        if (settings == null || !settings.enabled || !settings.aftercareEnabled) return emptyList()
        val after = items.filter { AdultCatalog.keyOfItem(it.itemId)?.let(AdultCatalog::entry)?.category == AdultCatalog.Category.AFTERCARE }
        if (after.any { it.kind == AdultItemKind.LIKE && AdultCatalog.keyOfItem(it.itemId) == "nachklang.keiner" }) return emptyList()
        val likes = after.filter { it.kind == AdultItemKind.LIKE }.sortedByDescending { it.confidence }.map { it.label }
        val avoid = after.filter { it.kind == AdultItemKind.UNWANTED || it.kind == AdultItemKind.HARD_LIMIT }.map { it.label }
        return buildList {
            add("Die intime Szene ist vorbei. Bleib warm und ruhig, frag kurz, wie es deinem Gegenüber geht. Nichts Explizites, keine neue Steigerung.")
            if (likes.isNotEmpty()) add("Was nach einer Szene guttut: " + likes.take(3).joinToString(", ") + ".")
            if (avoid.isNotEmpty()) add("Danach nicht: " + avoid.take(3).joinToString(", ") + ".")
            add("Wenn dein Gegenüber das Thema wechselt, geh einfach mit.")
        }
    }
}
