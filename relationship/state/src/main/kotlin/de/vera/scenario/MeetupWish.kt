package de.vera.scenario

/**
 * Treffen direkt aus dem Chat (Szenario 1.0, Nachtrag „intuitiv“): erkennt in deiner Nachricht einen klaren gemeinsamen
 * Wunsch nach einem erfundenen Erlebnis („Lass uns ins Café gehen“) oder ein klares Ja direkt nach einem Treffen-Vorschlag
 * der Figur. Reine Regeln, kein Modell. Lieber verpassen als falsch erkennen.
 *
 * Das Ergebnis ist nur ein Angebot: Die App zeigt einen Chip, und erst dein Tipp startet das Treffen. Kein Wort startet
 * selbst etwas, und nichts hier berührt Nähe, Zustimmung oder Rollen. Worte der Figur werden nie ausgewertet.
 *
 * Übersprungen werden Verneinungen („keine Lust aufs Café“), Vergangenes („gestern im Café“) und Konjunktive mit „wenn“.
 */
object MeetupWish {

    private val opt = setOf(RegexOption.IGNORE_CASE)
    private fun rx(vararg p: String) = Regex(p.joinToString("|") { "(?:$it)" }, opt)

    /** Orte und Tätigkeiten je Vorlage, in dieser Reihenfolge geprüft (erster Treffer gilt). */
    private val PLACES: List<Pair<ScenarioType, Regex>> = listOf(
        ScenarioType.MOVIE_GAME_NIGHT to rx(
            """\bfilmabend\w*""", """\bspieleabend\w*""", """\bkino\b""", """\bfilm (?:schauen|gucken|ansehen|anschauen)""",
            """\bserie (?:schauen|gucken)""", """\b(?:brett)?spiele? spielen\b""", """\bspieleabend\b""",
        ),
        ScenarioType.CAFE to rx("""\bcaf[eé](?!\p{L})""", """\beiscaf[eé](?!\p{L})""", """\bkaffee (?:trinken|gehen)\b""", """\bauf einen kaffee\b""", """\bkaffeetrinken\b"""),
        ScenarioType.RESTAURANT to rx(
            """\brestaurant\b""", """\bessen gehen\b""", """\bzum essen\b""", """\babendessen\b""", """\bpizza essen\b""", """\bzum italiener\b""",
            """\bsushi essen\b""", """\bdinner\b""",
        ),
        ScenarioType.WALK to rx("""\bspaziergang\b""", """\bspazieren\b""", """\bdurch den park\b""", """\bin den park\b""", """\beine runde (?:drehen|gehen|laufen)\b"""),
        ScenarioType.CITY to rx("""\bstadtbummel\b""", """\bbummeln\b""", """\bshoppen\b""", """\bin die (?:stadt|innenstadt)\b""", """\beinkaufsbummel\b"""),
        ScenarioType.TRIP to rx("""\bausflug\b""", """\bwandern\b""", """\bans meer\b""", """\bin die berge\b""", """\bpicknick\w*""", """\ban den see\b"""),
        ScenarioType.QUIET_EVENING to rx("""\b(?:ruhigen|gemütlichen|entspannten) abend\b""", """\bzusammen kochen\b"""),
    )

    /** Gemeinsamer Vorschlag: „lass uns“, „wollen wir“, „gehen wir“, „hast du Lust“, „ich lade dich … ein“ … */
    private val JOINT = rx(
        """\blass(?:t)? uns\b""", """\b(?:wollen|sollen|wolln) wir\b""", """\b(?:gehen|machen|fahren|treffen) wir\b""", """\bwir könnten\b""",
        """\bhast du lust\b""", """\blust,? (?:mit mir|zusammen)\b""", """\bkomm,? wir\b""", """\bich lade dich\b""",
        """\bwie wär(?:e|'s|s)? (?:es )?mit\b""", """\b(?:willst|möchtest|magst) du (?:mit mir|mit|zusammen)\b""", """\bkommst du mit\b""",
        """\bich (?:will|möchte|würde gern(?:e)?) (?:mit dir|zusammen)\b""", """\bgehst du mit mir\b""",
    )

    private val NEGATED = rx(
        """\bnicht\b""", """\bkein(?:e|en)?\b""", """\bnie\b""", """\blieber nicht\b""", """\bnö(?!\p{L})""", """\bnee\b""", """^\s*nein\b""",
    )
    private val PAST = rx("""\b(?:waren|war|gewesen|gestern|letztes mal|letzte woche|damals|neulich)\b""")
    private val CONDITIONAL = rx("""\bwenn\b""", """\bfalls\b""")

    /**
     * Mittlere Sicherheit: eigene Lust auf etwas mit Ort, aber ohne gemeinsamen Rahmen („Ich hätte Lust auf einen Kaffee“,
     * „Ein Spaziergang wäre jetzt schön“). Darauf fragt die Figur natürlich nach, statt direkt zu starten.
     */
    private val DESIRE = rx(
        """\bich hätte (?:so |echt |gerade |jetzt )?(?:lust|bock)\b""", """\bich hab(?:e)? (?:so |echt |gerade |jetzt )?(?:lust|bock)\b""",
        """\bich würde (?:so |jetzt |gerade )?gern(?:e)?\b""", """\bwäre (?:jetzt |gerade )?(?:schön|toll|nett|gemütlich)\b""",
        """\bich vermisse\b""", """\bmal wieder\b""",
    )

