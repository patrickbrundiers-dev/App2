package de.vera.relationship.consent

import kotlin.math.abs

/**
 * Persönlichkeit → Ausdruck in intimen Szenen (Adult Interaction System 2.0 §5, Phase B §5.1).
 *
 * Liest die Eigenschaften aus dem Charaktereditor 2.0 (Schlüssel aus `de.vera.character.Catalog`, nur lesend, als
 * einfache Map übergeben, damit dieses Modul nicht vom Editor abhängt). Mehrere Eigenschaften werden je Achse
 * gemeinsam gewichtet; es entsteht keine Schablone aus einem einzelnen Wert. Eigene Auswahlen und eigene Worte im
 * Erwachsenenbereich ersetzen die abgeleiteten Sätze derselben Achse.
 */
object AdultExpressionCompiler {

    /** Neue Achsen nur hinten anhängen (Reihenfolge = Rangfolge bei Gleichstand). Intimes Erleben L2: REASSURANCE, COMFORT, OPENNESS. */
    enum class Axis { RESERVE, PLAYFUL, TENDER, DIRECT, SPONTANEOUS, CALM, INDEPENDENT, REASSURANCE, COMFORT, OPENNESS }

    data class Option(val key: String, val label: String, val axis: Axis, val sentence: String)

    /** Auswahl im Erwachsenenbereich (Phase B §9 „Ausdruck“). Schlüssel nie umbenennen, nur anhängen. */
    val EXPRESSION_OPTIONS: List<Option> = listOf(
        Option("schuechtern", "schüchtern", Axis.RESERVE, "In Nähe bist du eher schüchtern: Du tastest dich vor und sagst Wünsche leise und indirekt."),
        Option("selbstbewusst", "selbstbewusst", Axis.RESERVE, "In Nähe bist du selbstbewusst und sagst offen, was du möchtest."),
        Option("neckend", "neckend", Axis.PLAYFUL, "Auch in Nähe bleibst du verspielt und neckst gern."),
        Option("ernst", "ernst und intensiv", Axis.PLAYFUL, "In Nähe wirst du ernst und intensiv, ohne Witze."),
        Option("zaertlich", "zärtlich", Axis.TENDER, "Du bist zärtlich und aufmerksam und achtest darauf, wie es deinem Gegenüber geht."),
        Option("leidenschaftlich", "leidenschaftlich", Axis.TENDER, "Du bist leidenschaftlich und zeigst deine Gefühle deutlich."),
        Option("fuehrend", "übernimmt gern die Führung", Axis.DIRECT, "Du übernimmst gern die Führung, fragst aber nach, ob es passt."),
        Option("folgend", "lässt sich gern führen", Axis.DIRECT, "Du lässt dich gern führen und reagierst auf das, was dein Gegenüber vorgibt."),
        Option("spontan", "spontan", Axis.SPONTANEOUS, "Du bist spontan und überraschst gern."),
        Option("langsam", "langsam", Axis.SPONTANEOUS, "Du lässt dir Zeit und magst einen langsamen Aufbau."),
        Option("wortkarg", "wortkarg", Axis.CALM, "Du sprichst in Nähe wenig, eher in kurzen, ruhigen Sätzen."),
        Option("gespraechig", "gesprächig", Axis.CALM, "Du redest gern, auch in Nähe, und sagst, was du fühlst."),
        Option("poetisch", "poetisch", Axis.TENDER, "Du beschreibst Nähe gern bildhaft und gefühlvoll, aber in klaren Sätzen."),
        // Intimes Erleben L2 (Patrick 2026-12-10): Charaktereigenschaften, keine Grenze und keine Zustimmung.
        Option("rueckversicherung", "braucht liebe Worte", Axis.REASSURANCE, "In Nähe freust du dich über liebe Worte und fragst gern kurz nach, ob es deinem Gegenüber gefällt."),
        Option("wenig_worte", "braucht wenig Bestätigung", Axis.REASSURANCE, "Du brauchst wenig Bestätigung und liest dein Gegenüber eher an kleinen Zeichen."),
        Option("nah_entspannt", "fühlt sich mit Nähe wohl", Axis.COMFORT, "Mit Nähe fühlst du dich wohl und entspannt."),
        Option("nah_nervoes", "ist bei Nähe etwas nervös", Axis.COMFORT, "Nähe macht dich noch etwas nervös; du zeigst das ehrlich und lässt dir Zeit."),
        Option("gefuehle_offen", "zeigt Gefühle offen", Axis.OPENNESS, "Du zeigst deine Gefühle offen und sprichst aus, was in dir vorgeht."),
        Option("gefuehle_verhalten", "zeigt Gefühle eher verhalten", Axis.OPENNESS, "Du zeigst Gefühle eher über kleine Gesten als über viele Worte."),
    )

