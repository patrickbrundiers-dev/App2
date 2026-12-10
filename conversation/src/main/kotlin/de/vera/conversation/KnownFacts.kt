package de.vera.conversation

import java.time.ZoneId

/**
 * Contextual Conversation Logic K3/K5 (docs/CONTEXTUAL_LOGIC_PHASE1.md §4): Was hat dein Gegenüber im laufenden Gespräch
 * schon gesagt (Tag, Uhrzeit, Ort, Angebot), damit die Figur nicht noch einmal danach fragt. Reine Regeln, kein Modell,
 * nichts wird gespeichert (keine zweite Kontextverwaltung neben `chat_events`).
 *
 * Status nach Auftrag §6: KNOWN = ausdrücklich gesagt, INFERRED = nur „vielleicht/eher“, CONFLICTING = zwei Tage ohne
 * klare Korrektur. OUTDATED gibt es hier nicht: Es zählen nur Nachrichten des laufenden Abschnitts (der Aufrufer schneidet
 * nach einer längeren Pause ab), und Vergangenes wird übersprungen.
 *
 * Ergebnis ist höchstens eine Zugzeile, plus nach einer doppelten Rückfrage einmal ein Hinweis.
 */
object KnownFacts {

    enum class Slot { DAY, TIME, PLACE, OFFER }
    enum class Status { KNOWN, INFERRED, CONFLICTING }

    data class Fact(
        val slot: Slot,
        /** Wie es im Zugkontext steht, aus Sicht der Figur („am Wochenende“, „bei deinem Gegenüber“). */
        val value: String,
        val status: Status,
        /** Was dazu noch offen ist („welcher Tag“), oder null. */
        val open: String? = null,
        /** Wörter, an denen eine erneute Rückfrage zu erkennen ist (klein geschrieben). */
        val keys: List<String> = emptyList(),
        /** Nur [Slot.TIME]: Stunde 0–23 (für die Prüfung auf eine falsch wiedergegebene Uhrzeit, K7). */
        val hour: Int? = null,
    )

    private val opt = setOf(RegexOption.IGNORE_CASE)
    private fun rx(vararg p: String) = Regex(p.joinToString("|") { "(?:$it)" }, opt)

    private val TENTATIVE = rx("""\bvielleicht\b""", """\beventuell\b""", """\bevtl\.?""", """\bmal sehen\b""", """\bmal schauen\b""", """\bwahrscheinlich\b""",
        """\beher\b""", """\bkönnte\b""", """\bweiß (?:ich )?noch nicht\b""", """\bmuss (?:ich )?noch schauen\b""")
    private val CORRECTION = rx("""\bstatt\b""", """\banstatt\b""", """\bdoch (?:lieber|eher|besser|erst)\b""", """\blieber doch\b""",
        """\bnicht .{0,20}\bsondern\b""", """\bdoch nicht\b""", """\bkorrektur\b""", """\bich meinte\b""", """\bverschieben\b""", """\bumplanen\b""")
    private val CHOICE = rx("""\b(?:samstag|sonntag|montag|dienstag|mittwoch|donnerstag|freitag|morgen|übermorgen) oder (?:am )?(?:samstag|sonntag|montag|dienstag|mittwoch|donnerstag|freitag|morgen|übermorgen)\b""")
    private val PLACE = listOf(
        rx("""\b(?:bei|zu) mir\b(?! (?:melden|bedanken|entschuldigen))""", """\bbei mir zu ?hause\b""", """\bzu mir (?:rüber|kommen|nach hause)\b""") to
            Triple("bei deinem Gegenüber", listOf("bei mir", "bei dir", "zu dir", "zu mir", "wo "), "bei_user"),
        rx("""\b(?:bei|zu) dir\b(?! (?:melden|bedanken|entschuldigen))""", """\bzu dir (?:rüber|kommen)\b""", """\bich komm(?:e)? (?:zu dir|rüber|vorbei)\b""") to
            Triple("bei dir", listOf("bei dir", "bei mir", "zu dir", "zu mir", "wo "), "bei_figure"),
    )
    private val PLACE_CONTEXT = rx("""\btreffen\b""", """\bbacken\b""", """\bkochen\b""", """\bkomm\w*\b""", """\bzeit\b""", """\bhelfen\b""", """\bvorbei\b""", """\brüber\b""", """\bda\b""", """\bzu hause\b""")
    private val OFFER = rx(
        """\bich (?:kann|könnte|werde|schick|schicke|bring|bringe|geb|gebe) dir\b.{0,60}?\b(?:schicken|geben|bringen|mitbringen|vorbeibringen|leihen)\b""",
        """\bich (?:schick|schicke|bring|bringe|geb|gebe) dir\b.{0,40}""",
    )
    private val QUESTION = Regex("""[^.!?…\n]*\?""")
    private val NEGATED = rx("""\bkeine zeit\b""", """\bnicht da\b""", """\bgeht nicht\b""", """\bkann (?:ich )?nicht\b""")

