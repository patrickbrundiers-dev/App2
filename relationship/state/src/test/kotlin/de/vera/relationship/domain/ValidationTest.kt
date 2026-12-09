package de.vera.relationship.domain

import de.vera.relationship.state.Stage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Deterministische Prüfung, Bestätigung, Trennung der Charaktere und Korrektur (Domain-Teil von L und M). */
class ValidationTest {

    private fun ctx(text: String, intimate: Boolean = false) = TurnContext("vera", "m1", text, 1000L, intimateScene = intimate)

    @Test fun evidenceMustBeQuotedFromUser() {
        val m = RelationshipModel("vera")
        val ok = EventValidator.validate(listOf(EventProposal(EventType.PERSONAL_SHARE, "meine  Mutter", EventSource.MODEL)), ctx("Meine Mutter ist krank"), m)
        assertTrue(ok.single() is Validation.Accepted)
        val made = EventValidator.validate(listOf(EventProposal(EventType.PERSONAL_SHARE, "mein Vater", EventSource.MODEL)), ctx("Meine Mutter ist krank"), m)
        assertEquals("Beleg steht nicht in der Nachricht", (made.single() as Validation.Rejected).reason)
        val tooShort = EventValidator.validate(listOf(EventProposal(EventType.PERSONAL_SHARE, "ja", EventSource.MODEL)), ctx("ja klar"), m)
        assertTrue(tooShort.single() is Validation.Rejected)
    }

    @Test fun modelExperiencesWaitForConfirmation() {
        val s = Sim()
        s.newDay()
        val before = s.model.dims
        val r = s.say("Das Picnic gestern war schön", EventType.SHARED_EXPERIENCE, source = EventSource.MODEL)
        val pending = r.accepted.single()
        assertEquals(ValidationStatus.PENDING_CONFIRMATION, pending.status)
        assertEquals(before, s.model.dims)
        val (m, confirmed) = StateUpdater.confirm(s.model, pending)
        assertEquals(ValidationStatus.ACCEPTED, confirmed.status)
        assertEquals(before[Dimension.SHARED_HISTORY] + Dimensions.STEP, m.dims[Dimension.SHARED_HISTORY])
    }

    @Test fun intimateScenesStoreNoContent() {
        val s = Sim()
        s.newDay()
        val r = s.say("Ich mag es, wenn du …", EventType.PERSONAL_SHARE, EventType.BOUNDARY_RESPECTED, intimate = true)
        assertEquals(listOf(EventType.BOUNDARY_RESPECTED), r.accepted.map { it.type })
        assertEquals("", r.accepted.single().description)
    }

    @Test fun atMostThreePerMessageAndNoDuplicates() {
        val m = RelationshipModel("vera")
        val text = "Ich erzähle dir was, ehrlich, haha, wie immer"
        val ps = listOf(EventType.PERSONAL_SHARE, EventType.PERSONAL_SHARE, EventType.HONEST_TALK, EventType.INSIDE_JOKE, EventType.DISAGREEMENT_RESPECTFUL)
            .map { EventProposal(it, text, EventSource.RULE) }
        val r = EventValidator.validate(ps, ctx(text), m)
        assertEquals(3, r.count { it is Validation.Accepted })
        assertEquals("Typ schon in dieser Nachricht", (r[1] as Validation.Rejected).reason)
    }

    @Test fun charactersStaySeparate() {
        val a = RelationshipModel("vera")
        assertFailsWith<IllegalArgumentException> {
            StateUpdater.turn(a, listOf(EventProposal(EventType.PERSONAL_SHARE, "hallo du", EventSource.RULE)), TurnContext("lena", "m1", "hallo du", 1L))
        }
        val e = (EventValidator.validate(listOf(EventProposal(EventType.PERSONAL_SHARE, "hallo du", EventSource.RULE)), TurnContext("lena", "m1", "hallo du", 1L), RelationshipModel("lena")).single() as Validation.Accepted).event
        assertFailsWith<IllegalArgumentException> { StateUpdater.apply(a, e) }
    }

    @Test fun correctedEventsDropOutOnRebuild() {
        val s = Sim()
        s.newDay()
        s.say("Unser Ausflug nach Rom", EventType.SHARED_EXPERIENCE, source = EventSource.USER)
        s.say("Ich erzähle dir was", EventType.PERSONAL_SHARE)
        val corrected = s.accepted.map { if (it.type == EventType.SHARED_EXPERIENCE) it.copy(status = ValidationStatus.CORRECTED) else it }
        val rebuilt = StateUpdater.rebuild(RelationshipModel("vera"), corrected)
        assertEquals(Dimension.SHARED_HISTORY.start, rebuilt.dims[Dimension.SHARED_HISTORY])
        assertTrue(corrected.none { it.type == EventType.SHARED_EXPERIENCE && it.inTimeline })
    }

    @Test fun twelveStagesMapToPhaseAndKind() {
        for (st in Stage.entries) {
            val (phase, kind) = StageMapping.fromStage(st)
            assertEquals(st.needsRomance, kind != RelationshipKind.FRIENDSHIP, st.name)
            val dims = Dimensions.fromLegacy(st.familiarity, st.trust, st.affection, phase)
            val back = StageMapping.stageFor(phase, kind, dims)
            assertEquals(st.needsRomance, back.needsRomance, "$st -> $back")
            assertEquals(phase, StageMapping.fromStage(back).first, "$st -> $back")
        }
        val reachable = Phase.entries.flatMap { p ->
            RelationshipKind.entries.flatMap { k ->
                listOf(0, 50, 100).map { v -> StageMapping.stageFor(p, k, Dimensions(Dimension.entries.associateWith { DimensionValue(v) })) }
            }
        }.toSet()
        assertEquals(Stage.entries.toSet(), reachable)
    }
}