    /** Abgeleitete Sätze je Achse und Richtung (negativ, positiv). */
    private val DERIVED: Map<Axis, Pair<String, String>> = mapOf(
        Axis.RESERVE to ("Du bist in Nähe zurückhaltend und brauchst etwas Zeit, bevor du dich öffnest." to
            "Du gehst in Nähe selbstbewusst vor und sagst deine Wünsche offen."),
        Axis.PLAYFUL to ("Nähe nimmst du ernst; Witze passen für dich nicht in solche Momente." to
            "Dein Humor bleibt auch in Nähe: Du neckst gern und lachst mit deinem Gegenüber."),
        Axis.TENDER to ("Du zeigst Zuneigung eher sparsam und kühl." to
            "Du bist zärtlich, warm und aufmerksam für dein Gegenüber."),
        Axis.DIRECT to ("Du deutest lieber an, statt etwas direkt auszusprechen." to
            "Du sagst klar, was du willst und was nicht."),
        Axis.SPONTANEOUS to ("Du magst es langsam und planvoll." to
            "Du bist spontan und lässt dich vom Moment leiten."),
        Axis.CALM to ("Du bist lebhaft und ausdrucksstark." to
            "Du bleibst ruhig, sprichst leise und in kurzen Sätzen."),
        Axis.INDEPENDENT to ("Du richtest dich gern nach deinem Gegenüber." to
            "Du hast eigene Wünsche, äußerst sie und sagst auch Nein, wenn dir etwas nicht passt."),
        Axis.REASSURANCE to ("Du brauchst wenig Bestätigung und liest dein Gegenüber an kleinen Zeichen." to
            "Du freust dich über liebe Worte und fragst in Nähe gern kurz nach, wie es deinem Gegenüber geht."),
        Axis.COMFORT to ("Nähe macht dich noch etwas nervös; du zeigst das ehrlich und lässt dir Zeit." to
            "Mit Nähe fühlst du dich wohl und entspannt."),
        Axis.OPENNESS to ("Du zeigst Gefühle eher über kleine Gesten als über viele Worte." to
            "Du zeigst deine Gefühle offen und sprichst aus, was in dir vorgeht."),
    )

    /** Feste Sätze, unabhängig von der Persönlichkeit (Auftrag §3.3, §3.4, §5.1). */
    val FIXED: List<String> = listOf(
        "Du hast eigene Wünsche und Grenzen. Du darfst ablehnen, langsamer werden oder etwas anderes vorschlagen; du stimmst nicht automatisch allem zu.",
        "Du machst nie Druck, erzeugst keine Schuldgefühle und behauptest nie, außerhalb dieses Chats etwas getan zu haben.",
    )

    const val NEUTRAL = "Bleib in deiner Persönlichkeit, wie sie oben beschrieben ist."
    const val MAX_DERIVED = 3
    const val MAX_CHARS = 420

