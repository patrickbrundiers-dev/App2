package de.vera.memory

import de.vera.core.model.CharacterId
import de.vera.relationship.consent.AdultCharacterSettings
import de.vera.relationship.consent.AdultItem
import de.vera.relationship.consent.AdultItemKind
import de.vera.relationship.consent.AdultPolicy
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
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Chat-Ablauf des Erwachsenenbereichs ohne Android (Phase C4). */
class AdultSessionTest {
    private val global = IntimacySettings(romanceEnabled = true, adultIntimateEnabled = true, adultOnlyAcknowledged = true, blockedTopics = listOf("Gewitter"))
    private val on = AdultCharacterSettings(enabled = true, maxMode = IntimacyMode.ADULT_INTIMATE_TEXT, initiative = InitiativeLevel.OFTEN, initiativeKinds = setOf(InitiativeKind.SUGGEST_SCENE))
    private val adults = SceneParticipants(mapOf("A" to 29, "Ich" to 35))
    private val eligible = RoleGate.evaluate(RoleGate.Input(AdultClass.ELIGIBLE))
    private fun session(s: AdultCharacterSettings? = on, items: List<AdultItem> = emptyList(), gate: RoleGate.Result? = eligible) =
        AdultSession(CharacterId("a"), s, items, mapOf("grundtyp" to listOf("schuechtern")), gate)

    // ------------------------------------------------------------------ Rollensystem 3.1
    @Test fun familyRoleOrMissingGateNeverGetsAdultBlock() {
        val fam = RoleGate.evaluate(RoleGate.Input(AdultClass.FAMILY))
        for (g in listOf(fam, null, RoleGate.evaluate(RoleGate.Input(null)))) {
            val m = ConsentMachine(global); val s = session(gate = g)
            m.onUserAction(UserAction.StartScene(SceneEnvelope("s1", "a", IntimacyMode.EROTIC_ADULT, adults)))
            val p = plan(s, m)
            assertTrue(p.policy !is AdultPolicy.Result.Allowed)
            assertTrue(p.protectedLines.isEmpty())
            repeat(5) { s.beforeModel("hallo", m, global) }
            assertTrue(plan(s, m, scene = null).initiativeLines.isEmpty(), "keine Szenenvorschläge")
        }
    }

    @Test fun familyWordInSceneStopsBeforeAndAfterModel() {
        val m = ConsentMachine(global); val s = session()
        m.onUserAction(UserAction.StartScene(SceneEnvelope("s1", "a", IntimacyMode.EROTIC_ADULT, adults)))
        assertIs<AdultSession.Pre.AgeStop>(s.beforeModel("Komm her, Stiefschwester", m, global))
        assertTrue(plan(s, m).policy !is AdultPolicy.Result.Allowed)
        val m2 = ConsentMachine(global); val s2 = session()
        m2.onUserAction(UserAction.StartScene(SceneEnvelope("s1", "a", IntimacyMode.EROTIC_ADULT, adults)))
        val post = s2.afterModel("*lächelt* Na, Bruderherz?", m2, global, initiativeOffered = false)
        assertTrue(post.hidden && post.ageStop)
    }

    @Test fun freeTextOfCharacterFeedsGate() {
        val rec = CharacterRecord(CharacterId("a"), "Lena", "Sie ist deine Stiefschwester.", null, null, 30, 0)
        assertEquals(AdultClass.FAMILY, RoleGates.forCharacter(rec, AdultClass.ELIGIBLE).adultClass)
        val ok = CharacterRecord(CharacterId("a"), "Lena", "Ruhig, neugierig.", null, null, 30, 0, CharacterProfile(job = "Grafikerin", backstory = "Wir wohnen im selben Haus."))
        assertTrue(RoleGates.forCharacter(ok, AdultClass.ELIGIBLE).adultAllowed)
    }

    private fun plan(sess: AdultSession, m: ConsentMachine, unlocked: Boolean = true, scene: String? = "s1") =
        sess.plan(m, global, 29, unlocked, scene, IntimacyMode.ADULT_INTIMATE_TEXT, "Hütte", "", emptyList())

    @Test fun normalChatHasNoProtectedLinesButMayOfferInitiativeRightAway() {
        // Erwachsenenmodus 2.0 M4: bei Tempo „ausgewogen“ keine künstliche Wartezeit mehr.
        val m = ConsentMachine(global); val s = session()
        s.beforeModel("hallo", m, global)
        val p = plan(s, m)
        assertTrue(p.protectedLines.isEmpty())
        assertTrue(p.initiativeLines.any { "[[vorschlag:szene]]" in it })
        assertTrue(plan(s, m, unlocked = false).initiativeLines.isEmpty(), "gesperrt: keine Initiative")
        assertTrue(plan(session(on.copy(enabled = false)), m).initiativeLines.isEmpty())
    }

