package de.vera.conversation

import de.vera.ai.engine.SamplingParams
import de.vera.ai.prompt.CharacterBrief
import de.vera.ai.prompt.PromptBuilder
import de.vera.core.model.CharacterId
import de.vera.core.model.ChatMessage
import de.vera.core.model.ChatRole
import de.vera.core.model.ConversationKind
import de.vera.memory.CharacterRecord
import de.vera.memory.ChatRepository
import de.vera.memory.DiaryRepository
import de.vera.memory.MemoryRepository
import de.vera.memory.Schema
import de.vera.memory.StyleRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Conversation Integrity, Phase 1 (Audit, docs/CONVERSATION_INTEGRITY_PHASE1.md): hält den HEUTIGEN Stand fest, ohne
 * Produktivcode zu ändern. Synthetische Texte, keine echten Chats.
 *
 * Fall aus dem Auftrag: dieselbe Antwort der Figur steht an zwei verschiedenen Stellen. Diese Tests zeigen, welcher Weg
 * im Code eine alte Antwort wörtlich in eine spätere, fremde Anfrage bringt (Befund K1) und welche Wege es nicht tun.
 * Tests mit „heute“ im Namen beschreiben einen Befund; nach der Korrektur (Phase 2) werden sie umgedreht.
 */
class ConversationIntegrityAuditTest {
    private val lena = CharacterId("lena")
    private val mara = CharacterId("mara")
    private val on = TurnMemory.Switches(remember = true, diary = true, learning = true)

    /** Synthetisch, angelehnt an die Lage im Auftrag (Figur bedankt sich, erzählt vom Einkauf, fragt nach dem Tag). */
    private val likedAnswer = "Oh, wie lieb von dir! Ich stehe gerade mit einem vollen Einkaufswagen im Laden. Wie läuft dein Tag so?"

    private class Env(val chat: ChatRepository, val mem: MemoryRepository, val diary: DiaryRepository, val style: StyleRepository)

    private fun env(): Env {
        val db = JdbcDb(); Schema.migrate(db)
        val chat = ChatRepository(db)
        chat.upsertCharacter(CharacterRecord(lena, "Lena", "ruhig", null, null, 29, 0))
        chat.upsertCharacter(CharacterRecord(mara, "Mara", "offen", null, null, 34, 1))
        return Env(chat, MemoryRepository(db), DiaryRepository(db), StyleRepository(db))
    }

    private fun Env.recall(id: CharacterId, text: String) =
        TurnMemory.recall(mem, diary, style, id, text, ConversationKind.COMPANION, on)

    private fun prompt(hints: List<String>, history: List<ChatMessage>, userMessage: String) =
        PromptBuilder().build(
            TurnPrompt.assemble(
                TurnPrompt.Frame(
                    "r", SidePrompts.Frame(CharacterBrief("Lena", "29"), "Patrick"), ConversationKind.COMPANION, "",
                    history, userMessage, SamplingParams.CHAT_DEFAULT,
                ),
                TurnContext(styleHints = hints),
            ),
        ).request

    /** Befund K1: Ein 👍 legt die ganze Antwort wörtlich in JEDE spätere Anfrage dieser Figur, egal worum es gerade geht. */
    @Test fun heute_gelobteAntwortStehtWoertlichInJederSpaeterenAnfrage() {
        val e = env()
        val conv = e.chat.currentConversation(lena)
        val answerId = e.chat.appendMessage(conv.conversationId, "ASSISTANT", likedAnswer)
        e.style.rate(lena, answerId, StyleRepository.Reason.GOOD, likedAnswer)

        // Später, ganz andere Lage: kein Einkauf, kein Rezept.
        val other = "Ich sitze gerade im Zug nach Hamburg."
        val req = prompt(e.recall(lena, other).styleHints, listOf(ChatMessage(ChatRole.USER, "Guten Morgen")), other)
        assertTrue(req.systemPrompt.contains(likedAnswer), "Die gelobte Antwort steht wörtlich im Systemprompt")
        assertFalse(req.turnContext.orEmpty().contains(likedAnswer))
    }

