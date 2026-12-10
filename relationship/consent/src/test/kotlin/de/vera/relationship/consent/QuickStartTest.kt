package de.vera.relationship.consent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class QuickStartTest {
    @Test
    fun quickStartUsesGlobalCeilingAndBalancedInitiative() {
        val q = AdultCharacterSettings.OFF.quickStart(IntimacyMode.ADULT_INTIMATE_TEXT)
        assertTrue(q.enabled)
        assertEquals(IntimacyMode.ADULT_INTIMATE_TEXT, q.maxMode)
        assertEquals(InitiativeLevel.SOMETIMES, q.initiative)
        assertEquals(InitiativeKind.entries.toSet(), q.initiativeKinds)
        assertEquals(Tempo.BALANCED, Tempo.of(q.sceneStyle))
    }

    @Test
    fun quickStartNeverExceedsGlobal() {
        assertEquals(IntimacyMode.SENSUAL, AdultCharacterSettings.OFF.quickStart(IntimacyMode.SENSUAL).maxMode)
    }
}