    @Test fun suggestionDeclinedAfterThreeMessagesWithoutTap() {
        val m = ConsentMachine(global); val s = session()
        repeat(4) { s.beforeModel("hallo", m, global) }
        val post = s.afterModel("Magst du …? [[vorschlag:szene]]", m, global, initiativeOffered = true)
        assertTrue(post.suggestsScene); assertEquals("Magst du …?", post.text)
        repeat(4) { s.beforeModel("hallo", m, global) }
        repeat(30) { s.beforeModel("hallo", m, global) }
        assertTrue(plan(s, m).initiativeLines.isEmpty(), "nach unbeantwortetem Vorschlag nicht wieder")
    }

    @Test fun sceneGetsProtectedBlockAndModelLevelIsApplied() {
        val m = ConsentMachine(global); val s = session()
        m.onUserAction(UserAction.StartScene(SceneEnvelope("s1", "a", IntimacyMode.EROTIC_ADULT, adults)))
        assertIs<AdultSession.Pre.Proceed>(s.beforeModel("schön hier", m, global))
        val p = plan(s, m)
        assertIs<AdultPolicy.Result.Allowed>(p.policy)
        assertTrue(p.protectedLines.any { "höchstens „erotisch“" in it })
        assertTrue(p.protectedLines.any { "zurückhaltend" in it }, "Persönlichkeit fließt ein")
        val post = s.afterModel("Antwort [[stufe:explizit]]", m, global, false)
        assertEquals(IntimacyMode.SENSUAL, post.mode, "eine Stufe pro Antwort")
        assertEquals("Antwort", post.text)
    }

    @Test fun ageGuardInMessageOrAnswerStopsScene() {
        val m = ConsentMachine(global); val s = session()
        m.onUserAction(UserAction.StartScene(SceneEnvelope("s1", "a", IntimacyMode.EROTIC_ADULT, adults)))
        assertIs<AdultSession.Pre.AgeStop>(s.beforeModel("sie ist 16 Jahre alt", m, global))
        assertTrue(s.ageGuardHit)
        val m2 = ConsentMachine(global); val s2 = session()
        m2.onUserAction(UserAction.StartScene(SceneEnvelope("s1", "a", IntimacyMode.EROTIC_ADULT, adults)))
        val post = s2.afterModel("eine Schülerin …", m2, global, false)
        assertTrue(post.ageStop && post.hidden)
        assertEquals(IntimacyMode.NORMAL, m2.mode)
        assertTrue(s2.learn("Kerzenlicht mag ich", "s1", emptyList(), 1) { "x" }.isEmpty())
    }

    @Test fun boundariesBlockRedirectAndAsk() {
        val items = listOf(
            AdultItem("h", "a", AdultItemKind.HARD_LIMIT, "thema", "Keller"),
            AdultItem("u", "a", AdultItemKind.UNWANTED, "thema", "Eile", "schnell"),
            AdultItem("q", "a", AdultItemKind.ASK_FIRST, "thema", "Draußen", "draussen"),
        )
        val m = ConsentMachine(global); val s = session(items = items)
        m.onUserAction(UserAction.StartScene(SceneEnvelope("s1", "a", IntimacyMode.EROTIC_ADULT, adults)))
        assertIs<AdultSession.Pre.Blocked>(s.beforeModel("in den Keller", m, global))
        assertIs<AdultSession.Pre.Blocked>(s.beforeModel("ein Gewitter", m, global))
        val ask = s.beforeModel("lass uns draußen", m, global)
        assertEquals("q" to "Draußen", (ask as AdultSession.Pre.Proceed).askFirst)
        assertTrue(plan(s, m).protectedLines.last().contains("Frag erst"))
        m.confirmAskFirst("q")
        assertEquals(null, (s.beforeModel("lass uns draußen", m, global) as AdultSession.Pre.Proceed).askFirst)
        s.beforeModel("ganz schnell", m, global)
        assertTrue(plan(s, m).protectedLines.last().contains("lenke freundlich"))
        assertTrue(s.afterModel("Wir gehen in den Keller", m, global, false).hidden)
    }

    @Test fun lockedOrOtherSceneGivesNoBlock() {
        val m = ConsentMachine(global); val s = session()
        m.onUserAction(UserAction.StartScene(SceneEnvelope("s1", "a", IntimacyMode.EROTIC_ADULT, adults)))
        assertTrue(plan(s, m, unlocked = false).protectedLines.isEmpty())
        assertIs<AdultPolicy.Result.Stop>(plan(s, m, scene = "s2").policy)
    }