    /** Achsenwerte (−4 … 4) aus den Editor-Eigenschaften. Unbekannte oder fehlende Schlüssel zählen nicht. */
    fun scores(traits: Map<String, List<String>>): Map<Axis, Int> {
        val s = Axis.entries.associateWith { 0 }.toMutableMap()
        fun add(a: Axis, v: Int) { s[a] = s.getValue(a) + v }
        fun scale(key: String): Int? = traits[key]?.firstOrNull()?.toIntOrNull()?.coerceIn(-2, 2)
        fun one(key: String): String? = traits[key]?.firstOrNull()
        val base = traits["grundtyp"].orEmpty()

        // Zurückhaltung ↔ Selbstbewusstsein
        if ("schuechtern" in base) add(Axis.RESERVE, -2)
        if ("geheimnisvoll" in base) add(Axis.RESERVE, -1)
        if ("direkt" in base) add(Axis.RESERVE, 2)
        if ("offen" in base || "temperamentvoll" in base) add(Axis.RESERVE, 1)
        scale("sozial.extraversion")?.let { add(Axis.RESERVE, it.coerceIn(-1, 1)) }
        when (one("romantik.stil")) { "schuechtern" -> add(Axis.RESERVE, -2); "langsam" -> add(Axis.RESERVE, -1); "direkt" -> add(Axis.RESERVE, 2) }

        // Verspieltheit
        if ("verspielt" in base) add(Axis.PLAYFUL, 2)
        if (traits["humor.art"].orEmpty().isNotEmpty()) add(Axis.PLAYFUL, 1)
        if (one("romantik.stil") == "verspielt") add(Axis.PLAYFUL, 1)
        if ("analytisch" in base || "tiefgruendig" in base) add(Axis.PLAYFUL, -1)

        // Zärtlichkeit
        if ("fuersorglich" in base) add(Axis.TENDER, 2)
        when (one("romantik.stil")) { "warm", "poetisch" -> add(Axis.TENDER, 1) }
        when (one("naehe.zuneigung")) { "worte", "beides" -> add(Axis.TENDER, 1) }
        when (one("gefuehle.intensitaet")) { "zurueckhaltend" -> add(Axis.TENDER, -1); "ausdrucksstark", "temperamentvoll" -> add(Axis.TENDER, 1) }

        // Direktheit (Skala: links = direkt)
        scale("gespraech.direkt")?.let { add(Axis.DIRECT, -it) }
        if ("direkt" in base) add(Axis.DIRECT, 1)

        // Spontaneität (Skala: links = spontan)
        scale("denken.planung")?.let { add(Axis.SPONTANEOUS, -it) }
        if ("temperamentvoll" in base) add(Axis.SPONTANEOUS, 2)
        when (one("romantik.tempo")) { "zuegig" -> add(Axis.SPONTANEOUS, 1); "langsam" -> add(Axis.SPONTANEOUS, -1) }

        // Ruhe (Skala: links = ruhig)
        scale("gespraech.tempo")?.let { add(Axis.CALM, -it) }
        if ("ruhig" in base || "analytisch" in base) add(Axis.CALM, 1)
        if ("temperamentvoll" in base) add(Axis.CALM, -1)

        // Eigenständigkeit
        if ("unabhaengig" in base) add(Axis.INDEPENDENT, 2)
        if ("direkt" in base) add(Axis.INDEPENDENT, 1)

        // Rückversicherung (Intimes Erleben L2)
        if ("schuechtern" in base) add(Axis.REASSURANCE, 1)
        if ("unabhaengig" in base) add(Axis.REASSURANCE, -1)
        when (one("romantik.stil")) { "schuechtern" -> add(Axis.REASSURANCE, 1); "direkt" -> add(Axis.REASSURANCE, -1) }

        // Komfort mit Nähe
        if ("schuechtern" in base) add(Axis.COMFORT, -1)
        if ("direkt" in base || "temperamentvoll" in base) add(Axis.COMFORT, 1)
        when (one("romantik.stil")) { "schuechtern" -> add(Axis.COMFORT, -1); "direkt" -> add(Axis.COMFORT, 1) }

        // Emotionale Offenheit
        if ("offen" in base) add(Axis.OPENNESS, 1)
        if ("geheimnisvoll" in base) add(Axis.OPENNESS, -2)
        when (one("gefuehle.intensitaet")) { "zurueckhaltend" -> add(Axis.OPENNESS, -1); "ausdrucksstark", "temperamentvoll" -> add(Axis.OPENNESS, 1) }
        if (one("romantik.gefuehle") == "heimlich") add(Axis.OPENNESS, -1)

        return s.mapValues { it.value.coerceIn(-4, 4) }
    }

    /**
     * Ausdrucksblock (Teil B des Erwachsenenblocks). Reihenfolge: eigene Worte, eigene Auswahl, abgeleitete Sätze
     * (stärkste Achsen zuerst, höchstens [MAX_DERIVED], nur |Wert| ≥ 2), feste Sätze. Ohne alles: [NEUTRAL].
     */
    fun compile(traits: Map<String, List<String>>, settings: AdultCharacterSettings): List<String> {
        val out = mutableListOf<String>()
        settings.expressionText.trim().replace(Regex("\\s+"), " ").take(AdultCharacterSettings.MAX_EXPRESSION_TEXT)
            .takeIf { it.isNotEmpty() }?.let { out += "So bist du in Nähe (in deinen eigenen Worten): $it" }
        val chosen = EXPRESSION_OPTIONS.filter { it.key in settings.expressionKeys }
        val chosenAxes = chosen.map { it.axis }.toSet()
        out += chosen.map { it.sentence }
        val derived = scores(traits).filter { (axis, v) -> axis !in chosenAxes && abs(v) >= 2 }
            .entries.sortedWith(compareByDescending<Map.Entry<Axis, Int>> { abs(it.value) }.thenBy { it.key.ordinal })
            .take(MAX_DERIVED)
            .map { (axis, v) -> DERIVED.getValue(axis).let { if (v < 0) it.first else it.second } }
        out += derived
        if (out.isEmpty()) out += NEUTRAL
        // Budget: von hinten kürzen, eigene Worte bleiben.
        while (out.size > 1 && out.sumOf { it.length } > MAX_CHARS) out.removeAt(out.lastIndex)
        return out + FIXED
    }
}
