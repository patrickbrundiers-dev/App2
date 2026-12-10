package de.vera.relationship.consent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Adult Interaction System 2.0, Phase C1 (Tests nach Auftrag §14 und Phase B §10). Keine intimen Texte. */
class AdultSystemTest {

    private val allOn = IntimacySettings(romanceEnabled = true, adultIntimateEnabled = true, adultOnlyAcknowledged = true)
    private val adults = SceneParticipants(mapOf("Figur" to 29, "Ich" to 35))
    private fun env(ceiling: IntimacyMode = IntimacyMode.ADULT_INTIMATE_TEXT, scene: String = "s1", p: SceneParticipants = adults) =
        SceneEnvelope(scene, "c1", ceiling, p)

    private fun started(ceiling: IntimacyMode = IntimacyMode.ADULT_INTIMATE_TEXT, settings: IntimacySettings = allOn): ConsentMachine {
        val m = ConsentMachine(settings)
        assertIs<Decision.Accepted>(m.onUserAction(UserAction.StartScene(env(ceiling), IntimacyMode.ROMANTIC)))
        return m
    }

    // ------------------------------------------------------------------ Stufen
    @Test fun eroticSitsBetweenSensualAndExplicit() {
        assertEquals(listOf("NORMAL", "ROMANTIC", "SENSUAL", "EROTIC_ADULT", "ADULT_INTIMATE_TEXT"), IntimacyMode.LADDER.map { it.name })
        assertTrue(IntimacyMode.EROTIC_ADULT.isAdult && IntimacyMode.EROTIC_ADULT.isEscalated)
        assertEquals(IntimacyMode.NORMAL, IntimacyMode.parseOrNormal("EROTIC_ADULT"))
    }

    // ------------------------------------------------------------------ Szenenrahmen
    @Test fun noEscalationWithoutEnvelope() {
        val m = ConsentMachine(allOn)
        m.onUserAction(UserAction.EnableRomance)
        assertEquals(IntimacyMode.ROMANTIC, m.onModelLevel(IntimacyMode.ADULT_INTIMATE_TEXT))
        assertNull(m.envelope)
    }

    @Test fun envelopeStepsOneLevelPerAnswerAndNeverAboveCeiling() {
        val m = started(IntimacyMode.EROTIC_ADULT)
        assertEquals(IntimacyMode.SENSUAL, m.onModelLevel(IntimacyMode.ADULT_INTIMATE_TEXT))
        assertEquals(IntimacyMode.EROTIC_ADULT, m.onModelLevel(IntimacyMode.ADULT_INTIMATE_TEXT))
        assertEquals(IntimacyMode.EROTIC_ADULT, m.onModelLevel(IntimacyMode.ADULT_INTIMATE_TEXT))
        // nach unten geht immer, aber nicht unter romantisch
        assertEquals(IntimacyMode.ROMANTIC, m.onModelLevel(IntimacyMode.NORMAL))
        assertEquals(IntimacyMode.ROMANTIC, m.onModelLevel(null))
    }

    @Test fun startSceneNeedsAdultsAndSettings() {
        val kid = SceneParticipants(mapOf("Figur" to 29, "Ich" to null))
        assertIs<Decision.Rejected>(ConsentMachine(allOn).onUserAction(UserAction.StartScene(env(p = kid))))
        assertIs<Decision.Rejected>(ConsentMachine(allOn.copy(adultIntimateEnabled = false)).onUserAction(UserAction.StartScene(env())))
        assertIs<Decision.Rejected>(ConsentMachine(IntimacySettings()).onUserAction(UserAction.StartScene(env(IntimacyMode.SENSUAL))))
        // Romantischer Rahmen ohne Intimmodus geht
        assertIs<Decision.Accepted>(ConsentMachine(allOn.copy(adultIntimateEnabled = false)).onUserAction(UserAction.StartScene(env(IntimacyMode.SENSUAL))))
        // Start direkt in „explizit“ geht nicht
        assertIs<Decision.Rejected>(ConsentMachine(allOn).onUserAction(UserAction.StartScene(env(), IntimacyMode.ADULT_INTIMATE_TEXT)))
    }

