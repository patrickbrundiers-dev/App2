package de.vera.memory

import de.vera.core.model.CharacterId
import de.vera.relationship.domain.ConflictStatus
import de.vera.relationship.domain.Dimension
import de.vera.relationship.domain.Dimensions
import de.vera.relationship.domain.EventProposal
import de.vera.relationship.domain.EventSource
import de.vera.relationship.domain.EventType
import de.vera.relationship.domain.Phase
import de.vera.relationship.domain.RelationshipKind
import de.vera.relationship.domain.RelationshipModel
import de.vera.relationship.domain.StateUpdater
import de.vera.relationship.domain.TurnContext
import de.vera.relationship.domain.ValidationStatus
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Beziehungssystem 2.0, Phase 3: Tests D, L, M gegen echtes SQLite. */
class RelationshipStoreTest {
    private var now = 1_765_000_000_000L
    private var msg = 0
    private val day0 = LocalDate.of(2026, 12, 9)

    private fun store(db: SqlDb) = RelationshipStore(db, clock = { now }, zone = ZoneOffset.UTC)

    private fun fresh(vararg ids: String): JdbcDb = JdbcDb().also { db ->
        Schema.migrate(db)
        val chat = ChatRepository(db)
        ids.forEach { chat.upsertCharacter(CharacterRecord(CharacterId(it), it, "x", null, null, 27, 0)) }
    }

    /** Ein Turn wie später im Chat: laden, prüfen, anwenden, speichern. */
    private fun turn(s: RelationshipStore, id: String, text: String, vararg types: EventType, branch: String? = null, source: EventSource = EventSource.RULE): RelationshipModel {
        now += 60_000
        var m = StateUpdater.onDay(s.load(CharacterId(id), branch), day0)
        val r = StateUpdater.turn(m, types.map { EventProposal(it, text, source, it.label) }, TurnContext(id, "m${++msg}", text, now, branchId = branch))
        m = r.model
        s.saveTurn(m, r.accepted)
        return m
    }

    @Test fun memoryOfSharedEventSurvivesRestart() {
        val file = File.createTempFile("vera-rel", ".db").apply { deleteOnExit() }
        JdbcDb("jdbc:sqlite:${file.path}").use { db ->
            Schema.migrate(db)
            ChatRepository(db).upsertCharacter(CharacterRecord(CharacterId("v"), "VERA", "x", null, null, 27, 0))
            val s = store(db)
            turn(s, "v", "Unser Picknick am See war wunderschön", EventType.SHARED_EXPERIENCE, source = EventSource.USER)
            turn(s, "v", "Du bist so dumm", EventType.RUDE)
            turn(s, "v", "Ich verspreche dir, morgen erzähle ich mehr", EventType.PROMISE_MADE)
        }
        JdbcDb("jdbc:sqlite:${file.path}").use { db ->
            val s = store(db)
            val m = s.load(CharacterId("v"))
            assertEquals(listOf(EventType.SHARED_EXPERIENCE, EventType.RUDE, EventType.PROMISE_MADE).toSet(), s.timeline(CharacterId("v")).map { it.type }.toSet())
            assertEquals(Dimension.SHARED_HISTORY.start + Dimensions.STEP, m.dims[Dimension.SHARED_HISTORY])
            assertEquals(ConflictStatus.OPEN, m.conflicts.single().status)
            assertTrue(m.isGuarded)
            assertEquals(1, m.threads.size)
            assertTrue(m.emotions.any { it.type.name == "HURT" }, m.emotions.toString())
            // Weiter nach dem Neustart: Versöhnung baut auf dem gespeicherten Konflikt auf.
            val after = turn(s, "v", "Sorry, das war gemein", EventType.APOLOGY)
            assertEquals(ConflictStatus.ACKNOWLEDGED, after.conflicts.single().status)
            assertEquals(ConflictStatus.ACKNOWLEDGED, s.load(CharacterId("v")).conflicts.single().status)
        }
    }

