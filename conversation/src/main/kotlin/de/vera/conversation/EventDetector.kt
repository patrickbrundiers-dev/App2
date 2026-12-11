package de.vera.conversation

import de.vera.memory.ChatEventStore
import java.time.ZoneId

/**
 * Ereigniserkennung 2.0 (Chatverlauf 2.0 Phase D, ADR-048): Termine, Vorhaben, Neuigkeiten und Zusagen der Figur aus
 * dem Text, nur über feste Muster. Lieber verpassen als falsch erkennen. Ergänzt den `RuleDetector` der Beziehung
 * (Entschuldigung, Versprechen, …), ersetzt ihn nicht.
 *
 * Übersprungen werden Fragen, Konjunktive („wenn“, „würde“, „vielleicht“) und Verneinungen („kein Termin“).
 */
object EventDetector {

    data class Found(
        val type: ChatEventStore.Type,
        val summary: String,
        val terms: List<String>,
        val occursAt: Long?,
        val precision: ChatEventStore.Precision,
        /** Kurzfristige Ankündigung der Figur (Natural Chat N4): verfällt nach [ERRAND_HOURS] Stunden. */
        val errand: Boolean = false,
    )

    /** Was eine Nachricht mit offenen Punkten macht. */
    sealed interface Update {
        val eventId: String
        data class Done(override val eventId: String) : Update
        data class Cancelled(override val eventId: String) : Update
        /** Verschoben: alter Punkt überholt, neuer wird angelegt und verknüpft. */
        data class Moved(override val eventId: String, val replacement: Found) : Update
    }

    private val opt = setOf(RegexOption.IGNORE_CASE)
    private fun rx(vararg p: String) = Regex(p.joinToString("|") { "(?:$it)" }, opt)

    private val SPLIT = Regex("""(?<=[.!?…])\s+|\n+""")
    private val HYPOTHETICAL = rx("""\b(wenn|falls|würde|würdest|wäre|hätte|vielleicht|angenommen|stell dir mal vor|könnte)\b""")
    private val NEGATED = rx("""\bkein(?:en|e)? (?:termin|plan|zeit)\b""", """\bnicht (?:mehr )?(?:hin|da)\b""", """\bdoch nicht\b""")
    private val FIRST_PERSON = rx("""\b(ich|wir|mein|meine|meinen|mir|mich)\b""")

