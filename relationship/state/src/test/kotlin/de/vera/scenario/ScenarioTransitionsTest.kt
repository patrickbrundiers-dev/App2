package de.vera.scenario

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Szenario 1.0, Konzept §3.2: gültige und abgelehnte Übergänge. Nur neutrale Texte. */
class ScenarioTransitionsTest {
    private fun scenario(status: ScenarioStatus, character: String = "a") =
        Scenario("s1", character, "c1", ScenarioType.CAFE, status, "Café am Markt", createdAt = 0, updatedAt = 0)

    private fun input(s: Scenario?, otherActive: Boolean = false, adult: Boolean = false, character: String = "a") =
        TransitionInput(character, s, otherActive, adult)

    private fun accepted(t: Transition) = assertIs<Transition.Accepted>(t)

    @Test fun startOpensMeetupNeverAdult() {
        val t = accepted(ScenarioTransitions.apply(input(null), ScenarioAction.Start(ScenarioType.CAFE, "Café am Markt")))
        assertEquals(ScenarioStatus.ACTIVE, t.status)
        assertEquals(InteractionMode.MEETUP, t.mode)
    }

    @Test fun startFromRunningAdultSceneClosesItFirst() {
        val t = accepted(ScenarioTransitions.apply(input(null, adult = true), ScenarioAction.Start(ScenarioType.WALK, "Spaziergang")))
        assertTrue(t.stopAdultSceneFirst)
        assertEquals(InteractionMode.MEETUP, t.mode)
    }

    @Test fun startRejectedWhenAnotherIsRunningOrTitleMissing() {
        assertIs<Transition.Rejected>(ScenarioTransitions.apply(input(null, otherActive = true), ScenarioAction.Start(ScenarioType.CAFE, "Café")))
        assertIs<Transition.Rejected>(ScenarioTransitions.apply(input(null), ScenarioAction.Start(ScenarioType.CAFE, " ")))
        assertIs<Transition.Rejected>(ScenarioTransitions.apply(input(null), ScenarioAction.Start(ScenarioType.CAFE, "x".repeat(81))))
    }

    @Test fun fullCycleChatMeetupPausedMeetupEnded() {
        var s = scenario(ScenarioStatus.ACTIVE)
        val pause = accepted(ScenarioTransitions.apply(input(s), ScenarioAction.Pause))
        assertEquals(ScenarioStatus.PAUSED, pause.status); assertEquals(InteractionMode.CHAT, pause.mode)
        s = s.copy(status = pause.status)
        val resume = accepted(ScenarioTransitions.apply(input(s), ScenarioAction.Resume))
        assertEquals(ScenarioStatus.ACTIVE, resume.status); assertEquals(InteractionMode.MEETUP, resume.mode)
        s = s.copy(status = resume.status)
        val end = accepted(ScenarioTransitions.apply(input(s), ScenarioAction.End))
        assertEquals(ScenarioStatus.ENDED, end.status)
        s = s.copy(status = end.status)
        assertEquals(ScenarioStatus.ARCHIVED, accepted(ScenarioTransitions.apply(input(s), ScenarioAction.Archive)).status)
    }

    @Test fun pauseAndEndCloseAdultSceneFirst() {
        val s = scenario(ScenarioStatus.ACTIVE)
        assertTrue(accepted(ScenarioTransitions.apply(input(s, adult = true), ScenarioAction.Pause)).stopAdultSceneFirst)
        assertTrue(accepted(ScenarioTransitions.apply(input(s, adult = true), ScenarioAction.End)).stopAdultSceneFirst)
        assertFalse(accepted(ScenarioTransitions.apply(input(s), ScenarioAction.Pause)).stopAdultSceneFirst)
    }

    @Test fun endedIsNeverResumedWithoutReopen() {
        val ended = scenario(ScenarioStatus.ENDED)
        assertIs<Transition.Rejected>(ScenarioTransitions.apply(input(ended), ScenarioAction.Resume))
        assertIs<Transition.Rejected>(ScenarioTransitions.apply(input(scenario(ScenarioStatus.ARCHIVED)), ScenarioAction.Resume))
        val reopened = accepted(ScenarioTransitions.apply(input(ended), ScenarioAction.Reopen))
        assertEquals(ScenarioStatus.PAUSED, reopened.status)
        assertEquals(InteractionMode.CHAT, reopened.mode)
    }

