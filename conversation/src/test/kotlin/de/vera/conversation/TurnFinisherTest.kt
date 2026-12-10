package de.vera.conversation

import de.vera.memory.AdultSession
import de.vera.relationship.consent.ConsentMachine
import de.vera.relationship.consent.IntimacyMode
import de.vera.relationship.consent.IntimacySettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TurnFinisherTest {
    private val global = IntimacySettings(romanceEnabled = true, adultIntimateEnabled = true, adultOnlyAcknowledged = true, blockedTopics = listOf("Gewitter"))

    @Test fun hiddenPostWins() {
        val post = AdultSession.Post("(Antwort ausgeblendet.)", IntimacyMode.NORMAL, ageStop = true, hidden = true)
        assertEquals("(Antwort ausgeblendet.)", TurnFinisher.finalText("roh", post, serious = false, escalated = true, consent = ConsentMachine(global)))
    }

    @Test fun blockedTopicHiddenOnlyWhenEscalated() {
        val m = ConsentMachine(global)
        assertEquals(TurnFinisher.HIDDEN_TOPIC_TEXT, TurnFinisher.finalText("Ein Gewitter zieht auf.", null, false, escalated = true, consent = m))
        assertTrue("Gewitter" in TurnFinisher.finalText("Ein Gewitter zieht auf.", null, false, escalated = false, consent = m))
    }

    @Test fun streamHoldWithoutAdultSessionUsesTopics() {
        val m = ConsentMachine(global)
        assertTrue(TurnFinisher.holdWhileStreaming("Gewitter", "Gewitter", null, m, global, escalatedBefore = true))
        assertFalse(TurnFinisher.holdWhileStreaming("Gewitter", "Gewitter", null, m, global, escalatedBefore = false))
    }
}
