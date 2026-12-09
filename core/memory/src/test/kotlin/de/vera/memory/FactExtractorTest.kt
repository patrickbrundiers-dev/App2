package de.vera.memory

import de.vera.core.model.CharacterId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FactExtractorTest {
    private val c = CharacterId("vera")
    private fun facts(text: String) = FactExtractor.extract(c, text).candidates.map { it.key to it.content }

    @Test
    fun name() {
        assertEquals(listOf("user.name" to "Dein Gegenüber heißt Patrick."), facts("Hi, ich heiße Patrick und bin neu hier."))
        assertEquals("user.name", facts("Mein Name ist anna.").single().first)
        assertEquals("Dein Gegenüber heißt Anna.", facts("Mein Name ist anna.").single().second)
    }

    @Test
    fun favourites() {
        assertEquals(listOf("user.liebling.essen" to "Lieblingsessen deines Gegenübers: Käsespätzle."), facts("Mein Lieblingsessen ist Käsespätzle."))
        assertEquals("user.liebling.farbe", facts("Meine Lieblingsfarbe ist dunkelblau, aber egal").single().first)
    }

    @Test
    fun placeJobAgePet() {
        assertEquals("Dein Gegenüber wohnt in Köln.", facts("Ich wohne in Köln.").single().second)
        assertEquals("Beruf deines Gegenübers: Elektriker.", facts("Ich arbeite als Elektriker.").single().second)
        assertEquals("Dein Gegenüber ist 34 Jahre alt.", facts("Ich bin 34 Jahre alt").single().second)
        assertEquals("Dein Gegenüber hat einen hund namens Bello.", facts("Ich habe einen Hund namens Bello.").single().second)
    }

    @Test
    fun severalFactsInOneSentence() {
        assertEquals(listOf("user.name", "user.wohnort"), facts("Ich heiße Patrick und wohne in Köln.").map { it.first })
    }

    @Test
    fun likes() {
        assertEquals("Dein Gegenüber mag Jazz.", facts("Ich mag Jazz.").single().second)
        assertEquals("user.mag_nicht.koriander", facts("Ich mag keinen Koriander.").single().first)
        assertEquals("user.mag_nicht.montage", facts("Ich hasse Montage!").single().first)
    }

    @Test
    fun skipsQuestionsHypotheticalsNegationsAndAffection() {
        assertTrue(facts("Magst du Jazz? Ich heiße doch Tom?").isEmpty())
        assertTrue(facts("Wenn ich in Berlin wohnen würde, wäre alles anders.").isEmpty())
        assertTrue(facts("Ich mag dich.").isEmpty())
        assertTrue(facts("Ich bin 12").isEmpty())
    }

    @Test
    fun correctionMarked() {
        val r = FactExtractor.extract(c, "Nein, ich heiße Patrick, nicht Patrik.").candidates.single()
        assertEquals(SourceType.USER_CORRECTION, r.sourceType)
        assertEquals("Dein Gegenüber heißt Patrick.", r.content)
    }

    @Test
    fun rememberAndForget() {
        assertEquals("Am Freitag ist mein Zahnarzttermin.", facts("Merk dir bitte: am Freitag ist mein Zahnarzttermin").single().second)
        assertEquals(listOf("meinen Job"), FactExtractor.extract(c, "Vergiss das mit meinen Job.").forget)
        assertTrue(FactExtractor.extract(c, "Vergiss es.").forget.isEmpty())
    }
}