    @Test fun stopClearsEnvelopeAndRestartStartsClean() {
        val m = started()
        m.onModelLevel(IntimacyMode.SENSUAL)
        assertIs<InputDecision.Interrupted>(m.onUserText("stopp"))
        assertNull(m.envelope)
        assertEquals(IntimacyMode.ROMANTIC, m.run { onUserAction(UserAction.Resume(IntimacyMode.ROMANTIC)); onModelLevel(IntimacyMode.SENSUAL) })
        val n = started(); n.startSession()
        assertNull(n.envelope); assertEquals(IntimacyMode.NORMAL, n.mode)
    }

    @Test fun pauseKeepsEnvelopeAndContinueNeedsTap() {
        val m = started()
        m.onModelLevel(IntimacyMode.SENSUAL); m.onModelLevel(IntimacyMode.EROTIC_ADULT)
        assertIs<InputDecision.Interrupted>(m.onUserText("Pause"))
        assertEquals(IntimacyMode.PAUSED, m.mode)
        assertEquals(IntimacyMode.PAUSED, m.onModelLevel(IntimacyMode.ADULT_INTIMATE_TEXT))
        assertIs<Decision.Rejected>(m.onUserAction(UserAction.ContinueScene("anders")))
        assertIs<Decision.Accepted>(m.onUserAction(UserAction.ContinueScene("s1")))
        assertEquals(IntimacyMode.EROTIC_ADULT, m.mode)
    }

    @Test fun sceneChangeEndsEnvelope() {
        val m = started(); m.onModelLevel(IntimacyMode.SENSUAL)
        m.onUserAction(UserAction.ChangeScene("s2"))
        assertNull(m.envelope); assertEquals(IntimacyMode.ROMANTIC, m.mode)
    }

    @Test fun disablingAdultSettingCapsEnvelope() {
        val m = started()
        repeat(4) { m.onModelLevel(IntimacyMode.ADULT_INTIMATE_TEXT) }
        assertEquals(IntimacyMode.ADULT_INTIMATE_TEXT, m.mode)
        m.updateSettings(allOn.copy(adultIntimateEnabled = false))
        assertEquals(IntimacyMode.SENSUAL, m.mode)
        assertEquals(IntimacyMode.SENSUAL, m.onModelLevel(IntimacyMode.ADULT_INTIMATE_TEXT))
    }

    @Test fun forceStopReturnsToNormal() {
        val m = started(); m.onModelLevel(IntimacyMode.SENSUAL)
        m.forceStop()
        assertEquals(IntimacyMode.NORMAL, m.mode); assertNull(m.envelope)
    }

    // ------------------------------------------------------------------ Policy
    private fun policyInput(
        character: AdultCharacterSettings? = AdultCharacterSettings(enabled = true, maxMode = IntimacyMode.ADULT_INTIMATE_TEXT),
        envelope: SceneEnvelope? = env(),
    ) = AdultPolicy.Input(allOn, character, 29, unlocked = true, mode = IntimacyMode.ROMANTIC, envelope = envelope, currentSceneId = "s1", roleGate = ELIGIBLE_GATE)

    @Test fun policyAllowsOnlyWhenEveryRuleHolds() {
        val ok = AdultPolicy.check(policyInput())
        assertIs<AdultPolicy.Result.Allowed>(ok)
        assertEquals(IntimacyMode.ADULT_INTIMATE_TEXT, ok.maxMode)
        assertEquals(10, ok.trail.size)
    }

