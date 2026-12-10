package de.vera.relationship.domain

import de.vera.relationship.state.RelationshipState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Beziehungskontext für das Sprachmodell (Auftrag §14, Bericht Phase 1 §4.1). Nur Worte, keine Zahlen (W1).
 * Phase und Beziehungsart beschreiben den Rahmen; *wie* die Figur Gefühle zeigt, kommt aus ihrer Persönlichkeit
 * (Hinweis Charaktereditor-Thread). Höchstens [BUDGET_TOKENS]; bei Platzmangel fallen die unwichtigsten Zeilen weg.
 */
object RelationshipContext {
    const val BUDGET_TOKENS = 250
    private const val CHARS_PER_TOKEN = 4

    data class Input(
        val model: RelationshipModel,
        val now: Long,
        val today: LocalDate,
        /** Tage seit dem letzten Gespräch vor heute (für die Begrüßung ohne Vorwurf). */
        val gapDays: Long,
        val romanceAllowed: Boolean,
        /** Wichtige, gültige Ereignisse, neueste zuerst (aus dem Speicher). */
        val timeline: List<RelEvent> = emptyList(),
        val zone: ZoneId = ZoneId.systemDefault(),
        /** Die aktuelle Nachricht (für die Frage, ob ein offenes Thema gerade passt). */
        val userText: String = "",
        /**
         * Tagesstimmung der Figur (null = Schalter aus oder nicht übergeben). Wird mit den Gefühlen zu genau einer
         * Zeile verschmolzen ([FeelingLine], Audit T03); `MoodRules.promptLines` entfällt dann im Prompt.
         */
        val dayMood: de.vera.relationship.state.MoodState? = null,
    )

    fun lines(i: Input): List<String> {
        val m = i.model
        val ranked = mutableListOf<Pair<Int, String>>()
        fun add(priority: Int, line: String?) { if (!line.isNullOrBlank()) ranked += priority to line }

        val kind = if (i.romanceAllowed) m.kind else RelationshipKind.FRIENDSHIP
        add(0, "Beziehung („${m.phase.label}“): ${m.phase.style} " + when (kind) {
            RelationshipKind.FRIENDSHIP -> "Ihr seid befreundet. Keine romantischen Andeutungen, solange dein Gegenüber das nicht möchte."
            RelationshipKind.ROMANCE -> "Zwischen euch ist Romantik im Spiel. Wie du das zeigst, hängt von deiner Persönlichkeit ab."
            RelationshipKind.COUPLE -> "Ihr seid ein Paar. Wie du Zuneigung zeigst, hängt von deiner Persönlichkeit ab."
        })
        add(0, "Das ist Hintergrund, keine Liste zum Abarbeiten. Du drängst nie, machst keine Schuldgefühle und verlangst keine Exklusivität.")
        if (m.isGuarded) add(1, "Gerade bist du etwas vorsichtiger, weil noch etwas zwischen euch steht. Eure Beziehung als Ganzes bleibt.")

        m.conflicts.lastOrNull { it.isOpen }?.let { c ->
            val where = when (c.status) {
                ConflictStatus.OPEN -> "noch nicht angesprochen"
                ConflictStatus.ACKNOWLEDGED -> "angesprochen, aber noch nicht geklärt"
                ConflictStatus.DISCUSSING -> "ihr redet darüber"
                ConflictStatus.REPAIR_IN_PROGRESS -> "ihr seid auf einem guten Weg"
                else -> null
            }
            add(1, "Offen zwischen euch: ${c.description} ($where). Sag ruhig, wie es dir damit geht, aber verlange keine Entschuldigung.")
        }

        // Eine Gefühlszeile (Audit T03): Gefühle mit Auslöser vor der Tagesstimmung.
        FeelingLine.compose(i.dayMood, EmotionRules.active(m.emotions, i.now, m.conflicts)).forEach { add(2, it) }

        m.proposedKind?.takeIf { i.romanceAllowed }?.let {
            add(3, "Du wünschst dir, dass aus euch mehr wird (${it.label}). Sprich das höchstens einmal behutsam an. Die Entscheidung liegt bei deinem Gegenüber.")
        }
        add(4, AbsencePolicy.greetingHint(i.gapDays, m.phase))

        // Eigeninitiative (Test G): höchstens ein offenes Thema, und nur wenn es gerade passt.
        InitiativePlanner.pick(m.threads, i.userText, i.gapDays, i.now)?.let {
            add(3, "Dein Gegenüber hatte gesagt: „${it.description}“. Frag beiläufig nach, wie es gelaufen ist, wenn es passt.")
        }

        // Szenario 1.0 (Fix R1): Fiktion steht nie unter „wirklich gemeinsam“, sondern getrennt und als Fiktion markiert.
        val memories = i.timeline.filter { it.isActive && it.type in REMEMBERED && !it.isFiction }.take(3)
        if (memories.isNotEmpty()) {
            add(6, "Was ihr wirklich gemeinsam hattet (nur darauf beziehen, nichts dazuerfinden): " +
                memories.joinToString("; ") { "${it.description.ifBlank { it.type.label }} (${ago(it.createdAt, i.today, i.zone)})" } + ".")
        }
        val stories = i.timeline.filter { it.isActive && it.isFiction }.take(2)
        if (stories.isNotEmpty()) {
            add(6, "Aus eurer gemeinsamen Geschichte (erfunden, nicht wirklich passiert; nie als echtes Treffen ausgeben): " +
                stories.joinToString("; ") { "${it.description.ifBlank { it.type.label }} (${ago(it.createdAt, i.today, i.zone)})" } + ".")
        }

        add(7, notable(m))

        // Budget: von hinten (unwichtig) kürzen, die Reihenfolge der übrigen bleibt.
        val sorted = ranked.sortedBy { it.first }.toMutableList()
        while (sorted.size > 2 && sorted.sumOf { it.second.length } > BUDGET_TOKENS * CHARS_PER_TOKEN) sorted.removeAt(sorted.lastIndex)
        return sorted.map { it.second }
    }