    /** Befund K1b: „Neues Gespräch“ leert den Verlauf, das Stilbeispiel bleibt und wirkt im neuen Gespräch weiter. */
    @Test fun heute_stilbeispielUeberlebtNeuesGespraech() {
        val e = env()
        val conv = e.chat.currentConversation(lena)
        val answerId = e.chat.appendMessage(conv.conversationId, "ASSISTANT", likedAnswer)
        e.style.rate(lena, answerId, StyleRepository.Reason.GOOD, likedAnswer)
        e.chat.clearConversation(conv.conversationId)

        assertTrue(e.chat.messages(conv.conversationId).isEmpty())
        assertTrue(e.recall(lena, "Hallo").styleHints.any { it.contains(likedAnswer) })
    }

    /** Befund K1c: Das Beispiel bleibt auch, wenn die Antwort selbst gelöscht wurde. */
    @Test fun heute_stilbeispielUeberlebtGeloeschteAntwort() {
        val e = env()
        val conv = e.chat.currentConversation(lena)
        val answerId = e.chat.appendMessage(conv.conversationId, "ASSISTANT", likedAnswer)
        e.style.rate(lena, answerId, StyleRepository.Reason.GOOD, likedAnswer)
        e.chat.deleteMessage(answerId)

        assertTrue(e.recall(lena, "Hallo").styleHints.any { it.contains(likedAnswer) })
    }

    /** Test C (Charaktertrennung) für diesen Weg: Lenas Beispiel kommt nie zu Mara. */
    @Test fun stilbeispielBleibtBeiSeinerFigur() {
        val e = env()
        val conv = e.chat.currentConversation(lena)
        val answerId = e.chat.appendMessage(conv.conversationId, "ASSISTANT", likedAnswer)
        e.style.rate(lena, answerId, StyleRepository.Reason.GOOD, likedAnswer)

        assertTrue(e.recall(mara, "Hallo").styleHints.none { it.contains(likedAnswer) })
    }

    /** Befund K2: Der Chat nutzt immer denselben Startwert. Gleiche Eingabe ergibt auf dem Gerät dieselbe Antwort. */
    @Test fun heute_chatStartwertIstFest() {
        assertEquals(0, SamplingParams.CHAT_DEFAULT.seed)
        assertEquals(SamplingParams.CHAT_DEFAULT.seed, prompt(emptyList(), emptyList(), "a").sampling.seed)
    }

    /** Schritte 2, 3 und 9 aus dem Auftrag: eindeutige Nachrichten-ID, genau ein Eintrag, Reihenfolge nach Einfügen. */
    @Test fun nachrichtenSindEindeutigUndInEinfuegeReihenfolge() {
        val e = env()
        val c = e.chat.currentConversation(lena).conversationId
        e.chat.appendMessage(c, "USER", "eins", "u1")
        e.chat.appendMessage(c, "ASSISTANT", "zwei", "a1")
        e.chat.appendMessage(c, "USER", "drei", "u2")
        assertFailsWith<Exception>("Dieselbe ID ein zweites Mal speichern geht nicht") { e.chat.appendMessage(c, "ASSISTANT", "zwei", "a1") }
        assertEquals(listOf("u1", "a1", "u2"), e.chat.messages(c).map { it.messageId })
    }

    /** Test B (Gesprächstrennung): Verlauf wird nur je Gespräch geladen, Figuren haben getrennte Gespräche. */
    @Test fun verlaeufeSindJeGespraechUndFigurGetrennt() {
        val e = env()
        val l = e.chat.currentConversation(lena).conversationId
        val m = e.chat.currentConversation(mara).conversationId
        assertTrue(l != m)
        e.chat.appendMessage(l, "USER", "Rezept", "lu")
        e.chat.appendMessage(m, "USER", "Akkuschrauber", "mu")
        assertEquals(listOf("lu"), e.chat.messages(l).map { it.messageId })
        assertEquals(listOf("mu"), e.chat.messages(m).map { it.messageId })
    }

    /** Test G (Cache) auf Prompt-Ebene: gleiche Nachricht in zwei Verläufen ergibt zwei verschiedene Anfragen. */
    @Test fun gleicheNachrichtAnderesGespraechGibtAndereAnfrage() {
        val a = prompt(emptyList(), listOf(ChatMessage(ChatRole.VERA, "Schickst du mir das Rezept?")), "Ja, ich schicke es dir.")
        val b = prompt(emptyList(), listOf(ChatMessage(ChatRole.VERA, "Wie war die Arbeit?")), "Ja, ich schicke es dir.")
        assertEquals(a.systemPrompt, b.systemPrompt)
        assertTrue(a.history != b.history, "Verlauf unterscheidet die Anfragen; die Engine setzt nur bei exakt gleichem Verlauf fort")
    }
}
