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
 * Conversation Integrity (docs/CONVERSATION_INTEGRITY_PHASE1.md): Regressionstests zum Lena-Fall (dieselbe Antwort an
 * zwei Stellen). Synthetische Texte, keine echten Chats. In Phase 1 hielten die Tests den Befund fest; seit Phase 2
 * (P1–P3) prüfen sie die Korrektur.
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

    /** K1 behoben (P1): Nach einem 👍 stehen nur Merkmale im Prompt, nie der Wortlaut der Antwort. */
    @Test fun gelobteAntwortStehtNichtMehrImPrompt() {
        val e = env()
        val conv = e.chat.currentConversation(lena)
        val answerId = e.chat.appendMessage(conv.conversationId, "ASSISTANT", likedAnswer)
        e.style.rate(lena, answerId, StyleRepository.Reason.GOOD, likedAnswer)

        val other = "Ich sitze gerade im Zug nach Hamburg."
        val req = prompt(e.recall(lena, other).styleHints, listOf(ChatMessage(ChatRole.USER, "Guten Morgen")), other)
        assertFalse(req.systemPrompt.contains("Einkaufswagen"), "Kein Wort der gelobten Antwort im Systemprompt")
        assertFalse(req.turnContext.orEmpty().contains("Einkaufswagen"))
        assertTrue(req.systemPrompt.contains("mittellang, ohne Emoji, endet mit einer Frage"), "Merkmale bleiben als Stilhinweis")
    }

    /** K1b behoben: „Neues Gespräch“ nimmt den Text des Beispiels mit. */
    @Test fun stilbeispielVerfaelltMitNeuemGespraech() {
        val e = env()
        val conv = e.chat.currentConversation(lena)
        val answerId = e.chat.appendMessage(conv.conversationId, "ASSISTANT", likedAnswer)
        e.style.rate(lena, answerId, StyleRepository.Reason.GOOD, likedAnswer)
        e.chat.clearConversation(conv.conversationId)

        assertTrue(e.style.likedExcerpts(lena).isEmpty())
        assertTrue(e.recall(lena, "Hallo").styleHints.none { it.contains("Merkmalen") })
    }

    /** K1c behoben: Das Beispiel verfällt mit der gelöschten Antwort. */
    @Test fun stilbeispielVerfaelltMitGeloeschterAntwort() {
        val e = env()
        val conv = e.chat.currentConversation(lena)
        val answerId = e.chat.appendMessage(conv.conversationId, "ASSISTANT", likedAnswer)
        e.style.rate(lena, answerId, StyleRepository.Reason.GOOD, likedAnswer)
        e.chat.deleteMessage(answerId)

        assertTrue(e.style.likedExcerpts(lena).isEmpty())
    }

    /** Test C (Charaktertrennung) für diesen Weg: Lenas Beispiel kommt nie zu Mara. */
    @Test fun stilbeispielBleibtBeiSeinerFigur() {
        val e = env()
        val conv = e.chat.currentConversation(lena)
        val answerId = e.chat.appendMessage(conv.conversationId, "ASSISTANT", likedAnswer)
        e.style.rate(lena, answerId, StyleRepository.Reason.GOOD, likedAnswer)

        assertTrue(e.recall(mara, "Hallo").styleHints.isEmpty())
        assertTrue(e.style.likedExcerpts(mara).isEmpty())
    }

    /** K2 behoben (P3): Startwert je Gespräch und Tag, stabil innerhalb eines Tages (Fortsetzung bleibt möglich). */
    @Test fun chatStartwertHaengtAnGespraechUndTag() {
        val day = java.time.LocalDate.of(2026, 12, 10)
        assertEquals(ChatSeed.of("c1", day), ChatSeed.of("c1", day))
        assertTrue(ChatSeed.of("c1", day) != ChatSeed.of("c2", day))
        assertTrue(ChatSeed.of("c1", day) != ChatSeed.of("c1", day.plusDays(1)))
        assertTrue(ChatSeed.of("c1", day) >= 0 && ChatSeed.retry(ChatSeed.of("c1", day)) >= 0)
        assertTrue(ChatSeed.retry(5) != 5)
    }

    /** K3 behoben (P2): Der Screenshot-Fall als Regressionstest. Eine abgeschriebene Antwort wird erkannt, eine passende nicht. */
    @Test fun screenshotFall_wiederholteAntwortWirdErkannt() {
        val earlier = listOf("Schickst du mir das Rezept nachher?", likedAnswer)
        // Wörtlich wiederholt, auch mit kleiner Änderung.
        assertTrue(RepeatCheck.isRepeat(likedAnswer, earlier))
        assertTrue(RepeatCheck.isRepeat(likedAnswer.replace("Tag", "Freitag"), earlier))
        // Passende neue Antwort auf „Ja, ich schicke es dir.“
        assertFalse(RepeatCheck.isRepeat("Super, danke dir! Dann probiere ich es am Wochenende gleich aus.", earlier))
        // Kurze Floskeln dürfen sich wiederholen.
        assertFalse(RepeatCheck.isRepeat("Super, danke dir!", listOf("Super, danke dir!")))
        assertEquals(0.0, RepeatCheck.similarity(likedAnswer, emptyList()))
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
