package de.vera.memory

import de.vera.core.model.CharacterId
import de.vera.relationship.domain.Confidence
import de.vera.relationship.domain.Conflict
import de.vera.relationship.domain.ConflictStatus
import de.vera.relationship.domain.DecayPolicy
import de.vera.relationship.domain.Dimension
import de.vera.relationship.domain.DimensionValue
import de.vera.relationship.domain.Dimensions
import de.vera.relationship.domain.EmotionType
import de.vera.relationship.domain.EmotionalState
import de.vera.relationship.domain.EventSource
import de.vera.relationship.domain.EventType
import de.vera.relationship.domain.OpenThread
import de.vera.relationship.domain.Phase
import de.vera.relationship.domain.RelEvent
import de.vera.relationship.domain.RelationshipKind
import de.vera.relationship.domain.RelationshipModel
import de.vera.relationship.domain.StageMapping
import de.vera.relationship.domain.StateUpdater
import de.vera.relationship.domain.ThreadKind
import de.vera.relationship.domain.ThreadStatus
import de.vera.relationship.domain.ValidationStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Speicher für das Beziehungssystem 2.0 (Schema v8, Phase 3). Kennt nur Tabellen, keine Regeln: Die Regeln liegen in
 * `de.vera.relationship.domain`. Alle Zugriffe gelten für genau einen Charakter und einen Story-Branch.
 *
 * - [load] übernimmt beim ersten Mal die alten Werte aus `relationship_state` (Stufe → Phase und Beziehungsart).
 * - [saveTurn] schreibt Zustand und Ereignisse eines Turns in **einer** Transaktion.
 * - [setStatus] korrigiert oder löscht ein Ereignis und baut den Zustand aus den übrigen Ereignissen neu auf (Test M).
 */
