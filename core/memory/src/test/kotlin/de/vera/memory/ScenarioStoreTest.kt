package de.vera.memory

import de.vera.core.model.CharacterId
import de.vera.relationship.consent.IntimacyMode
import de.vera.relationship.consent.SceneParticipants
import de.vera.relationship.domain.EventType
import de.vera.scenario.ScenarioPhase
import de.vera.scenario.ScenarioSnapshot
import de.vera.scenario.ScenarioStatus
import de.vera.scenario.ScenarioType
import java.io.File
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Schema v12 und ScenarioStore (Szenario 1.0, Konzept §2, §4, §8). Nur neutrale Texte. */
class ScenarioStoreTest {
    private val a = CharacterId("a")
    private val b = CharacterId("b")

    private class Env(val db: JdbcDb, val chat: ChatRepository, val store: ScenarioStore, val memory: MemoryRepository)

    private fun setup(): Env {
        val db = JdbcDb()
        Schema.migrate(db)
        val chat = ChatRepository(db)
        chat.upsertCharacter(CharacterRecord(a, "A", "", null, null, 29, 0))
        chat.upsertCharacter(CharacterRecord(b, "B", "", null, null, 31, 1))
        return Env(db, chat, ScenarioStore(db), MemoryRepository(db))
    }

    @Test fun migrationFromV11KeepsChatsAndInventsNoScenarios() {
        val file = File.createTempFile("vera-v11", ".db").apply { deleteOnExit() }
        JdbcDb("jdbc:sqlite:${file.path}").use { db ->
            Schema.migrateTo(db, 11)
            val chat = ChatRepository(db)
            chat.upsertCharacter(CharacterRecord(a, "A", "", null, null, 29, 0))
            val conv = chat.newConversation(a, "ROLEPLAY", "Ein Café").conversationId
            chat.appendMessage(conv, "USER", "Hallo", "m1", "NORMAL")
            Schema.migrate(db)
            assertEquals(Schema.VERSION, Schema.currentVersion(db))
            assertEquals(1, chat.messages(conv).size)
            assertEquals(0L, db.longValue("SELECT count(*) FROM scenarios"))
            assertEquals(conv, chat.currentConversation(a).conversationId)
        }
    }

    @Test fun createGivesOwnConversationAndOnlyOneActivePerFigure() {
        val e = setup()
        val main = e.chat.currentConversation(a)
        val s = e.store.create(a, ScenarioType.CAFE, "Café am Markt")
        assertEquals(ScenarioStatus.ACTIVE, s.status)
        assertEquals(ScenarioPhase.VORSCHLAG, s.phase)
        assertNotEquals(main.conversationId, s.conversationId)
        assertFailsWith<IllegalStateException> { e.store.create(a, ScenarioType.WALK, "Spaziergang") }
        // Die andere Figur ist unabhängig.
        assertNotNull(e.store.create(b, ScenarioType.WALK, "Spaziergang"))
        // Das Hauptgespräch bleibt das Hauptgespräch, auch wenn das Treffen neuer ist.
        assertEquals(main.conversationId, e.chat.currentConversation(a).conversationId)
        assertTrue(e.chat.chatSummaries().none { it.conversationId == s.conversationId })
    }

    @Test fun snapshotInputNeverContainsNearnessMessages() {
        val e = setup()
        val s = e.store.create(a, ScenarioType.CAFE, "Café")
        e.chat.appendMessage(s.conversationId, "USER", "Ich bestelle einen Tee.", "m1", "NORMAL", null)
        e.chat.appendMessage(s.conversationId, "ASSISTANT", "Ich nehme Kakao.", "m2", "NORMAL", null)
        e.chat.appendMessage(s.conversationId, "USER", "(Szene)", "m3", "ROMANTIC", "sc1")
        e.chat.appendMessage(s.conversationId, "ASSISTANT", "(Szene)", "m4", "NORMAL", "sc1")
        e.chat.appendMessage(s.conversationId, "ASSISTANT", " ", "m5", "NORMAL", null)
        assertEquals(listOf("m1", "m2"), e.store.snapshotMessages(s.id).map { it.messageId })
        assertTrue(e.store.snapshotMessages("fehlt").isEmpty())
    }

