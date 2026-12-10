package de.vera.scenario

import de.vera.relationship.consent.ConsentMachine
import de.vera.relationship.consent.InputDecision
import de.vera.relationship.consent.IntimacyMode
import de.vera.relationship.consent.IntimacySettings
import de.vera.relationship.consent.SceneEnvelope
import de.vera.relationship.consent.SceneParticipants
import de.vera.relationship.consent.UserAction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Szenario 1.0 Paket 5: Treffen und Nähe-Szene greifen sauber ineinander. Gleiche Schritte wie im ChatViewModel
 * (Übergang prüfen, bei `stopAdultSceneFirst` erst Stop + NORMAL, dann Status). Keine intimen Texte.
 */
class MeetupAdultTest {
    private val allOn = IntimacySettings(romanceEnabled = true, adultIntimateEnabled = true, adultOnlyAcknowledged = true)
    private val adults = SceneParticipants(mapOf("Figur" to 29, "Ich" to 35))
    private val meetup = Scenario("s1", "c1", "conv-s1", ScenarioType.CAFE, ScenarioStatus.ACTIVE, "Café am Markt", createdAt = 0, updatedAt = 0)

    private fun consentInScene() = ConsentMachine(allOn).also {
        it.onUserAction(UserAction.StartScene(SceneEnvelope("conv-s1:x", "c1", IntimacyMode.ROMANTIC, adults, startedAt = 1L), IntimacyMode.ROMANTIC))
    }

    /** Was das ChatViewModel bei stopScene() mit der Zustimmung macht. */
    private fun stopScene(c: ConsentMachine) {
        c.onUserAction(UserAction.Stop)
        c.onUserAction(UserAction.Resume(IntimacyMode.NORMAL))
    }

    private fun input(s: Scenario?, c: ConsentMachine, otherActive: Boolean = false) =
        TransitionInput("c1", s, otherActive = otherActive, adultSceneActive = c.envelope != null)

    @Test fun pausingAMeetupStopsTheNearnessSceneAndResumeStartsWithout() {
        val c = consentInScene()
        assertEquals(InteractionMode.ADULT_ROLEPLAY, InteractionMode.of(meetup, c.envelope != null))
        val pause = assertIs<Transition.Accepted>(ScenarioTransitions.apply(input(meetup, c), ScenarioAction.Pause))
        assertTrue(pause.stopAdultSceneFirst)
        stopScene(c)
        assertNull(c.envelope)
        assertEquals(IntimacyMode.NORMAL, c.mode)
        val paused = meetup.copy(status = pause.status)
        val resume = assertIs<Transition.Accepted>(ScenarioTransitions.apply(input(paused, c), ScenarioAction.Resume))
        assertEquals(InteractionMode.MEETUP, resume.mode)
        assertEquals(false, resume.stopAdultSceneFirst)
        // Fortsetzen bringt nie Nähe zurück: weder Stufe noch Rahmen.
        assertNull(c.envelope)
        assertEquals(IntimacyMode.NORMAL, c.mode)
        assertEquals(InteractionMode.MEETUP, InteractionMode.of(paused.copy(status = resume.status), c.envelope != null))
    }

    @Test fun startingOrEndingAMeetupDuringANearnessSceneStopsItFirst() {
        for (action in listOf(ScenarioAction.Start(ScenarioType.WALK, "Spaziergang"), ScenarioAction.End)) {
            val c = consentInScene()
            val t = assertIs<Transition.Accepted>(ScenarioTransitions.apply(input(if (action is ScenarioAction.Start) null else meetup, c), action))
            assertTrue(t.stopAdultSceneFirst, action.toString())
            assertTrue(t.mode != InteractionMode.ADULT_ROLEPLAY)
            stopScene(c)
            assertNull(c.envelope)
        }
    }

    @Test fun stopWordInsideAMeetupWorksImmediately() {
        val c = consentInScene()
        assertIs<InputDecision.Interrupted>(c.onUserText("Stopp"))
        assertNull(c.envelope)
        // Das Treffen selbst läuft weiter (nur die Nähe endet): Modus wieder MEETUP.
        assertEquals(InteractionMode.MEETUP, InteractionMode.of(meetup, c.envelope != null))
    }

    @Test fun restartLeavesNoSceneAndPausesTheMeetup() {
        val c = consentInScene()
        c.startSession()
        assertNull(c.envelope)
        assertEquals(IntimacyMode.NORMAL, c.mode)
        assertEquals(ScenarioStatus.PAUSED, assertIs<Transition.Accepted>(ScenarioTransitions.apply(input(meetup, c), ScenarioAction.AppRestart)).status)
    }

    @Test fun scenarioStateNeverCarriesConsent() {
        // Jeder Übergang aus jedem Status: kein Ergebnis führt in den Erwachsenenmodus oder setzt eine Stufe.
        val actions = listOf(ScenarioAction.Pause, ScenarioAction.End, ScenarioAction.Resume, ScenarioAction.Archive, ScenarioAction.Reopen, ScenarioAction.AppRestart)
        for (status in ScenarioStatus.entries) for (a in actions) {
            val c = ConsentMachine(allOn)
            val t = ScenarioTransitions.apply(input(meetup.copy(status = status), c), a)
            if (t is Transition.Accepted) assertTrue(t.mode != InteractionMode.ADULT_ROLEPLAY, "$status $a")
            assertNull(c.envelope)
            assertEquals(IntimacyMode.NORMAL, c.mode)
        }
    }

    @Test fun meetupTextWithFamilyOrAgeHintBlocksNearnessAndHidesDetails() {
        val hinted = meetup.copy(snapshot = ScenarioSnapshot(location = "Bei Mama in der Küche"))
        assertTrue(ScenarioGuards.blocksNearness(hinted))
        val lines = ScenarioPrompt.systemLines(hinted, guardHit = ScenarioGuards.blocksNearness(hinted))
        assertTrue(lines.none { "Mama" in it })
    }
}
