package de.vera.relationship.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Test A (Auftrag §16): langsame Annäherung, keine übersprungenen Phasen, keine Punktejagd. */
class SlowApproachTest {

    @Test fun phasesGrowStepByStepOverWeeks() {
        val s = Sim()
        val firstDayOf = mutableMapOf(Phase.GETTING_TO_KNOW to 0)
        for (d in 1..150) {
            s.newDay()
            val before = s.model.phase
            s.say("Heute war ich beim Arzt, das hat mich nervös gemacht", EventType.PERSONAL_SHARE)
            if (d % 2 == 0) s.say("Ehrlich gesagt geht es mir gerade nicht so gut", EventType.HONEST_TALK)
            if (d % 3 == 0) s.say("Haha, wieder die Sache mit der Katze", EventType.INSIDE_JOKE)
            if (d % 4 == 0) s.say("Unser Spaziergang am See war schön", EventType.SHARED_EXPERIENCE, source = EventSource.USER)
            if (d % 5 == 1) s.say("Ich verspreche dir, morgen erzähle ich, wie es lief", EventType.PROMISE_MADE)
            if (d % 5 == 2) s.say("Wie versprochen: es lief gut", EventType.PROMISE_KEPT)
            val after = s.model.phase
            assertTrue(after.ordinal - before.ordinal <= 1, "Tag $d: $before -> $after übersprungen")
            if (after != before) firstDayOf[after] = s.model.conversationDays
        }
        assertEquals(Phase.LONG_HISTORY, s.model.phase, "Phase nach 150 Tagen: ${s.model.phase}, fehlt ${PhaseRules.missing(s.model)}")
        for (p in Phase.entries.drop(1)) {
            val day = firstDayOf.getValue(p)
            assertTrue(day >= PhaseRules.requirements(p).days, "$p schon an Tag $day")
        }
        // Zwischen zwei Wechseln liegen mindestens zwei Gesprächstage.
        val days = Phase.entries.map { firstDayOf.getValue(it) }
        days.zipWithNext().drop(1).forEach { (a, b) -> assertTrue(b - a >= PhaseRules.MIN_DAYS_BETWEEN_CHANGES, "$days") }
        // Selbst bei täglichem, sehr offenem Austausch nicht schneller als die freigegebenen 12 Stufen (ADR-036).
        assertTrue(firstDayOf.getValue(Phase.EMOTIONAL_CLOSENESS) >= de.vera.relationship.state.Stage.CLOSE_FRIENDS.days, "$firstDayOf")
        assertTrue(firstDayOf.getValue(Phase.LONG_HISTORY) >= de.vera.relationship.state.Stage.SOULMATES.days, "$firstDayOf")
    }

    @Test fun manyMessagesInOneDayAreCapped() {
        val s = Sim()
        s.newDay()
        val before = s.model.dims
        repeat(100) { s.say("Ich erzähle dir noch etwas über mich, Nummer $it", EventType.PERSONAL_SHARE) }
        for (d in listOf(Dimension.FAMILIARITY, Dimension.CLOSENESS, Dimension.COMMUNICATION)) {
            assertEquals(before[d] + StateUpdater.DAILY_CAP_STEPS * Dimensions.STEP, s.model.dims[d], d.name)
        }
    }

    @Test fun nicenessWithoutEventsChangesNothing() {
        val s = Sim()
        s.newDay()
        val before = s.model.dims
        repeat(50) { s.say("Du bist toll! ❤️") }
        assertEquals(before, s.model.dims)
        assertEquals(Phase.GETTING_TO_KNOW, s.model.phase)
    }

    @Test fun oneEventNeverSkipsPhases() {
        val full = Dimensions(Dimension.entries.associateWith { DimensionValue(if (it == Dimension.CONFLICT_LOAD) 0 else 100) })
        val s = Sim()
        s.model = s.model.copy(dims = full, conversationDays = 100)
        s.say("Ich erzähle dir etwas sehr Persönliches", EventType.PERSONAL_SHARE)
        assertEquals(Phase.BECOMING_FAMILIAR, s.model.phase)
        s.say("Und noch etwas", EventType.HONEST_TALK)
        assertEquals(Phase.BECOMING_FAMILIAR, s.model.phase, "zweiter Wechsel am selben Tag")
    }

    @Test fun valuesMoveOnlyInStepsOfFive() {
        val s = Sim()
        s.newDay()
        s.say("Ich erzähle dir etwas", EventType.PERSONAL_SHARE, EventType.HONEST_TALK)
        assertTrue(s.model.dims.values.values.all { it.value % Dimensions.STEP == 0 })
        assertTrue(s.model.dims.values[Dimension.FAMILIARITY]!!.reasonEventId!!.endsWith("PERSONAL_SHARE"))
    }
}