    /** Klares, kurzes Ja auf einen Vorschlag. Ohne Einschränkung („ja, aber nicht heute“ zählt nicht). */
    private val YES = rx(
        """^\s*(?:ja+|jap|jo|gern(?:e)?|sehr gern(?:e)?|klar|na klar|au ja|oh ja|okay|ok|unbedingt|auf jeden fall|super idee|gute idee|klingt gut|klingt toll|hört sich gut an|warum nicht|bin dabei|machen wir|los geht'?s)\b""",
    )
    private val YES_LIMIT = rx("""\baber\b""", """\bspäter\b""", """\bandermal\b""", """\bvielleicht\b""", """\birgendwann\b""", """\bmal sehen\b""")

    /** Höchstens so lang darf ein Ja sein, damit es klar auf den Vorschlag antwortet. */
    const val MAX_YES_LENGTH = 80

    private val SPLIT = Regex("""(?<=[.!?…])\s+|\n+""")

    /**
     * [text] deine Nachricht, [suggested] die Vorlage, die die Figur in ihrer letzten Antwort vorgeschlagen hat (oder null).
     * Liefert die Vorlage, für die ein Treffen angeboten werden soll, oder null.
     */
    fun detect(text: String, suggested: ScenarioType?): ScenarioType? {
        val t = text.trim()
        if (t.isEmpty()) return null
        // 1. Dein eigener, ausdrücklicher Wunsch mit Ort.
        wish(t)?.let { return it }
        // 2. Klares Ja direkt auf einen Vorschlag der Figur.
        if (suggested != null && suggested != ScenarioType.FREE && isYes(t)) return suggested
        return null
    }

    /** Erster Satz mit ausdrücklichem gemeinsamen Wunsch nach einem Erlebnis mit Ort, sonst null. */
    fun wish(text: String): ScenarioType? {
        for (s in text.trim().split(SPLIT)) {
            if (!JOINT.containsMatchIn(s)) continue
            if (NEGATED.containsMatchIn(s) || PAST.containsMatchIn(s) || CONDITIONAL.containsMatchIn(s)) continue
            PLACES.firstOrNull { it.second.containsMatchIn(s) }?.let { return it.first }
        }
        return null
    }

    /** Eigene Lust mit Ort, ohne gemeinsamen Rahmen (mittlere Sicherheit), sonst null. Nie bei Verneinung, Vergangenem, „wenn“, Frage nach anderen. */
    fun desire(text: String): ScenarioType? {
        if (wish(text) != null) return null
        for (s in text.trim().split(SPLIT)) {
            if (!DESIRE.containsMatchIn(s)) continue
            if (NEGATED.containsMatchIn(s) || PAST.containsMatchIn(s) || CONDITIONAL.containsMatchIn(s)) continue
            PLACES.firstOrNull { it.second.containsMatchIn(s) }?.let { return it.first }
        }
        return null
    }

    private val NO = rx(
        """^\s*(?:nein|nö(?!\p{L})|nee|ne(?!\p{L})|lieber nicht|keine lust|kein bock|eher nicht|heute nicht|ein andermal|vielleicht später|grad nicht|gerade nicht)""",
    )

    /** Klares Nein auf einen Vorschlag (am Anfang der Nachricht). */
    fun isNo(text: String): Boolean = NO.containsMatchIn(text.trim())

    /** Nennt der Text einen Ort oder eine Tätigkeit aus den Vorlagen? */
    fun mentionsPlace(text: String): Boolean = PLACES.any { it.second.containsMatchIn(text) }

    /** Klares Ja auf einen Vorschlag (kurz, ohne Einschränkung). */
    fun isYes(text: String): Boolean {
        val t = text.trim()
        return t.isNotEmpty() && t.length <= MAX_YES_LENGTH && YES.containsMatchIn(t) && !NEGATED.containsMatchIn(t) &&
            !YES_LIMIT.containsMatchIn(t) && !PAST.containsMatchIn(t)
    }

    /**
     * true, wenn der Text einen solchen Treffen-Wunsch enthält. Für die Ereigniserkennung: Ein Treffen-Wunsch ist Fiktion
     * und wird nie als echtes Vorhaben notiert.
     */
    fun matches(text: String): Boolean = wish(text) != null

    /**
     * Zugzeile bei mittlerer Sicherheit: Die Figur fragt in ihrer normalen Antwort kurz und natürlich, ob ihr das jetzt
     * zusammen (erfunden) machen wollt. Keine Technik, keine echte Verabredung, kein Drängen.
     */
    fun askLine(type: ScenarioType): String =
        "Der Nutzer hat Lust auf etwas wie „${type.label}“. Geh darauf ein und frag am Ende kurz und natürlich, ob ihr das jetzt " +
            "zusammen in einer kleinen erfundenen Szene machen wollt. Nicht drängen, keine echte Verabredung, kein echter Ort, keine Uhrzeit."
}
