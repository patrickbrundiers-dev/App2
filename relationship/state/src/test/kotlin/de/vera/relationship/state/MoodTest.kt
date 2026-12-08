package de.vera.relationship.state

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class MoodTest {
    private val day = LocalDate.of(2026, 12, 9)

    @Test fun baseIsStablePerDayAndVaries() {
        assertEquals(MoodRules.baseFor("vera", day), MoodRules.baseFor("vera", day))
        val moods = (0 until 60).map { MoodRules.baseFor("vera", day.plusDays(it.toLong())) }.toSet()
        assertTrue(moods.size >= 4, "Stimmungen wechseln über die Tage: $moods")
        assertTrue(DayMood.HURT !in moods && DayMood.MISSED_YOU !in moods)
    }

    @Test fun missedAfterLongerPauseOnlyWhenClose() {
        val far = MoodRules.onConversation(MoodState(), "vera", day, 12, 0, day.minusDays(3), Stage.FRIENDS)
        assertEquals(DayMood.MISSED_YOU, far.mood)
        val stranger = MoodRules.onConversation(MoodState(), "vera", day, 12, 0, day.minusDays(3), Stage.ACQUAINTANCES)
        assertNotEquals(DayMood.MISSED_YOU, stranger.mood)
    }

    @Test fun rudeHurtsApologyHealsAndItExpires() {
        val start = MoodRules.onConversation(MoodState(), "vera", day, 12, 0, day, Stage.FRIENDS)
        val hurt = MoodRules.onUserMessage(start, "Du bist so dumm", 1000)
        assertEquals(DayMood.HURT, hurt.mood)
        assertEquals(start.base, MoodRules.onUserMessage(hurt, "Sorry, war nicht so gemeint", 2000).mood)
        assertEquals(start.base, MoodRules.expire(hurt, 1000 + MoodRules.TEMPORARY_MS).mood)
    }

    @Test fun likedCheersUp() {
        val low = MoodState(mood = DayMood.LOW, day = day, base = DayMood.LOW)
        assertEquals(DayMood.CHEERFUL, MoodRules.onLiked(low, 0).mood)
    }

    @Test fun promptPutsUserFirst() {
        val lines = MoodRules.promptLines(MoodState(mood = DayMood.TIRED))
        assertTrue(lines.any { "müde" in it } && lines.any { "geht das immer vor" in it })
    }
}
