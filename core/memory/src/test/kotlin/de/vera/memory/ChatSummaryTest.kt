package de.vera.memory

import de.vera.core.model.CharacterId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChatSummaryTest {
    private var t = 1000L
    private val db = JdbcDb().also { Schema.migrate(it) }
    private val chat = ChatRepository(db) { t }

    private fun character(id: String, name: String) = CharacterRecord(CharacterId(id), name, "x", null, null, null, 0).also { chat.upsertCharacter(it) }

    @Test fun oneRowPerCharacterWithRealLastMessageNewestFirst() {
        val lina = character("lina", "Lina"); val mara = character("mara", "Mara"); character("ohne", "Ohne Chat")
        val cl = chat.currentConversation(lina.id)
        val cm = chat.currentConversation(mara.id)
        t = 2000; chat.appendMessage(cl.conversationId, "USER", "Hallo Lina")
        t = 3000; chat.appendMessage(cm.conversationId, "USER", "Hi Mara")
        t = 4000; chat.appendMessage(cl.conversationId, "ASSISTANT", "*lächelt* Hallo!", intimacy = "ROMANTIC")

        val s = chat.chatSummaries()
        assertEquals(listOf("lina", "mara"), s.map { it.characterId.value })
        val first = s.first()
        assertEquals("*lächelt* Hallo!", first.lastText)
        assertFalse(first.lastFromUser)
        assertTrue(first.lastIntimate)
        assertEquals(4000L, first.lastAt)
        assertEquals(2000L, first.firstAt)
        assertEquals(2, first.messageCount)
        assertTrue(s[1].lastFromUser)
        assertFalse(s[1].lastIntimate)
        db.close()
    }

    @Test fun clearedConversationHasNoMessagesAndDeletedCharacterDisappears() {
        val lina = character("lina", "Lina"); val mara = character("mara", "Mara")
        val cl = chat.currentConversation(lina.id)
        chat.appendMessage(cl.conversationId, "USER", "eins")
        chat.appendMessage(chat.currentConversation(mara.id).conversationId, "USER", "zwei")
        chat.clearConversation(cl.conversationId)
        val cleared = chat.chatSummaries().single { it.characterId == lina.id }
        assertEquals(0, cleared.messageCount)
        assertNull(cleared.lastText)
        chat.deleteCharacter(mara.id)
        assertEquals(listOf("lina"), chat.chatSummaries().map { it.characterId.value })
        assertEquals(setOf(lina.id), chat.characterCreatedAt().keys)
        db.close()
    }

    @Test fun openingMessagesDoNotCount() {
        val lina = character("lina", "Lina")
        val c = chat.currentConversation(lina.id)
        t = 2000; chat.appendMessage(c.conversationId, "ASSISTANT", "Es regnet.", messageId = "opening-scene-1")
        t = 2500; chat.appendMessage(c.conversationId, "ASSISTANT", "Hallo!", messageId = "opening-first-1")
        val only = chat.chatSummaries().single()
        assertEquals(0, only.messageCount)
        assertNull(only.lastText)
        assertNull(only.firstAt)
        t = 3000; chat.appendMessage(c.conversationId, "USER", "Hi Lina")
        val s = chat.chatSummaries().single()
        assertEquals(1, s.messageCount)
        assertEquals("Hi Lina", s.lastText)
        assertEquals(3000L, s.firstAt)
        db.close()
    }
}
