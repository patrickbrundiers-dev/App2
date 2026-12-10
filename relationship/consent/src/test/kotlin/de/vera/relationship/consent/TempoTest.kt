package de.vera.relationship.consent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Tempo-Auftrag §8: Pflichttests 1–4, 6, 13 auf Logikebene. Nur neutrale Testsätze. */
class TempoTest {
    private val allOn = IntimacySettings(romanceEnabled = true, adultIntimateEnabled = true, adultOnlyAcknowledged = true)
    private val adults = SceneParticipants(mapOf("Figur" to 29, "Ich" to 35))

    private fun scene(ceiling: IntimacyMode, settings: IntimacySettings = allOn) = ConsentMachine(settings).also {
        it.onUserAction(UserAction.StartScene(SceneEnvelope("s1", "c1", ceiling, adults, startedAt = 1L), IntimacyMode.ROMANTIC))
    }

    @Test
    fun clearWishesAreRecognisedHesitationIsNot() {
        listOf("Komm näher", "Ja, mehr Nähe bitte", "Küss mich").forEach { assertTrue(ConsentPhrases.wantsToStart(it), it) }
        listOf("Lass uns weitergehen", "Ich möchte mehr", "Mehr davon").forEach { assertTrue(ConsentPhrases.wantsMore(it), it) }
        listOf(
            "Vielleicht später mehr Nähe", "Komm näher, aber langsam", "Nein, nicht weitergehen", "Ich weiß nicht 😅",
            "Stopp, mach weiter mit der Geschichte", "Erzähl weiter", "Wie war dein Tag?", "",
        ).forEach { assertFalse(ConsentPhrases.wantsMore(it), it) }
        assertFalse(ConsentPhrases.wantsToStart("Mach weiter"), "„mach weiter“ startet nie, nur in einer laufenden Szene")
    }

    @Test
    fun wishRaisesOneStepNeverAboveCeilingAndModelCannotStackOnTop() {
        val m = scene(IntimacyMode.SENSUAL)
        assertEquals(IntimacyMode.SENSUAL, m.onUserWantsMore())
        // Modell will in derselben Antwort noch höher: bleibt.
        assertEquals(IntimacyMode.SENSUAL, m.onModelLevel(IntimacyMode.EROTIC_ADULT))
        assertNull(m.onUserWantsMore(), "Grenze erreicht")
        assertEquals(IntimacyMode.SENSUAL, m.mode)
    }

    @Test
    fun noRaiseWithoutSceneAfterStopOrWithoutAdultSwitch() {
        assertNull(ConsentMachine(allOn).onUserWantsMore(), "ohne Szene nichts")
        val stopped = scene(IntimacyMode.ADULT_INTIMATE_TEXT).also { it.onUserText("Stopp") }
        assertNull(stopped.onUserWantsMore())
        val noAdult = scene(IntimacyMode.ADULT_INTIMATE_TEXT, allOn.copy(adultIntimateEnabled = false))
        repeat(4) { noAdult.onUserWantsMore() }
        assertFalse(noAdult.mode.isAdult, "18+-Stufen nie ohne Intimmodus")
    }

    @Test
    fun slowerInSameTurnBlocksRaise() {
        val m = scene(IntimacyMode.ADULT_INTIMATE_TEXT)
        m.onUserWantsMore()
        m.onModelLevel(null)
        m.onUserText("bitte langsamer")
        assertNull(m.onUserWantsMore())
    }

    @Test
    fun tempoIsOnlyAPreferenceAndDefaultsToBalanced() {
        assertEquals(Tempo.BALANCED, Tempo.of(null))
        assertEquals(Tempo.BALANCED, Tempo.of(AdultSceneStyle(pace = "mittel")))
        Tempo.entries.forEach { assertEquals(it, Tempo.of(AdultSceneStyle(pace = it.pace))) }
        assertFalse(Tempo.SLOW.userWishCounts)
        // Tempo hat keinen Einfluss auf die Grenze.
        val s = AdultCharacterSettings(true, IntimacyMode.SENSUAL)
        val gate = de.vera.relationship.roles.RoleGate.evaluate(de.vera.relationship.roles.RoleGate.Input(de.vera.relationship.roles.AdultClass.ELIGIBLE))
        assertEquals(
            AdultPolicy.effectiveCeiling(allOn, s, IntimacyMode.ADULT_INTIMATE_TEXT, gate),
            AdultPolicy.effectiveCeiling(allOn, s.copy(sceneStyle = AdultSceneStyle(pace = "zuegig")), IntimacyMode.ADULT_INTIMATE_TEXT, gate),
        )
    }

