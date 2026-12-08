package de.vera.relationship.consent

import kotlin.test.Test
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
}
