package de.vera.conversation

/**
 * Gesprächszustand (Chatverlauf 2.0 Phase B, ADR-048): Worüber wird gerade geredet, was war das Thema davor, welche Frage
 * ist noch offen, und was will die letzte Nachricht. Nur Regeln, kein Modell, deterministisch.
 *
 * Der Tracker deutet keine Sprache für das Modell. Er liefert Anker aus dem, was wirklich geschrieben wurde, und verbietet
 * das Raten, wenn ein Bezug („das andere“, „der Termin“) nicht eindeutig ist.
 */
object DialogueStateTracker {

    enum class Intent {
        GREETING, FAREWELL, ASK, FOLLOW_UP, CONTINUE, CORRECTION, REFERENCE_PAST, TOPIC_SWITCH, SHARE, SMALLTALK,
        /** Anschlussfragen R1: Rückfrage („ja und du?“, „und bei dir?“) – dein Gegenüber fragt dasselbe zurück. */
        ASK_BACK,
        /** Anschlussfragen R1: kurze Nachfrage zur letzten Nachricht der Figur („warum denn?“, „wie meinst du das?“). */
        CLARIFY,
    }

    /** Absichten, die eine Frage an die Figur sind (für offene Fragen und die Situationszeile). */
    val QUESTIONS: Set<Intent> = setOf(Intent.ASK, Intent.ASK_BACK, Intent.CLARIFY)

    /** Gespeicherter Zustand eines Gesprächs (Tabelle `conversation_state`, v13). */
    data class State(
        val topicTerms: List<String> = emptyList(),
        /** Kurztext des Themas (der Satz, mit dem es begann, gekürzt). */
        val topicLabel: String = "",
        val previousTerms: List<String> = emptyList(),
        val previousLabel: String = "",
        /** Deine Frage, auf die VERA noch nicht eingegangen ist. */
        val openUserQuestion: String? = null,
        /** VERAs Frage, auf die du noch nicht eingegangen bist. */
        val openCharacterQuestion: String? = null,
        val lastIntent: Intent? = null,
        val lastUserAt: Long = 0,
        val lastCharacterAt: Long = 0,
        /** Beginn des laufenden Gesprächsabschnitts (nach der letzten Pause ab einigen Stunden). */
        val sessionStartedAt: Long = 0,
    )

    private val opt = setOf(RegexOption.IGNORE_CASE)
    private fun rx(vararg p: String) = Regex(p.joinToString("|") { "(?:$it)" }, opt)

    private val INTENTS: List<Pair<Intent, Regex>> = listOf(
        Intent.CORRECTION to rx(
            """^\s*(?:nein|nee|ne),? (?:ich mein(?:e|te)|das (?:andere|meinte ich nicht))""", """\bich meinte (?:eigentlich|das andere|nicht)\b""",
            """\bdas andere\b""", """^\s*(?:nicht das|falsch verstanden)\b""", """\bdu hast mich falsch verstanden\b""",
        ),
        Intent.REFERENCE_PAST to rx(
            """\bhatte ich dir (?:\p{L}+ ){0,3}(?:erzählt|gesagt|geschrieben)\b""", """\bwie war das (?:noch ?mal|nochmal) mit\b""",
            """\bweißt du noch\b""", """\berinnerst du dich\b""", """\bwie ich (?:dir )?(?:schon )?(?:erzählt|gesagt) habe\b""",
            """\bwovon ich (?:dir )?erzählt hab""",
        ),
        Intent.FOLLOW_UP to rx(
            """\bund (?:was ist )?daraus geworden\b""", """\bwas ist daraus geworden\b""", """^\s*und (?:dann|weiter|jetzt)\??\s*$""",
            """^\s*(?:und )?wie ging(?:'s| es) weiter""", """^\s*was (?:passiert|kommt) dann\b""",
        ),
        Intent.CONTINUE to rx(
            """\bmach (?:ruhig |einfach )?weiter\b""", """\berzähl (?:ruhig |doch )?weiter\b""", """^\s*weiter\.?!?\s*$""", """^\s*(?:ja,? )?und\?\s*$""",
        ),
        Intent.TOPIC_SWITCH to rx(
            """\banderes thema\b""", """\bwas anderes\b""", """^\s*übrigens\b""", """\bmal ganz was anderes\b""", """^\s*ach,? (?:übrigens|apropos)\b""",
        ),
        Intent.FAREWELL to rx(
            """\b(?:gute nacht|schlaf gut|bis morgen|bis später|bis bald|ich muss (?:jetzt )?los|tschüss|ciao|ich geh(?:e)? (?:jetzt )?(?:schlafen|ins bett))\b""",
        ),
        Intent.GREETING to rx(
            """^\s*(?:hallo|hi|hey|huhu|moin|servus|guten (?:morgen|tag|abend))\b""", """^\s*na,? (?:du|wie geht'?s)""",
        ),
    )