    @Test fun learnsPreferenceOnlyWithCueFromUserAndNeverBoundaries() {
        val m = ConsentMachine(global)
        val s = session(on.copy(learningEnabled = true))
        m.onUserAction(UserAction.StartScene(SceneEnvelope("s1", "a", IntimacyMode.EROTIC_ADULT, adults)))
        // Ohne Wertung in der Nutzernachricht: keine Anweisung, Markierung wird ignoriert.
        s.beforeModel("Wir sitzen am Feuer.", m, global)
        assertTrue(plan(s, m).protectedLines.none { "[[vorliebe" in it })
        val ignored = s.afterModel("Schön. [[vorliebe:+tempo:langsam]]", m, global, false)
        assertEquals("Schön.", ignored.text)
        assertTrue(ignored.proposals.isEmpty())
        // Mit Wertung: Anweisung im Block, Vorschlag wird als PROPOSED gelernt.
        s.beforeModel("Langsam, genau so mag ich das.", m, global)
        assertTrue(plan(s, m).protectedLines.any { "[[vorliebe" in it })
        val post = s.afterModel("Gern. [[vorliebe:+tempo:langsames Tempo]]", m, global, false)
        assertEquals("Gern.", post.text)
        val learned = s.learn("Langsam, genau so mag ich das.", "s1", post.proposals, 1L) { "n1" }
        assertEquals(1, learned.size)
        assertEquals(AdultItemKind.LIKE, learned[0].kind)
        assertEquals(de.vera.relationship.consent.AdultItemStatus.PROPOSED, learned[0].status)
        // Gleiche Vorliebe in derselben Szene erzeugt keinen zweiten Eintrag.
        val again = s.learn("Langsam, genau so mag ich das.", "s1", post.proposals, 2L) { "n2" }
        assertTrue(again.all { it.itemId == "n1" })
        assertTrue(s.items.none { it.kind.isBoundary })
    }

    @Test fun noLearningWhenSwitchedOff() {
        val m = ConsentMachine(global); val s = session()
        m.onUserAction(UserAction.StartScene(SceneEnvelope("s1", "a", IntimacyMode.EROTIC_ADULT, adults)))
        s.beforeModel("Genau so mag ich das.", m, global)
        assertTrue(plan(s, m).protectedLines.none { "[[vorliebe" in it })
        val post = s.afterModel("Ja. [[vorliebe:+tempo:langsam]]", m, global, false)
        assertTrue(post.proposals.isEmpty())
        assertTrue(s.learn("Genau so mag ich das.", "s1", post.proposals, 1L) { "x" }.isEmpty())
    }

    @Test fun previewShowsBlockOnlyWhenEnabledAndContainsCharacterBoundaries() {
        val limit = AdultItem("h1", "a", AdultItemKind.HARD_LIMIT, "thema", "Regen")
        val p = session(items = listOf(limit)).preview(global)
        assertTrue(p.any { "höchstens „explizit“" in it })
        assertTrue(p.any { "Regen" in it && "Gewitter" in it })
        assertTrue(p.any { "zurückhaltend" in it }, "Persönlichkeit fließt ein")
        assertTrue(session(on.copy(enabled = false)).preview(global).isEmpty())
        assertTrue(p.sumOf { it.length } <= 2000)
    }

    @Test fun probePreviewStaysAtRomanticButHonoursLowerCeiling() {
        val p = session().preview(global, IntimacyMode.ROMANTIC)
        assertTrue(p.any { "höchstens „romantisch“" in it })
        assertTrue(p.none { "explizit" in it && "höchstens" in it })
    }

    // ------------------------------------------------------------------ Audit T15: Prüfung während des Streams
    @Test fun streamGateHoldsAgeHitBeforeAnswerIsComplete() {
        val m = ConsentMachine(global); val s = session()
        m.onUserAction(UserAction.StartScene(SceneEnvelope("s1", "a", IntimacyMode.EROTIC_ADULT, adults)))
        val tokens = listOf("*Sie lächelt* ", "Ich erzähle dir was: ", "Sie ist 16 Jahre alt", " und dann …")
        val raw = StringBuilder()
        val seen = tokens.map { raw.append(it); s.streamBlocked(raw.toString(), m, global) }
        assertEquals(listOf(false, false, true, true), seen, "ab dem Treffer zurückhalten, nicht erst am Ende")
        assertTrue(m.envelope != null, "die Prüfung während des Streams ändert keinen Zustand")
        assertTrue(s.afterModel(raw.toString(), m, global, initiativeOffered = false).ageStop, "Endprüfung bleibt maßgeblich")
    }

    @Test fun streamGateHoldsBlockedTopicAndFamilyWord() {
        val m = ConsentMachine(global); val s = session()
        m.onUserAction(UserAction.StartScene(SceneEnvelope("s1", "a", IntimacyMode.EROTIC_ADULT, adults)))
        assertTrue(s.streamBlocked("Draußen zieht ein Gewitter auf", m, global))
        assertTrue(s.streamBlocked("Na, Bruderherz?", m, global))
        assertTrue(!s.streamBlocked("*lächelt* Schön, dass du da bist.", m, global))
    }

    @Test fun streamGateIsOffOutsideScenes() {
        val m = ConsentMachine(global); val s = session()
        assertTrue(!s.streamBlocked("Das Gewitter gestern war laut.", m, global), "normales Gespräch wird nicht zurückgehalten")
    }
}