    private val APPOINTMENT_WORDS = rx(
        """\btermin\w*""", """\barzt\w*""", """\bzahnarzt\w*""", """(?<!\p{L})ärztin\b""", """\bvorstellungsgespräch\w*""", """\bbewerbungsgespräch\w*""",
        """\bprüfung\w*""", """\bklausur\w*""", """\bmeeting\w*""", """\bbesprechung\w*""", """\bgeburtstag\w*""", """\bhochzeit\w*""",
        """\bflug\b""", """\bdate\b""", """\boperation\b""", """\bop\b""", """\bbehörde\b""", """\bamt\b""", """\bpräsentation\w*""",
        """\bkonzert\w*""", """\bumzug\b""", """\bfriseur\w*""", """\btraining\b""", """\bfeier\b""", """\bparty\b""", """\bschicht\b""",
    )
    private val PLAN = rx(
        """\bich (?:will|werde|muss|möchte|plane|wollte)\b""", """\bich hab(?:e)? vor\b""", """\bwir (?:wollen|werden|müssen|fahren|gehen|fliegen)\b""",
        """\bich (?:fahre|fliege|gehe|treffe|besuche)\b""",
        // Umgestellte Wortfolge („Am Samstag gehe ich klettern“, „Morgen fahren wir“), im Deutschen der Normalfall nach Zeitangaben.
        """\b(?:will|werde|muss|möchte|plane|fahre|fliege|gehe|treffe|besuche) ich\b""", """\b(?:wollen|werden|müssen|fahren|gehen|fliegen) wir\b""",
        // Gemeinsame Absprache (Kuchen-Fall 2: „dann haben wir Samstag ab 14 Uhr einen Backtag“). Zählt nur mit Datum in der Zukunft.
        """\b(?:haben|machen|treffen|sehen|backen|kochen) wir\b""", """\bwir (?:haben|machen|treffen|sehen|backen|kochen)\b""",
    )
    private val NEWS = rx(
        """\bich hab(?:e)? (?:endlich |gerade |heute |jetzt )?(?:den job|die stelle|eine neue stelle|einen neuen job|die prüfung bestanden|bestanden|gekündigt|eine (?:neue )?wohnung|meinen führerschein)\b""",
        """\bich bin (?:jetzt |endlich |gerade )?(?:umgezogen|befördert|verlobt|krank geschrieben|krankgeschrieben|in rente|arbeitslos)\b""",
        """\bich wurde (?:befördert|gekündigt|entlassen)\b""", """\bwir haben uns getrennt\b""", """\bich habe mich getrennt\b""",
        """\bstell dir vor,? ich\b""",
    )
    private val CHARACTER_PROMISE = rx(
        """\bich (?:frag|frage) dich (?:morgen|später|nachher|dann)\b""", """\b(?:frag|frage) ich dich (?:morgen|später|nachher|dann)\b""",
        """\bich (?:erinnere|erinner) dich\b""",
        """\bich denk(?:e)? (?:morgen |später )?(?:an dich|dran)\b""", """\berzähl(?:e)? (?:mir|du mir) (?:morgen|später|dann)\b""",
    )
    private val DONE = rx(
        """\b(?:war|lief|ging) (?:echt |richtig |total |ganz |super |ziemlich )?(?:gut|okay|ok|schlecht|super|toll|mies|anstrengend|schön|furchtbar)\b""",
        """\bhab(?:e)? (?:es|ich|das) (?:endlich )?(?:hinter mir|geschafft)\b""", """\bist (?:vorbei|erledigt|geschafft)\b""", """\bhat (?:gut )?geklappt\b""",
        """\bbestanden\b""", """\bdurchgefallen\b""", """\berledigt\b""", """\bhinter mir\b""",
    )
    private val CANCELLED = rx("""\babgesagt\b""", """\bfällt aus\b""", """\bausgefallen\b""", """\bdoch nicht\b""", """\bstorniert\b""")
    private val MOVED = rx("""\bverschoben\b""", """\bverlegt\b""", """\bauf (?:morgen|übermorgen|nächste woche|montag|dienstag|mittwoch|donnerstag|freitag|samstag|sonntag)\b""")

    private val TIME_TERMS = setOf("morgen", "heute", "gestern", "übermorgen", "woche", "nächst", "nächste", "montag", "dienstag", "mittwoch",
        "donnerstag", "freitag", "samstag", "sonntag", "abend", "mittag", "früh", "nachmittag", "vormittag")

    fun sentences(text: String): List<String> = text.split(SPLIT).map { it.trim() }.filter { it.length >= 6 }

    private fun eventTerms(sentence: String) = DialogueStateTracker.terms(sentence).filter { t -> TIME_TERMS.none { t.startsWith(it) } && !t.all(Char::isDigit) }

    private fun summaryOf(sentence: String) = sentence.replace(Regex("\\s+"), " ").let { if (it.length > 160) it.take(157).trimEnd() + " …" else it }

    /** Deine Nachricht: neue Termine, Vorhaben, Neuigkeiten. [at] = Zeitpunkt der Nachricht. */
    fun fromUser(text: String, at: Long, zone: ZoneId = ZoneId.systemDefault()): List<Found> {
        val out = mutableListOf<Found>()
        for (s in sentences(text)) {
            if (s.trimEnd().endsWith("?") || HYPOTHETICAL.containsMatchIn(s) || NEGATED.containsMatchIn(s)) continue
            if (!FIRST_PERSON.containsMatchIn(s) && !APPOINTMENT_WORDS.containsMatchIn(s)) continue
            val refs = TimeLens.resolve(s, at, zone)
            val dated = refs.firstOrNull { it.day != null }
            val terms = eventTerms(s)
            if (terms.isEmpty()) continue
            val today = TimeLens.day(at, zone)
            val future = dated?.day?.let { !it.isBefore(today) } ?: false
            val (occurs, precision) = when {
                dated != null -> dated.epochMillis(zone) to precisionOf(dated.precision)
                refs.isNotEmpty() -> null to ChatEventStore.Precision.VAGUE
                else -> null to ChatEventStore.Precision.NONE
            }
            val type = when {
                NEWS.containsMatchIn(s) -> ChatEventStore.Type.NEWS
                APPOINTMENT_WORDS.containsMatchIn(s) && (future || (dated == null && refs.isNotEmpty())) && FIRST_PERSON.containsMatchIn(s) -> ChatEventStore.Type.APPOINTMENT
                PLAN.containsMatchIn(s) && (future || (dated == null && refs.isNotEmpty())) -> ChatEventStore.Type.PLAN
                else -> null
            } ?: continue
            if (type == ChatEventStore.Type.NEWS) {
                out += Found(type, summaryOf(s), terms, at, ChatEventStore.Precision.DAY)
            } else {
                out += Found(type, summaryOf(s), terms, occurs, precision)
            }
            if (out.size >= MAX_PER_MESSAGE) break
        }
        return out
    }

