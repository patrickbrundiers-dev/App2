package de.vera.memory

import de.vera.core.model.CharacterId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OpeningStoreTest {
    private var t = 1000L
    private val db = JdbcDb().also { Schema.migrate(it) }
    private val chat = ChatRepository(db) { t++ }
    private val lu = CharacterRecord(CharacterId("lu"), "Lu", "x", null, null, null, 0).also { chat.upsertCharacter(it) }

    @Test fun nurInLeeresGespraechUndNieDoppelt() {
        val c = chat.currentConversation(lu.id)
        val parts = listOf("opening-scene-1" to "*Treppenhaus.*", "opening-msg-1" to "Hi!")
        assertTrue(chat.insertOpening(c.conversationId, parts))
        assertFalse(chat.insertOpening(c.conversationId, listOf("opening-scene-2" to "*nochmal*")), "zweiter Aufruf (Neustart, Doppeltippen)")
        assertEquals(listOf("*Treppenhaus.*", "Hi!"), chat.messages(c.conversationId).map { it.text })
        assertTrue(chat.messages(c.conversationId).all { it.role == "ASSISTANT" && it.intimacy == "NORMAL" })
        // Wiederöffnen: dasselbe Gespräch, kein neuer Einstieg
        assertEquals(c.conversationId, chat.currentConversation(lu.id).conversationId)
        // „Neues Gespräch“ leert den Verlauf: dann darf der Einstieg wieder kommen
        chat.clearConversation(c.conversationId)
        assertTrue(chat.insertOpening(c.conversationId, listOf("opening-msg-3" to "Hi again!")))
        db.close()
    }

    @Test fun kiNachrichtNurVorDerErstenNutzernachricht() {
        val c = chat.currentConversation(lu.id)
        chat.insertOpening(c.conversationId, listOf("opening-scene-1" to "*Szene*"))
        assertTrue(chat.appendOpeningMessage(c.conversationId, "opening-msg-1", "Hallo!"))
        assertFalse(chat.appendOpeningMessage(c.conversationId, "opening-msg-2", "Nochmal"), "nie zwei erste Nachrichten")
        val d = chat.newConversation(lu.id, "COMPANION")
        chat.insertOpening(d.conversationId, listOf("opening-scene-9" to "*Szene*"))
        chat.appendMessage(d.conversationId, "USER", "Ich war schneller")
        assertFalse(chat.appendOpeningMessage(d.conversationId, "opening-msg-9", "Zu spät"))
        db.close()
    }
}