    // Anschlussfragen R1: nur kurze Nachrichten (bis MAX_FOLLOW_WORDS Wörter), damit eine lange Erzählung mit „und du?“ am
    // Ende ihre eigene Einordnung behält.
    private val ASK_BACK_RX = rx(
        """\b(?:und|aber) (?:du|dir|dich|bei dir|selbst|selber|du so|bei dir so)\s*[?!.…]*\s*$""",
        """\bwie (?:war|ist|läuft|lief)(?:'s| es| das)? (?:denn )?bei dir\b""", """\bund wie geht(?:'s| es) dir\b""",
        """\bund was machst du (?:so|heute|gerade)\b""", """\bwas ist mit dir\b""",
    )
    private val CLARIFY_RX = rx(
        """^\s*(?:und |aber )?(?:warum|wieso|weshalb|wie|wann|wo|wer|was|womit|wohin)(?: denn| genau| das| nicht| so)*\s*\?*\s*$""",
        """^\s*(?:wie|was) meinst du (?:das|damit|genau)\b""", """^\s*was heißt das\b""", """^\s*inwiefern\b""",
        """^\s*und was (?:steht|hast du) (?:\p{L}+ ){0,2}(?:an|vor)\b""", """^\s*(?:echt|wirklich|ernsthaft|ach ja|ach so)\s*\?+\s*$""",
        """^\s*(?:wann|wo|wie|warum|wieso) (?:genau|denn)\b""",
        // „Warum so früh?“: kurzes Warum (bis drei Wörter) fragt fast immer nach dem eben Gesagten.
        """^\s*(?:und |aber )?(?:warum|wieso|weshalb)(?:\s+\p{L}+){0,2}\s*\?*\s*$""",
    )
    const val MAX_FOLLOW_WORDS = 8

    private val STOP = setOf(
        "ich", "du", "er", "sie", "es", "wir", "ihr", "mir", "mich", "dir", "dich", "uns", "euch", "sich", "und", "oder", "aber", "dass", "das",
        "die", "der", "den", "dem", "des", "ein", "eine", "einen", "einem", "einer", "nicht", "kein", "keine", "auch", "noch", "schon", "mal",
        "ganz", "sehr", "echt", "jetzt", "heute", "morgen", "gestern", "dann", "denn", "doch", "halt", "eben", "wie", "was", "wer", "wo",
        "warum", "wieso", "weil", "wenn", "ob", "mit", "von", "für", "über", "unter", "auf", "aus", "bei", "nach", "zum", "zur", "habe", "hab",
        "hast", "hat", "haben", "bin", "bist", "ist", "sind", "war", "waren", "wird", "werde", "wurde", "kann", "kannst", "muss", "will",
        "möchte", "würde", "gerade", "wirklich", "einfach", "irgendwie", "vielleicht", "immer", "nie", "viel", "mehr", "etwas", "nichts",
        "alles", "hier", "dort", "diese", "dieser", "dieses", "meine", "mein", "deine", "dein", "seine", "ihre", "eigentlich", "erzählt",
        "erzähl", "weiter", "andere", "anderes", "meinte", "meine", "thema", "haha", "okay", "voll", "total", "wieder", "bisschen", "richtig", "gut", "schön", "danke", "bitte", "klar",
    )