    /**
     * Natural Chat (N4): kurzfristige Ankündigungen der Figur („Bin gleich bei dir und hol ihn ab“, „Ich bring ihn dir
     * morgen zurück“). Werden als offener Faden mit [ERRAND] markiert und verfallen nach [ERRAND_HOURS] Stunden.
     */
    private val CHARACTER_ERRAND = rx(
        """\bbin (?:gleich|sofort|in \d+ minuten|kurz) (?:bei dir|da|drüben|rüber|unten|oben|vor deiner tür)\b""",
        """\b(?:ich )?komm(?:e)? (?:gleich |kurz |schnell |sofort )?(?:rüber|vorbei)\b""",
        """\bich hol(?:e)? (?:ihn|sie|es|das|den|die|dich)\b.{0,40}\bab\b""", """\bhol(?:e)? (?:ihn|sie|es|das) (?:gleich|nachher|später|morgen|kurz) ab\b""",
        """\bich bring(?:e)? (?:ihn|sie|es|das|dir)\b.{0,40}\b(?:zurück|vorbei)\b""", """\bbring(?:e)? ich (?:dir )?(?:ihn |sie |es )?(?:\p{L}+ )?(?:zurück|vorbei)\b""",
        """\bich meld(?:e)? mich (?:gleich|später|nachher|heute abend|morgen)\b""",
    )

    /**
     * Kontextlogik K6: Zusage der Figur mit Tag („Samstag helf ich dir gern“, „Am Wochenende bin ich dabei“). Wird ein offener
     * Punkt wie andere Zusagen, mit Datum; eine Absage oder Verschiebung von dir aktualisiert ihn ([updates]).
     */
    private val CHARACTER_HELP = rx(
        """\b(?:helf|helfe) ich dir\b""", """\bich helf(?:e)? dir\b""", """\bbin ich dabei\b""", """\bich bin (?:dann |gern(?:e)? )?dabei\b""",
        """\bkomm(?:e)? ich (?:gern(?:e)? |dann )?(?:rüber|vorbei|zu dir)\b""", """\bich komm(?:e)? (?:dann |gern(?:e)? )?(?:rüber|vorbei|zu dir)\b""",
        """\b(?:machen|backen|kochen) wir (?:das |den |ihn |es )?(?:zusammen|gemeinsam)\b""",
    )

    /** Markierung kurzfristiger Fäden im Feld `participants` (keine Schemaänderung). */
    const val ERRAND = ChatEventStore.ERRAND
    const val ERRAND_HOURS = ChatEventStore.ERRAND_HOURS