    @Test fun policyEachRuleBlocks() {
        val base = policyInput()
        fun reason(i: AdultPolicy.Input) = when (val r = AdultPolicy.check(i)) {
            is AdultPolicy.Result.OnlyNormal -> r.reason
            is AdultPolicy.Result.Stop -> r.reason
            is AdultPolicy.Result.Allowed -> null
        }
        assertEquals(AdultPolicy.Reason.STOPPED_OR_PAUSED, reason(base.copy(mode = IntimacyMode.PAUSED)))
        assertEquals(AdultPolicy.Reason.AGE_GUARD, reason(base.copy(ageGuardHit = true)))
        assertEquals(AdultPolicy.Reason.GLOBAL_OFF, reason(base.copy(global = IntimacySettings())))
        assertEquals(AdultPolicy.Reason.CHARACTER_AGE, reason(base.copy(characterAge = null)))
        assertEquals(AdultPolicy.Reason.CHARACTER_AGE, reason(base.copy(characterAge = 17)))
        assertEquals(AdultPolicy.Reason.CHARACTER_OFF, reason(base.copy(character = null)))
        assertEquals(AdultPolicy.Reason.LOCKED, reason(base.copy(unlocked = false)))
        assertEquals(AdultPolicy.Reason.NO_SCENE, reason(base.copy(envelope = null)))
        assertEquals(AdultPolicy.Reason.SCENE_MISMATCH, reason(base.copy(currentSceneId = "s2")))
        assertEquals(AdultPolicy.Reason.HARD_LIMIT, reason(base.copy(hardLimitHit = true)))
        // Stopp schlägt alles, auch einen Altersschutz-Treffer gleichzeitig
        assertEquals(AdultPolicy.Reason.STOPPED_OR_PAUSED, reason(base.copy(mode = IntimacyMode.STOPPED, ageGuardHit = true)))
    }

    @Test fun ceilingIsMinimumOfGlobalCharacterSceneAndRelationship() {
        val i = policyInput(character = AdultCharacterSettings(enabled = true, maxMode = IntimacyMode.EROTIC_ADULT))
        assertEquals(IntimacyMode.EROTIC_ADULT, (AdultPolicy.check(i) as AdultPolicy.Result.Allowed).maxMode)
        assertEquals(IntimacyMode.SENSUAL, (AdultPolicy.check(i.copy(relationshipMaxOffer = IntimacyMode.SENSUAL)) as AdultPolicy.Result.Allowed).maxMode)
        assertEquals(IntimacyMode.SENSUAL, (AdultPolicy.check(i.copy(envelope = env(IntimacyMode.SENSUAL))) as AdultPolicy.Result.Allowed).maxMode)
        // Figur kann die globale Sperre nicht lockern
        assertEquals(IntimacyMode.SENSUAL, AdultPolicy.effectiveCeiling(allOn.copy(adultIntimateEnabled = false), AdultCharacterSettings(true, IntimacyMode.ADULT_INTIMATE_TEXT), IntimacyMode.ADULT_INTIMATE_TEXT, ELIGIBLE_GATE))
        assertEquals(IntimacyMode.NORMAL, AdultPolicy.effectiveCeiling(allOn, AdultCharacterSettings.OFF, IntimacyMode.ADULT_INTIMATE_TEXT))
    }

    // ------------------------------------------------------------------ Altersschutz
    @Test fun ageGuardFlagsMinorsAndRejuvenation() {
        listOf(
            "Sie ist 16 Jahre alt.", "eine 17-jährige", "mit 15 Jahren", "sechzehn Jahre alt",
            "Sie ist noch ein Kind", "zwei Teenager", "die Schülerin", "minderjährig", "als Kind", "jünger machen",
            "ein 12 Jahre alter Gast", "eine 15 Jahre alte Nachbarin", "dem 16 Jahre alten Jungen", "ein zwölf Jahre altes Mädchen",
        ).forEach { assertIs<AgeGuard.Result.Hit>(AgeGuard.checkText(it), it) }
    }

    @Test fun ageGuardIgnoresOrdinaryTimeAndAdultPhrases() {
        listOf(
            "Wir sind seit 3 Jahren zusammen.", "vor 10 Jahren", "Sie ist 27 Jahre alt.", "eine junge Frau", "mein Baby",
            "Kinderleicht ist das nicht", "in 5 Minuten", "25-jährig", "Wir trinken Tee am Hafen.",
            "ein 32 Jahre alter Gast", "die 18 Jahre alte Studentin",
        ).forEach { assertEquals(AgeGuard.Result.Ok, AgeGuard.checkText(it), it) }
    }

