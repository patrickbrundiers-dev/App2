package de.vera.relationship.domain

import de.vera.relationship.domain.BalancedInitiative.Input
import de.vera.relationship.domain.BalancedInitiative.Kind
import de.vera.relationship.domain.BalancedInitiative.Memory
import de.vera.relationship.domain.BalancedInitiative.SceneRef
import de.vera.scenario.ScenarioType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Szenario 1.0 Paket 3: ausgewogene Eigeninitiative (Konzept §6). Neutrale Alltagstexte, keine intimen Inhalte. */
class BalancedInitiativeTest {
    private val day = BalancedInitiative.DAY
    private val now = 100 * day

    /** Gedächtnis nach [n] gewöhnlichen Zügen ohne Initiative. */
    private fun warm(n: Int, start: Memory = Memory()) = (1..n).fold(start) { m, _ ->
        BalancedInitiative.onReply(BalancedInitiative.onUserMessage(m, "ok", now), null, now)
    }

    private fun input(text: String = "Bin grad zu Hause.", m: Memory = warm(25), vararg kinds: String, hour: Int = 15) =
        Input(text, now, hour, gapDays = 0, memory = BalancedInitiative.onUserMessage(m, text, now), serious = false,
            initiativeKinds = kinds.toList(), interests = listOf("Musik"))

    @Test fun noMeetupIdeaRightAtTheStart() {
        val i = BalancedInitiative.plan(input(m = Memory(), kinds = arrayOf("vorschlaege")))
        assertNull(i, "erst nach 20 Nutzernachrichten")
    }

    @Test fun meetupIdeaAfterBudgetAndNeverAsRealMeeting() {
        val i = assertNotNull(BalancedInitiative.plan(input(kinds = arrayOf("vorschlaege"))))
        assertEquals(Kind.ACTIVITY_IDEA, i.kind)
        assertNotNull(i.template)
        assertTrue("nie ein echtes Treffen" in i.line && "kein Drängen" in i.line)
        assertTrue("nicht romantisch" in i.line, "ohne Romantik-Freigabe freundschaftlich gerahmt")
    }

    @Test fun atMostOneMeetupIdeaPerDayAndPer20Messages() {
        val first = BalancedInitiative.plan(input(kinds = arrayOf("vorschlaege")))!!
        val m = BalancedInitiative.onReply(BalancedInitiative.onUserMessage(warm(25), "x", now), first, now)
        assertNull(BalancedInitiative.plan(input(m = warm(25, m), kinds = arrayOf("vorschlaege"))), "am selben Tag nicht noch einmal")
        val later = input(m = warm(5, m), kinds = arrayOf("vorschlaege")).copy(now = now + 2 * day)
        assertNull(BalancedInitiative.plan(later), "zu wenige Nachrichten seit dem letzten Vorschlag")
    }

    @Test fun sameTemplateNotWithinSevenDays() {
        val m = warm(25).copy(templateAt = listOf(ScenarioType.CAFE, ScenarioType.WALK, ScenarioType.CITY).associateWith { now - day })
        val i = BalancedInitiative.plan(input(m = m, kinds = arrayOf("vorschlaege")))!!
        assertEquals(ScenarioType.TRIP, i.template)
        val all = m.copy(templateAt = m.templateAt + (ScenarioType.TRIP to now - day))
        assertNull(BalancedInitiative.plan(input(m = all, kinds = arrayOf("vorschlaege"))))
    }

    @Test fun declineMeansThreeDaysPause() {
        val offered = BalancedInitiative.plan(input(kinds = arrayOf("vorschlaege")))!!
        var m = BalancedInitiative.onReply(BalancedInitiative.onUserMessage(warm(25), "x", now), offered, now)
        m = BalancedInitiative.onUserMessage(m, "Nee, heute nicht", now)
        assertEquals(now, m.declinedAt)
        val soon = input(m = warm(40, m), kinds = arrayOf("vorschlaege")).copy(now = now + 2 * day)
        assertNull(BalancedInitiative.plan(soon))
        val after = soon.copy(now = now + 4 * day)
        assertNotNull(BalancedInitiative.plan(after))
    }