    @Test fun meetupConversationCanBeOpenedButIsNeverTheMainChat() {
        val e = setup()
        val main = e.chat.currentConversation(a)
        val s = e.store.create(a, ScenarioType.WALK, "Spaziergang")
        val conv = assertNotNull(e.chat.conversation(s.conversationId))
        assertEquals("ROLEPLAY", conv.kind)
        assertEquals(main.conversationId, e.chat.currentConversation(a).conversationId)
        assertNull(e.chat.conversation("fehlt"))
    }

    @Test fun statusChangesAndTimestamps() {
        val e = setup()
        val s = e.store.create(a, ScenarioType.CAFE, "Café")
        assertEquals(ScenarioStatus.PAUSED, e.store.setStatus(s.id, ScenarioStatus.PAUSED).status)
        e.store.create(a, ScenarioType.WALK, "Spaziergang")
        assertFailsWith<IllegalStateException> { e.store.setStatus(s.id, ScenarioStatus.ACTIVE) }
        val ended = e.store.setStatus(s.id, ScenarioStatus.ENDED)
        assertNotNull(ended.endedAt)
        assertEquals(ScenarioStatus.ARCHIVED, e.store.setStatus(s.id, ScenarioStatus.ARCHIVED).status)
        assertEquals(listOf(ScenarioStatus.ACTIVE, ScenarioStatus.ARCHIVED), e.store.list(a).map { it.status })
    }

    @Test fun restartPausesEverythingRunning() {
        val e = setup()
        e.store.create(a, ScenarioType.CAFE, "Café")
        e.store.create(b, ScenarioType.WALK, "Spaziergang")
        assertEquals(2, e.store.pauseAllActive())
        assertNull(e.store.active(a))
        assertNull(e.store.active(b))
        assertEquals(0, e.store.pauseAllActive())
    }

    @Test fun snapshotRoundTripAndGuard() {
        val e = setup()
        val s = e.store.create(a, ScenarioType.CAFE, "Café")
        assertTrue(e.store.saveSnapshot(s.id, ScenarioSnapshot("Fensterplatz", "Ihr bestellt gerade.", ScenarioPhase.BESTELLUNG, listOf("Kuchen probieren")), "m9"))
        val r = e.store.get(s.id)!!
        assertEquals("Fensterplatz", r.snapshot.location)
        assertEquals(ScenarioPhase.BESTELLUNG, r.phase)
        assertEquals(listOf("Kuchen probieren"), r.snapshot.openPoints)
        assertEquals("m9", r.lastMessageId)
        assertFalse(e.store.saveSnapshot(s.id, ScenarioSnapshot("Café", "Mama kommt dazu."), "m10"))
        assertEquals("Fensterplatz", e.store.get(s.id)!!.snapshot.location)
        assertTrue(e.store.setSummary(s.id, "Ein ruhiger Nachmittag im Café, ihr habt über Musik geredet.", "m9"))
        assertEquals(1, e.store.get(s.id)!!.summaryVersion)
    }

    @Test fun eventsAreFictionOnlyAndStayOutOfGeneralRetrieval() {
        val e = setup()
        val s = e.store.create(a, ScenarioType.CAFE, "Café")
        val proposed = e.store.addEvent(s.id, "Draußen fängt es an zu regnen", confirmed = false)!!
        e.store.addEvent(s.id, "Ihr teilt euch ein Stück Kuchen", confirmed = true)
        val events = e.store.events(s.id)
        assertEquals(2, events.size)
        assertFalse(events.first { it.memoryId == proposed }.confirmed)
        val rows = e.db.query("SELECT scope, source_type, memory_type FROM memory_items") { Triple(it.string(0), it.string(1), it.string(2)) }
        assertTrue(rows.all { it == Triple("SHARED_FICTION", "ROLEPLAY", "STORY_EVENT") })
        // Nie im allgemeinen Abruf, auch nicht im freien Rollenspiel.
        assertTrue(e.memory.retrieve(MemoryRepository.RetrievalQuery(a, "regnen Kuchen", includeFiction = true)).isEmpty())
        e.store.confirmEvent(proposed)
        assertTrue(e.store.events(s.id).all { it.confirmed })
        assertTrue(e.store.updateEvent(proposed, "Es nieselt nur leicht"))
        assertEquals("Es nieselt nur leicht", e.store.events(s.id).first { it.memoryId == proposed }.content)
        e.store.deleteEvent(proposed)
        assertEquals(1, e.store.events(s.id).size)
        assertNull(e.store.addEvent(s.id, "Der Gast ist 12 Jahre alt", confirmed = true))
    }