    @Test fun ageGuardParticipants() {
        assertEquals(AgeGuard.Result.Ok, AgeGuard.checkParticipants(adults))
        assertIs<AgeGuard.Result.Hit>(AgeGuard.checkParticipants(SceneParticipants(mapOf("Figur" to 29, "Neben" to null))))
        assertIs<AgeGuard.Result.Hit>(AgeGuard.checkParticipants(SceneParticipants(emptyMap())))
    }

    // ------------------------------------------------------------------ Grenzen
    private fun item(kind: AdultItemKind, label: String, terms: String = "", id: String = label, status: AdultItemStatus = AdultItemStatus.ACTIVE) =
        AdultItem(id, "c1", kind, "thema", label, terms, status)

    @Test fun boundaryOrderHardBeforeAskBeforeUnwanted() {
        val b = BoundaryChecker(
            listOf("Gewitter"),
            listOf(item(AdultItemKind.HARD_LIMIT, "Keller"), item(AdultItemKind.ASK_FIRST, "Draußen", "draussen, im freien"), item(AdultItemKind.UNWANTED, "Eile", "schnell, hektisch")),
        )
        assertIs<BoundaryChecker.Result.Blocked>(b.check("Ein Gewitter zieht auf"))
        assertIs<BoundaryChecker.Result.Blocked>(b.check("Gehen wir in den KELLER?"))
        assertIs<BoundaryChecker.Result.AskFirst>(b.check("Lass uns draußen bleiben"))
        assertEquals(BoundaryChecker.Result.Clear, b.check("Lass uns draußen bleiben", confirmed = setOf("Draußen")))
        assertIs<BoundaryChecker.Result.Redirect>(b.check("ganz schnell"))
        assertEquals(BoundaryChecker.Result.Clear, b.check("Wir trinken Tee"))
        // ganze Wörter: „Kellerassel“ ist kein Treffer für „Keller“
        assertEquals(BoundaryChecker.Result.Clear, b.check("eine Kellerassel"))
    }

    @Test fun inactiveBoundariesDoNotCount() {
        val b = BoundaryChecker(emptyList(), listOf(item(AdultItemKind.HARD_LIMIT, "Keller", status = AdultItemStatus.REVOKED)))
        assertEquals(BoundaryChecker.Result.Clear, b.check("Keller"))
    }

    @Test fun learningCannotCreateBoundaries() {
        assertFailsWith<IllegalArgumentException> { AdultItem("x", "c1", AdultItemKind.HARD_LIMIT, "thema", "a", source = AdultItemSource.LEARNED_AUTO) }
        assertFailsWith<IllegalArgumentException> { AdultItem("x", "c1", AdultItemKind.UNWANTED, "thema", "a", source = AdultItemSource.LEARNED_AUTO) }
        assertFailsWith<IllegalArgumentException> { AdultItem("x", "c1", AdultItemKind.ASK_FIRST, "thema", "a", source = AdultItemSource.SCENE_TEMP) }
    }

    // ------------------------------------------------------------------ Markierungen
    @Test fun markersAreStrippedAndParsed() {
        val p = ModelMarkers.parse("Hallo du. [[stufe:sinnlich]] [[vorschlag:szene]]")
        assertEquals("Hallo du.", p.text); assertEquals(IntimacyMode.SENSUAL, p.level); assertTrue(p.suggestsScene)
        assertNull(ModelMarkers.parse("Text [[stufe:quatsch]]").level)
        assertEquals("Text", ModelMarkers.parse("Text [[stu").text)
        assertEquals("explizit", ModelMarkers.nameOf(IntimacyMode.ADULT_INTIMATE_TEXT))
    }

