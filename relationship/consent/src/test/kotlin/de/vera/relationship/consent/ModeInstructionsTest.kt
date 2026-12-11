package de.vera.relationship.consent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ModeInstructionsTest {
    @Test
    fun initiativeOnlyWhenAllowedAndEscalated() {
        val normal = ModeInstructions.forTurn(IntimacyMode.SENSUAL, stoppedEarlier = false)
        assertTrue(normal.any { "nicht von dir aus" in it })
        val auto = ModeInstructions.forTurn(IntimacyMode.SENSUAL, stoppedEarlier = false, initiativeAllowed = true)
        assertFalse(auto.any { "nicht von dir aus" in it })
        assertTrue(auto.containsAll(ModeInstructions.INITIATIVE))
        assertFalse(ModeInstructions.forTurn(IntimacyMode.NORMAL, false, initiativeAllowed = true).containsAll(ModeInstructions.INITIATIVE))
        assertTrue(ModeInstructions.forTurn(IntimacyMode.NORMAL, stoppedEarlier = true, initiativeAllowed = true).containsAll(ModeInstructions.AFTER_STOP))
    }

    @Test
    fun inLoveLinesOnlyWhenRomanceAllowedAndNoHardStop() {

        assertEquals(ModeInstructions.Feelings.OPEN, ModeInstructions.Feelings.of("offen", romanticBond = false, romanceAllowed = true, hardStopThisSession = false))
        assertEquals(ModeInstructions.Feelings.SECRET, ModeInstructions.Feelings.of("heimlich", romanticBond = true, romanceAllowed = true, hardStopThisSession = false))
        assertEquals(ModeInstructions.Feelings.OPEN, ModeInstructions.Feelings.of(null, romanticBond = true, romanceAllowed = true, hardStopThisSession = false))
        assertEquals(ModeInstructions.Feelings.NONE, ModeInstructions.Feelings.of("unklar", romanticBond = true, romanceAllowed = true, hardStopThisSession = false))
        assertEquals(ModeInstructions.Feelings.NONE, ModeInstructions.Feelings.of(null, romanticBond = false, romanceAllowed = true, hardStopThisSession = false))
        // Rolle, Nur-Freundschaft oder globaler Schalter sperren Romantik: nie verliebt.
        assertEquals(ModeInstructions.Feelings.NONE, ModeInstructions.Feelings.of("offen", romanticBond = true, romanceAllowed = false, hardStopThisSession = false))
        // Nach hartem Stopp im Gespräch: keine Flirtzeilen mehr.
        assertEquals(ModeInstructions.Feelings.NONE, ModeInstructions.Feelings.of("heimlich", romanticBond = true, romanceAllowed = true, hardStopThisSession = true))
    }

    @Test
    fun inLoveFlirtsWithoutExplicitContent() {
        val normal = ModeInstructions.forTurn(IntimacyMode.NORMAL, stoppedEarlier = false, feelings = ModeInstructions.Feelings.OPEN)
        assertTrue(normal.containsAll(ModeInstructions.IN_LOVE_OPEN))
        assertTrue(normal.any { "Nichts Explizites ohne Szene" in it })
        val romantic = ModeInstructions.forTurn(IntimacyMode.ROMANTIC, stoppedEarlier = false, feelings = ModeInstructions.Feelings.SECRET)
        assertFalse(romantic.any { "nicht von dir aus" in it })
        assertTrue(romantic.containsAll(ModeInstructions.IN_LOVE_SECRET))
        // Ohne Gefühle bleibt alles wie bisher.
        assertTrue(ModeInstructions.forTurn(IntimacyMode.ROMANTIC, stoppedEarlier = false).any { "nicht von dir aus" in it })
        // In expliziten Stufen und in Pause/Stopp keine Verliebt-Zeilen.
        assertFalse(ModeInstructions.forTurn(IntimacyMode.ADULT_INTIMATE_TEXT, false, feelings = ModeInstructions.Feelings.OPEN).containsAll(ModeInstructions.IN_LOVE_OPEN))
        assertFalse(ModeInstructions.forTurn(IntimacyMode.STOPPED, false, feelings = ModeInstructions.Feelings.OPEN).containsAll(ModeInstructions.IN_LOVE_OPEN))
        // Nach ruhig beendeter Szene: alte Szene bleibt zu.
        val after = ModeInstructions.forTurn(IntimacyMode.NORMAL, stoppedEarlier = true, feelings = ModeInstructions.Feelings.OPEN)
        assertTrue(after.contains(ModeInstructions.AFTER_STOP.first()))
    }
}
