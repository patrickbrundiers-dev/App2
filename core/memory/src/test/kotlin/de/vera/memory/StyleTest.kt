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
        assertTrue(s.hints(vera).single().contains("Erzähl mal"))
        assertTrue(s.hints(CharacterId("nele")).isEmpty())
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