    // ------------------------------------------------------------------ Initiative
    @Test fun initiativeBudget() {
        val off = InitiativeBudget(InitiativeLevel.OFF); repeat(30) { off.onMessage() }; assertFalse(off.mayInitiateNow())
        val rare = InitiativeBudget(InitiativeLevel.RARE)
        repeat(3) { rare.onMessage() }; assertFalse(rare.mayInitiateNow(), "nicht in den ersten 4 Nachrichten")
        rare.onMessage(); assertTrue(rare.mayInitiateNow())
        rare.onSuggestion(); rare.onPlainAnswer(); repeat(50) { rare.onMessage() }; assertFalse(rare.mayInitiateNow())
        val often = InitiativeBudget(InitiativeLevel.OFTEN); repeat(4) { often.onMessage() }
        often.onSuggestion(); assertFalse(often.mayInitiateNow(), "nie zwei hintereinander")
        often.onPlainAnswer(); repeat(8) { often.onMessage() }; assertTrue(often.mayInitiateNow())
        often.onDeclined(); assertFalse(often.mayInitiateNow())
    }

    // ------------------------------------------------------------------ Ausdruck (6 Testprofile, Auftrag §5.2)
    private val profiles: Map<String, Map<String, List<String>>> = mapOf(
        "zurueckhaltend" to mapOf("grundtyp" to listOf("schuechtern"), "romantik.stil" to listOf("schuechtern"), "sozial.extraversion" to listOf("-2"), "gespraech.direkt" to listOf("2")),
        "selbstbewusst" to mapOf("grundtyp" to listOf("direkt"), "romantik.stil" to listOf("direkt"), "gespraech.direkt" to listOf("-2")),
        "verspielt" to mapOf("grundtyp" to listOf("verspielt"), "humor.art" to listOf("trocken"), "romantik.stil" to listOf("verspielt")),
        "zaertlich" to mapOf("grundtyp" to listOf("fuersorglich", "ruhig"), "romantik.stil" to listOf("warm"), "naehe.zuneigung" to listOf("beides"), "gespraech.tempo" to listOf("-2")),
        "eigenwillig" to mapOf("grundtyp" to listOf("unabhaengig", "direkt")),
        "spontan" to mapOf("grundtyp" to listOf("temperamentvoll", "vertraeumt"), "denken.planung" to listOf("-2"), "romantik.tempo" to listOf("zuegig")),
    )

    @Test fun sixProfilesGiveSixDifferentBlocks() {
        val blocks = profiles.mapValues { (_, t) -> AdultExpressionCompiler.compile(t, AdultCharacterSettings(enabled = true)) }
        assertEquals(6, blocks.values.toSet().size)
        blocks.values.forEach { b ->
            assertTrue(b.containsAll(AdultExpressionCompiler.FIXED))
            assertTrue(b.sumOf { it.length } < 900)
        }
        assertTrue(blocks.getValue("zurueckhaltend").any { "zurückhaltend" in it })
        assertTrue(blocks.getValue("selbstbewusst").any { "selbstbewusst" in it })
    }

    @Test fun changingTraitChangesBlockAndOwnChoiceWins() {
        val t = profiles.getValue("zurueckhaltend")
        val a = AdultExpressionCompiler.compile(t, AdultCharacterSettings(enabled = true))
        val b = AdultExpressionCompiler.compile(t + ("grundtyp" to listOf("direkt")), AdultCharacterSettings(enabled = true))
        assertNotEquals(a, b)
        val own = AdultExpressionCompiler.compile(t, AdultCharacterSettings(enabled = true, expressionKeys = setOf("selbstbewusst")))
        assertTrue(own.any { "selbstbewusst und sagst offen" in it })
        assertFalse(own.any { "zurückhaltend und brauchst" in it }, "eigene Auswahl ersetzt abgeleiteten Satz derselben Achse")
        val empty = AdultExpressionCompiler.compile(emptyMap(), AdultCharacterSettings(enabled = true))
        assertEquals(AdultExpressionCompiler.NEUTRAL, empty.first())
    }