    private fun dayKeys(phrase: String, weekend: Boolean): List<String> =
        if (weekend) listOf("wochenende") else listOf(phrase.lowercase().removePrefix("am ").removePrefix("nächsten ").removePrefix("kommenden ").trim())

    /**
     * [userTexts] deine Nachrichten des laufenden Abschnitts, älteste zuerst, die aktuelle zuletzt (höchstens die letzten
     * [WINDOW] zählen). [at] Zeitpunkt der aktuellen Nachricht.
     */
    fun facts(userTexts: List<String>, at: Long, zone: ZoneId = ZoneId.systemDefault()): List<Fact> {
        val recent = userTexts.filter { it.isNotBlank() }.takeLast(WINDOW)
        if (recent.isEmpty()) return emptyList()
        val today = TimeLens.day(at, zone)
        var day: Fact? = null
        var time: Fact? = null
        var place: Fact? = null
        var offer: Fact? = null
        for (text in recent) {
            for (s in EventDetector.sentences(text).ifEmpty { listOf(text.trim()) }) {
                val tentative = TENTATIVE.containsMatchIn(s)
                val status = if (tentative) Status.INFERRED else Status.KNOWN
                // Tag: nur Zukunft oder heute, nichts Vergangenes.
                val refs = TimeLens.resolve(s, at, zone).filter { r ->
                    r.day != null && !r.day.isBefore(today.minusDays(if (r.precision == TimeLens.Precision.WEEKEND) 1 else 0)) &&
                        r.precision in setOf(TimeLens.Precision.DAY, TimeLens.Precision.EXACT, TimeLens.Precision.WEEKEND)
                }
                if (refs.isNotEmpty() && !NEGATED.containsMatchIn(s)) {
                    val days = refs.distinctBy { it.day to it.precision }
                    val next: Fact = when {
                        days.size >= 2 && CHOICE.containsMatchIn(s) -> Fact(Slot.DAY, "${days[0].phrase} oder ${days[1].phrase}", Status.INFERRED,
                            "welcher der beiden Tage", days.flatMap { dayKeys(it.phrase, false) })
                        days.size >= 2 && CORRECTION.containsMatchIn(s) -> {
                            // „Sonntag statt Samstag“: was nach „statt“ steht, fällt weg; „nicht X, sondern Y“: Y gilt.
                            val lower = s.lowercase()
                            val dropped = Regex("""(?:statt|anstatt|nicht)\s+(?:am\s+)?(\p{L}+)""").find(lower)?.groupValues?.get(1)
                            val keep = days.firstOrNull { !it.phrase.lowercase().contains(dropped ?: "\u0000") } ?: days.last()
                            dayFact(keep, Status.KNOWN)
                        }
                        else -> dayFact(days.last(), status)
                    }
                    val prev = day
                    day = when {
                        prev == null || prev.value == next.value -> next
                        // Neuer Tag mit Korrektur-Wort oder klarer Bitte: der neue gilt.
                        CORRECTION.containsMatchIn(s) -> next.copy(status = if (tentative) Status.INFERRED else Status.KNOWN)
                        // Wochenende, dann ein Tag davon: genauer, kein Widerspruch.
                        prev.keys == listOf("wochenende") && next.keys.firstOrNull() in setOf("samstag", "sonntag") -> next
                        else -> Fact(Slot.DAY, "erst ${prev.value}, dann ${next.value}", Status.CONFLICTING, "welcher Tag jetzt gilt", prev.keys + next.keys)
                    }
                }
                TimeLens.clockPhrase(s)?.let { c ->
                    val h = TimeLens.clockHour(s)
                    time = Fact(Slot.TIME, c + (h?.let { spoken(it)?.let { w -> " ($w)" } } ?: ""), status, null, listOf("uhr", "wann", "uhrzeit"), hour = h)
                }
                if (PLACE_CONTEXT.containsMatchIn(s) || place != null) PLACE.firstOrNull { it.first.containsMatchIn(s) }?.let { (_, p) ->
                    place = Fact(Slot.PLACE, p.first, status, null, p.second)
                }
                OFFER.find(s)?.let { m ->
                    val what = m.value.trim().trimEnd('.', '!', ',').let { if (it.length > 70) it.take(67).trimEnd() + " …" else it }
                    offer = Fact(Slot.OFFER, "„$what“", Status.KNOWN, null, offerKeys(m.value))
                }
            }
        }
        return listOfNotNull(day, time, place, offer)
    }

