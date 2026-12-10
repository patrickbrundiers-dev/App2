package de.vera.relationship.consent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Marktvergleich M3: „Ausblenden“ beendet die Szene aus jeder Stufe, ohne Zustimmung mitzunehmen. */
class FadeOutTest {
    private val settings = IntimacySettings(romanceEnabled = true, adultIntimateEnabled = true, adultOnlyAcknowledged = true)

    @Test fun fadeOutFromEveryLevelEndsScene() {
        for (target in IntimacyMode.LADDER.filter { it.rank >= IntimacyMode.ROMANTIC.rank }) {
            val m = ConsentMachine(settings)
            val env = SceneEnvelope("s-$target", "c1", IntimacyMode.ADULT_INTIMATE_TEXT, SceneParticipants(mapOf("user" to 30, "c1" to 28)), startedAt = 1L)
            m.onUserAction(UserAction.StartScene(env, IntimacyMode.ROMANTIC))
            while (m.mode.rank < target.rank) { m.onUserWantsMore(); m.onModelLevel(null) }
            assertEquals(target, m.mode)
            m.onUserAction(UserAction.FadeOut)
            assertEquals(IntimacyMode.NORMAL, m.mode, "$target")
            assertNull(m.envelope, "$target")
            // Danach hebt nichts die Stufe ohne neuen Tipp an.
            m.onModelLevel(IntimacyMode.ADULT_INTIMATE_TEXT)
            assertEquals(IntimacyMode.NORMAL, m.mode)
        }
    }

    @Test fun fadeOutLineIsNeverExplicit() {
        assertTrue(ModeInstructions.FADE_OUT.any { "ohne explizite Inhalte" in it })
        assertFalse(ModeInstructions.FADE_OUT.any { "weiter" in it.lowercase() && "nicht" !in it })
    }
}
