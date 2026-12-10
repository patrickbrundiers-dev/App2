package de.vera.conversation

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * Zeitgefühl eines Chat-Zugs (Chatverlauf 2.0 Phase B, ADR-048): Wann ist jetzt, wie lange war Pause, und worauf beziehen
 * sich Zeitwörter wie „gestern“ oder „nächste Woche“. Reine Funktionen, keine Datenbank, kein Modell.
 *
 * Grundsatz: Unklare Zeitangaben werden nie geraten. Sie bekommen [Precision.VAGUE] und kein Datum.
 */
object TimeLens {

    enum class Pause(val label: String) {
        /** Erste Nachricht überhaupt. */
        NONE("erste Nachricht"),
        SAME_FLOW("im Gesprächsfluss"),
        SHORT("kurze Pause"),
        LATER_TODAY("später am selben Tag"),
        NEXT_DAY("am nächsten Tag"),
        DAYS("nach einigen Tagen"),
        LONG("nach langer Pause"),
    }

    enum class Precision { EXACT, DAY, WEEK, VAGUE,
        /** Kontextlogik K1: „am Wochenende“ = Samstag und Sonntag; [TimeRef.day] ist der Samstag. Welcher Tag, bleibt offen. */
        WEEKEND }

    /** Aufgelöster Zeitbezug aus einem Text. [day] ist null bei [Precision.VAGUE]. */
    data class TimeRef(val phrase: String, val day: LocalDate?, val precision: Precision, val hour: Int? = null) {
        /** Für den Zeitpunkt eines Ereignisses (Mitte des Tages, sonst die Stunde). */
        fun epochMillis(zone: ZoneId): Long? =
            // Wochenende: Sonntag 18 Uhr, damit eine Nachfrage („wie war's?“) erst danach kommt.
            if (precision == Precision.WEEKEND) day?.plusDays(1)?.atTime(18, 0)?.atZone(zone)?.toInstant()?.toEpochMilli()
            else day?.atTime(hour ?: 12, 0)?.atZone(zone)?.toInstant()?.toEpochMilli()
    }

    data class Frame(val now: Long, val zone: ZoneId, val pause: Pause, val sinceLastMillis: Long?, val lastAt: Long?)

    private const val MIN = 60_000L
    private const val HOUR = 60 * MIN

    /** Pause zwischen der letzten Nachricht (egal von wem) und jetzt. */
    fun frame(now: Long, lastAt: Long?, zone: ZoneId = ZoneId.systemDefault()): Frame {
        if (lastAt == null || lastAt <= 0) return Frame(now, zone, Pause.NONE, null, null)
        val gap = (now - lastAt).coerceAtLeast(0)
        val days = ChronoUnit.DAYS.between(day(lastAt, zone), day(now, zone))
        val pause = when {
            gap < 20 * MIN -> Pause.SAME_FLOW
            days == 0L && gap < 3 * HOUR -> Pause.SHORT
            days == 0L -> Pause.LATER_TODAY
            days == 1L -> Pause.NEXT_DAY
            days < 14 -> Pause.DAYS
            else -> Pause.LONG
        }
        return Frame(now, zone, pause, gap, lastAt)
    }

    /** Eine Zeile für den Zugkontext: Jetzt und wann zuletzt geschrieben wurde. */
    fun line(f: Frame): String {
        val now = LocalDateTime.ofInstant(Instant.ofEpochMilli(f.now), f.zone)
        val head = "Jetzt ist ${weekday(now.dayOfWeek)}, ${now.dayOfMonth}. ${MONTHS[now.monthValue - 1]}, ${partOfDay(now.hour)} (etwa ${now.hour} Uhr)."
        val last = f.lastAt ?: return head
        val tail = when (f.pause) {
            Pause.NONE, Pause.SAME_FLOW -> return head
            Pause.SHORT -> "Eure letzte Nachricht ist ${minutesOrHours(f.sinceLastMillis ?: 0)} her."
            else -> "Eure letzte Nachricht war ${relativeDay(last, f.now, f.zone)}."
        }
        return "$head $tail"
    }

    /** Ab welcher Pause eine Markierung im Verlauf steht (Modell sieht sonst nicht, dass Zeit vergangen ist). */
    const val MARK_GAP_MILLIS = 3 * HOUR

    /**
     * Markierung vor der ersten Nachricht nach einer Pause, z. B. „[am nächsten Tag]“. Hängt nur von den beiden
     * Zeitstempeln ab: einmal gesetzt, bleibt sie gleich (stabiler Verlauf für die Engines).
     */
    fun marker(prevAt: Long, at: Long, zone: ZoneId = ZoneId.systemDefault()): String? {
        if (prevAt <= 0 || at <= 0 || at - prevAt < MARK_GAP_MILLIS) return null
        val days = ChronoUnit.DAYS.between(day(prevAt, zone), day(at, zone))
        return when {
            days == 0L -> "[einige Stunden später]"
            days == 1L -> "[am nächsten Tag]"
            days < 14 -> "[$days Tage später]"
            days < 60 -> "[${days / 7} Wochen später]"
            else -> "[${days / 30} Monate später]"
        }
    }

