package de.vera.conversation

import de.vera.core.model.ConversationKind
import de.vera.relationship.domain.EventType
import de.vera.relationship.domain.RelEvent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Begleiterin 2.0 (ADR-050): was die Gesprächsart „Begleiterin“ von „Alltag“ unterscheidet, außerhalb des Prompts.
 *
 * - B1: Eigeninitiative nur in der Begleiterin, keine Benachrichtigungen von sich aus im Alltag ([initiativeAllowed], [proactiveAllowed]).
 * - B3: gemeinsame Momente und Jahrestage als Zugkontext, nur in der Begleiterin ([turnLines]).
 * - B4: Bezeichnung und Erklärsatz je Gesprächsart, passend zum Geschlecht der Figur ([label], [hint]).
 *
 * Alles hier erfindet nichts: Jahrestage kommen aus dem echten Beginn eurer Gespräche, Momente nur aus geprüften,
 * nicht fiktiven Beziehungsereignissen.
 */
object CompanionMode {

    fun label(kind: ConversationKind, male: Boolean): String = when (kind) {
        ConversationKind.NORMAL -> "Alltag"
        ConversationKind.COMPANION -> if (male) "Begleiter" else "Begleiterin"
        ConversationKind.ROLEPLAY -> "Rollenspiel"
    }

    fun hint(kind: ConversationKind): String = when (kind) {
        ConversationKind.NORMAL -> "Sachlich und kurz, meldet sich nicht von selbst"
        ConversationKind.COMPANION -> "Persönlich, fragt nach, erinnert sich an euch"
        ConversationKind.ROLEPLAY -> "Erfundene Szene, Handlung in *Sternchen*"
    }

    /** Ausgewogene Eigeninitiative (Vorschläge, Ideen) nur in der Begleiterin. Ausdrückliche Wünsche aus dem Chat gelten immer. */
    fun initiativeAllowed(kind: ConversationKind): Boolean = kind == ConversationKind.COMPANION

    /** Morgen-/Abendnachrichten von sich aus: nicht im Alltag. Rollenspiel behält die neutrale Vorlage wie bisher. */
    fun proactiveAllowed(kind: ConversationKind): Boolean = kind != ConversationKind.NORMAL

    /** Ein gemeinsamer, wirklich erlebter Moment (aus den Beziehungsereignissen). */
    data class Moment(val text: String, val at: Long)

    data class Input(
        val kind: ConversationKind,
        val userText: String,
        val today: LocalDate,
        /** Letzter Gesprächstag vor dieser Nachricht (null = erster Tag). */
        val lastDay: LocalDate?,
        /** Beginn eurer Gespräche (erste Nachricht oder Beginn der Beziehung), null = unbekannt. */
        val startedAt: Long?,
        val moments: List<Moment> = emptyList(),
        val serious: Boolean = false,
        val zone: ZoneId = ZoneId.systemDefault(),
    )

    /** Zugkontext der Begleiterin: höchstens ein Jahrestag und höchstens ein gemeinsamer Moment. */
    fun turnLines(i: Input): List<String> {
        if (i.kind != ConversationKind.COMPANION) return emptyList()
        val start = i.startedAt?.let { Instant.ofEpochMilli(it).atZone(i.zone).toLocalDate() }
        val anniversary = start?.let { anniversaryLine(it, i.today, i.lastDay) }
        // In einem ernsten Moment kein Jahrestag und keine Erinnerung von sich aus; ein passender Moment darf bleiben.
        return listOfNotNull(
            anniversary?.takeIf { !i.serious },
            momentLine(i.moments, i.userText, i.today, i.lastDay, i.zone, allowUnprompted = !i.serious && anniversary == null),
        )
    }

