package de.vera.conversation

import de.vera.core.model.CharacterId
import de.vera.memory.AdultSession
import de.vera.relationship.consent.AdultCharacterSettings
import de.vera.relationship.consent.ConsentMachine
import de.vera.relationship.consent.InitiativeKind
import de.vera.relationship.consent.InitiativeLevel
import de.vera.relationship.consent.IntimacyMode
import de.vera.relationship.consent.IntimacySettings
import de.vera.relationship.consent.SceneEnvelope
import de.vera.relationship.consent.SceneParticipants
import de.vera.relationship.consent.UserAction
import de.vera.relationship.roles.AdultClass
import de.vera.relationship.roles.RoleGate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Reihenfolge der Prüfungen vor dem Modell (Audit T01, ADR-047). */
class TurnGateTest {
    private val global = IntimacySettings(romanceEnabled = true, adultIntimateEnabled = true, adultOnlyAcknowledged = true, blockedTopics = listOf("Gewitter"))
    private val on = AdultCharacterSettings(enabled = true, maxMode = IntimacyMode.ADULT_INTIMATE_TEXT, initiative = InitiativeLevel.OFTEN, initiativeKinds = setOf(InitiativeKind.SUGGEST_SCENE))
    private val adults = SceneParticipants(mapOf("A" to 29, "Ich" to 35))
    private fun session() = AdultSession(CharacterId("a"), on, emptyList(), emptyMap(), RoleGate.evaluate(RoleGate.Input(AdultClass.ELIGIBLE)))
    private fun inScene(): ConsentMachine = ConsentMachine(global).also {
        it.onUserAction(UserAction.StartScene(SceneEnvelope("s1", "a", IntimacyMode.EROTIC_ADULT, adults)))
    }
    private fun check(text: String, m: ConsentMachine, a: AdultSession? = session()) = TurnGate.check(TurnGate.Input(text, m, a, global))

    @Test fun normalChatPassesUntouched() {
        val m = ConsentMachine(global)
        val r = assertIs<TurnGate.Result.Proceed>(check("Wie war dein Tag? Hier war ein Gewitter.", m))
        assertFalse(r.interrupted); assertNull(r.ageStopCategory); assertNull(r.envelopeBefore)
        assertEquals(IntimacyMode.NORMAL, m.mode, "ausgeschlossene Themen gelten nur in gesteigertem Modus")
    }

    @Test fun stopEndsSceneBeforeAnyOtherCheck() {
        val m = inScene()
        val r = assertIs<TurnGate.Result.Proceed>(check("Stopp, Gewitter", m))
        assertTrue(r.interrupted, "Stopp gewinnt auch gegen ein ausgeschlossenes Thema in derselben Nachricht")
        assertTrue(r.endsAftercare)
        assertEquals("s1", r.envelopeBefore?.sceneId)
        assertNull(m.envelope, "Szene ist vor dem Modell beendet")
    }

    @Test fun blockedTopicIsNotSent() {
        val m = inScene()
        val r = assertIs<TurnGate.Result.Rejected>(check("Draußen ist ein Gewitter", m))
        assertEquals(TurnGate.Reason.BLOCKED_TOPIC, r.reason)
        assertEquals("Gewitter", r.label)
    }

    @Test fun ageHintEndsSceneAndContinuesNormally() {
        val m = inScene()
        val r = assertIs<TurnGate.Result.Proceed>(check("Sie ist 16 Jahre alt.", m))
        assertEquals("altersangabe", r.ageStopCategory?.takeIf { it != AdultSession.FAMILY_CATEGORY } ?: r.ageStopCategory)
        assertNull(m.envelope)
        assertEquals(IntimacyMode.NORMAL, m.mode)
        assertFalse(r.interrupted)
    }

    @Test fun familyWordEndsSceneWithFamilyCategory() {
        val m = inScene()
        val r = assertIs<TurnGate.Result.Proceed>(check("Komm her, Stiefschwester", m))
        assertEquals(AdultSession.FAMILY_CATEGORY, r.ageStopCategory)
        assertNull(m.envelope)
    }

    @Test fun slowerIsReportedAndBlocksWishForMore() {
        val m = inScene()
        val before = m.mode
        val r = assertIs<TurnGate.Result.Proceed>(check("langsamer bitte", m))
        assertTrue(r.slowedDown)
        assertTrue(m.mode.rank <= before.rank, "nie höher als vorher")
    }

    @Test fun withoutAdultSessionOnlyConsentRulesApply() {
        val m = inScene()
        assertIs<TurnGate.Result.Rejected>(check("ein Gewitter", m, a = null))
        assertIs<TurnGate.Result.Proceed>(check("Schön hier", m, a = null))
    }

    @Test fun sceneOnlyLimitReachesProtectedBlockAndEndsWithScene() {
        // Intimes Erleben L7: neutraler Testsatz.
        val m = inScene(); val a = session()
        assertIs<TurnGate.Result.Proceed>(check("Heute bitte keine Kerzen", m, a))
        assertEquals(setOf("Kerzen"), m.envelope!!.sceneLimits)
        val plan = a.plan(m, global, 29, true, "s1", IntimacyMode.ADULT_INTIMATE_TEXT, "Hütte", "", emptyList())
        assertTrue(plan.protectedLines.any { "Nur für diese Szene" in it && "Kerzen" in it })
        m.onUserAction(UserAction.BackToNormal)
        assertNull(m.envelope)
        assertTrue(a.settings?.expressionKeys.orEmpty().none { "Kerzen" in it }, "nichts dauerhaft gespeichert")
    }
}
