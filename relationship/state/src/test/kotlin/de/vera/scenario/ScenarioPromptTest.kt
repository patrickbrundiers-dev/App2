package de.vera.scenario

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Szenario 1.0 Paket 4: Vorlagen und Prompt-Teile. Neutrale Alltagstexte. */
class ScenarioPromptTest {
    private fun scn(snapshot: ScenarioSnapshot = ScenarioSnapshot(), phase: ScenarioPhase = ScenarioPhase.BESTELLUNG) = Scenario(
        "s1", "c1", "conv1", ScenarioType.CAFE, ScenarioStatus.ACTIVE, "Café am Markt", setting = "Ein kleines Café am Nachmittag.",
        phase = phase, snapshot = snapshot, createdAt = 0, updatedAt = 0,
    )

    @Test fun everyTypeHasATemplate() {
        ScenarioType.entries.forEach { assertEquals(it, ScenarioPrompt.template(it).type) }
    }

    @Test fun blockSaysFictionAndPhaseAndStaysInBudget() {
        val long = ScenarioSnapshot("Am Fenstertisch " + "x".repeat(100), "Ihr wartet auf den Kaffee " + "y".repeat(250), null, List(5) { "Punkt $it " + "z".repeat(100) })
        val lines = ScenarioPrompt.systemLines(scn(long))
        assertTrue("keine reale Begegnung" in lines.first())
        assertTrue(lines.last().startsWith("Ihr seid ungefähr bei: Bestellung"))
        assertTrue(lines.sumOf { it.length + 1 } <= ScenarioPrompt.MAX_BLOCK_CHARS)
    }

    @Test fun guardHitDropsDetails() {
        val lines = ScenarioPrompt.systemLines(scn(ScenarioSnapshot("Am Fenstertisch", "Ihr bestellt")), guardHit = true)
        assertTrue(lines.none { "Fenstertisch" in it || "Ausgangslage" in it })
    }

    @Test fun eventsAreMarkedAsFictionAtMostThree() {
        val lines = ScenarioPrompt.eventLines(listOf("Ihr habt Kuchen geteilt" to true, "Es fing an zu regnen" to false, "a" to true, "b" to true))
        assertEquals(4, lines.size)
        assertTrue(lines.drop(1).all { it.startsWith("- [FIKTION]") })
        assertTrue(ScenarioPrompt.eventLines(emptyList()).isEmpty())
        val unconfirmed = ScenarioPrompt.eventLines(listOf("Es fing an zu regnen" to false))
        assertTrue("[UNBESTÄTIGT]" in unconfirmed[1])
    }

    @Test fun snapshotInstructionListsTemplatePhases() {
        val i = ScenarioPrompt.snapshotInstruction(ScenarioType.CAFE)
        assertTrue("Bestellung" in i && "Mittendrin" !in i)
        assertEquals(ScenarioPhase.BESTELLUNG, SnapshotParser.parse("Ort: Café\nSituation: Ihr bestellt\nPhase: Bestellung\nOffen:", ScenarioType.CAFE.phases)?.snapshot?.phase)
    }
}
