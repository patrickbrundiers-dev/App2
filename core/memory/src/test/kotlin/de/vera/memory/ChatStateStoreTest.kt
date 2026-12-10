package de.vera.memory

import de.vera.core.model.CharacterId
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Schema v13 (Chatverlauf 2.0, ADR-048): Gesprächszustand und offene Punkte. */
class ChatStateStoreTest {
    private val a = CharacterId("a")

    private fun event(id: String, origin: ChatEventStore.Origin = ChatEventStore.Origin.USER_STATED, confidence: Double = 0.8, at: Long? = 1000L,
                      precision: ChatEventStore.Precision = ChatEventStore.Precision.DAY) =
        ChatEventStore.Event(id, a.value, null, ChatEventStore.Type.APPOINTMENT, "Zahnarzt", listOf("zahnarzt"), at, precision, 500, "", "m1",
            origin, confidence, ChatEventStore.Status.OPEN)

    @Test fun migrationFromV12KeepsChatsAndInventsNothing() {
        val file = File.createTempFile("vera-v12", ".db").apply { deleteOnExit() }
        JdbcDb("jdbc:sqlite:${file.path}").use { db ->
            Schema.migrateTo(db, 12)
            val chat = ChatRepository(db)
            chat.upsertCharacter(CharacterRecord(a, "A", "", null, null, 29, 0))
            val conv = chat.newConversation(a, "COMPANION").conversationId
            chat.appendMessage(conv, "USER", "Ich hab morgen Zahnarzt", "m1", "NORMAL")
            Schema.migrate(db)
            assertEquals(13, Schema.currentVersion(db))
            assertEquals(1, chat.messages(conv).size)
            assertEquals(0L, db.longValue("SELECT count(*) FROM chat_events"))
            assertNull(ConversationStateStore(db).get(conv))
        }
    }

    @Test fun checksProtectOrigins() {
        JdbcDb().use { db ->
            Schema.migrate(db)
            ChatRepository(db).upsertCharacter(CharacterRecord(a, "A", "", null, null, 29, 0))
            val s = ChatEventStore(db)
            assertFailsWith<Exception>("Vermutung nie sicher") { s.insert(event("x", ChatEventStore.Origin.INFERRED, 0.9)) }
            assertFailsWith<Exception>("unklarer Zeitpunkt ohne Datum") { s.insert(event("y", at = 5L, precision = ChatEventStore.Precision.VAGUE)) }
            assertTrue(s.insert(event("z")))
            assertTrue(!s.insert(event("z")), "gleiche ID nur einmal")
            s.insert(event("f", ChatEventStore.Origin.FICTION))
            assertEquals(listOf("z"), s.open(a).map { it.id }, "Fiktion nie im Alltagsabruf")
        }
    }

    @Test fun deleteCharacterRemovesEverything() {
        JdbcDb().use { db ->
            Schema.migrate(db)
            val chat = ChatRepository(db)
            chat.upsertCharacter(CharacterRecord(a, "A", "", null, null, 29, 0))
            val conv = chat.newConversation(a, "COMPANION").conversationId
            ConversationStateStore(db).put(conv, ConversationStateStore.Record(topicLabel = "Zahnarzt", lastUserAt = 1))
            ChatEventStore(db).insert(event("z"))
            chat.deleteCharacter(a)
            assertEquals(0L, db.longValue("SELECT count(*) FROM chat_events"))
            assertEquals(0L, db.longValue("SELECT count(*) FROM conversation_state"))
        }
    }

    @Test fun deleteIsLogged() {
        JdbcDb().use { db ->
            Schema.migrate(db)
            ChatRepository(db).upsertCharacter(CharacterRecord(a, "A", "", null, null, 29, 0))
            val s = ChatEventStore(db)
            s.insert(event("z")); s.delete("z")
            assertNull(s.get("z"))
            assertEquals(1L, db.longValue("SELECT count(*) FROM deletion_log WHERE object_type = 'chat_event'"))
        }
    }
}