    @Test fun deleteLeavesNothingBehind() {
        val e = setup()
        val keep = e.store.create(b, ScenarioType.WALK, "Spaziergang")
        e.store.addEvent(keep.id, "Ihr seht Enten am See", confirmed = true)
        val s = e.store.create(a, ScenarioType.CAFE, "Café")
        e.chat.appendMessage(s.conversationId, "USER", "Hallo", "m1", "NORMAL")
        e.chat.appendMessage(s.conversationId, "ASSISTANT", "Hi", "m2", "NORMAL", "sc1")
        e.store.addEvent(s.id, "Draußen regnet es", confirmed = true)
        AdultStore(e.db).startScene(a, "sc1", s.conversationId, IntimacyMode.ROMANTIC, IntimacyMode.ROMANTIC, SceneParticipants(mapOf("A" to 29, "Ich" to 35)), "")
        DiaryRepository(e.db).add(a, s.conversationId, LocalDate.of(2026, 12, 9), "Ein Nachmittag im Café.", "m2")
        RelationshipRepository(e.db).engine.sharedExperience(a, "Café-Treffen", true, fiction = true, sceneId = s.id)
        assertEquals(1L, e.db.longValue("SELECT count(*) FROM relationship_events WHERE scene_id = ? AND validation_status = 'ACCEPTED'", s.id))

        assertTrue(e.store.delete(s.id))

        assertNull(e.store.get(s.id))
        assertEquals(0L, e.db.longValue("SELECT count(*) FROM conversations WHERE conversation_id = ?", s.conversationId))
        assertEquals(0L, e.db.longValue("SELECT count(*) FROM messages WHERE conversation_id = ?", s.conversationId))
        assertEquals(0L, e.db.longValue("SELECT count(*) FROM adult_scenes WHERE scene_id = 'sc1'"))
        assertEquals(0L, e.db.longValue("SELECT count(*) FROM diary_entries WHERE conversation_id = ?", s.conversationId))
        assertEquals(0L, e.db.longValue("SELECT count(*) FROM memory_relations WHERE to_id = ?", s.id))
        assertEquals(0L, e.db.longValue("SELECT count(*) FROM relationship_events WHERE scene_id = ? AND validation_status = 'ACCEPTED'", s.id))
        assertEquals(1L, e.db.longValue("SELECT count(*) FROM memory_items WHERE character_id = 'a' OR character_id = 'b'"))
        // Das Szenario der anderen Figur bleibt vollständig.
        assertEquals(1, e.store.events(keep.id).size)
    }

    @Test fun deletingTheFigureRemovesItsScenarios() {
        val e = setup()
        val s = e.store.create(a, ScenarioType.CAFE, "Café")
        e.store.addEvent(s.id, "Draußen regnet es", confirmed = true)
        e.chat.deleteCharacter(a)
        assertEquals(0L, e.db.longValue("SELECT count(*) FROM scenarios"))
        assertEquals(0L, e.db.longValue("SELECT count(*) FROM memory_relations WHERE to_id = ?", s.id))
    }

    @Test fun roleplayAsExperienceIsStoredAsFiction() {
        val e = setup()
        val r = RelationshipRepository(e.db).engine
        r.sharedExperience(a, "Gemeinsames Rollenspiel", true, fiction = true)
        val types = e.db.query("SELECT event_type FROM relationship_events WHERE character_id = 'a'") { it.string(0) }
        assertEquals(listOf(EventType.FICTIONAL_SCENE.name), types)
        val lines = r.current(a, true).promptLines.joinToString("\n")
        assertFalse(Regex("wirklich gemeinsam hattet[^\\n]*Rollenspiel").containsMatchIn(lines))
    }
}