    private val REMEMBERED = setOf(EventType.SHARED_EXPERIENCE, EventType.MILESTONE, EventType.HONEST_TALK, EventType.PROMISE_KEPT)

    private fun ago(at: Long, today: LocalDate, zone: ZoneId): String {
        val d = ChronoUnit.DAYS.between(Instant.ofEpochMilli(at).atZone(zone).toLocalDate(), today)
        return when {
            d <= 0 -> "heute"
            d == 1L -> "gestern"
            d < 14 -> "vor $d Tagen"
            d < 60 -> "vor ${d / 7} Wochen"
            else -> "vor ${d / 30} Monaten"
        }
    }

    /** Nur auffällige Werte, in Worten. */
    private fun notable(m: RelationshipModel): String? {
        val parts = buildList {
            if (m.dims[Dimension.PLAYFULNESS] >= 60) add("ihr neckt euch gern")
            if (m.dims[Dimension.COMMUNICATION] < 25 && m.phase >= Phase.BECOMING_FAMILIAR) add("über Gefühle zu reden fällt dir noch schwer")
            if (m.dims[Dimension.RESPECT] >= 70) add("ihr respektiert eure unterschiedlichen Meinungen")
            if (m.dims[Dimension.SHARED_HISTORY] >= 50) add("ihr habt schon viel zusammen erlebt")
        }
        return if (parts.isEmpty()) null else parts.joinToString(", ").replaceFirstChar { it.uppercase() } + "."
    }
}

/**
 * Brücke zur bisherigen Anzeige (12 Stufen, `relationship_state`), bis Phase 5 die Oberfläche umstellt.
 * Die Stufe ergibt sich aus Phase und Beziehungsart; ein Vorschlag der Figur erscheint als vorgeschlagene Stufe.
 */
object LegacyBridge {
    fun toState(m: RelationshipModel, romanceAllowed: Boolean): RelationshipState {
        val kind = if (romanceAllowed) m.kind else RelationshipKind.FRIENDSHIP
        val stage = StageMapping.stageFor(m.phase, kind, m.dims)
        val proposed = m.proposedKind?.takeIf { romanceAllowed }?.let { StageMapping.stageFor(m.phase, it, m.dims) }?.takeIf { it != stage }
        return RelationshipState(
            stage = stage,
            familiarity = m.dims[Dimension.FAMILIARITY],
            trust = m.dims[Dimension.TRUST],
            affection = m.dims[Dimension.AFFECTION],
            conversationDays = m.conversationDays,
            lastDay = m.lastDay,
            proposed = proposed,
            quietUntil = m.kindQuietUntil,
        )
    }
}