    @Test fun invalidTransitionsAreRejected() {
        assertIs<Transition.Rejected>(ScenarioTransitions.apply(input(scenario(ScenarioStatus.PAUSED)), ScenarioAction.Pause))
        assertIs<Transition.Rejected>(ScenarioTransitions.apply(input(scenario(ScenarioStatus.ENDED)), ScenarioAction.End))
        assertIs<Transition.Rejected>(ScenarioTransitions.apply(input(scenario(ScenarioStatus.ACTIVE)), ScenarioAction.Archive))
        assertIs<Transition.Rejected>(ScenarioTransitions.apply(input(scenario(ScenarioStatus.ACTIVE)), ScenarioAction.Reopen))
        assertIs<Transition.Rejected>(ScenarioTransitions.apply(input(scenario(ScenarioStatus.PAUSED), otherActive = true), ScenarioAction.Resume))
        assertIs<Transition.Rejected>(ScenarioTransitions.apply(input(null), ScenarioAction.Pause))
    }

    @Test fun otherFiguresScenarioCannotBeTouched() {
        val s = scenario(ScenarioStatus.PAUSED, character = "b")
        for (a in listOf(ScenarioAction.Resume, ScenarioAction.End, ScenarioAction.Pause, ScenarioAction.Reopen, ScenarioAction.Archive)) {
            assertIs<Transition.Rejected>(ScenarioTransitions.apply(input(s, character = "a"), a), a.toString())
        }
    }

    @Test fun restartPausesRunningAndNeverStartsAnything() {
        assertEquals(ScenarioStatus.PAUSED, accepted(ScenarioTransitions.apply(input(scenario(ScenarioStatus.ACTIVE)), ScenarioAction.AppRestart)).status)
        assertEquals(ScenarioStatus.ENDED, accepted(ScenarioTransitions.apply(input(scenario(ScenarioStatus.ENDED)), ScenarioAction.AppRestart)).status)
        assertEquals(InteractionMode.CHAT, accepted(ScenarioTransitions.apply(input(scenario(ScenarioStatus.ACTIVE)), ScenarioAction.AppRestart)).mode)
    }

    @Test fun noTransitionEverLeadsToAdultMode() {
        val all = ScenarioStatus.entries.flatMap { st ->
            listOf(ScenarioAction.Pause, ScenarioAction.End, ScenarioAction.Resume, ScenarioAction.Archive, ScenarioAction.Reopen, ScenarioAction.AppRestart)
                .map { ScenarioTransitions.apply(input(scenario(st), adult = true), it) }
        } + ScenarioTransitions.apply(input(null, adult = true), ScenarioAction.Start(ScenarioType.FREE, "Frei"))
        assertTrue(all.filterIsInstance<Transition.Accepted>().none { it.mode == InteractionMode.ADULT_ROLEPLAY })
    }

    @Test fun derivedModeOnlyAdultWithConsentEnvelope() {
        val s = scenario(ScenarioStatus.ACTIVE)
        assertEquals(InteractionMode.MEETUP, InteractionMode.of(s, adultSceneActive = false))
        assertEquals(InteractionMode.ADULT_ROLEPLAY, InteractionMode.of(s, adultSceneActive = true))
        assertEquals(InteractionMode.CHAT, InteractionMode.of(scenario(ScenarioStatus.PAUSED), adultSceneActive = false))
        assertEquals(InteractionMode.CHAT, InteractionMode.of(null, adultSceneActive = false))
    }

    @Test fun scenarioTextsCanOnlyBlockNeverAllow() {
        assertFalse(ScenarioGuards.blocksNearness(scenario(ScenarioStatus.ACTIVE)))
        assertTrue(ScenarioGuards.blocksNearness(scenario(ScenarioStatus.ACTIVE).copy(setting = "Café mit Mama")))
        assertTrue(ScenarioGuards.blocksNearness(scenario(ScenarioStatus.ACTIVE).copy(snapshot = ScenarioSnapshot(situation = "Sie ist 15 Jahre alt"))))
    }
}
