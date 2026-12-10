package de.vera.relationship.consent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Intimes Erleben Phase D/F (L7): Grenze nur für diese Szene, nie dauerhaft. Neutrale Testsätze. */
class SceneLimitTest {
    private val allOn = IntimacySettings(romanceEnabled = true, adultIntimateEnabled = true, adultOnlyAcknowledged = true)
    private val adults = SceneParticipants(mapOf("Figur" to 29, "Ich" to 35))

    @Test fun phraseExtractsTopic() {
        assertEquals("Kerzen", SceneLimitPhrase.of("Heute bitte keine Kerzen, okay?"))
        assertEquals("Musik", SceneLimitPhrase.of("diesmal keine Musik"))
        assertNull(SceneLimitPhrase.of("Ich mag keine Kerzen"))
        assertNull(SceneLimitPhrase.of("Heute war ein langer Tag"))
    }

    @Test fun limitLivesOnlyInThisScene() {
        val m = ConsentMachine(allOn)
        m.addSceneLimit("Kerzen")
        assertNull(m.envelope, "ohne Szene nichts")
        m.onUserAction(UserAction.StartScene(SceneEnvelope("s1", "c1", IntimacyMode.SENSUAL, adults, startedAt = 1L), IntimacyMode.ROMANTIC))
        m.addSceneLimit("Kerzen")
        assertEquals(setOf("Kerzen"), m.envelope!!.sceneLimits)
        m.onUserAction(UserAction.BackToNormal)
        m.onUserAction(UserAction.StartScene(SceneEnvelope("s2", "c1", IntimacyMode.SENSUAL, adults, startedAt = 2L), IntimacyMode.ROMANTIC))
        assertTrue(m.envelope!!.sceneLimits.isEmpty(), "neue Szene startet ohne die alte Szenengrenze")
    }

    @Test fun cappedInCountAndLength() {
        val m = ConsentMachine(allOn)
        m.onUserAction(UserAction.StartScene(SceneEnvelope("s1", "c1", IntimacyMode.SENSUAL, adults, startedAt = 1L), IntimacyMode.ROMANTIC))
        repeat(8) { m.addSceneLimit("Thema $it " + "x".repeat(60)) }
        assertEquals(5, m.envelope!!.sceneLimits.size)
        assertTrue(m.envelope!!.sceneLimits.all { it.length <= 40 })
    }
}
