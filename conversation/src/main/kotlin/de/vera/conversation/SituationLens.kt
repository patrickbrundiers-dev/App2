package de.vera.conversation

/**
 * Natural Chat Phase 2 (N1, docs/NATURAL_CHAT_PHASE1.md §4.1): Welche Art von Moment ist das, und wie lang und in welchem Ton
 * passt die Antwort? Reine Regeln auf der Nutzernachricht und der letzten Antwort der Figur, kein Modellaufruf. Ergebnis ist
 * höchstens **eine** Zugzeile. Ersetzt den bisherigen Längenhinweis des [StyleController].
 *
 * Vorrang: ernst/emotional > ausführlich erwünscht > Abschied > Bitte (Kontextlogik K2) > Angebot/Zusage > Bestätigung/Status > kurze Nachricht.
 * Erzählung, Erlebnis und Themenwechsel erkennen [ChatIntent] und [DialogueStateTracker]; dort gibt diese Klasse keine Zeile.
 */
object SituationLens {

    /** Interne Gesprächsarten (Auftrag §4.1), nie in der Oberfläche sichtbar. */
    enum class Kind { CASUAL_CHAT, DIRECT_QUESTION, REQUEST_OR_OFFER,
        /** Kontextlogik K2: Dein Gegenüber bittet die Figur um etwas („Könntest du mir am Wochenende helfen?“). */
        REQUEST,
        /** Dein Gegenüber macht ein Geheimnis oder eine Überraschung daraus („Das verrate ich dir noch nicht“). */
        SECRET, STATUS_UPDATE, EMOTIONAL_SUPPORT, DETAIL_WANTED, FAREWELL, SHORT, UNCLEAR }

    data class Input(
        val userText: String,
        /** Letzte Antwort der Figur (für „Ja, komm rüber“ auf ihre Bitte). */
        val lastAnswer: String? = null,
        val intent: DialogueStateTracker.Intent? = null,
        /** Ernstes Thema laut Zugprüfung (SeriousDetector). */
        val serious: Boolean = false,
        /** Figur hat eine feste Längeneinstellung: dann nur Ton, keine Länge. */
        val fixedLength: Boolean = false,
        /** Messenger-Chatgefühl (ADR-056): Antwort kommt als mehrere Blasen; „kurz“ heißt dann eine Blase. */
        val messenger: Boolean = false,
    )

    data class Result(val kind: Kind, val line: String?)

    private fun rx(vararg p: String) = Regex(p.joinToString("|") { "(?:$it)" }, RegexOption.IGNORE_CASE)

    /** Bitte der Figur in ihrer letzten Antwort („Hast du zufällig …?“, „Kannst du mir … leihen?“). */
    private val FIGURE_ASKS = rx(
        """\bhast du (?:zufällig|mal|vielleicht|noch)\b""", """\bkannst du mir\b""", """\bkönntest du\b""", """\bdarf ich (?:mir|mal|kurz)\b""",
        """\b(?:leihen|ausleihen|borgen)\b""", """\bwürdest du\b""",
    )
    /** Angebot oder Zusage des Gegenübers. */
    private val OFFER = rx(
        """\bkomm (?:(?:doch|einfach|ruhig|gern|gerne) )*(?:rüber|vorbei|hoch|runter)\b""", """\bkannst (?:du )?(?:dir |ihn |sie |es )*(?:holen|haben|abholen|ausleihen|leihen|vorbeikommen)\b""",
        """\b(?:klar|gern|gerne|kein problem),? (?:mach ich|kann ich|bring ich|hol ich)\b""", """\bich bring (?:dir )?(?:ihn|sie|es|das)\b""",
        """\bsteht (?:vor der tür|bereit)\b""", """\bich leg (?:dir )?(?:ihn|sie|es)\b""", """^\s*(?:ja|klar|na klar|sicher),? (?:hab ich|habe ich)\b""",
    )
    /** Kontextlogik K2: Bitte an die Figur. Nur mit klarem Bitt-Verb, damit „Kannst du kochen?“ eine Frage bleibt. */
    private val REQUEST = rx(
        """\b(?:kannst|könntest|würdest|magst|möchtest|willst) du mir\b.{0,80}?\b(?:helfen|aushelfen|leihen|ausleihen|geben|bringen|mitbringen|besorgen|einen gefallen tun)\b""",
        """\b(?:hilfst|hälfst) du mir\b""", """\b(?:hättest|hast) du (?:lust|zeit),? mir\b.{0,60}?\bzu helfen\b""",
        """\b(?:kannst|könntest|würdest) du (?:mal |bitte |vielleicht |eventuell )*(?:für mich|mit mir)\b.{0,60}?\b(?:helfen|backen|kochen|aufbauen|tragen|schauen|gucken|abholen)\b""",
        """\b(?:bräuchte|brauche) (?:mal )?(?:deine|ein bisschen) hilfe\b""",
    )
    /** Du hältst etwas zurück (Kuchen-Fall 2: Mara tat danach so, als hätte sie selbst das Geheimnis). */
    private val SECRET = rx(
        """\b(?:das |es )?verrat(?:e)? ich (?:dir )?(?:noch |jetzt |aber )?nicht\b""", """\bwird (?:noch )?nicht verraten\b""", """\b(?:ist|bleibt) (?:noch )?(?:ein |mein )?geheimnis\b""",
        """\blass dich überraschen\b""", """\bwirst du (?:schon )?(?:sehen|merken)\b""", """\bsag ich (?:dir )?(?:noch )?nicht\b""", """\bist eine überraschung\b""",
    )

