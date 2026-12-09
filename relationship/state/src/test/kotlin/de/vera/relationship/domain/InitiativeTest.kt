package de.vera.relationship.domain

import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Test G (Domain-Teil): offene Themen passend aufgreifen, nicht in jeder Antwort. */
class InitiativeTest {
    private val day = 24 * 60 * 60 * 1000L
    private val promise = OpenThread("t1", ThreadKind.PROMISE, "Morgen erzähle ich dir vom Vorstellungsgespräch", "e1", 0L)

    @Test fun notEveryTurn() {
        assertEquals(null, InitiativePlanner.pick(listOf(promise), "Was machst du gerade?", gapDays = 0, now = 2 * 60_000L))
    }

    @Test fun nextDayFirstMessage() {
        assertEquals(promise, InitiativePlanner.pick(listOf(promise), "Guten Morgen!", gapDays = 1, now = day))
    }

    @Test fun whenTheTopicComesUp() {
        assertEquals(promise, InitiativePlanner.pick(listOf(promise), "Puh, das Vorstellungsgespräch war hart", gapDays = 0, now = 60_000L))
        assertEquals(null, InitiativePlanner.pick(listOf(promise.copy(status = ThreadStatus.DONE)), "Vorstellungsgespräch", 1, day))
    }

    @Test fun contextMentionsAtMostOneAndOnlyWhenItFits() {
        val s = Sim()
        s.model = s.model.copy(threads = listOf(promise, promise.copy(id = "t2", description = "Ich zeige dir mein Lieblingsbild")))
        val quiet = RelationshipContext.lines(RelationshipContext.Input(s.model, 60_000L, s.day, 0, true, zone = ZoneOffset.UTC, userText = "Wie geht's?"))
        assertTrue(quiet.none { "hatte gesagt" in it })
        val next = RelationshipContext.lines(RelationshipContext.Input(s.model, day, s.day, 1, true, zone = ZoneOffset.UTC, userText = "Morgen!"))
        assertEquals(1, next.count { "hatte gesagt" in it })
    }
}