    private fun dayFact(r: TimeLens.TimeRef, status: Status): Fact {
        val weekend = r.precision == TimeLens.Precision.WEEKEND
        return Fact(Slot.DAY, r.phrase.trim(), status, if (weekend) "welcher Tag genau" else null, dayKeys(r.phrase, weekend))
    }

    private fun offerKeys(text: String): List<String> =
        DialogueStateTracker.terms(text).filter { it.length >= 4 && it !in setOf("schicken", "geben", "bringen", "mitbringen", "kann", "könnte", "werde") }.take(3)

    /** Höchstens eine Zeile für den Zugkontext, nur wenn eine Angabe aus den letzten beiden Nachrichten stammt. */
    fun line(userTexts: List<String>, at: Long, zone: ZoneId = ZoneId.systemDefault()): String? {
        val all = facts(userTexts, at, zone)
        if (all.isEmpty()) return null
        val fresh = facts(userTexts.filter { it.isNotBlank() }.takeLast(2), at, zone).map { it.slot }.toSet()
        if (all.none { it.slot in fresh }) return null
        return line(all)
    }

    fun line(facts: List<Fact>): String? {
        if (facts.isEmpty()) return null
        val conflict = facts.firstOrNull { it.status == Status.CONFLICTING }
        val parts = facts.filter { it.status != Status.CONFLICTING }.map { f ->
            when {
                f.slot == Slot.OFFER -> "Angebot: ${f.value}"
                f.status == Status.INFERRED -> "${f.value} (nur vielleicht, noch nicht fest)"
                f.open != null -> "${f.value} (${f.open} ist noch offen)"
                else -> f.value
            }
        }
        val known = if (parts.isEmpty()) null else "Schon gesagt: ${parts.joinToString("; ")}. Frag nicht noch einmal danach."
        val conflictText = conflict?.let { "Beim Tag ist es unklar (${it.value}): frag kurz, was jetzt gilt." }
        val tentative = if (facts.any { it.status == Status.INFERRED }) " Behandle Unverbindliches nicht als feste Verabredung." else ""
        return listOfNotNull(known?.plus(tentative), conflictText).joinToString(" ")
    }

    /**
     * K5: Fragt [answer] nach etwas, das in [facts] schon steht (etwa „Vielleicht am Wochenende?“ bei bekanntem Wochenende)?
     * Liefert die betroffene Angabe oder null. Gedanken (( )) und Handlungen * * zählen nicht.
     */
    fun reasked(answer: String, facts: List<Fact>): Fact? {
        val speech = answer.replace(Regex("""\(\(.*?\)\)|\*[^*]*\*"""), " ")
        val questions = QUESTION.findAll(speech).map { it.value.lowercase() }.toList()
        if (questions.isEmpty()) return null
        for (f in facts.filter { it.status == Status.KNOWN }) {
            val hit = when (f.slot) {
                Slot.DAY -> questions.any { q ->
                    // „Eher Samstag oder Sonntag?“ bei bekanntem Wochenende ist die gewünschte Rückfrage, keine Wiederholung.
                    if (f.keys == listOf("wochenende")) "wochenende" in q && !Regex("""samstag|sonntag""").containsMatchIn(q)
                    else f.keys.any { k -> k.isNotEmpty() && Regex("""\b${Regex.escape(k)}\b""").containsMatchIn(q) } && !Regex("""\boder\b""").containsMatchIn(q)
                }
                Slot.TIME -> questions.any { q -> Regex("""\b(?:wann|um wie viel uhr|welche uhrzeit)\b""").containsMatchIn(q) && !Regex("""\b(?:tag|samstag|sonntag)\b""").containsMatchIn(q) }
                Slot.PLACE -> questions.any { q -> Regex("""\bwo (?:wollen|sollen|treffen|machen|backen)\b|\bbei (?:dir|mir) oder\b|\bwo genau\b""").containsMatchIn(q) }
                Slot.OFFER -> questions.any { q -> Regex("""\b(?:kannst|könntest|würdest) du mir\b""").containsMatchIn(q) && f.keys.any { it in q } }
            }
            if (hit) return f
        }
        return null
    }