    /**
     * Antwort der Figur: Zusagen („ich frag dich morgen“) und kurzfristige Ankündigungen. [context]: die Nachricht davor und
     * die Frage der Figur davor, damit der Faden weiß, worum es geht („Akkuschrauber“). Nur außerhalb von Szenen aufrufen.
     * Eine Ankündigung wird immer offen angelegt, nie als erledigt.
     */
    fun fromCharacter(answer: String, at: Long, zone: ZoneId = ZoneId.systemDefault(), context: List<String> = emptyList()): List<Found> {
        val speech = answer.replace(Regex("""\(\(.*?\)\)|\*[^*]*\*"""), " ")
        val sentences = sentences(speech).filter { !it.trimEnd().endsWith("?") && !HYPOTHETICAL.containsMatchIn(it) }
        sentences.firstOrNull { CHARACTER_ERRAND.containsMatchIn(it) && !CHARACTER_PROMISE.containsMatchIn(it) }?.let { s ->
            val about = context.flatMap { c -> c.split(SPLIT).map { it.trim() } }.firstOrNull { it.endsWith("?") && eventTerms(it).isNotEmpty() }
            val terms = (eventTerms(s) + context.flatMap(::eventTerms)).distinct().take(8)
            if (terms.isNotEmpty()) {
                val ref = TimeLens.resolve(s, at, zone).firstOrNull { it.day != null }
                val summary = summaryOf(if (about != null) "$s (zu: $about)" else s)
                return listOf(Found(ChatEventStore.Type.PROMISE_CHARACTER, summary, terms, ref?.epochMillis(zone) ?: at,
                    ref?.let { precisionOf(it.precision) } ?: ChatEventStore.Precision.EXACT, errand = true))
            }
        }
        sentences.firstOrNull { CHARACTER_HELP.containsMatchIn(it) }?.let { s ->
            val ref = TimeLens.resolve(s, at, zone).firstOrNull { r ->
                r.day != null && !r.day.isBefore(TimeLens.day(at, zone)) &&
                    r.precision in setOf(TimeLens.Precision.DAY, TimeLens.Precision.EXACT, TimeLens.Precision.WEEKEND)
            }
            val terms = (eventTerms(s) + context.flatMap(::eventTerms)).distinct().take(8)
            if (ref != null && terms.isNotEmpty()) {
                val about = context.flatMap { c -> c.split(SPLIT).map { it.trim() } }.lastOrNull { eventTerms(it).isNotEmpty() && it.length <= 160 }
                return listOf(Found(ChatEventStore.Type.PROMISE_CHARACTER, summaryOf(if (about != null) "$s (zu: $about)" else s), terms,
                    ref.epochMillis(zone), precisionOf(ref.precision)))
            }
        }
        return sentences.filter { CHARACTER_PROMISE.containsMatchIn(it) }
            .take(1).mapNotNull { s ->
                val ref = TimeLens.resolve(s, at, zone).firstOrNull { it.day != null }
                val terms = eventTerms(s)
                if (terms.isEmpty()) null
                else Found(ChatEventStore.Type.PROMISE_CHARACTER, summaryOf(s), terms, ref?.epochMillis(zone),
                    ref?.let { precisionOf(it.precision) } ?: ChatEventStore.Precision.NONE)
            }
    }

    /**
     * Was deine Nachricht mit offenen Punkten macht: erledigt, abgesagt oder verschoben. Nur Punkte, deren Schlüsselwörter
     * in der Nachricht vorkommen; bei mehreren der mit den meisten Treffern. Höchstens ein Punkt je Nachricht.
     */
    fun updates(text: String, open: List<ChatEventStore.Event>, at: Long, zone: ZoneId = ZoneId.systemDefault()): List<Update> {
        if (open.isEmpty() || text.trimEnd().endsWith("?")) return emptyList()
        val words = DialogueStateTracker.terms(text)
        // Zusagen der Figur mit Tag (K6) kann deine Nachricht absagen oder verschieben, aber nicht „erledigen“.
        val datedPromise = { e: ChatEventStore.Event -> e.type == ChatEventStore.Type.PROMISE_CHARACTER && e.participants != ERRAND && e.occursAt != null &&
            e.precision in setOf(ChatEventStore.Precision.DAY, ChatEventStore.Precision.EXACT, ChatEventStore.Precision.WEEKEND) }
        val best = open.filter { it.type != ChatEventStore.Type.PROMISE_CHARACTER || (datedPromise(it) && (MOVED.containsMatchIn(text) || CANCELLED.containsMatchIn(text))) }
            .map { e -> e to e.terms.count { it in words } }.filter { it.second > 0 }.maxByOrNull { it.second }?.first ?: return emptyList()
        return when {
            MOVED.containsMatchIn(text) -> {
                val ref = TimeLens.resolve(text, at, zone).firstOrNull { it.day != null }
                if (ref == null) emptyList()
                else listOf(Update.Moved(best.id, Found(best.type, summaryOf(best.summary), best.terms, ref.epochMillis(zone), precisionOf(ref.precision))))
            }
            CANCELLED.containsMatchIn(text) -> listOf(Update.Cancelled(best.id))
            DONE.containsMatchIn(text) -> listOf(Update.Done(best.id))
            else -> emptyList()
        }
    }