    @Test fun neverInSeriousMomentsQuestionsScenesOrRightAfterAnInitiative() {
        val base = input(kinds = arrayOf("vorschlaege", "weiter"))
        assertNotNull(BalancedInitiative.plan(base))
        assertNull(BalancedInitiative.plan(base.copy(serious = true)))
        assertNull(BalancedInitiative.plan(base.copy(sadMood = true)))
        assertNull(BalancedInitiative.plan(base.copy(meetupActive = true)))
        assertNull(BalancedInitiative.plan(base.copy(adultSceneActive = true)))
        assertNull(BalancedInitiative.plan(base.copy(promiseChosen = true)), "es bleibt bei einer Initiative")
        assertNull(BalancedInitiative.plan(base.copy(userText = "Was machst du heute?")))
        val justDid = base.memory.copy(lastInitiativeReply = base.memory.replies)
        assertNull(BalancedInitiative.plan(base.copy(memory = justDid)))
    }

    @Test fun seriousTurnFromTextBlocksToo() {
        assertTrue(SeriousTurn.detect("Mir geht's heute echt mies"))
    }

    @Test fun ownTopicRespectsStrength() {
        assertNull(BalancedInitiative.plan(input(m = warm(4), kinds = arrayOf("weiter"))), "ausgewogen: erst die 6. Antwort")
        val i = BalancedInitiative.plan(input(m = warm(5), kinds = arrayOf("weiter")))!!
        assertEquals(Kind.OWN_TOPIC, i.kind)
        assertTrue("Musik" in i.line)
        assertNotNull(BalancedInitiative.plan(input(m = warm(3), kinds = arrayOf("weiter")).copy(themen = "hoch")))
        assertNull(BalancedInitiative.plan(input(m = warm(8), kinds = arrayOf("weiter")).copy(themen = "niedrig")))
    }

    @Test fun profileKindsSwitchTypesAndUnsetMeansBalancedAll() {
        assertEquals(Kind.entries.toSet(), BalancedInitiative.allowedKinds(emptyList()))
        assertEquals(setOf(Kind.OWN_TOPIC), BalancedInitiative.allowedKinds(listOf("weiter", "rueckfragen")))
        assertNull(BalancedInitiative.plan(input(kinds = arrayOf("rueckfragen"))))
    }

    @Test fun sceneCallbackIsMarkedAsFictionAndPausesPerScene() {
        val scene = SceneRef("s-1", "Regen im Café", ScenarioType.CAFE, now - day)
        val base = input(m = warm(2), kinds = arrayOf("erinnert")).copy(scenes = listOf(scene), gapDays = 1)
        val i = BalancedInitiative.plan(base)!!
        assertEquals(Kind.SCENE_CALLBACK, i.kind)
        assertTrue("fiktiv, nicht wirklich passiert" in i.line)
        val m = BalancedInitiative.onReply(base.memory, i, now)
        val again = base.copy(memory = warm(3, m), now = now + day)
        assertNull(BalancedInitiative.plan(again), "dasselbe Treffen nicht schon am nächsten Tag")
        assertNull(BalancedInitiative.plan(base.copy(gapDays = 0)), "ohne Anlass kein Rückbezug")
        assertNotNull(BalancedInitiative.plan(base.copy(gapDays = 0, userText = "Ich war heute wieder im Café")), "Thema berührt")
    }

    @Test fun memoryRoundTripAndBrokenInput() {
        val m = Memory(4, 9, 3, Kind.OWN_TOPIC, 7L, 2, 3, 5L, mapOf(ScenarioType.CAFE to 11L), mapOf("s1" to 12L))
        assertEquals(m, Memory.decode(m.encode()))
        assertEquals(Memory(), Memory.decode("kaputt"))
        assertEquals(Memory(), Memory.decode(null))
    }

    @Test fun notificationGuardFallsBackOnPressure() {
        assertNull(NotificationGuard.safe("Warum meldest du dich so lange nicht?"))
        assertEquals("Wie war dein Tag?", NotificationGuard.safe("Wie war dein Tag?"))
        assertNull(NotificationGuard.safe(" "))
    }
}