    /** Angebot deines Gegenübers an die Figur („Ich kann dir das Rezept schicken“). */
    private val USER_OFFER = rx(
        """\bich (?:kann|könnte|würde|werde) dir\b.{0,60}?\b(?:schicken|geben|bringen|mitbringen|leihen|zeigen|helfen|vorbeibringen|ausdrucken)\b""",
        """\bich (?:schick|schicke|bring|bringe|geb|gebe|leih|leihe) dir\b""",
    )
    private val CONFIRM = rx(
        """^\s*(?:ok(?:ay)?|alles klar|passt|gut|super|perfekt|top|abgemacht|geht klar|machen wir so|deal)[.!]*\s*$""",
        """\bmachen wir so\b""", """^\s*(?:ok(?:ay)?|gut|alles klar),? (?:dann|machen|bis)\b""",
    )
    private val STATUS = rx(
        """^\s*bin (?:gleich|in \d+ minuten|kurz|jetzt|schon|wieder) (?:da|zurück|weg|unterwegs|zu hause|daheim|wieder da)\b""",
        """^\s*(?:bin|ich bin) (?:unterwegs|angekommen|zu hause|daheim|zurück)\b""", """^\s*tür ist (?:offen|auf)\b""", """^\s*(?:bin )?gleich wieder da\b""",
    )
    private val DETAIL = rx(
        """\b(?:ausführlich|genau|im detail|schritt für schritt|ganz genau)\b.{0,40}\b(?:erklär|erzähl|beschreib)""",
        """\b(?:erklär|erzähl|beschreib)\w* (?:mir )?(?:mal )?(?:bitte )?(?:ausführlich|genau|im detail|schritt für schritt)\b""",
    )
    private val EMOTION = rx(
        """\b(?:traurig|einsam|verzweifelt|überfordert|fertig mit den nerven|weinen|geweint|angst|panik|mies(?:en)? tag|beschissen|runtergemacht|gekränkt|verletzt|enttäuscht)\b""",
        """\b(?:mir geht'?s|es geht mir) (?:nicht gut|schlecht|mies|dreckig)\b""", """\b(?:gestorben|trennung|getrennt|gekündigt|krank)\b""",
    )