    fun intent(text: String): Intent {
        INTENTS.firstOrNull { it.second.containsMatchIn(text) }?.let { return it.first }
        val t = text.trim()
        val short = t.split(Regex("\\s+")).count { it.any(Char::isLetterOrDigit) } <= MAX_FOLLOW_WORDS
        if (short && ASK_BACK_RX.containsMatchIn(t)) return Intent.ASK_BACK
        if (short && CLARIFY_RX.containsMatchIn(t)) return Intent.CLARIFY
        return when {
            t.endsWith("?") -> Intent.ASK
            terms(t).size >= 3 -> Intent.SHARE
            else -> Intent.SMALLTALK
        }
    }

    /** Schlüsselwörter (klein, ab 4 Buchstaben, ohne Füllwörter), in Reihenfolge, ohne Doppelte. */
    fun terms(text: String): List<String> =
        text.lowercase().replace(Regex("""\(\(.*?\)\)|\*[^*]*\*"""), " ").split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length >= 4 && it !in STOP }.map(::stem).distinct()

    /** Grobe Wortstammbildung, damit „Termin“/„Termins“/„Termine“ zusammenfallen. */
    private fun stem(w: String): String = when {
        w.length > 6 && w.endsWith("en") -> w.dropLast(2)
        w.length > 5 && (w.endsWith("es") || w.endsWith("er")) -> w.dropLast(2)
        w.length > 5 && (w.endsWith("e") || w.endsWith("s") || w.endsWith("n")) -> w.dropLast(1)
        else -> w
    }

    private fun overlap(a: Collection<String>, b: Collection<String>): Int = a.count { it in b }

    private fun label(text: String): String = text.trim().replace(Regex("\\s+"), " ").let { if (it.length > 80) it.take(77).trimEnd() + " …" else it }

    /** Ergebnis eines Nutzerzugs: neuer Zustand und die Absicht. */
    data class UserTurn(val state: State, val intent: Intent, val topicChanged: Boolean)

    /** Nutzernachricht einordnen und den Zustand fortschreiben (vor der Antwort). */
    fun onUser(prev: State, text: String, at: Long): UserTurn {
        val intent = intent(text)
        val words = terms(text)
        val newSession = prev.lastUserAt == 0L && prev.lastCharacterAt == 0L ||
            at - maxOf(prev.lastUserAt, prev.lastCharacterAt) >= TimeLens.MARK_GAP_MILLIS
        val shared = overlap(words, prev.topicTerms)
        val switch = intent == Intent.TOPIC_SWITCH ||
            (intent in setOf(Intent.SHARE, Intent.ASK) && words.size >= 2 && shared == 0 && prev.topicTerms.isNotEmpty()) ||
            (newSession && words.size >= 2 && shared == 0)
        val stays = intent in setOf(Intent.FOLLOW_UP, Intent.CONTINUE, Intent.CORRECTION, Intent.REFERENCE_PAST, Intent.FAREWELL, Intent.GREETING, Intent.SMALLTALK, Intent.ASK_BACK, Intent.CLARIFY)
        val state = when {
            switch && !stays && words.isNotEmpty() -> prev.copy(
                previousTerms = prev.topicTerms, previousLabel = prev.topicLabel,
                topicTerms = words.take(MAX_TERMS), topicLabel = label(text),
            )
            words.isNotEmpty() && intent != Intent.CORRECTION -> prev.copy(
                topicTerms = (words + prev.topicTerms).distinct().take(MAX_TERMS),
                topicLabel = prev.topicLabel.ifEmpty { label(text) },
            )
            else -> prev
        }
        val topicChanged = state.topicLabel != prev.topicLabel && prev.topicLabel.isNotEmpty()
        return UserTurn(
            state.copy(
                lastIntent = intent,
                lastUserAt = at,
                sessionStartedAt = if (newSession) at else prev.sessionStartedAt.takeIf { it > 0 } ?: at,
                // Eine neue Frage von dir ersetzt die alte; jede Antwort auf VERAs Frage erledigt sie.
                openUserQuestion = if (intent in QUESTIONS || text.trim().endsWith("?")) label(text) else prev.openUserQuestion,
                openCharacterQuestion = null,
            ),
            intent,
            topicChanged,
        )
    }

    /** Nach VERAs fertiger Antwort: ihre Frage merken, deine Frage gilt als beantwortet. */
    fun onCharacter(prev: State, answer: String, at: Long): State {
        val speech = answer.replace(Regex("""\(\(.*?\)\)|\*[^*]*\*"""), " ").trim()
        val question = Regex("""[^.!?…\n]*\?""").findAll(speech).lastOrNull()?.value?.trim()?.takeIf { speech.trimEnd().endsWith("?") }
        return prev.copy(
            openUserQuestion = null,
            openCharacterQuestion = question?.let(::label),
            lastCharacterAt = at,
        )
    }

    /**
     * Zeilen für den Zugkontext. Nur, wenn sie etwas beitragen: bei Rückbezug, Korrektur oder Themenwechsel; sonst leer,
     * damit der Prompt kurz bleibt. [candidates]: weitere Anker aus gespeicherten Ereignissen (Phase D), schon passend gefiltert.
     */
    fun promptLines(turn: UserTurn, prev: State, text: String, candidates: List<String> = emptyList()): List<String> {
        val s = turn.state
        return when (turn.intent) {
            Intent.CORRECTION -> listOf(
                if (prev.previousLabel.isNotEmpty() && prev.topicLabel.isNotEmpty())
                    "Dein Gegenüber korrigiert dich. Vorher ging es um „${prev.topicLabel}“, davor um „${prev.previousLabel}“. " +
                        "Ist nicht klar, was gemeint ist, frag kurz nach, statt zu raten."
                else "Dein Gegenüber korrigiert dich. Nimm die Korrektur an, ohne dich lange zu entschuldigen. Ist unklar, was gemeint ist, frag kurz nach.",
            )
            Intent.FOLLOW_UP, Intent.CONTINUE -> listOfNotNull(
                prev.topicLabel.takeIf { it.isNotEmpty() }?.let { "Dein Gegenüber will beim aktuellen Thema bleiben („$it“). Mach dort weiter, ohne neu anzufangen." },
            )
            Intent.REFERENCE_PAST -> {
                val shared = terms(text)
                val matches = candidates.ifEmpty { listOfNotNull(prev.topicLabel.takeIf { overlap(terms(it), shared) > 0 }, prev.previousLabel.takeIf { overlap(terms(it), shared) > 0 }) }
                when {
                    matches.size == 1 -> listOf("Dein Gegenüber bezieht sich auf etwas Früheres. Gespeichert ist dazu: ${matches.single()}. Bleib bei dem, was dort steht, und erfinde keine Einzelheiten.")
                    matches.size > 1 -> listOf("Dein Gegenüber bezieht sich auf etwas Früheres; infrage kommen: ${matches.take(3).joinToString("; ")}. Wenn unklar ist, was gemeint ist, frag kurz nach.")
                    else -> listOf("Dein Gegenüber bezieht sich auf etwas Früheres, das du nicht sicher weißt. Gib nicht vor, dich zu erinnern; frag ehrlich nach.")
                }
            }
            // Nur ein ausdrücklicher Wechsel („übrigens“, „anderes Thema“) bekommt eine Zeile. Ein Wechsel, der nur aus fehlenden
            // gemeinsamen Wörtern geschlossen wird, war im Gerätelauf (N12, build-393) meist keiner („langer Tag“ → „Drucker
            // ausgefallen“) und kostete die Fortsetzung der Laufzeit. Der Zustand merkt sich das Thema trotzdem (für Rückbezüge).
            Intent.TOPIC_SWITCH -> listOfNotNull(
                "Neues Thema. Lass das alte ruhen und geh auf das neue ein.",
                prev.openCharacterQuestion?.let { "Deine letzte Frage („$it“) ist offen geblieben; stell sie nicht gleich noch einmal." },
            )
            // Anschlussfragen R1 (Mara-Fall „ja und du“): ohne diese Zeile wiederholte die Figur ihre letzte Nachricht.
            Intent.ASK_BACK -> listOf(LINE_ASK_BACK)
            Intent.CLARIFY -> listOf(LINE_CLARIFY)
            else -> emptyList()
        }
    }

    const val LINE_ASK_BACK = "Dein Gegenüber fragt dich dasselbe zurück. Erzähl kurz von dir, ohne deine letzte Nachricht zu wiederholen."
    const val LINE_CLARIFY = "Dein Gegenüber fragt zu deiner letzten Nachricht nach. Beantworte genau das, kurz und direkt, ohne sie zu wiederholen."

    const val MAX_TERMS = 12
}
