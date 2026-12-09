package de.vera.relationship.domain

import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Phase 4: Regel-Detektoren und Beziehungskontext (Tests C, G, H, I auf Domain-Ebene). */
class OrchestrationTest {
    private fun types(t: String) = RuleDetector.detect(t).map { it.type }

    @Test fun detectorsFindTheObviousAndNothingElse() {
        assertEquals(listOf(EventType.RUDE), types("Halt die Fresse, du nervst"))
        assertTrue(EventType.APOLOGY in types("Tut mir echt leid wegen vorhin"))
        assertTrue(EventType.DISAGREEMENT_RESPECTFUL in types("Hm, ich sehe das anders, aber erzähl"))
        assertTrue(EventType.PROMISE_MADE in types("Ich verspreche dir, dass ich es probiere"))
        assertTrue(EventType.PROMISE_KEPT in types("Wie versprochen: es lief gut"))
        assertTrue(EventType.PERSONAL_SHARE in types("Meine Schwester zieht nach Berlin"))
        assertTrue(EventType.SOLUTION_FOUND in types("Lass uns abmachen, dass wir sowas direkt sagen"))
        for (nice in listOf("Du bist toll!", "gut und dir?", "Was machst du heute?", "Haha ja", "Ich mag dich ❤️")) {
            assertTrue(types(nice).isEmpty(), "$nice -> ${types(nice)}")
        }
        // Jeder Vorschlag ist mit einem wörtlichen Zitat belegt.
        val text = "Ehrlich gesagt mache ich mir Sorgen um meine Mutter."
        RuleDetector.detect(text).forEach { assertTrue(EventValidator.quoted(it.evidence, text), it.toString()) }
    }

    @Test fun personalNoteFromMemoryCounts() {
        assertTrue(types("Ich heiße Patrick").isEmpty())
        assertEquals(listOf(EventType.PERSONAL_SHARE), RuleDetector.detect("Ich heiße Patrick", personalNoted = true).map { it.type })
    }

    private fun input(s: Sim, gap: Long = 0, romance: Boolean = true, timeline: List<RelEvent> = emptyList()) =
        RelationshipContext.Input(s.model, s.now, s.day, gap, romance, timeline, ZoneOffset.UTC)

    @Test fun contextShowsMixedFeelingsAndOpenConflictInWords() {
        val s = Sim()
        s.newDay()
        s.say("Du bist so dumm", EventType.RUDE)
        s.say("Sorry", EventType.APOLOGY)
        val lines = RelationshipContext.lines(input(s))
        val all = lines.joinToString("\n")
        assertTrue("Offen zwischen euch" in all && "angesprochen, aber noch nicht geklärt" in all, all)
        assertTrue("Kränkung" in all && "Erleichterung" in all && "gemischt" in all, all)
        assertTrue("vorsichtiger" in all, all)
        assertFalse(Regex("\\d").containsMatchIn(all), "keine Zahlen (W1): $all")
        assertTrue(AntiManipulation.isClean(all), AntiManipulation.findings(all).toString())
    }

    @Test fun contextStaysInBudgetAndKeepsTheFrame() {
        val s = Sim()
        s.newDay()
        s.say("Du bist so dumm", EventType.RUDE)
        s.say("Ich verspreche dir, morgen erzähle ich dir alles über die ganze lange Geschichte mit meinem Chef und der Arbeit", EventType.PROMISE_MADE)
        s.say("Ich verspreche dir außerdem, dass ich am Wochenende mit dir über das Konzert rede, das wir geplant haben", EventType.PROMISE_MADE)
        s.model = s.model.copy(proposedKind = RelationshipKind.ROMANCE)
        val timeline = (1..10).map {
            RelEvent("e$it", "vera", EventType.SHARED_EXPERIENCE, EventSource.USER, "m$it", null, null, null,
                "Ein sehr langer Ausflug Nummer $it ans Meer mit Picknick und Sonnenuntergang und vielen Geschichten", 3, s.now, ValidationStatus.ACCEPTED)
        }
        val lines = RelationshipContext.lines(input(s, gap = 20, timeline = timeline))
        assertTrue(lines.sumOf { it.length } <= RelationshipContext.BUDGET_TOKENS * 4, "${lines.sumOf { it.length }}")
        assertTrue(lines.first().startsWith("Beziehung („Erstes Kennenlernen“)"))
        assertTrue(lines.any { "keine Liste zum Abarbeiten" in it })
    }

    @Test fun onlyRealMemoriesAndNoReproachAfterAbsence() {
        val s = Sim()
        s.newDay()
        val pending = RelEvent("p", "vera", EventType.SHARED_EXPERIENCE, EventSource.MODEL, "m", null, null, null, "Picknick", 3, s.now, ValidationStatus.PENDING_CONFIRMATION)
        val real = RelEvent("r", "vera", EventType.SHARED_EXPERIENCE, EventSource.USER, "m2", null, null, null, "Kino", 3, s.now - 3 * 86_400_000L, ValidationStatus.ACCEPTED)
        val all = RelationshipContext.lines(input(s, gap = 30, timeline = listOf(pending, real))).joinToString("\n")
        assertTrue("Kino" in all && "Picknick" !in all, all)
        assertTrue("ohne Vorwurf" in all, all)
        assertTrue(AntiManipulation.isClean(all))
    }

    @Test fun romanceOffMeansFriendshipFrame() {
        val s = Sim()
        s.model = s.model.copy(kind = RelationshipKind.COUPLE, phase = Phase.ESTABLISHED)
        assertTrue(RelationshipContext.lines(input(s, romance = false)).first().contains("befreundet"))
        assertEquals(de.vera.relationship.state.Stage.CLOSE_FRIENDS, LegacyBridge.toState(s.model, romanceAllowed = false).stage)
        assertEquals(de.vera.relationship.state.Stage.DATING, LegacyBridge.toState(s.model, romanceAllowed = true).stage)
    }

    @Test fun legacyProjectionShowsProposalAsNextStage() {
        val s = Sim()
        s.model = s.model.copy(phase = Phase.EMOTIONAL_CLOSENESS, proposedKind = RelationshipKind.ROMANCE)
        val st = LegacyBridge.toState(s.model, true)
        assertEquals(de.vera.relationship.state.Stage.CLOSE_FRIENDS, st.stage)
        assertEquals(de.vera.relationship.state.Stage.SPARKS, st.proposed)
        assertEquals(null, LegacyBridge.toState(s.model, false).proposed)
    }

    @Test fun styleTextsDoNotPrescribeFeelings() {
        // Hinweis Charaktereditor: Phase beschreibt Nähe und Rahmen, nicht festgelegte Gefühle.
        val prescribed = listOf("verlegen", "aufgeregt", "unsicher", "schmetterlinge")
        for (p in Phase.entries) assertTrue(prescribed.none { it in p.style.lowercase() }, p.style)
    }
}
