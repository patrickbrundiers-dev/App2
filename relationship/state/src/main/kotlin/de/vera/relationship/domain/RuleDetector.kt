package de.vera.relationship.domain

import de.vera.relationship.state.RelationshipRules

/**
 * Stufe A der Ereigniserkennung (Bericht Phase 1 §5.3): feste Muster in der Nutzernachricht, deterministisch und
 * sofort. Lieber zu wenig als zu viel: Ein verpasstes Ereignis kostet nichts, ein falsches verändert die Beziehung.
 * Jeder Vorschlag trägt das wörtliche Zitat als Beleg; ob er gilt, entscheidet danach der [EventValidator].
 */
object RuleDetector {
    private fun rx(vararg parts: String) = Regex(parts.joinToString("|") { "(?:$it)" }, RegexOption.IGNORE_CASE)

    private val patterns: List<Pair<EventType, Regex>> = listOf(
        EventType.APOLOGY to rx(
            """\btut mir (echt |wirklich |so |sehr )?leid\b""", """\bentschuldig(e|ung)\b""", """\bsorry\b""",
            """\bverzeih(st)?\b""", """\bwar nicht so gemeint\b""",
        ),
        EventType.EXPLANATION to rx(
            """\bich war (einfach |echt |total |so )?(gestresst|müde|genervt|überfordert|schlecht drauf)\b""",
            """\bdas lag (daran|an)\b""", """\bder grund (war|ist)\b""", """\bich meinte (eigentlich|damit)\b""",
        ),
        EventType.PERSPECTIVE_SHARED to rx(
            """\bich (kann )?(gut |total )?verstehe?n?,? (dass|dich|warum|wieso)\b""", """\baus deiner sicht\b""",
            """\bdas hat dich (bestimmt |sicher )?verletzt\b""", """\bdu hast recht,? (das|es) war\b""",
        ),
        EventType.SOLUTION_FOUND to rx(
            """\blass uns (abmachen|ausmachen|vereinbaren)\b""", """\b(beim )?nächste[ns]? mal (sage|mache|achte|frage)\b""",
            """\bwir machen (es|das) (ab jetzt|künftig|in zukunft) so\b""", """\babgemacht\b""",
        ),
        EventType.PROMISE_KEPT to rx("""\bwie versprochen\b""", """\bhab(e)? ich (dir )?(doch )?versprochen\b"""),
        EventType.PROMISE_MADE to rx(
            """\bich verspreche\b""", """\bich melde mich (morgen|später|heute abend|nachher)\b""",
            """\bich erzähl(e)? dir (morgen|später|nachher)\b""",
        ),
        EventType.DISAGREEMENT_RESPECTFUL to rx(
            """\bich sehe das (etwas |ganz |ein bisschen )?anders\b""", """\bda bin ich (anderer|nicht deiner) meinung\b""",
            """\bda muss ich (dir )?widersprechen\b""", """\bich finde (das|es) (eigentlich )?nicht\b""",
        ),
        EventType.HONEST_TALK to rx(
            """\behrlich gesagt\b""", """\bum ehrlich zu sein\b""", """\bich muss dir (was|etwas) (sagen|gestehen)\b""",
            """\bdas fällt mir schwer zu sagen\b""",
        ),
        // Erwachsenenmodus 2.0 M5: Komplimente und Flirt (nur Wirkung auf „Anziehung“, nie auf eine Grenze).
        EventType.FLIRT to rx(
            """\bdu bist (so |echt |wirklich |total |einfach )?(süß|hübsch|schön|wunderschön|sexy|heiß|attraktiv|bezaubernd)(?!\p{L})""",
            """\bdu siehst (so |echt |wirklich )?(gut|süß|hübsch|toll|umwerfend|wunderschön) aus(?!\p{L})""",
            """\bich vermisse dich(?!\p{L})""", """\bich denk(e)? (oft |ständig |immer )?an dich(?!\p{L})""",
            """\bdein lächeln(?!\p{L})""", """\b(kuss|küsschen)(?!\p{L})""",
        ),
        EventType.PERSONAL_SHARE to rx(
            """\bich fühle mich\b""", """\bich habe? angst\b""", """\bich mache mir sorgen\b""",
            """\bmir geht es (gerade |heute |echt |nicht so )?(gut|schlecht|mies|nicht gut)\b""",
            """\bmeine? (mutter|mama|vater|papa|schwester|bruder|oma|opa|tochter|sohn|freundin|kollegin|kollege|chef(in)?)\b""",
            """\b(auf|bei) der arbeit\b""",
        ),
    )

    /** [personalNoted]: das Gedächtnis hat aus dieser Nachricht etwas Persönliches übernommen (FactExtractor). */
    fun detect(text: String, personalNoted: Boolean = false): List<EventProposal> {
        if (RelationshipRules.isRude(text)) {
            return listOf(EventProposal(EventType.RUDE, text.take(40), EventSource.RULE, "Verletzende Bemerkung"))
        }
        val found = patterns.mapNotNull { (type, rx) ->
            rx.find(text)?.let {
                // Flirt ohne Zitat in der Timeline: nur die Art, nie der Wortlaut.
                if (type == EventType.FLIRT) EventProposal(type, it.value, EventSource.RULE, type.label)
                else EventProposal(type, it.value, EventSource.RULE, sentenceAround(text, it.range.first))
            }
        }.toMutableList()
        if (personalNoted && found.none { it.type == EventType.PERSONAL_SHARE }) {
            found += EventProposal(EventType.PERSONAL_SHARE, text.take(60), EventSource.RULE, sentenceAround(text, 0))
        }
        // Ein Versprechen einlösen schließt ein neues in derselben Nachricht nicht aus, Entschuldigung und Erklärung
        // dürfen gemeinsam kommen; die Reihenfolge oben ist zugleich die Priorität (höchstens 3 je Nachricht).
        return found
    }

    /** Der Satz rund um einen Treffer, als kurze Beschreibung für Timeline und Kontext. */
    fun sentenceAround(text: String, index: Int): String {
        val start = text.lastIndexOfAny(charArrayOf('.', '!', '?', '\n'), (index - 1).coerceAtLeast(0)).let { if (it < 0 || index == 0) 0 else it + 1 }
        val endIdx = text.indexOfAny(charArrayOf('.', '!', '?', '\n'), index).let { if (it < 0) text.length else it + 1 }
        return text.substring(start, endIdx).trim().take(120)
    }
}