    const val LINE_OFFER = "Kleine Absprache: Nimm das Angebot direkt an, ein bis zwei kurze Sätze, so wie du eben schreibst. " +
        "Keine Nebentätigkeiten erzählen und keine übertriebene Begeisterung."
    const val LINE_REQUEST = "Dein Gegenüber bittet dich um etwas: Sag zuerst, ob du hilfst, so wie es zu dir passt (gern, vielleicht, leider nicht). " +
        "Danach höchstens eine Rückfrage, und nur zu etwas, das wirklich noch offen ist. Keine Begeisterungsfloskeln."
    const val LINE_SECRET = "Dein Gegenüber macht ein Geheimnis daraus und weiß es selbst, du nicht: Reagier neugierig oder neckend darauf, " +
        "zum Beispiel mit einer Vermutung. Tu nicht so, als wüsstest du es oder als hättest du selbst ein Geheimnis."
    const val LINE_CONFIRM = "Kurze Bestätigung: knapp reagieren, die Absprache nicht wiederholen."
    const val LINE_STATUS = "Kurze Mitteilung: kurz und natürlich antworten, ohne etwas dazuzuerzählen."
    const val LINE_EMOTION = "Hier geht es um etwas, das dein Gegenüber beschäftigt: Nimm dir Raum für eine echte Reaktion, nicht knapp abfertigen und keine Floskeln."
    const val LINE_DETAIL = "Dein Gegenüber möchte es ausführlich: Antworte ruhig ausführlich und gründlich, in normalen Sätzen."
    const val LINE_FAREWELL = "Kurz verabschieden, ein bis zwei Sätze."
    const val LINE_SHORT = "Die Nachricht ist kurz: Antworte kurz, ein bis zwei Sätze reichen."
    const val LINE_SHORT_MESSENGER = "Die Nachricht ist kurz: Antworte kurz, eine kurze Nachricht reicht, höchstens zwei."

    /** Die Figur hat in ihrer letzten Antwort um etwas gebeten (eine Frage mit Bitte, egal an welcher Stelle). */
    private fun figureAsked(answer: String): Boolean =
        Regex("""[^.!?…\n]*\?""").findAll(answer).any { FIGURE_ASKS.containsMatchIn(it.value) }

    fun classify(i: Input): Kind {
        val t = i.userText.trim()
        val words = StyleController.words(t)
        return when {
            i.serious || EMOTION.containsMatchIn(t) -> Kind.EMOTIONAL_SUPPORT
            DETAIL.containsMatchIn(t) -> Kind.DETAIL_WANTED
            i.intent == DialogueStateTracker.Intent.FAREWELL -> Kind.FAREWELL
            // Anschlussfragen R1: Rückfrage/Nachfrage („ja und du“) ist eine Frage, keine Bestätigung; die Zugzeile kommt vom Tracker.
            i.intent == DialogueStateTracker.Intent.ASK_BACK || i.intent == DialogueStateTracker.Intent.CLARIFY -> Kind.DIRECT_QUESTION
            SECRET.containsMatchIn(t) -> Kind.SECRET
            REQUEST.containsMatchIn(t) && !USER_OFFER.containsMatchIn(t) -> Kind.REQUEST
            OFFER.containsMatchIn(t) || USER_OFFER.containsMatchIn(t) || (i.lastAnswer?.let(::figureAsked) == true &&
                words <= 10 && Regex("""^\s*(?:ja|klar|na klar|sicher|gern|gerne|logo|türlich)\b""", RegexOption.IGNORE_CASE).containsMatchIn(t)) -> Kind.REQUEST_OR_OFFER
            CONFIRM.containsMatchIn(t) && words <= 6 -> Kind.STATUS_UPDATE
            STATUS.containsMatchIn(t) -> Kind.STATUS_UPDATE
            t.endsWith("?") || i.intent in DialogueStateTracker.QUESTIONS -> Kind.DIRECT_QUESTION
            words <= 4 && i.intent != DialogueStateTracker.Intent.CONTINUE -> Kind.SHORT
            else -> Kind.CASUAL_CHAT
        }
    }

    fun read(i: Input): Result {
        val kind = classify(i)
        val t = i.userText.trim()
        val line = when (kind) {
            Kind.EMOTIONAL_SUPPORT -> LINE_EMOTION
            Kind.DETAIL_WANTED -> LINE_DETAIL
            Kind.FAREWELL -> LINE_FAREWELL.takeUnless { i.fixedLength }
            Kind.REQUEST -> LINE_REQUEST
            Kind.SECRET -> LINE_SECRET
            Kind.REQUEST_OR_OFFER -> LINE_OFFER
            Kind.STATUS_UPDATE -> if (CONFIRM.containsMatchIn(t)) LINE_CONFIRM else LINE_STATUS
            Kind.SHORT -> (if (i.messenger) LINE_SHORT_MESSENGER else LINE_SHORT).takeUnless { i.fixedLength }
            else -> null
        }
        return Result(kind, line)
    }
}
