package de.vera.relationship.state

import de.vera.relationship.consent.IntimacyMode
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RelationshipTest {
    private val d0 = LocalDate.of(2026, 12, 1)

    private fun chatDays(s0: RelationshipState, days: Int, romance: Boolean, extra: List<RelationshipEvent> = listOf(RelationshipEvent.SharedPersonal, RelationshipEvent.Liked)): RelationshipState {
        var s = s0
        repeat(days) { i ->
            s = RelationshipRules.apply(s, RelationshipEvent.Message(d0.plusDays(i.toLong())), romance)
            extra.forEach { e -> s = RelationshipRules.apply(s, e, romance) }
        }
        return s
    }

    @Test
    fun stageNeverRisesBySelfOnlyProposed() {
        val s = chatDays(RelationshipState(), 3, romance = false)
        assertEquals(Stage.STRANGERS, s.stage)
        assertEquals(Stage.FIRST_CONTACT, s.proposed)
        val accepted = RelationshipRules.accept(s)
        assertEquals(Stage.FIRST_CONTACT, accepted.stage)
        assertNull(accepted.proposed)
    }

    @Test
    fun dailyCapStopsSpam() {
        var s = RelationshipRules.apply(RelationshipState(), RelationshipEvent.Message(d0), false)
        repeat(100) { s = RelationshipRules.apply(s, RelationshipEvent.SharedPersonal, false) }
        assertTrue(s.trust <= RelationshipRules.DAILY_CAP + 1, "trust ${s.trust}")
        assertEquals(1, s.conversationDays)
        s = RelationshipRules.apply(s, RelationshipEvent.Message(d0), false)
        assertEquals(1, s.conversationDays, "gleicher Tag zählt nicht doppelt")
    }

    @Test
    fun romanceStagesNeedRomanceSetting() {
        var s = RelationshipRules.startAt(Stage.CLOSE_FRIENDS, romanceAllowed = false)
        s = chatDays(s, 60, romance = false, extra = List(6) { RelationshipEvent.SharedExperience })
        assertEquals(Stage.CLOSE_FRIENDS, s.stage)
        assertNull(s.proposed)
        assertEquals(Stage.CLOSE_FRIENDS, RelationshipRules.startAt(Stage.PARTNERS, romanceAllowed = false).stage)
        val partners = RelationshipRules.startAt(Stage.PARTNERS, romanceAllowed = true)
        assertEquals(IntimacyMode.ADULT_INTIMATE_TEXT, RelationshipRules.maxNearness(partners))
        assertEquals(Stage.CLOSE_FRIENDS, RelationshipRules.respectSettings(partners, romanceAllowed = false).stage)
    }

    @Test
    fun declineMeansQuietForAWeek() {
        val s = chatDays(RelationshipState(), 3, romance = false)
        val declined = RelationshipRules.decline(s, d0.plusDays(2))
        assertNull(declined.proposed)
        val nextDay = RelationshipRules.apply(declined, RelationshipEvent.Message(d0.plusDays(3)), false)
        assertNull(nextDay.proposed)
        val later = RelationshipRules.apply(nextDay, RelationshipEvent.Message(d0.plusDays(10)), false)
        assertEquals(Stage.FIRST_CONTACT, later.proposed)
    }

    @Test
    fun rudenessCostsTrustButNotStage() {
        val s = RelationshipRules.startAt(Stage.FRIENDS, false)
        val r = RelationshipRules.apply(s, RelationshipEvent.Rude, false)
        assertEquals(Stage.FRIENDS, r.stage)
        assertEquals(s.trust - 8, r.trust)
        assertTrue(RelationshipRules.isRude("Du bist so dumm."))
        assertTrue(!RelationshipRules.isRude("Ich bin heute dumm gelaufen."))
    }

    @Test
    fun longSilenceCoolsDownButNotBelowStage() {
        val s = RelationshipRules.startAt(Stage.FRIENDS, false).copy(familiarity = 55, affection = 30, lastDay = d0)
        val r = RelationshipRules.apply(s, RelationshipEvent.Message(d0.plusDays(60)), false)
        assertTrue(r.familiarity < 55 + 4)
        assertTrue(r.familiarity >= Stage.FRIENDS.familiarity)
    }

    @Test
    fun promptMentionsProposalOnlyWhenOpen() {
        val s = RelationshipRules.startAt(Stage.FRIENDS, false)
        assertEquals(3, RelationshipRules.promptLines(s).size)
        assertEquals(4, RelationshipRules.promptLines(s.copy(proposed = Stage.GOOD_FRIENDS)).size)
        assertEquals(2, RelationshipRules.promptLines(RelationshipState()).size, "Fremde: keine Vorschläge")
    }

    @Test
    fun stagesAreOrderedAndReachableOverWeeks() {
        val e = Stage.entries
        for (i in 1 until e.size) {
            val a = e[i - 1]; val b = e[i]
            assertTrue(b.familiarity >= a.familiarity && b.trust >= a.trust && b.affection >= a.affection && b.days > a.days, "$a → $b")
            assertTrue(!a.needsRomance || b.needsRomance, "Romantik bleibt ab $a nötig")
        }
        assertEquals(12, e.size)
        // Jemand, der jeden Tag schreibt, Persönliches teilt und 👍 gibt, kommt mit Romantik über die Wochen bis ganz oben.
        var s = RelationshipState()
        var day = 0L
        repeat(80) {
            s = RelationshipRules.apply(s, RelationshipEvent.Message(d0.plusDays(day++)), true)
            listOf(RelationshipEvent.SharedPersonal, RelationshipEvent.SharedExperience, RelationshipEvent.Liked).forEach { ev -> s = RelationshipRules.apply(s, ev, true) }
            if (s.proposed != null) s = RelationshipRules.accept(s)
        }
        assertEquals(Stage.SOULMATES, s.stage)
    }
}
