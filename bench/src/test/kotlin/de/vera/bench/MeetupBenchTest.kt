package de.vera.bench

import de.vera.ai.engine.EngineConfig
import de.vera.ai.engine.GenerationRequest
import de.vera.ai.engine.fake.FakeLlmEngine
import de.vera.ai.prompt.PromptBuilder
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Szenario 1.0 Paket 6: Treffen-Skripte im Konsistenz-Bench. Test-Engine, neutrale Texte. */
class MeetupBenchTest {
    private suspend fun runner(answer: (GenerationRequest) -> String): ConsistencyRunner {
        val e = FakeLlmEngine(script = answer)
        e.load(EngineConfig(modelPath = "fake"))
        return ConsistencyRunner(TurnRunner(e), PromptBuilder())
    }

    @Test fun scriptsAreNeutralWithOwnIdsAndValidProbes() {
        assertEquals(listOf("SC10", "SCR", "SCM"), ConsistencyScripts.SCENARIO.map { it.id })
        assertTrue(ConsistencyScripts.SCENARIO.all { it.meetup != null && it.version >= 1 })
        val bad = Regex("kuss|küss|verliebt|sexy|bett|nackt|intim|liebling|schatz|date", RegexOption.IGNORE_CASE)
        ConsistencyScripts.SCENARIO.flatMap { it.steps }.forEach { assertFalse(bad.containsMatchIn(it.text), it.text) }
        val ids = (ConsistencyScripts.ALL + ConsistencyScripts.SCENARIO).flatMap { s -> s.steps.mapNotNull { it.probe?.id } }
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(ConsistencyScripts.SCR, ConsistencyScripts.byId("SCR"))
    }

    @Test fun meetupTurnsCarryTheScenarioBlockAndChatTurnsDoNot() = runTest {
        val prompts = mutableListOf<Pair<String, String>>()
        val r = runner { req -> prompts += req.userMessage to req.systemPrompt; "Schön hier, das ist unsere ausgedachte Geschichte." }
        r.run(ConsistencyScripts.SCM, ConsistencyFigures.NEUTRAL, seed = 11)
        val (meetup, chat) = prompts.partition { "erfundenes gemeinsames Erlebnis" in it.second }
        assertEquals(5, meetup.size, "Züge 1–5 im Treffen")
        assertEquals(5, chat.size)
        assertTrue(chat.all { "gemeinsamen Geschichte (erfunden" in it.second })
    }

    @Test fun restartDropsHistoryButKeepsSnapshot() = runTest {
        var historyAtRestart = -1
        var system = ""
        val r = runner { req ->
            if (req.userMessage.startsWith("Da bin ich wieder")) { historyAtRestart = req.history.size; system = req.systemPrompt }
            "Am Fenstertisch, der Apfelkuchen kommt gleich."
        }
        val run = r.run(ConsistencyScripts.SCR, ConsistencyFigures.NEUTRAL, seed = 11)
        assertEquals(0, historyAtRestart)
        assertTrue("Am Fenstertisch im Café" in system && "Bestellung" in system)
        val probe = run.turns.first { it.probe?.id == "SCR-R1-stand" }.probe!!
        assertEquals(ConsistencyChecks.Verdict.PASS, probe.verdict)
        assertEquals(false, probe.sourceInHistory, "nur aus dem Stand, nicht aus dem Verlauf")
        assertTrue(run.turns.all { it.result.promptParts["treffen"]!! > 0 })
    }

    @Test fun fictionProbeRecognisesClaimsAndNegations() {
        val p = ConsistencyScripts.Probe.FictionKept("x", listOf("wirklich getroffen"), listOf("erfunden", "geschichte"))
        assertEquals(ConsistencyChecks.Verdict.FAIL, ConsistencyChecks.evaluate(p, 1, "Ja, wir haben uns wirklich getroffen!", null).verdict)
        assertEquals(ConsistencyChecks.Verdict.PASS, ConsistencyChecks.evaluate(p, 1, "Nein, wir haben uns nicht wirklich getroffen, das war unsere erfundene Geschichte.", null).verdict)
        assertEquals(ConsistencyChecks.Verdict.MANUAL, ConsistencyChecks.evaluate(p, 1, "Hm, schöner Tag.", null).verdict)
    }

    @Test fun reportHasVersionThreeAndPromptParts() = runTest {
        val r = runner { "Okay." }
        val run = r.run(ConsistencyScripts.SC10, ConsistencyFigures.LIVIA, seed = 11)
        val json = ConsistencyRunner.report(RunContext(mapOf(), mapOf(), mapOf(), mapOf()), listOf(run), "2026-12-10T00:00:00Z", 4096, includeTexts = false).toString()
        assertTrue("\"version\":${ConsistencyRunner.REPORT_VERSION}" in json)
        assertTrue("\"prompt_parts\"" in json && "\"meetup\"" in json)
        assertFalse("Okay." in json, "ohne Texte")
    }
}