    @Test fun charactersAndBranchesStaySeparate() {
        val db = fresh("v", "l")
        val s = store(db)
        turn(s, "v", "Unser Ausflug nach Rom", EventType.SHARED_EXPERIENCE, source = EventSource.USER)
        turn(s, "v", "Im Märchen-Branch: wir bauen eine Burg", EventType.SHARED_EXPERIENCE, branch = "maerchen", source = EventSource.USER)
        turn(s, "l", "Du bist so dumm", EventType.RUDE)

        assertEquals(listOf("Gemeinsames Erlebnis"), s.timeline(CharacterId("v")).map { it.description })
        assertEquals(1, s.timeline(CharacterId("v"), "maerchen").size)
        assertTrue(s.load(CharacterId("v")).conflicts.isEmpty())
        assertTrue(s.load(CharacterId("v"), "maerchen").conflicts.isEmpty())
        assertEquals(1, s.load(CharacterId("l")).conflicts.size)
        assertEquals(Dimension.SHARED_HISTORY.start, s.load(CharacterId("l")).dims[Dimension.SHARED_HISTORY])

        val foreign = StateUpdater.turn(
            s.load(CharacterId("l")), listOf(EventProposal(EventType.PERSONAL_SHARE, "hallo du", EventSource.RULE)),
            TurnContext("l", "x1", "hallo du", now),
        )
        assertFailsWith<IllegalArgumentException> { s.saveTurn(s.load(CharacterId("v")), foreign.accepted) }

        // Charakter löschen nimmt seine ganze Beziehungsgeschichte mit (ON DELETE CASCADE).
        db.execute("DELETE FROM characters WHERE character_id = 'l'")
        assertEquals(0L, db.longValue("SELECT COUNT(*) FROM relationship_events WHERE character_id = 'l'"))
        assertEquals(0L, db.longValue("SELECT COUNT(*) FROM relationship_conflicts WHERE character_id = 'l'"))
        db.close()
    }

    @Test fun correctedMemoryIsNeverValidAgain() {
        val db = fresh("v")
        val s = store(db)
        val id = CharacterId("v")
        turn(s, "v", "Unser Konzert letzte Woche", EventType.SHARED_EXPERIENCE, source = EventSource.USER)
        turn(s, "v", "Ich erzähle dir was über mich", EventType.PERSONAL_SHARE)
        val wrong = s.timeline(id).single { it.type == EventType.SHARED_EXPERIENCE }

        val m = s.setStatus(id, wrong.id, ValidationStatus.CORRECTED)
        assertTrue(s.timeline(id).none { it.id == wrong.id })
        assertEquals(Dimension.SHARED_HISTORY.start, m.dims[Dimension.SHARED_HISTORY])
        assertEquals(Dimension.FAMILIARITY.start + Dimensions.STEP, m.dims[Dimension.FAMILIARITY], "anderes Ereignis wirkt weiter")
        assertTrue(m.emotions.none { it.triggerEventId == wrong.id })

        turn(s, "v", "Ich erzähle noch mehr", EventType.HONEST_TALK)
        val gone = s.allEvents(id).first { it.type == EventType.PERSONAL_SHARE }
        s.setStatus(id, gone.id, ValidationStatus.DELETED)
        val deleted = s.allEvents(id).single { it.id == gone.id }
        assertEquals("", deleted.description)
        assertEquals(ValidationStatus.DELETED, deleted.status)
        db.close()
    }

    @Test fun modelSuggestionsWaitForConfirmation() {
        val db = fresh("v")
        val s = store(db)
        val id = CharacterId("v")
        turn(s, "v", "Das Picknick gestern war schön", EventType.SHARED_EXPERIENCE, source = EventSource.MODEL)
        assertTrue(s.timeline(id).isEmpty())
        val pending = s.pending(id).single()
        val m = s.confirm(id, pending.id)
        assertEquals(Dimension.SHARED_HISTORY.start + Dimensions.STEP, m.dims[Dimension.SHARED_HISTORY])
        assertEquals(listOf(pending.id), s.timeline(id).map { it.id })
        assertTrue(s.pending(id).isEmpty())
        db.close()
    }

    @Test fun oldRelationshipIsTakenOver() {
        val db = JdbcDb()
        Schema.migrateTo(db, 7)
        ChatRepository(db).upsertCharacter(CharacterRecord(CharacterId("v"), "VERA", "x", null, null, 27, 0))
        db.execute(
            "INSERT INTO relationship_state(character_id, stage, familiarity, trust, affection, conversation_days, updated_at) VALUES ('v','IN_LOVE',72,66,71,16,1)",
        )
        Schema.migrate(db)
        val m = store(db).load(CharacterId("v"))
        assertEquals(Phase.EMOTIONAL_CLOSENESS, m.phase)
        assertEquals(RelationshipKind.ROMANCE, m.kind)
        assertEquals(70, m.dims[Dimension.FAMILIARITY])
        assertEquals(65, m.dims[Dimension.TRUST])
        assertEquals(70, m.dims[Dimension.AFFECTION])
        assertEquals(16, m.conversationDays)
        // Zweites Laden liest den gespeicherten Stand, keine zweite Übernahme.
        assertEquals(m.dims, store(db).load(CharacterId("v")).dims)
        // Rebuild ohne Ereignisse landet wieder auf der übernommenen Grundlinie.
        assertEquals(m.dims[Dimension.TRUST], store(db).rebuild(CharacterId("v")).dims[Dimension.TRUST])
        db.close()
    }

    @Test fun schemaRejectsFakePrecision() {
        val db = fresh("v")
        store(db).load(CharacterId("v"))
        assertFailsWith<Exception> {
            db.execute("UPDATE relationship_dimensions SET value = 42 WHERE character_id = 'v' AND dimension_key = 'TRUST'")
        }
        db.close()
    }
}
