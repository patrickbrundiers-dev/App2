package de.vera.relationship.state

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ProgressTest {
    @Test fun startIsZeroAndListsWhatIsMissing() {
        val p = RelationshipRules.progress(RelationshipState(), romanceAllowed = false)
        assertEquals(Stage.FIRST_CONTACT, p.next)
        assertEquals(0f, p.fraction)
        assertTrue(p.missing.any { it.startsWith("Vertrautheit 0 von 6") } && p.missing.contains("noch 1 Gesprächstag"), p.missing.toString())
    }

    @Test fun halfwayAndWaitingAndTop() {
        val s = RelationshipState(Stage.STRANGERS, familiarity = 15, trust = 10, affection = 5, conversationDays = 0)
        assertEquals(0.75f, RelationshipRules.progress(s, false).fraction)
        val waiting = RelationshipRules.progress(s.copy(conversationDays = 1, proposed = Stage.FIRST_CONTACT), false)
        assertTrue(waiting.waitingForYou && waiting.fraction == 1f && waiting.missing.isEmpty())
        val top = RelationshipRules.progress(RelationshipState(Stage.SOULMATES), true)
        assertEquals(null, top.next)
    }

    @Test fun romanceOffIsNamed() {
        val s = RelationshipRules.startAt(Stage.CLOSE_FRIENDS, false)
        assertTrue(RelationshipRules.progress(s, romanceAllowed = false).missing.first().contains("Romantik"))
    }
}