    /** „heute“, „gestern“, „vor 3 Tagen“, … relativ zu [now]. */
    fun relativeDay(at: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val d = ChronoUnit.DAYS.between(day(at, zone), day(now, zone))
        val part = partOfDay(LocalDateTime.ofInstant(Instant.ofEpochMilli(at), zone).hour)
        return when {
            d <= 0 -> "heute $part"
            d == 1L -> "gestern $part"
            d == 2L -> "vorgestern"
            d < 14 -> "vor $d Tagen"
            d < 60 -> "vor ${d / 7} Wochen"
            else -> "vor ${d / 30} Monaten"
        }
    }

    /** Kontextlogik K1: Wochenende eines Ereignisses ([at] = Sonntagabend) als Text: „dieses Wochenende“, „letztes Wochenende“ … */
    fun weekendLabel(at: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val d = ChronoUnit.DAYS.between(day(now, zone), day(at, zone))
        return when {
            d in 0..6 -> "dieses Wochenende"
            d in 7..13 -> "nächstes Wochenende"
            d in -7..-1 -> "letztes Wochenende"
            d > 13 -> "am Wochenende in ${d / 7} Wochen"
            else -> "an einem Wochenende ${relativeDay(at, now, zone)}"
        }
    }

    /** „in 2 Tagen“, „morgen“, „heute“, „gestern“ … für einen Zeitpunkt in Zukunft oder Vergangenheit. */
    fun relativeDayAny(at: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val d = ChronoUnit.DAYS.between(day(now, zone), day(at, zone))
        return when {
            d == 0L -> "heute"
            d == 1L -> "morgen"
            d == 2L -> "übermorgen"
            d in 3..13 -> "in $d Tagen"
            d >= 14 -> "in ${d / 7} Wochen"
            else -> relativeDay(at, now, zone)
        }
    }

    // ---------------------------------------------------------------- Zeitwörter auflösen

    private val opt = setOf(RegexOption.IGNORE_CASE)
    private val WEEKDAYS = listOf("montag", "dienstag", "mittwoch", "donnerstag", "freitag", "samstag", "sonntag")
    /** „um 10“, „um 10 Uhr“; Kontextlogik K1 zusätzlich „ab/bis/gegen 15 Uhr“ (dort nur mit „Uhr“, damit „ab 3 Leuten“ nicht zählt). */
    private val CLOCK = Regex("""\bum (\d{1,2})(?:[:.](\d{2}))?\s*(?:uhr)?\b|\b(?:ab|bis|gegen|so gegen|ca\.?|etwa) (\d{1,2})(?:[:.](\d{2}))?\s*uhr\b""", opt)

    /** Uhrzeitangabe im Text („ab 15 Uhr“, „um 10“), wie geschrieben, oder null. */
    fun clockPhrase(text: String): String? = CLOCK.find(text)?.value?.trim()

    /** Stunde der ersten Uhrzeitangabe (0–23) oder null. */
    fun clockHour(text: String): Int? = CLOCK.find(text)?.let { m -> (m.groupValues[1].ifEmpty { m.groupValues[3] }).toIntOrNull() }?.takeIf { it in 0..23 }

    private data class Rule(val regex: Regex, val resolve: (MatchResult, LocalDate, String) -> Pair<LocalDate?, Precision>)