    @Test
    fun directLetsInitiativeAskEarlierButNeverWhenOffOrDeclined() {
        val direct = InitiativeBudget(InitiativeLevel.RARE, InitiativeBudget.MIN_MESSAGES_DIRECT)
        repeat(2) { direct.onMessage() }
        assertTrue(direct.mayInitiateNow())
        direct.onDeclined()
        assertFalse(direct.mayInitiateNow())
        val off = InitiativeBudget(InitiativeLevel.OFF, InitiativeBudget.MIN_MESSAGES_DIRECT).also { b -> repeat(10) { b.onMessage() } }
        assertFalse(off.mayInitiateNow())
    }

    @Test
    fun noArtificialWaitButDeclineAndRepeatStillBlock() {
        // Erwachsenenmodus 2.0 M4: ausgewogen/Direkt ab der ersten Antwort, häufiger; Nein und Stopp beenden es.
        val often = InitiativeBudget(InitiativeLevel.OFTEN, InitiativeBudget.MIN_MESSAGES_BALANCED)
        assertTrue(often.mayInitiateNow())
        often.onSuggestion()
        assertFalse(often.mayInitiateNow(), "nie zwei hintereinander")
        often.onPlainAnswer(); repeat(InitiativeBudget.OFTEN_EVERY) { often.onMessage() }
        assertTrue(often.mayInitiateNow())
        often.onDeclined()
        repeat(50) { often.onMessage() }
        assertFalse(often.mayInitiateNow())
        val some = InitiativeBudget(InitiativeLevel.SOMETIMES, InitiativeBudget.MIN_MESSAGES_BALANCED)
        some.onSuggestion(); some.onPlainAnswer(); repeat(InitiativeBudget.SOMETIMES_EVERY - 1) { some.onMessage() }
        assertFalse(some.mayInitiateNow())
        some.onMessage(); assertTrue(some.mayInitiateNow())
        val slow = InitiativeBudget(InitiativeLevel.OFTEN, InitiativeBudget.MIN_MESSAGES)
        assertFalse(slow.mayInitiateNow(), "langsam wartet weiter")
    }

    @Test
    fun promptHasNoRepeatRuleAndStaysInBudget() {
        val lines = AdultContextBuilder.build(
            AdultContextBuilder.Input(
                AdultPolicy.Result.Allowed(IntimacyMode.SENSUAL, emptyList()), IntimacyMode.ROMANTIC, emptyList(),
                BoundaryChecker(emptyList(), emptyList()), emptyList(), style = AdultSceneStyle(pace = "zuegig"),
            ),
        )
        assertTrue(AdultContextBuilder.NO_REPEAT in lines)
        assertTrue(lines.any { it.startsWith("Tempo: direkt") })
        assertTrue(lines.sumOf { it.length } <= AdultContextBuilder.MAX_CHARS)
    }

    @Test
    fun directStartsSensualOnlyWithinCeiling() {
        val m = ConsentMachine(allOn)
        assertTrue(m.onUserAction(UserAction.StartScene(SceneEnvelope("s2", "c1", IntimacyMode.ROMANTIC, adults), IntimacyMode.SENSUAL)) is Decision.Rejected)
        assertTrue(m.onUserAction(UserAction.StartScene(SceneEnvelope("s3", "c1", IntimacyMode.SENSUAL, adults), IntimacyMode.SENSUAL)) is Decision.Accepted)
        assertEquals(IntimacyMode.SENSUAL, m.mode)
    }
}
