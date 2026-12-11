package de.vera.memory

import de.vera.core.model.CharacterId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StyleTest {
    private val vera = CharacterId("vera")
    private var now = 1L

    private fun setup(): StyleRepository {
        val db = JdbcDb()
        Schema.migrate(db)
        ChatRepository(db).upsertCharacter(CharacterRecord(vera, "VERA", "", null, null, 27, 0))
        ChatRepository(db).upsertCharacter(CharacterRecord(CharacterId("nele"), "Nele", "", null, null, 30, 1))
        return StyleRepository(db) { now++ }
    }

    @Test
    fun singleOutlierDoesNotChangeStyle() {
        val s = setup()
        s.rate(vera, "m1", StyleRepository.Reason.MACHINE, null)
        assertTrue(s.hints(vera).isEmpty())
        s.rate(vera, "m2", StyleRepository.Reason.MACHINE, null)
        assertTrue(s.hints(vera).single().contains("Maschine"))
    }

    @Test
    fun likedAnswerBecomesToneExampleOnlyForThatCharacter() {
        val s = setup()
        s.rate(vera, "m1", StyleRepository.Reason.GOOD, "Oh nein, komm her. Erzähl mal, was los war.")
        val hint = s.hints(vera).single()
        // Conversation Integrity P1: nur Merkmale, nie der Wortlaut (Lena-Fall: das Modell schrieb das Beispiel ab).
        assertTrue(hint.contains("eher kurz") && hint.contains("ohne Emoji") && hint.contains("ohne Frage am Ende"), hint)
        assertTrue(!hint.contains("Erzähl mal") && !hint.contains("komm her"), hint)
        assertTrue(s.hints(CharacterId("nele")).isEmpty())
        assertEquals(listOf("Oh nein, komm her. Erzähl mal, was los war."), s.likedExcerpts(vera))
    }

    @Test
    fun traitsDescribeLengthEmojisAndQuestion() {
        assertEquals("mittellang, mit einem Emoji, endet mit einer Frage",
            StyleRepository.traits("Oh, wie lieb von dir! 🥰 Ich stehe gerade mit einem vollen Einkaufswagen im Laden und suche Zutaten. Wie läuft dein Tag so?"))
        assertEquals("eher kurz, mit ein paar Emojis, endet mit einer Frage", StyleRepository.traits("Echt? 😄 Wie war es? ✨"))
    }

    @Test
    fun excerptExpiresWithItsAnswer() {
        val db = JdbcDb(); Schema.migrate(db)
        val chat = ChatRepository(db)
        chat.upsertCharacter(CharacterRecord(vera, "VERA", "", null, null, 27, 0))
        val s = StyleRepository(db) { now++ }
        val c = chat.currentConversation(vera).conversationId
        chat.appendMessage(c, "ASSISTANT", "Antwort eins mit Text", "a1")
        chat.appendMessage(c, "ASSISTANT", "Antwort zwei mit Text", "a2")
        s.rate(vera, "a1", StyleRepository.Reason.GOOD, "Antwort eins mit Text")
        s.rate(vera, "a2", StyleRepository.Reason.GOOD, "Antwort zwei mit Text")
        chat.deleteMessage("a2")
        assertEquals(listOf("Antwort eins mit Text"), s.likedExcerpts(vera))
        chat.clearConversation(c)
        assertTrue(s.likedExcerpts(vera).isEmpty())
        assertEquals(2, s.count(vera), "Die Bewertungen selbst bleiben (Stil-Hinweise), nur die Texte verfallen")
    }

    @Test
    fun rerateReplacesAndNegativeStoresNoText() {
        val s = setup()
        s.rate(vera, "m1", StyleRepository.Reason.GOOD, "Text")
        s.rate(vera, "m1", StyleRepository.Reason.TOO_LONG, "Text")
        assertEquals(StyleRepository.Reason.TOO_LONG, s.ratingOf("m1"))
        assertEquals(1, s.count(vera))
        assertTrue(s.hints(vera).none { "Text" in it })
        s.clear(vera)
        assertEquals(0, s.count(vera))
    }
}

class RelationshipRepositoryTest {
    @Test
    fun persistsAndCascades() {
        val db = JdbcDb()
        Schema.migrate(db)
        val chat = ChatRepository(db)
        val id = CharacterId("vera")
        chat.upsertCharacter(CharacterRecord(id, "VERA", "", null, null, 27, 0))
        val repo = RelationshipRepository(db)
        assertEquals(de.vera.relationship.state.Stage.STRANGERS, repo.get(id).stage)
        val day = java.time.LocalDate.of(2026, 12, 9)
        val s = repo.record(id, listOf(de.vera.relationship.state.RelationshipEvent.Message(day)), romanceAllowed = false)
        assertEquals(s, repo.get(id))
        assertEquals(day, repo.get(id).lastDay)
        repo.update(id) { de.vera.relationship.state.RelationshipRules.startAt(de.vera.relationship.state.Stage.PARTNERS, true) }
        // Romantik aus: Partnerschaft fällt beim nächsten Ereignis auf enge Freunde zurück.
        assertEquals(de.vera.relationship.state.Stage.CLOSE_FRIENDS, repo.record(id, emptyList(), romanceAllowed = false).stage)
        chat.deleteCharacter(id)
        assertEquals(0L, db.longValue("SELECT count(*) FROM relationship_state"))
    }
}