    private val RULES: List<Rule> = listOf(
        Rule(Regex("""(?<!\p{L})über ?morgen\b""", opt)) { _, d, _ -> d.plusDays(2) to Precision.DAY },
        Rule(Regex("""\bvorgestern\b""", opt)) { _, d, _ -> d.minusDays(2) to Precision.DAY },
        // „morgen“ = nächster Tag; „guten Morgen“, „am Morgen“, „jeden Morgen“ nicht. „heute morgen“ fängt resolve() vorher ab.
        Rule(Regex("""(?<!guten )(?<!am )(?<!jeden )(?<!diesen )(?<!den )\bmorgen\b""", opt)) { _, d, _ -> d.plusDays(1) to Precision.DAY },
        Rule(Regex("""\bgestern\b""", opt)) { _, d, _ -> d.minusDays(1) to Precision.DAY },
        Rule(Regex("""\bheute\b|\bheut\b""", opt)) { _, d, _ -> d to Precision.DAY },
        Rule(Regex("""\bnächste[ns]? woche\b""", opt)) { _, d, _ -> d.with(TemporalAdjusters.next(DayOfWeek.MONDAY)) to Precision.WEEK },
        Rule(Regex("""\bletzte[ns]? woche\b""", opt)) { _, d, _ -> d.with(TemporalAdjusters.previous(DayOfWeek.MONDAY)).minusWeeks(1) to Precision.WEEK },
        // Kontextlogik K1: Wochenende. Ohne Zusatz das kommende (an Sa/So das laufende), „nächstes“ immer das folgende,
        // „letztes“ oder Vergangenheit im Text das vorige.
        Rule(Regex("""\b(?:am |übers |übern |über das |dieses |diesem |kommendes |kommenden |nächstes |nächsten |letztes |letzten |vergangenes |vergangenen )?wochenende\b""", opt)) { m, d, text ->
            val v = m.value.lowercase()
            val thisSat = when (d.dayOfWeek) {
                DayOfWeek.SATURDAY -> d
                DayOfWeek.SUNDAY -> d.minusDays(1)
                else -> d.with(TemporalAdjusters.next(DayOfWeek.SATURDAY))
            }
            val sat = when {
                v.startsWith("letzt") || v.startsWith("vergangen") -> d.with(TemporalAdjusters.previous(DayOfWeek.SATURDAY)).let { if (d.dayOfWeek == DayOfWeek.SUNDAY) it.minusWeeks(1) else it }
                v.startsWith("nächst") && d.dayOfWeek in setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY, DayOfWeek.FRIDAY) -> thisSat.plusWeeks(1)
                v.startsWith("nächst") || v.startsWith("kommend") -> thisSat
                PAST.containsMatchIn(text) && d.dayOfWeek !in setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY) -> d.with(TemporalAdjusters.previous(DayOfWeek.SATURDAY))
                else -> thisSat
            }
            sat to Precision.WEEKEND
        },
        Rule(Regex("""\b(?:am |nächsten |kommenden |diesen )?(montag|dienstag|mittwoch|donnerstag|freitag|samstag|sonntag)\b""", opt)) { m, d, text ->
            val dow = DayOfWeek.of(WEEKDAYS.indexOf(m.groupValues[1].lowercase()) + 1)
            // Ohne „letzten“ gilt der nächste solche Tag (heute zählt nicht: „am Montag“ an einem Montag = in einer Woche).
            // Ausnahme Vergangenheit im selben Text („am Montag war …“): dann der letzte solche Tag.
            if (PAST.containsMatchIn(text) && !m.value.lowercase().let { it.startsWith("nächsten") || it.startsWith("kommenden") })
                d.with(TemporalAdjusters.previous(dow)) to Precision.DAY
            else d.with(TemporalAdjusters.next(dow)) to Precision.DAY
        },
        Rule(Regex("""\bgerade eben\b|\bvorhin\b|\bnachher\b|\bgleich\b|\bbald\b|\birgendwann\b|\bdemnächst\b|\bspäter\b""", opt)) { _, _, _ ->
            null to Precision.VAGUE
        },
    )
    private val PAST = Regex("""\b(war|waren|hatte|hatten|gewesen|habe? ich .{0,30}ge\p{L}+t)\b""", opt)
    private val LAST_WEEKDAY = Regex("""\b(?:letzten|vergangenen) (montag|dienstag|mittwoch|donnerstag|freitag|samstag|sonntag)\b""", opt)

    /** Alle erkannten Zeitbezüge in Reihenfolge ihres Auftretens; [at] = Zeitpunkt der Nachricht. */
    fun resolve(text: String, at: Long, zone: ZoneId = ZoneId.systemDefault()): List<TimeRef> {
        val base = day(at, zone)
        val hour = clockHour(text)
        val found = mutableListOf<Pair<Int, TimeRef>>()
        val taken = mutableListOf<IntRange>()
        fun free(r: IntRange) = taken.none { it.first <= r.last && r.first <= it.last }
        LAST_WEEKDAY.findAll(text).forEach { m ->
            val dow = DayOfWeek.of(WEEKDAYS.indexOf(m.groupValues[1].lowercase()) + 1)
            found += m.range.first to TimeRef(m.value, base.with(TemporalAdjusters.previous(dow)), Precision.DAY)
            taken += m.range
        }
        // „heute morgen“ = heute, nicht morgen.
        Regex("""\bheute (?:morgen|früh)\b""", opt).findAll(text).forEach { m ->
            found += m.range.first to TimeRef(m.value, base, Precision.DAY); taken += m.range
        }
        for (rule in RULES) {
            rule.regex.findAll(text).forEach { m ->
                if (!free(m.range)) return@forEach
                val (d, p) = rule.resolve(m, base, text)
                found += m.range.first to TimeRef(m.value.trim(), d, p, if (d != null && p == Precision.DAY) hour else null)
                taken += m.range
            }
        }
        return found.sortedBy { it.first }.map { (_, r) -> if (r.hour != null) r.copy(precision = Precision.EXACT) else r }
    }

    // ---------------------------------------------------------------- Hilfen

    fun day(at: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()

    fun partOfDay(hour: Int): String = when (hour) {
        in 5..9 -> "morgens"
        in 10..11 -> "vormittags"
        in 12..13 -> "mittags"
        in 14..17 -> "nachmittags"
        in 18..22 -> "abends"
        else -> "nachts"
    }

    private fun minutesOrHours(ms: Long): String {
        val min = ms / MIN
        return if (min < 90) "etwa $min Minuten" else "etwa ${(min + 30) / 60} Stunden"
    }

    private fun weekday(d: DayOfWeek) = WEEKDAYS[d.value - 1].replaceFirstChar { it.uppercase() }

    private val MONTHS = listOf("Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober", "November", "Dezember")
}