    private val HOUR_WORDS = listOf("null", "eins", "zwei", "drei", "vier", "fünf", "sechs", "sieben", "acht", "neun", "zehn", "elf", "zwölf")

    /** „14“ → „zwei Uhr nachmittags“: kleine Modelle verwechseln sonst 24-Stunden-Zeiten (Kuchen-Fall: „ab 14 Uhr“ → „um vier Uhr“). */
    fun spoken(hour: Int): String? {
        if (hour !in 0..23) return null
        val h12 = if (hour % 12 == 0) 12 else hour % 12
        val word = if (h12 == 1) "ein" else HOUR_WORDS[h12]
        val part = when (hour) { in 5..10 -> "morgens"; 11 -> "vormittags"; 12 -> "mittags"; in 13..17 -> "nachmittags"; in 18..22 -> "abends"; else -> "nachts" }
        return "$word Uhr $part"
    }

    private val ANSWER_CLOCK = Regex(
        """(?<!halb )\b(?:um|ab|gegen|so gegen|bis)?\s*(\d{1,2})(?:[:.]\d{2})?\s*uhr\b|(?<!halb )\b(?:um|ab|gegen|bis) (ein|eins|zwei|drei|vier|fünf|sechs|sieben|acht|neun|zehn|elf|zwölf)(?: uhr)?\b""",
        RegexOption.IGNORE_CASE,
    )

    /**
     * K7: Nennt [answer] eine andere Uhrzeit als die ausgemachte (Fakt [Slot.TIME] mit Stunde)? 14 Uhr und „zwei Uhr“ gelten
     * als gleich, 14 Uhr und „vier Uhr“ nicht. Liefert die falsch genannte Angabe, wie geschrieben, oder null.
     */
    fun misstatedTime(answer: String, facts: List<Fact>): String? {
        val known = facts.firstOrNull { it.slot == Slot.TIME && it.hour != null && it.status == Status.KNOWN }?.hour ?: return null
        val speech = answer.replace(Regex("""\(\(.*?\)\)|\*[^*]*\*"""), " ")
        return ANSWER_CLOCK.findAll(speech).firstOrNull { m ->
            val h = m.groupValues[1].toIntOrNull() ?: HOUR_WORDS.indexOf(m.groupValues[2].lowercase().let { if (it == "ein") "eins" else it }).takeIf { it >= 0 }
            h != null && h % 12 != known % 12
        }?.value?.trim()
    }

    fun misstatedHint(said: String, f: Fact): String =
        "Du hast eben „$said“ geschrieben, ausgemacht ist aber ${f.value}. Stell das kurz und beiläufig richtig."

    /** Hinweis für den nächsten Zug, nachdem die Figur eben nach Bekanntem gefragt hat (E2: nur Hinweis, keine neue Antwort). */
    fun reaskHint(f: Fact): String = "Du hast eben nach etwas gefragt, das schon gesagt war (${f.value}). Tu das nicht noch einmal."

    /**
     * Schneidet [messages] (Text, Zeitpunkt; älteste zuerst) auf den laufenden Abschnitt: ab der letzten Pause von mindestens
     * [SESSION_GAP_MS]. Zeitpunkt 0 = unbekannt, zählt als ohne Pause. Liefert höchstens [WINDOW] Texte.
     */
    fun session(messages: List<Pair<String, Long>>): List<String> {
        var start = 0
        for (k in 1 until messages.size) {
            val a = messages[k - 1].second; val b = messages[k].second
            if (a > 0 && b > 0 && b - a >= SESSION_GAP_MS) start = k
        }
        return messages.drop(start).map { it.first }.takeLast(WINDOW)
    }

    const val SESSION_GAP_MS = 3 * 60 * 60 * 1000L
    const val WINDOW = 6
}
