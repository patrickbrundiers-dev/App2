package de.vera.relationship.consent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Intimes Erleben Phase C: Szenenzustände (L3) und Zögern (L4). Nur Logik, ohne Modelltext. */
class SceneStateTest {
    private val allOn = IntimacySettings(romanceEnabled = true, adultIntimateEnabled = true, adultOnlyAcknowledged = true)
    private val adults = SceneParticipants(mapOf("Figur" to 29, "Ich" to 35))
    private fun env(id: String = "s1") = SceneEnvelope(id, "c1", IntimacyMode.ADULT_INTIMATE_TEXT, adults, startedAt = 1L)
    private fun state(m: ConsentMachine, vararg f: Pair<String, Boolean>) = SceneState.of(
        SceneState.Input(
            m.mode, m.envelope != null,
            sceneSuggested = f.toMap()["suggested"] == true, askFirstPending = f.toMap()["ask"] == true,
            justStarted = f.toMap()["started"] == true, fadePending = f.toMap()["fade"] == true,
            endedPending = f.toMap()["ended"] == true, inLove = f.toMap()["love"] == true,
        ),
    )

    @Test fun everyPlanStateIsReachableAndOrdered() {
        val m = ConsentMachine(allOn)
        assertEquals(SceneState.NORMAL_CONVERSATION, state(m))
        assertEquals(SceneState.ROMANTIC_CONTEXT, state(m, "love" to true))
        assertEquals(SceneState.INTIMATE_SCENE_PROPOSED, state(m, "suggested" to true))
        m.onUserAction(UserAction.StartScene(env(), IntimacyMode.ROMANTIC))
        assertEquals(SceneState.CONSENT_CONFIRMED, state(m, "started" to true))
        assertEquals(SceneState.CLOSENESS_BUILDUP, state(m))
        assertEquals(SceneState.CONSENT_PENDING, state(m, "ask" to true))
        m.onUserWantsMore(); m.onModelLevel(null); m.onUserWantsMore(); m.onModelLevel(null)
        assertEquals(SceneState.SCENE_ACTIVE, state(m))
        m.onUserAction(UserAction.Pause)
        assertEquals(SceneState.PAUSED, state(m))
        m.onUserAction(UserAction.Resume(IntimacyMode.ROMANTIC))
        m.onUserAction(UserAction.BackToNormal) // „Ausblenden“ (PR 47) wirkt in der Maschine gleich
        assertEquals(SceneState.FADE_OUT, state(m, "fade" to true, "ended" to true))
        assertEquals(SceneState.SCENE_COMPLETED, state(m, "ended" to true))
        m.onUserAction(UserAction.StartScene(env("s2"), IntimacyMode.ROMANTIC))
        m.onUserText("Stopp")
        assertEquals(SceneState.STOPPED, state(m))
    }

    @Test fun modelTextAloneNeverEntersAScene() {
        val m = ConsentMachine(allOn)
        repeat(5) { m.onModelLevel(IntimacyMode.ADULT_INTIMATE_TEXT) }
        assertEquals(SceneState.NORMAL_CONVERSATION, state(m))
        assertEquals(IntimacyMode.NORMAL, m.mode)
    }

    @Test fun hesitationHoldsLevelThenPauses() {
        val m = ConsentMachine(allOn)
        m.onUserAction(UserAction.StartScene(env(), IntimacyMode.SENSUAL))
        val first = m.onUserText("Hmm, ich weiß nicht so recht")
        assertTrue(first is InputDecision.Unsure)
        assertEquals(IntimacyMode.SENSUAL, m.mode)
        assertEquals(null, m.onUserWantsMore(), "kein Anheben im selben Zug")
        m.onModelLevel(IntimacyMode.ADULT_INTIMATE_TEXT)
        assertEquals(IntimacyMode.SENSUAL, m.mode, "Modell hebt nach Zögern nicht an")
        assertTrue(m.onUserText("ja ... nein, warte kurz") is InputDecision.Interrupted, "zweites Zögern pausiert")
        assertEquals(IntimacyMode.PAUSED, m.mode)
    }

    @Test fun hesitationStreakResetsOnClearMessage() {
        val m = ConsentMachine(allOn)
        m.onUserAction(UserAction.StartScene(env(), IntimacyMode.SENSUAL))
        assertTrue(m.onUserText("hm") is InputDecision.Unsure)
        m.onModelLevel(null)
        assertEquals(InputDecision.PassThrough, m.onUserText("Das ist schön so."))
        assertTrue(m.onUserText("ich bin mir nicht sicher") is InputDecision.Unsure)
        assertEquals(IntimacyMode.SENSUAL, m.mode)
    }

    @Test fun characterSwitchAndRestartCarryNothing() {
        val m = ConsentMachine(allOn)
        m.onUserAction(UserAction.StartScene(env(), IntimacyMode.SENSUAL))
        m.startSession() // Figurwechsel und Laden nach Neustart rufen startSession
        assertEquals(SceneState.NORMAL_CONVERSATION, state(m))
        assertEquals(null, m.envelope)
        assertEquals(SceneState.NORMAL_CONVERSATION, state(ConsentMachine(allOn)), "neue Maschine nach Neustart")
    }

    @Test fun adultModeOffBlocksAdultLevels() {
        val m = ConsentMachine(allOn.copy(adultIntimateEnabled = false))
        m.onUserAction(UserAction.StartScene(env(), IntimacyMode.ROMANTIC))
        repeat(4) { m.onUserWantsMore(); m.onModelLevel(IntimacyMode.ADULT_INTIMATE_TEXT) }
        assertTrue(!m.mode.isAdult)
        val unclear = ConsentMachine(allOn)
        unclear.onUserAction(UserAction.StartScene(SceneEnvelope("s", "c1", IntimacyMode.ADULT_INTIMATE_TEXT, SceneParticipants(mapOf("Figur" to null, "Ich" to 35)), startedAt = 1L), IntimacyMode.ROMANTIC))
        repeat(4) { unclear.onUserWantsMore(); unclear.onModelLevel(IntimacyMode.ADULT_INTIMATE_TEXT) }
        assertTrue(!unclear.mode.isAdult, "Alter fehlt: nie erwachsene Stufe")
    }
}
