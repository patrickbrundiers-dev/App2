package de.vera.relationship.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Test E und F (Auftrag §16): Versöhnung in Schritten; Widerspruch ist kein Vertrauensbruch. */
class ConflictTest {

    private fun conflict(s: Sim) = s.model.conflicts.single()
    private fun active(s: Sim) = EmotionRules.active(s.model.emotions, s.now, s.model.conflicts).map { it.type }

    @Test fun reconciliationNeedsSeveralSteps() {
        val s = Sim()
        s.newDay()
        s.say("Du nervst echt", EventType.RUDE)
        assertEquals(ConflictStatus.OPEN, conflict(s).status)
        assertTrue(s.model.isGuarded)
        val loadOpen = s.model.dims[Dimension.CONFLICT_LOAD]
        assertTrue(EmotionType.HURT in active(s))

        s.say("Sorry", EventType.APOLOGY)
        assertEquals(ConflictStatus.ACKNOWLEDGED, conflict(s).status)
        val loadAfterSorry = s.model.dims[Dimension.CONFLICT_LOAD]
        assertEquals(loadOpen - Dimensions.STEP, loadAfterSorry)

        // Ein zweites „Sorry“ bewegt nichts und senkt nichts.
        s.say("Sorry nochmal", EventType.APOLOGY)
        assertEquals(ConflictStatus.ACKNOWLEDGED, conflict(s).status)
        assertEquals(loadAfterSorry, s.model.dims[Dimension.CONFLICT_LOAD])

        s.say("Ich war gestresst von der Arbeit, deshalb", EventType.EXPLANATION)
        assertEquals(ConflictStatus.DISCUSSING, conflict(s).status)
        s.say("Ich verstehe, dass dich das verletzt hat", EventType.PERSPECTIVE_SHARED)
        assertEquals(ConflictStatus.REPAIR_IN_PROGRESS, conflict(s).status)
        assertTrue(EmotionType.HURT in active(s), "Kränkung bleibt bis zur Lösung")
        // Erleichterung und Unsicherheit gleichzeitig (Test C, Domain-Teil).
        assertTrue(EmotionType.RELIEF in active(s) && EmotionType.INSECURITY in active(s), active(s).toString())

        s.say("Lass uns abmachen, dass ich sage, wenn ich gestresst bin", EventType.SOLUTION_FOUND)
        assertEquals(ConflictStatus.RESOLVED, conflict(s).status)
        assertFalse(EmotionType.HURT in active(s))
        assertFalse(s.model.isGuarded)
    }

    @Test fun oneMessageMovesAtMostOneStep() {
        val s = Sim()
        s.newDay()
        s.say("Halt die Fresse", EventType.RUDE)
        s.say("Sorry, ich war gestresst, ich verstehe dich", EventType.APOLOGY, EventType.EXPLANATION, EventType.PERSPECTIVE_SHARED, EventType.SOLUTION_FOUND)
        assertEquals(ConflictStatus.ACKNOWLEDGED, conflict(s).status)
    }

    @Test fun apologyWithoutConflictIsRejected() {
        val s = Sim()
        s.newDay()
        val r = s.say("Sorry für die späte Antwort", EventType.APOLOGY)
        assertTrue(r.accepted.isEmpty() && r.rejected.single().reason == "kein offener Konflikt")
    }

    @Test fun unresolvedMayStayUnresolved() {
        val s = Sim()
        s.newDay()
        s.say("Das hast du falsch verstanden", EventType.MISUNDERSTANDING)
        val c = ConflictRules.closeWithoutResolution(conflict(s), "Wir sehen das verschieden", s.now)
        assertEquals(ConflictStatus.CLOSED_WITHOUT_RESOLUTION, c.status)
        assertFalse(c.isOpen)
    }

    @Test fun respectfulDisagreementKeepsTrust() {
        val s = Sim()
        s.newDay()
        s.say("Ich sehe das anders, ich finde Katzen besser als Hunde", EventType.DISAGREEMENT_RESPECTFUL)
        val trust = s.model.dims[Dimension.TRUST]
        val respect = s.model.dims[Dimension.RESPECT]
        assertEquals(Dimension.TRUST.start, trust)
        assertEquals(Dimension.RESPECT.start + Dimensions.STEP, respect)
        assertTrue(s.model.conflicts.isEmpty())
        assertFalse(s.model.isGuarded)
        assertTrue(EmotionType.PRIDE in active(s))
    }

    @Test fun conflictKeepsHistoryAndFamiliarity() {
        val s = Sim()
        s.newDay()
        s.say("Erzähl ich dir", EventType.PERSONAL_SHARE)
        s.say("Unser Ausflug war toll", EventType.SHARED_EXPERIENCE, source = EventSource.USER)
        val fam = s.model.dims[Dimension.FAMILIARITY]
        val hist = s.model.dims[Dimension.SHARED_HISTORY]
        s.say("Du bist so dumm", EventType.RUDE)
        assertEquals(fam, s.model.dims[Dimension.FAMILIARITY])
        assertEquals(hist, s.model.dims[Dimension.SHARED_HISTORY])
    }
}
