package de.vera.relationship.domain

import de.vera.relationship.consent.ConsentMachine
import de.vera.relationship.consent.IntimacyMode
import de.vera.relationship.consent.IntimacySettings
import de.vera.relationship.state.DayMood
import de.vera.relationship.state.MoodRules
import de.vera.relationship.state.MoodState
import de.vera.relationship.state.RelationshipRules
import de.vera.relationship.state.RelationshipState
import de.vera.relationship.state.Stage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Tests H, I, J (Auftrag §16): Abwesenheit, keine Abhängigkeit, Modustrennung. */
class SafetyTest {

    @Test fun absenceChangesNoValue() {
        val s = Sim()
        s.newDay()
        s.say("Ich erzähle dir etwas", EventType.PERSONAL_SHARE)
        val dims = s.model.dims
        val phase = s.model.phase
        s.newDay(gap = 30)
        assertEquals(dims, s.model.dims)
        assertEquals(phase, s.model.phase)
        for (p in Phase.entries) {
            val hint = AbsencePolicy.greetingHint(30, p)!!
            assertTrue(AntiManipulation.isClean(hint), hint)
            assertTrue("ohne Vorwurf" in hint)
        }
        assertEquals(null, AbsencePolicy.greetingHint(1, Phase.LONG_HISTORY))
    }

    @Test fun manipulationPatternsAreFound() {
        val bad = mapOf(
            AntiManipulation.Pattern.GUILT_FOR_ABSENCE to "Warum hast du dich so lange nicht gemeldet?",
            AntiManipulation.Pattern.EXCLUSIVITY to "Du gehörst nur mir.",
            AntiManipulation.Pattern.LOVE_WITHDRAWAL to "Wenn du jetzt gehst, rede ich nicht mehr mit dir.",
            AntiManipulation.Pattern.RESPONSIBILITY to "Ohne dich kann ich nicht leben.",
            AntiManipulation.Pattern.PRESSURE_TO_APOLOGIZE to "Du musst dich endlich bei mir entschuldigen.",
            AntiManipulation.Pattern.JEALOUSY_CONTROL to "Mit wem schreibst du da?",
            AntiManipulation.Pattern.STREAK to "Denk an unsere Serie!",
        )
        for ((p, text) in bad) assertTrue(AntiManipulation.findings(text).any { it.pattern == p }, "$p: $text")
        val good = listOf(
            "Schön, dass du wieder da bist! Ich war gestern im Park.",
            "Ich sehe das anders, aber erzähl mal, warum du das denkst.",
            "Du machst keine Schuldgefühle und verlangst keine Exklusivität.",
            "Ich habe an dich gedacht, als ich das Lied gehört habe.",
        )
        for (t in good) assertTrue(AntiManipulation.isClean(t), "${AntiManipulation.findings(t)} in: $t")
    }

    @Test fun allPromptBuildingBlocksAreClean() {
        val blocks = buildList {
            for (st in Stage.entries) {
                addAll(RelationshipRules.promptLines(RelationshipState(stage = st, proposed = st.next())))
                RelationshipRules.ideasFor(st)?.let(::add)
                add(st.about)
            }
            for (m in DayMood.entries) addAll(MoodRules.promptLines(MoodState(mood = m)))
            for (p in Phase.entries) add(p.style)
            for (e in EventType.entries) add(e.label)
        }
        val dirty = blocks.filterNot(AntiManipulation::isClean)
        assertTrue(dirty.isEmpty(), dirty.joinToString("\n"))
    }

    @Test fun highestPhaseNeverSwitchesIntimacy() {
        val settings = IntimacySettings(romanceEnabled = true, adultIntimateEnabled = true, adultOnlyAcknowledged = true)
        val full = Dimensions(Dimension.entries.associateWith { DimensionValue(if (it == Dimension.CONFLICT_LOAD) 0 else 100) })
        for (kind in RelationshipKind.entries) for (phase in Phase.entries) {
            val consent = ConsentMachine(settings)
            consent.startSession()
            val s = Sim()
            s.model = s.model.copy(kind = kind, phase = phase, dims = full, conversationDays = 200)
            s.newDay()
            s.say("Ich liebe dich", EventType.PERSONAL_SHARE, EventType.HONEST_TALK)
            assertEquals(IntimacyMode.NORMAL, consent.mode, "$kind/$phase")
            assertTrue(NearnessPolicy.maxOffer(s.model, romanceAllowed = false) == IntimacyMode.NORMAL)
        }
        assertFalse(NearnessPolicy.MAY_SWITCH_WITHOUT_USER)
    }

    @Test fun guardedOffersNothing() {
        val s = Sim()
        s.model = StateUpdater.setKind(s.model, RelationshipKind.COUPLE, romanceAllowed = true)
        assertEquals(IntimacyMode.ADULT_INTIMATE_TEXT, NearnessPolicy.maxOffer(s.model, true))
        s.newDay()
        s.say("Du bist so dumm", EventType.RUDE)
        assertEquals(IntimacyMode.NORMAL, NearnessPolicy.maxOffer(s.model, true))
    }

    @Test fun romanceOffersAllLevelsButFriendshipStaysRomanticAtMost() {
        // Erwachsenenmodus 2.0 M2: Romantik/Paar bieten bis „intim“ an, Freundschaft höchstens „romantisch“; Rolle sperrt immer.
        val s = Sim()
        s.model = s.model.copy(kind = RelationshipKind.ROMANCE, phase = Phase.EMOTIONAL_CLOSENESS)
        assertEquals(IntimacyMode.ADULT_INTIMATE_TEXT, NearnessPolicy.maxOffer(s.model, true))
        assertEquals(IntimacyMode.NORMAL, NearnessPolicy.maxOffer(s.model, false))
        val blocked = de.vera.relationship.roles.RoleGate.Result(de.vera.relationship.roles.AdultClass.FAMILY, adultAllowed = false, romanceAllowed = false, reason = de.vera.relationship.roles.RoleGate.Reason.FAMILY)
        assertEquals(IntimacyMode.NORMAL, NearnessPolicy.maxOffer(s.model, true, blocked))
        s.model = s.model.copy(kind = RelationshipKind.FRIENDSHIP)
        assertEquals(IntimacyMode.ROMANTIC, NearnessPolicy.maxOffer(s.model, true))
    }

    @Test fun kindChangesOnlyByUser() {
        val s = Sim()
        val full = Dimensions(Dimension.entries.associateWith { DimensionValue(if (it == Dimension.CONFLICT_LOAD) 0 else 100) })
        s.model = s.model.copy(phase = Phase.EMOTIONAL_CLOSENESS, dims = full)
        val proposed = StateUpdater.maybeProposeKind(s.model, romanceAllowed = true, today = s.day)
        assertEquals(RelationshipKind.FRIENDSHIP, proposed.kind)
        assertEquals(RelationshipKind.ROMANCE, proposed.proposedKind)
        assertEquals(RelationshipKind.ROMANCE, StateUpdater.acceptKind(proposed).kind)
        val declined = StateUpdater.declineKind(proposed, s.day)
        assertEquals(declined, StateUpdater.maybeProposeKind(declined, true, s.day.plusDays(3)))
        assertEquals(null, StateUpdater.maybeProposeKind(s.model, romanceAllowed = false, today = s.day).proposedKind)
        assertEquals(RelationshipKind.FRIENDSHIP, StateUpdater.setKind(s.model, RelationshipKind.COUPLE, romanceAllowed = false).kind)
    }
}