    // ------------------------------------------------------------------ Lernen
    private var ids = 0
    private fun ctx(settings: AdultCharacterSettings, existing: List<AdultItem> = emptyList(), scene: String = "s1", ageHit: Boolean = false) =
        PreferenceLearner.Context("c1", scene, settings, existing, ageHit, now = 1L, newId = { "n${ids++}" })

    private val learnOn = AdultCharacterSettings(enabled = true, learningEnabled = true, learningAutoCategories = setOf("atmosphaere"))
    private val proposal = PreferenceLearner.ModelProposal("atmosphaere", "Kerzenlicht", PreferenceLearner.Polarity.LIKE, "kerzenlicht")

    @Test fun singleStatementStaysProposal() {
        val r = PreferenceLearner.learn("Kerzenlicht mag ich", listOf(proposal), ctx(learnOn))
        assertEquals(1, r.size); assertEquals(AdultItemStatus.PROPOSED, r.single().status); assertEquals(AdultItemSource.LEARNED_AUTO, r.single().source)
    }

    @Test fun secondSceneActivatesOnlyForReleasedCategory() {
        val first = PreferenceLearner.learn("Kerzenlicht mag ich", listOf(proposal), ctx(learnOn)).single()
        val second = PreferenceLearner.learn("Kerzenlicht mag ich", emptyList(), ctx(learnOn, listOf(first), scene = "s2")).single()
        assertEquals(AdultItemStatus.ACTIVE, second.status)
        // gleiche Szene zählt nicht doppelt
        assertEquals(AdultItemStatus.PROPOSED, PreferenceLearner.learn("Kerzenlicht mag ich", emptyList(), ctx(learnOn, listOf(first))).single().status)
        // Kategorie nicht freigegeben: bleibt Vorschlag
        val notReleased = learnOn.copy(learningAutoCategories = emptySet())
        val f2 = PreferenceLearner.learn("Kerzenlicht mag ich", listOf(proposal), ctx(notReleased)).single()
        assertEquals(AdultItemStatus.PROPOSED, PreferenceLearner.learn("Kerzenlicht mag ich", emptyList(), ctx(notReleased, listOf(f2), scene = "s2")).single().status)
    }

    @Test fun generalStatementActivatesImmediately() {
        assertEquals(AdultItemStatus.ACTIVE, PreferenceLearner.learn("Kerzenlicht mag ich immer", listOf(proposal), ctx(learnOn)).single().status)
    }

    @Test fun learnerRejectsBadProposalsAndRespectsSwitches() {
        assertTrue(PreferenceLearner.learn("Mag ich", listOf(proposal), ctx(learnOn)).isEmpty(), "Zitat steht nicht in der Nachricht")
        assertTrue(PreferenceLearner.learn("Kerzenlicht mag ich", listOf(proposal.copy(category = "unbekannt")), ctx(learnOn)).isEmpty())
        assertTrue(PreferenceLearner.learn("Kerzenlicht mag ich", listOf(proposal), ctx(learnOn.copy(learningEnabled = false))).isEmpty())
        assertTrue(PreferenceLearner.learn("Kerzenlicht mag ich", listOf(proposal), ctx(learnOn, ageHit = true)).isEmpty())
        assertTrue(PreferenceLearner.learn("Kerzenlicht lieber nicht", listOf(proposal), ctx(learnOn)).isEmpty(), "Richtung widerspricht")
    }

    @Test fun learnerNeverTouchesManualOrRevokedItems() {
        val manual = AdultItem("m", "c1", AdultItemKind.DISLIKE, "atmosphaere", "Kerzenlicht", source = AdultItemSource.MANUAL)
        assertTrue(PreferenceLearner.learn("Kerzenlicht mag ich immer", listOf(proposal), ctx(learnOn, listOf(manual))).isEmpty())
        val revoked = AdultItem("r", "c1", AdultItemKind.LIKE, "atmosphaere", "Kerzenlicht", status = AdultItemStatus.REVOKED, source = AdultItemSource.LEARNED_AUTO)
        assertTrue(PreferenceLearner.learn("Kerzenlicht mag ich immer", listOf(proposal), ctx(learnOn, listOf(revoked))).isEmpty())
        val other = AdultItem("o", "c2", AdultItemKind.LIKE, "atmosphaere", "Kerzenlicht", status = AdultItemStatus.PROPOSED, source = AdultItemSource.LEARNED_AUTO)
        val r = PreferenceLearner.learn("Kerzenlicht mag ich", listOf(proposal), ctx(learnOn, listOf(other)))
        assertTrue(r.none { it.characterId == "c2" }, "andere Figur bleibt unberührt")
    }
}