    /**
     * Messenger-Chatgefühl M6 (ADR-056): Die Figur macht ein kleines Spiel mit Regel auf („ich geb dir drei Versuche, und wenn du
     * richtig liegst, darfst du dir was wünschen“). Wird ein kurzlebiger Faden wie eine Ankündigung (12 h, nie Benachrichtigung),
     * damit sie sich in den nächsten Zügen an ihre Regeln hält. Fragen und „wenn“ sind hier erlaubt, weil Spielregeln so klingen.
     */
    private val GAME = rx(
        """\b(?:zwei|drei|vier|fünf|\d) (?:versuche|chancen|tipps)\b""", """\bdarfst du dir (?:was|etwas|eine sache|einen wunsch) (?:wünschen|aussuchen)\b""",
        """\bhast du einen wunsch frei\b""", """\bwenn du (?:richtig liegst|gewinnst|es errätst|es rausfindest|recht hast)\b""",
        """\b(?:wollen wir|lass uns) wetten\b""", """\bum was wetten wir\b""", """\bwer verliert,? (?:muss|darf)\b""",
        """\b(?:lass uns|wollen wir) (?:ein )?(?:spiel|spielchen) spielen\b""", """\bspielen wir (?:ein )?(?:spiel|spielchen)\b""", """\bwahrheit oder pflicht\b""",
    )
    /** Die Figur löst das Spiel auf (richtig geraten, Wunsch eingelöst, aufgegeben). */
    private val GAME_RESOLVED = rx(
        """\b(?:richtig|erraten|getroffen|treffer|gewonnen|verloren)\b""", """\bdu kriegst deinen wunsch\b""", """\bdein wunsch\b""",
        """\b(?:ich )?(?:verrat|verrate|sag) (?:es )?dir(?: es)? (?:jetzt )?(?:einfach|doch)\b""", """\bkeine versuche mehr\b""",
    )
    /** Anfang der Zusammenfassung eines Spiel-Fadens (keine Schemaänderung). */
    const val GAME_PREFIX = "Spiel: "
    /** So viele Züge hält ein Spiel höchstens, dann gilt es als vorbei. */
    const val GAME_TURNS = 6

    fun isGame(e: ChatEventStore.Event) = e.participants == ERRAND && e.summary.startsWith(GAME_PREFIX)

    /** Spielregel in der Antwort der Figur, oder null. Nur außerhalb von Szenen aufrufen. */
    fun game(answer: String, at: Long): Found? {
        val speech = answer.replace(Regex("""\(\(.*?\)\)|\*[^*]*\*"""), " ")
        val hits = speech.split(SPLIT).map { it.trim() }.filter { it.isNotEmpty() && GAME.containsMatchIn(it) }
        if (hits.isEmpty()) return null
        val rule = hits.joinToString(" ")
        val terms = (eventTerms(rule) + "spiel").distinct().take(8)
        return Found(ChatEventStore.Type.PROMISE_CHARACTER, summaryOf(GAME_PREFIX + rule), terms, at, ChatEventStore.Precision.EXACT, errand = true)
    }

    /** Hat die Figur das Spiel in dieser Antwort aufgelöst? */
    fun gameResolved(answer: String): Boolean = GAME_RESOLVED.containsMatchIn(answer)

    private fun precisionOf(p: TimeLens.Precision) = when (p) {
        TimeLens.Precision.EXACT -> ChatEventStore.Precision.EXACT
        TimeLens.Precision.DAY -> ChatEventStore.Precision.DAY
        TimeLens.Precision.WEEK -> ChatEventStore.Precision.WEEK
        TimeLens.Precision.VAGUE -> ChatEventStore.Precision.VAGUE
        TimeLens.Precision.WEEKEND -> ChatEventStore.Precision.WEEKEND
    }

    const val MAX_PER_MESSAGE = 2
}