class RelationshipStore(
    private val db: SqlDb,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: ZoneId = ZoneId.systemDefault(),
) {
    /** Geladener Zustand. Ohne Eintrag: Übernahme aus dem alten System oder Neubeginn. */
    fun load(characterId: CharacterId, branchId: String? = null): RelationshipModel {
        val b = branchId.orEmpty()
        val profile = db.query(
            """SELECT kind, phase, phase_since_day, conversation_days, last_day, gained_today, proposed_kind, kind_quiet_until
               FROM relationship_profiles WHERE character_id = ? AND branch_id = ?""",
            characterId.value, b,
        ) { r ->
            RelationshipModel(
                characterId = characterId.value,
                branchId = branchId,
                kind = RelationshipKind.valueOf(r.string(0)!!),
                phase = Phase.valueOf(r.string(1)!!),
                phaseSinceDay = r.long(2)!!.toInt(),
                conversationDays = r.long(3)!!.toInt(),
                lastDay = r.string(4)?.let(LocalDate::parse),
                gainedToday = decodeCounts(r.string(5).orEmpty()),
                proposedKind = r.string(6)?.let(RelationshipKind::valueOf),
                kindQuietUntil = r.string(7)?.let(LocalDate::parse),
            )
        }.firstOrNull() ?: return db.transaction { importLegacy(characterId, branchId) }

        val now = clock()
        val conflicts = conflicts(characterId, b)
        return profile.copy(
            dims = dimensions(characterId, b),
            conflicts = conflicts,
            emotions = emotions(characterId, b).filter { it.activeAt(now, conflicts) },
            threads = threads(characterId, b, openOnly = true),
        )
    }

    /** Zustand nach einem Turn plus die neuen Ereignisse speichern, alles oder nichts. */
    fun saveTurn(model: RelationshipModel, newEvents: List<RelEvent>) = db.transaction {
        require(newEvents.all { it.characterId == model.characterId && it.branchId.orEmpty() == model.branchId.orEmpty() }) {
            "Ereignis gehört zu einem anderen Charakter oder Branch"
        }
        saveModel(model)
        newEvents.forEach(::insertEvent)
    }

    /** Begleiterin 2.0 (ADR-050, B3): seit wann es die Beziehung gibt (Anlage des Profils), null = noch keine. */
    fun startedAt(characterId: CharacterId, branchId: String? = null): Long? =
        db.query("SELECT created_at FROM relationship_profiles WHERE character_id = ? AND branch_id = ?", characterId.value, branchId.orEmpty()) {
            it.long(0)
        }.firstOrNull()

    /** Ereignisse für die Timeline (§7.1): nur gültige, wichtige, neueste zuerst. */
    fun timeline(characterId: CharacterId, branchId: String? = null, limit: Int = 50): List<RelEvent> =
        events(characterId, branchId, "AND validation_status = 'ACCEPTED' AND importance >= 2 ORDER BY created_at DESC LIMIT $limit")

    /** Begleiterin 2.0 (ADR-050, B3): gültige Ereignisse bestimmter Arten, neueste zuerst (für gemeinsame Momente). */
    fun eventsOfTypes(characterId: CharacterId, types: Set<EventType>, branchId: String? = null, limit: Int = 30): List<RelEvent> {
        if (types.isEmpty()) return emptyList()
        val list = types.joinToString(",") { "'${it.name}'" }
        return events(characterId, branchId, "AND validation_status = 'ACCEPTED' AND event_type IN ($list) ORDER BY created_at DESC LIMIT $limit")
    }

    /** Vom Modell vorgeschlagene Erlebnisse, Rituale und Meilensteine, die auf Bestätigung warten. */
    fun pending(characterId: CharacterId, branchId: String? = null): List<RelEvent> =
        events(characterId, branchId, "AND validation_status = 'PENDING_CONFIRMATION' ORDER BY created_at")

    fun allEvents(characterId: CharacterId, branchId: String? = null): List<RelEvent> =
        events(characterId, branchId, "ORDER BY created_at")

    /** Nutzer bestätigt einen Vorschlag: erst jetzt wirkt er. */
    fun confirm(characterId: CharacterId, eventId: String, branchId: String? = null): RelationshipModel = db.transaction {
        val e = event(eventId) ?: error("Ereignis $eventId fehlt")
        require(e.characterId == characterId.value && e.branchId.orEmpty() == branchId.orEmpty())
        val (m, confirmed) = StateUpdater.confirm(load(characterId, branchId), e)
        db.execute("UPDATE relationship_events SET validation_status = 'ACCEPTED', source = 'USER' WHERE event_id = ?", confirmed.id)
        saveModel(m)
        m
    }

    /**
     * Korrektur oder Löschung durch den Nutzer (§7.1, Test M). Danach werden Werte, Konflikte, offene Themen und Gefühle
     * aus den verbliebenen Ereignissen neu berechnet. Phase und Beziehungsart bleiben (eine Phase geht nie zurück, §4).
     */
    fun setStatus(characterId: CharacterId, eventId: String, status: ValidationStatus, branchId: String? = null): RelationshipModel = db.transaction {
        require(status == ValidationStatus.CORRECTED || status == ValidationStatus.DELETED)
        val e = event(eventId) ?: error("Ereignis $eventId fehlt")
        require(e.characterId == characterId.value && e.branchId.orEmpty() == branchId.orEmpty())
        if (status == ValidationStatus.DELETED) {
            db.execute("UPDATE relationship_events SET validation_status = 'DELETED', description = '' WHERE event_id = ?", eventId)
        } else {
            db.execute("UPDATE relationship_events SET validation_status = ? WHERE event_id = ?", status.name, eventId)
        }
        rebuild(characterId, branchId)
    }

    /** Zustand aus Grundlinie (Übernahme) und allen gültigen Ereignissen neu berechnen. */
    fun rebuild(characterId: CharacterId, branchId: String? = null): RelationshipModel = db.transaction {
        val current = load(characterId, branchId)
        val b = branchId.orEmpty()
        val baseline = db.query("SELECT baseline FROM relationship_profiles WHERE character_id = ? AND branch_id = ?", characterId.value, b) {
            it.string(0).orEmpty()
        }.firstOrNull().orEmpty()
        val start = RelationshipModel(
            characterId = characterId.value,
            branchId = branchId,
            kind = current.kind,
            phase = current.phase,
            phaseSinceDay = current.phaseSinceDay,
            dims = decodeDims(baseline),
        )
        val byDay = allEvents(characterId, branchId).filter { it.isActive }
            .groupBy { Instant.ofEpochMilli(it.createdAt).atZone(zone).toLocalDate() }
            .toSortedMap().map { (d, list) -> d to list }
        var m = StateUpdater.rebuild(start, emptyList(), byDay)
        m = m.copy(
            // Zeit und Beziehungsart sind keine Folge von Ereignissen und bleiben wie sie waren.
            conversationDays = current.conversationDays,
            lastDay = current.lastDay,
            gainedToday = current.gainedToday,
            kind = current.kind,
            phase = maxOf(current.phase, m.phase),
            proposedKind = current.proposedKind,
            kindQuietUntil = current.kindQuietUntil,
        )
        db.execute("DELETE FROM relationship_conflicts WHERE character_id = ? AND branch_id = ?", characterId.value, b)
        db.execute("DELETE FROM relationship_threads WHERE character_id = ? AND branch_id = ?", characterId.value, b)
        saveModel(m)
        load(characterId, branchId)
    }

    /** Neuer Anfang mit gesetzten Grundwerten (Startstufe im Profil). Die Werte werden zur Grundlinie für [rebuild]. */
    fun initialize(m: RelationshipModel) = db.transaction {
        reset(CharacterId(m.characterId), m.branchId)
        val now = clock()
        db.execute(
            """INSERT INTO relationship_profiles(character_id, branch_id, kind, phase, phase_since_day, conversation_days, last_day,
                 gained_today, baseline, created_at, updated_at) VALUES (?,?,?,?,?,?,?,?,?,?,?)""",
            m.characterId, m.branchId.orEmpty(), m.kind.name, m.phase.name, m.phaseSinceDay.toLong(), m.conversationDays.toLong(),
            m.lastDay?.toString(), "", encodeDims(m.dims), now, now,
        )
        saveDims(m)
    }

    /** Beziehung dieses Charakters (und Branches) vollständig vergessen. */
    fun reset(characterId: CharacterId, branchId: String? = null) = db.transaction {
        for (t in TABLES) db.execute("DELETE FROM $t WHERE character_id = ? AND branch_id = ?", characterId.value, branchId.orEmpty())
    }

    // --- intern -------------------------------------------------------------------------------------------------

    private fun importLegacy(characterId: CharacterId, branchId: String?): RelationshipModel {
        val legacy = if (branchId == null) RelationshipRepository(db, clock).let { repo ->
            db.query("SELECT 1 FROM relationship_state WHERE character_id = ?", characterId.value) { true }.firstOrNull()?.let { repo.get(characterId) }
        } else null
        val m = if (legacy == null) RelationshipModel(characterId.value, branchId) else {
            val (phase, kind) = StageMapping.fromStage(legacy.stage)
            RelationshipModel(
                characterId = characterId.value,
                branchId = branchId,
                kind = kind,
                phase = phase,
                phaseSinceDay = legacy.conversationDays,
                dims = Dimensions.fromLegacy(legacy.familiarity, legacy.trust, legacy.affection, phase),
                conversationDays = legacy.conversationDays,
                lastDay = legacy.lastDay,
            )
        }
        val now = clock()
        db.execute(
            """INSERT INTO relationship_profiles(character_id, branch_id, kind, phase, phase_since_day, conversation_days, last_day,
                 gained_today, baseline, created_at, updated_at) VALUES (?,?,?,?,?,?,?,?,?,?,?)""",
            characterId.value, branchId.orEmpty(), m.kind.name, m.phase.name, m.phaseSinceDay.toLong(), m.conversationDays.toLong(),
            m.lastDay?.toString(), "", encodeDims(m.dims), now, now,
        )
        saveDims(m)
        return m
    }

    private fun saveModel(m: RelationshipModel) {
        val b = m.branchId.orEmpty()
        val now = clock()
        db.execute(
            """INSERT INTO relationship_profiles(character_id, branch_id, kind, phase, phase_since_day, conversation_days, last_day,
                 gained_today, proposed_kind, kind_quiet_until, baseline, created_at, updated_at)
               VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)
               ON CONFLICT(character_id, branch_id) DO UPDATE SET kind = excluded.kind, phase = excluded.phase,
                 phase_since_day = excluded.phase_since_day, conversation_days = excluded.conversation_days, last_day = excluded.last_day,
                 gained_today = excluded.gained_today, proposed_kind = excluded.proposed_kind, kind_quiet_until = excluded.kind_quiet_until,
                 updated_at = excluded.updated_at, version = version + 1""",
            m.characterId, b, m.kind.name, m.phase.name, m.phaseSinceDay.toLong(), m.conversationDays.toLong(), m.lastDay?.toString(),
            encodeCounts(m.gainedToday), m.proposedKind?.name, m.kindQuietUntil?.toString(), encodeDims(Dimensions.initial()), now, now,
        )
        saveDims(m)
        db.execute("DELETE FROM emotional_states WHERE character_id = ? AND branch_id = ?", m.characterId, b)
        for (e in m.emotions) {
            val hours = (e.decay as? DecayPolicy.Hours)?.hours?.toLong()
            val conflict = (e.decay as? DecayPolicy.UntilResolved)?.conflictId
            db.execute(
                """INSERT OR REPLACE INTO emotional_states(emotion_id, character_id, branch_id, emotion_type, intensity, trigger_event_id,
                     started_at, last_updated_at, decay_hours, decay_conflict_id, confidence, is_resolved) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)""",
                e.emotionId, m.characterId, b, e.type.name, e.intensity.toLong(), e.triggerEventId, e.startedAt, e.lastUpdatedAt,
                hours, conflict, e.confidence.name, if (e.isResolved) 1L else 0L,
            )
        }
        for (c in m.conflicts) {
            db.execute(
                """INSERT INTO relationship_conflicts(conflict_id, character_id, branch_id, trigger_event_id, description, severity,
                     affected_dimensions, status, resolution, opened_at, last_discussed_at, resolved_at, last_step_message_id)
                   VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)
                   ON CONFLICT(conflict_id) DO UPDATE SET status = excluded.status, resolution = excluded.resolution,
                     last_discussed_at = excluded.last_discussed_at, resolved_at = excluded.resolved_at,
                     last_step_message_id = excluded.last_step_message_id""",
                c.id, m.characterId, b, c.triggerEventId, c.description, c.severity.toLong(),
                c.affectedDimensions.joinToString(",") { it.name }, c.status.name, c.resolution, c.openedAt, c.lastDiscussedAt,
                c.resolvedAt, c.lastStepMessageId,
            )
        }
        for (t in m.threads) {
            db.execute(
                """INSERT INTO relationship_threads(thread_id, character_id, branch_id, kind, description, source_event_id, opened_at, status)
                   VALUES (?,?,?,?,?,?,?,?) ON CONFLICT(thread_id) DO UPDATE SET status = excluded.status""",
                t.id, m.characterId, b, t.kind.name, t.description, t.sourceEventId, t.openedAt, t.status.name,
            )
        }
    }

    private fun saveDims(m: RelationshipModel) {
        for (d in Dimension.entries) {
            val v = m.dims.values[d] ?: DimensionValue(d.start)
            db.execute(
                """INSERT INTO relationship_dimensions(character_id, branch_id, dimension_key, value, confidence, last_changed_at, change_reason_event_id)
                   VALUES (?,?,?,?,?,?,?) ON CONFLICT(character_id, branch_id, dimension_key) DO UPDATE SET value = excluded.value,
                     confidence = excluded.confidence, last_changed_at = excluded.last_changed_at, change_reason_event_id = excluded.change_reason_event_id""",
                m.characterId, m.branchId.orEmpty(), d.name, v.value.toLong(), v.confidence.name, v.changedAt, v.reasonEventId,
            )
        }
    }

    private fun insertEvent(e: RelEvent) {
        db.execute(
            """INSERT OR IGNORE INTO relationship_events(event_id, character_id, branch_id, event_type, source, source_conversation_id,
                 source_message_id, scene_id, description, importance, created_at, validation_status) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)""",
            e.id, e.characterId, e.branchId.orEmpty(), e.type.name, e.source.name, e.conversationId, e.sourceMessageId, e.sceneId,
            e.description.take(200), e.importance.toLong(), e.createdAt, e.status.name,
        )
    }

    private fun dimensions(characterId: CharacterId, b: String): Dimensions {
        val stored = db.query(
            "SELECT dimension_key, value, confidence, last_changed_at, change_reason_event_id FROM relationship_dimensions WHERE character_id = ? AND branch_id = ?",
            characterId.value, b,
        ) { r -> runCatching { Dimension.valueOf(r.string(0)!!) }.getOrNull()?.let { it to DimensionValue(r.long(1)!!.toInt(), Confidence.valueOf(r.string(2)!!), r.string(4), r.long(3)) } }
            .filterNotNull().toMap()
        return Dimensions(Dimensions.initial().values + stored)
    }

    private fun conflicts(characterId: CharacterId, b: String): List<Conflict> = db.query(
        """SELECT conflict_id, trigger_event_id, description, severity, affected_dimensions, status, resolution, opened_at,
             last_discussed_at, resolved_at, last_step_message_id FROM relationship_conflicts
           WHERE character_id = ? AND branch_id = ? AND (resolved_at IS NULL OR resolved_at > ?) ORDER BY opened_at""",
        characterId.value, b, clock() - RECENT_CONFLICT_MS,
    ) { r ->
        Conflict(
            id = r.string(0)!!, triggerEventId = r.string(1)!!, characterId = characterId.value, description = r.string(2)!!,
            severity = r.long(3)!!.toInt(),
            affectedDimensions = r.string(4)!!.split(',').filter { it.isNotBlank() }.map(Dimension::valueOf).toSet(),
            status = ConflictStatus.valueOf(r.string(5)!!), resolution = r.string(6), openedAt = r.long(7)!!,
            lastDiscussedAt = r.long(8)!!, resolvedAt = r.long(9), lastStepMessageId = r.string(10),
        )
    }

    private fun emotions(characterId: CharacterId, b: String): List<EmotionalState> = db.query(
        """SELECT emotion_id, emotion_type, intensity, trigger_event_id, started_at, last_updated_at, decay_hours, decay_conflict_id,
             confidence, is_resolved FROM emotional_states WHERE character_id = ? AND branch_id = ?""",
        characterId.value, b,
    ) { r ->
        EmotionalState(
            emotionId = r.string(0)!!, type = EmotionType.valueOf(r.string(1)!!), intensity = r.long(2)!!.toInt(),
            triggerEventId = r.string(3)!!, relatedCharacterId = characterId.value, startedAt = r.long(4)!!, lastUpdatedAt = r.long(5)!!,
            decay = r.long(6)?.let { DecayPolicy.Hours(it.toInt()) } ?: DecayPolicy.UntilResolved(r.string(7)!!),
            confidence = Confidence.valueOf(r.string(8)!!), isResolved = r.long(9) == 1L,
        )
    }

    fun threads(characterId: CharacterId, branchId: String? = null, openOnly: Boolean = false): List<OpenThread> = db.query(
        """SELECT thread_id, kind, description, source_event_id, opened_at, status FROM relationship_threads
           WHERE character_id = ? AND branch_id = ? ${if (openOnly) "AND status = 'OPEN'" else ""} ORDER BY opened_at""",
        characterId.value, branchId.orEmpty(),
    ) { r -> OpenThread(r.string(0)!!, ThreadKind.valueOf(r.string(1)!!), r.string(2)!!, r.string(3)!!, r.long(4)!!, ThreadStatus.valueOf(r.string(5)!!)) }

    private fun event(id: String): RelEvent? = db.query("$EVENT_SELECT WHERE event_id = ?", id, row = ::toEvent).firstOrNull()

    private fun events(characterId: CharacterId, branchId: String?, tail: String): List<RelEvent> =
        db.query("$EVENT_SELECT WHERE character_id = ? AND branch_id = ? $tail", characterId.value, branchId.orEmpty(), row = ::toEvent)

    private fun toEvent(r: SqlDb.Row) = RelEvent(
        id = r.string(0)!!, characterId = r.string(1)!!, branchId = r.string(2)!!.ifEmpty { null },
        type = EventType.valueOf(r.string(3)!!), source = EventSource.valueOf(r.string(4)!!), conversationId = r.string(5),
        sourceMessageId = r.string(6)!!, sceneId = r.string(7), description = r.string(8)!!, importance = r.long(9)!!.toInt(),
        createdAt = r.long(10)!!, status = ValidationStatus.valueOf(r.string(11)!!),
    )

    companion object {
        /** Erledigte Konflikte bleiben so lange im Zustand (für Gefühle und Kontext), danach nur noch in der Tabelle. */
        const val RECENT_CONFLICT_MS = 30L * 24 * 60 * 60 * 1000
        private val TABLES = listOf(
            "relationship_events", "emotional_states", "relationship_conflicts", "relationship_rituals",
            "relationship_threads", "relationship_preferences", "relationship_dimensions", "relationship_profiles",
        )
        private const val EVENT_SELECT = """SELECT event_id, character_id, branch_id, event_type, source, source_conversation_id,
            source_message_id, scene_id, description, importance, created_at, validation_status FROM relationship_events"""

        internal fun encodeCounts(m: Map<Dimension, Int>) = m.entries.joinToString(";") { "${it.key.name}=${it.value}" }
        internal fun decodeCounts(s: String): Map<Dimension, Int> = s.split(';').filter { '=' in it }.mapNotNull {
            val (k, v) = it.split('=', limit = 2)
            runCatching { Dimension.valueOf(k) to v.toInt() }.getOrNull()
        }.toMap()
        internal fun encodeDims(d: Dimensions) = encodeCounts(Dimension.entries.associateWith { d[it] })
        internal fun decodeDims(s: String): Dimensions {
            val vals = decodeCounts(s)
            return Dimensions(Dimension.entries.associateWith { DimensionValue(vals[it] ?: it.start, Confidence.MEDIUM) })
        }
    }
}