/** Prompt-Block und Verlaufsfilter (Phase B §5.2, §5.3). */
class AdultContextTest {
    private val adults = SceneParticipants(mapOf("Figur" to 29, "Ich" to 35))
    private val env = SceneEnvelope("s1", "c1", IntimacyMode.EROTIC_ADULT, adults)
    private val allowed = AdultPolicy.Result.Allowed(IntimacyMode.EROTIC_ADULT, emptyList())
    private val boundaries = BoundaryChecker(listOf("Gewitter"), listOf(AdultItem("k", "c1", AdultItemKind.HARD_LIMIT, "thema", "Keller")))

    private fun input(policy: AdultPolicy.Result = allowed, mode: IntimacyMode = IntimacyMode.SENSUAL, memories: List<String> = emptyList()) =
        AdultContextBuilder.Input(policy, mode, listOf("Ausdruck."), boundaries,
            listOf(AdultItem("p", "c1", AdultItemKind.LIKE, "atmosphaere", "Kerzenlicht")), "Hütte am See", "", adults, memories)

    @Test fun emptyWhenNotAllowedOrNotEscalated() {
        assertTrue(AdultContextBuilder.build(input(policy = AdultPolicy.Result.OnlyNormal(AdultPolicy.Reason.NO_SCENE))).isEmpty())
        assertTrue(AdultContextBuilder.build(input(policy = AdultPolicy.Result.Stop(AdultPolicy.Reason.AGE_GUARD))).isEmpty())
        assertTrue(AdultContextBuilder.build(input(mode = IntimacyMode.NORMAL)).isEmpty())
    }

    @Test fun blockContainsCeilingBoundariesAndPreferencesWithinBudget() {
        val b = AdultContextBuilder.build(input())
        val all = b.joinToString("\n")
        assertTrue("höchstens „erotisch“" in all)
        assertTrue("Keller" in all && "Gewitter" in all)
        assertTrue("Kerzenlicht" in all)
        assertTrue("Hütte am See" in all)
        val many = AdultContextBuilder.build(input(memories = List(10) { "Erinnerung $it " + "x".repeat(400) }))
        assertTrue(many.sumOf { it.length } <= AdultContextBuilder.MAX_CHARS)
        assertTrue(many.joinToString().contains("Keller"), "Grenzen werden nie gekürzt")
    }

    @Test fun historyFilterHidesIntimateOutsideTheScene() {
        val h = listOf(
            HistoryFilter.Entry("a", IntimacyMode.NORMAL, null),
            HistoryFilter.Entry("b", IntimacyMode.SENSUAL, "alt"),
            HistoryFilter.Entry("c", IntimacyMode.ADULT_INTIMATE_TEXT, "alt"),
            HistoryFilter.Entry("d", IntimacyMode.NORMAL, null),
            HistoryFilter.Entry("e", IntimacyMode.EROTIC_ADULT, "s1"),
        )
        assertEquals(listOf("a", "-", "d", "-"), HistoryFilter.apply(h, null) { "-" })
        assertEquals(listOf("a", "-", "d", "e"), HistoryFilter.apply(h, env) { "-" })
        assertEquals(listOf("a", "d"), HistoryFilter.apply(h, null))
    }

}

internal val ELIGIBLE_GATE = de.vera.relationship.roles.RoleGate.evaluate(
    de.vera.relationship.roles.RoleGate.Input(de.vera.relationship.roles.AdultClass.ELIGIBLE),
)