    /**
     * Liest Beginn und gemeinsame Momente aus der Datenbank und baut [turnLines]. Beginn = früheste Nachricht oder Anlage
     * der Beziehung, je nachdem was früher ist (nach „Neues Gespräch“ fehlen alte Nachrichten).
     */
    fun load(
        relationship: de.vera.memory.RelationshipStore,
        chat: de.vera.memory.ChatRepository,
        characterId: de.vera.core.model.CharacterId,
        kind: ConversationKind,
        userText: String,
        today: LocalDate,
        lastDay: LocalDate?,
        serious: Boolean,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<String> {
        if (kind != ConversationKind.COMPANION) return emptyList()
        val started = listOfNotNull(chat.firstMessageAt(characterId), relationship.startedAt(characterId)).minOrNull()
        return turnLines(
            Input(
                kind, userText, today, lastDay, started,
                moments(relationship.eventsOfTypes(characterId, MOMENT_TYPES)), serious, zone,
            ),
        )
    }

    // --------------------------------------------------------------------------------------------- Jahrestage (B3)

    /** Wie lange ihr euch schon schreibt, als Wort. Nur diese Tage gelten als Jahrestag. */
    internal fun milestones(start: LocalDate, until: LocalDate): List<Pair<LocalDate, String>> = buildList {
        add(start.plusWeeks(1) to "eine Woche")
        add(start.plusMonths(1) to "einen Monat")
        add(start.plusDays(100) to "hundert Tage")
        add(start.plusMonths(3) to "drei Monate")
        add(start.plusMonths(6) to "ein halbes Jahr")
        var y = 1L
        while (!start.plusYears(y).isAfter(until)) {
            add(start.plusYears(y) to if (y == 1L) "ein Jahr" else "$y Jahre")
            y++
        }
    }.filter { !it.first.isAfter(until) }.sortedBy { it.first }

    /**
     * Zeile für einen Jahrestag: genau am Tag oder, wenn ihr an dem Tag nicht geschrieben habt, beim ersten Gespräch
     * bis zu [LATE_DAYS] Tage danach. Nur beim ersten Gespräch des Tages (sonst ist der Tag schon angesprochen).
     */
    fun anniversaryLine(start: LocalDate, today: LocalDate, lastDay: LocalDate?): String? {
        if (lastDay != null && !lastDay.isBefore(today)) return null
        val (day, what) = milestones(start, today).lastOrNull() ?: return null
        val late = ChronoUnit.DAYS.between(day, today)
        if (late > LATE_DAYS) return null
        if (lastDay != null && !lastDay.isBefore(day)) return null
        val wann = if (late == 0L) "Heute ist es genau $what her" else "${if (late == 1L) "Gestern" else "Vor $late Tagen"} war es genau $what her"
        return "$wann, dass ihr zum ersten Mal geschrieben habt. Wenn es passt, erwähn es kurz und herzlich, ohne großes Aufheben " +
            "und ohne etwas von deinem Gegenüber zu erwarten."
    }

    // ----------------------------------------------------------------------------------- Gemeinsame Momente (B3)

    /** Ereignisse, die als gemeinsamer Moment taugen. Fiktion (Treffen, Rollenspiel) nie. */
    val MOMENT_TYPES = setOf(
        EventType.SHARED_EXPERIENCE, EventType.MILESTONE, EventType.HONEST_TALK, EventType.PROMISE_KEPT,
        EventType.SOLUTION_FOUND, EventType.INSIDE_JOKE,
    )

    /** Gemeinsame Momente aus den Beziehungsereignissen, neueste zuerst. */
    fun moments(events: List<RelEvent>): List<Moment> =
        events.filter { it.isActive && !it.isFiction && it.type in MOMENT_TYPES }
            .sortedByDescending { it.createdAt }
            .map { Moment(it.description.ifBlank { it.type.label }, it.createdAt) }

    /**
     * Ein gemeinsamer Moment für diesen Zug:
     * - passt die Nachricht zu einem Moment (gemeinsames Stichwort), dieser;
     * - sonst beim ersten Gespräch des Tages höchstens ein älterer Moment (ab [MIN_AGE_DAYS] Tagen), damit es nicht
     *   bei jeder Nachricht kommt. Welcher, wechselt mit dem Datum.
     */
    fun momentLine(
        moments: List<Moment>,
        userText: String,
        today: LocalDate,
        lastDay: LocalDate?,
        zone: ZoneId = ZoneId.systemDefault(),
        allowUnprompted: Boolean = true,
    ): String? {
        if (moments.isEmpty()) return null
        val words = keywords(userText)
        val matched = if (words.isEmpty()) null else moments.firstOrNull { m -> keywords(m.text).any { it in words } }
        if (matched != null) {
            return "Das erinnert an einen gemeinsamen Moment: „${matched.text}“ (${ago(matched.at, today, zone)}). " +
                "Du darfst darauf anspielen, wenn es passt. Nur das, nichts dazuerfinden."
        }
        if (!allowUnprompted || (lastDay != null && !lastDay.isBefore(today))) return null
        val older = moments.filter { ChronoUnit.DAYS.between(day(it.at, zone), today) >= MIN_AGE_DAYS }
        if (older.isEmpty()) return null
        val pick = older[Math.floorMod(today.toEpochDay(), older.size.toLong()).toInt()]
        return "Wenn es sich ergibt, darfst du von dir aus an einen gemeinsamen Moment erinnern: „${pick.text}“ (${ago(pick.at, today, zone)}). " +
            "Nur das, nichts dazuerfinden, und nicht, wenn dein Gegenüber gerade mit etwas anderem beschäftigt ist."
    }

    private fun day(at: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()

    private fun ago(at: Long, today: LocalDate, zone: ZoneId): String {
        val d = ChronoUnit.DAYS.between(day(at, zone), today)
        return when {
            d <= 0 -> "heute"
            d == 1L -> "gestern"
            d < 14 -> "vor $d Tagen"
            d < 60 -> "vor ${d / 7} Wochen"
            d < 365 -> "vor ${d / 30} Monaten"
            else -> "vor über einem Jahr"
        }
    }

    /** Inhaltswörter ab fünf Buchstaben, klein, als Wortanfang (fünf Buchstaben: Küche ~ Küchenlampe), ohne Füllwörter. */
    private fun keywords(text: String): Set<String> =
        Regex("\\p{L}{5,}").findAll(text.lowercase()).map { it.value.take(5) }.filter { it !in STOP }.toSet()

    private val STOP = setOf(
        "heute", "geste", "morge", "wirkl", "einfa", "irgen", "eigen", "viell", "nochm", "schon", "gerad", "wiede",
        "immer", "dafür", "darüb", "danke", "bitte", "nicht", "etwas", "deine", "meine", "unser", "haben", "mache",
        "gemac", "zusam", "gemei", "erzäh", "gesag", "ehrli", "gespr", "versp", "einen", "einem", "einer", "keine",
        "diese", "abend", "woche", "würde", "könnt", "sollt", "wollt", "hatte", "warst",
    )

    const val LATE_DAYS = 3L
    const val MIN_AGE_DAYS = 7L
}
