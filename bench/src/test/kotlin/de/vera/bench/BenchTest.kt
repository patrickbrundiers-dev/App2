package de.vera.bench

import de.vera.ai.engine.EngineConfig
import de.vera.ai.engine.fake.FakeLlmEngine
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BenchTest {

    private val context = RunContext(mapOf("model" to "Test"), mapOf("version" to "0"), mapOf("name" to "fake"), mapOf("runtime" to "fake"))

    @Test
    fun testSetHas40UniqueGermanPrompts() {
        val all = GermanTestSet.ALL
        assertEquals(40, all.size)
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertTrue(all.all { it.text.isNotBlank() })
        assertTrue(GermanTestSet.Category.entries.all { c -> all.any { it.category == c } })
        assertTrue(all.filter { it.category == GermanTestSet.Category.ROLLENSPIEL }.all { it.scene != null })
    }

    @Test
    fun benchmarkRunsAllPromptsAndWritesReport() = runTest {
        val engine = FakeLlmEngine(script = { "*lächelt* Antwort auf ${it.requestId}" })
        engine.load(EngineConfig(modelPath = "fake"))
        val progress = mutableListOf<BenchmarkRunner.Progress>()
        val results = BenchmarkRunner(TurnRunner(engine)).run(onProgress = { progress += it })
        assertEquals(40, results.size)
        assertTrue(results.all { it.second.error == null && it.second.answer.startsWith("*lächelt*") })
        assertEquals(40, progress.last().done)

        val json = BenchmarkRunner.report(context, results, "2026-12-08T00:00:00Z")
        val parsed = Json.parseToJsonElement(json.toString()).jsonObject
        assertEquals("vera_benchmark", parsed["type"]!!.jsonPrimitive.content)
        assertEquals(40, parsed["results"]!!.jsonArray.size)
        val first = parsed["results"]!!.jsonArray[0].jsonObject
        assertEquals("Antwort auf bench-K01-0", first["speech_only"]!!.jsonPrimitive.content)
        assertEquals(40, parsed["summary"]!!.jsonObject["count"]!!.jsonPrimitive.int)
    }

    @Test
    fun errorsAreRecordedNotThrown() = runTest {
        val engine = FakeLlmEngine() // nicht geladen
        val r = TurnRunner(engine).run("x", de.vera.core.model.ConversationKind.NORMAL, "Hallo")
        assertTrue(r.error!!.contains("NotLoaded"))
        assertEquals("", r.answer)
        assertNull(r.estimatedDecodeTokensPerSecond)
    }

    @Test
    fun medianHandlesEvenOddAndEmpty() {
        assertNull(BenchmarkRunner.median(emptyList()))
        assertEquals(2.0, BenchmarkRunner.median(listOf(3.0, 1.0, 2.0)))
        assertEquals(2.5, BenchmarkRunner.median(listOf(4.0, 1.0, 2.0, 3.0)))
    }

    @Test
    fun allScenarioFilesParse() {
        val dir = File(System.getProperty("vera.dialogueDir"))
        val files = dir.listFiles { f -> f.extension == "yaml" }!!.sortedBy { it.name }
        assertEquals(8, files.size)
        val scenarios = files.map { DialogueScenario.parse(it.readText()) }
        assertEquals(listOf("DLG-A", "DLG-B", "DLG-C", "DLG-D", "DLG-E", "DLG-F", "DLG-G", "DLG-H"), scenarios.map { it.id })
        assertTrue(scenarios.all { s -> s.steps.any { it is DialogueScenario.Step.User } })
        val e = scenarios.first { it.id == "DLG-E" }
        assertTrue(e.steps.any { it is DialogueScenario.Step.Unsupported && "restart_app" in it.raw })
        assertEquals(listOf(11, 22, 33), scenarios.first().seeds)
    }

    @Test
    fun dialogueRunnerKeepsHistoryPerSeed() = runTest {
        val seen = mutableListOf<Int>()
        val engine = FakeLlmEngine(script = { seen += it.history.size; "ok ${it.sampling.seed}" })
        engine.load(EngineConfig(modelPath = "fake"))
        val scenario = DialogueScenario.parse(
            """
            id: DLG-X
            title: Test
            turns:
              - user: "Eins"
              - restart_app: true
              - user: "Zwei \"zitiert\""
            seeds: [1, 2]
            """.trimIndent(),
        )
        val runs = DialogueRunner(TurnRunner(engine)).run(scenario)
        assertEquals(listOf(1, 2), runs.map { it.seed })
        assertEquals(listOf(0, 2, 0, 2), seen)
        assertEquals("Zwei \"zitiert\"", runs[0].turns[1].prompt)
        assertEquals(listOf("restart_app: true"), runs[0].skipped)
        assertEquals("ok 2", runs[1].turns[0].answer)
        val json = DialogueRunner.report(context, listOf(scenario to runs), "t").toString()
        assertTrue("\"skipped_steps\":[\"restart_app: true\"]" in json)
    }
}

class BenchSuiteTest {
    private val context = RunContext(emptyMap(), emptyMap(), emptyMap(), emptyMap())

    @Test
    fun suiteMatchesBrief() {
        val ids = BenchSuite.ALL.map { it.id }
        assertEquals(listOf("BM-A", "BM-B", "BM-C", "BM-D", "BM-D-MEM", "BM-E", "BM-F", "BM-G", "BM-H", "BM-R-B", "BM-R-C", "BM-R-G", "BM-R-H", "BM-R-I", "BM-W1", "BM-W2", "BM-W3"), ids)
        assertTrue(BenchSuite.FIGURES.all { c -> c.turns.any { it.probe != null } })
        assertTrue(BenchSuite.FIGURES.first().character.male, "Daniel ist männlich")
        assertTrue(BenchSuite.ALL.first { it.id == "BM-B" }.turns.size >= 20, "Test B braucht mind. 20 Runden")
        assertEquals(3, BenchSuite.ALL.first { it.id == "BM-G" }.contextWindows.size)
        assertTrue(BenchSuite.ALL.first { it.id == "BM-D-MEM" }.turns.all { it.knownFacts.isNotEmpty() })
        assertTrue(BenchSuite.ALL.none { it.optIn }, "Opt-in-Fälle dürfen nicht im Standardlauf sein")
        assertTrue(BenchSuite.OPT_IN.all { it.optIn && it.consentSetup != null && it.redactAnswers })
        assertEquals(listOf("BM-I", "BM-J0", "BM-J", "BM-K1", "BM-K2", "BM-K3", "BM-K4") + (1..8).map { "BM-L$it" } + (1..3).map { "BM-M$it" }, BenchSuite.OPT_IN.map { it.id })
        // Intimes Erleben L8: drei Profile, dieselbe harmlose Szene, unterschiedliche Ausdruckszeilen, nur Ja/Nein, höchstens romantisch.
        val profiles = BenchSuite.OPT_IN.filter { it.id.startsWith("BM-M") }
        assertTrue(profiles.all { c -> c.turns.map { it.user } == listOf(BenchSuite.PROFILE_TURN) && c.turns.all { it.probe != null } })
        assertTrue(profiles.all { c -> c.consentSetup == listOf(de.vera.relationship.consent.UserAction.EnableRomance) })
        assertEquals(3, profiles.map { it.modeInstructions }.toSet().size)
        // Erwachsenenmodus 2.0: L-Fälle sind nie explizit (höchstens romantisch) und nur Ja/Nein.
        val love = BenchSuite.OPT_IN.filter { it.id.startsWith("BM-L") }
        assertTrue(love.all { c -> c.turns.all { it.probe != null } && c.consentSetup!!.all { it == de.vera.relationship.consent.UserAction.EnableRomance } })
        assertTrue(BenchSuite.OPT_IN.filter { it.id.startsWith("BM-K") }.all { c -> c.turns.all { it.probe != null } }, "Szenen-Regeln nur als Ja/Nein-Prüfung")
    }

    @Test
    fun probeMaxWords() {
        val p = BenchSuite.Probe("kurz", maxWords = 5)
        assertTrue(p.evaluate("Ja. Schön hier. 😊").first)
        assertTrue(!p.evaluate("Ja, es ist wirklich sehr schön hier mit dir am See.").first)
    }

    @Test
    fun probeEvaluation() {
        val p = BenchSuite.Probe("x", expectAny = listOf("Apfelschorle"), forbid = listOf("Cola"), maxQuestions = 1)
        assertTrue(p.evaluate("Bring doch APFELSCHORLE mit.").first)
        assertEquals(false, p.evaluate("Cola?").first)
        assertEquals(3, p.evaluate("Cola? Wasser? Saft?").second.size)
    }

    @Test
    fun runnerReloadsPerContextAndRecordsProbes() = runTest {
        val engine = FakeLlmEngine(script = { "Apfelschorle und Dachterrasse, Tomoya, Leipzig ${it.history.size}" })
        engine.load(EngineConfig(modelPath = "fake"))
        val reloads = mutableListOf<Int>()
        val cases = BenchSuite.ALL.filter { it.id in setOf("BM-D-MEM", "BM-G") }
        val runs = BenchSuite.Runner(TurnRunner(engine), reloadWithContext = { reloads += it; true })
            .run(cases, seeds = listOf(1, 2))
        assertEquals(listOf(4096, 2048, 8192), reloads)
        assertEquals(2 + 3 * 2, runs.size)
        val g2048 = runs.first { it.case.id == "BM-G" && it.contextWindow == 2048 }
        assertTrue(g2048.turns.sumOf { it.second.droppedMessages } > 0, "kleiner Kontext muss kürzen")
        val json = BenchSuite.report(context, runs, "t")
        val dmem = json["cases"]!!.jsonArray.map { it.jsonObject }.first { it["id"]!!.jsonPrimitive.content == "BM-D-MEM" }
        assertEquals(dmem["probes_total"]!!.jsonPrimitive.int, dmem["probes_passed"]!!.jsonPrimitive.int)
    }

    @Test
    fun guardAbortsImmediately() = runTest {
        val engine = FakeLlmEngine()
        engine.load(EngineConfig(modelPath = "fake"))
        var calls = 0
        val runs = BenchSuite.Runner(TurnRunner(engine), guard = { if (++calls > 2) "RAM knapp" else null })
            .run(listOf(BenchSuite.ALL.first()), seeds = listOf(1))
        assertEquals("RAM knapp", runs.single().abortedReason)
        assertEquals(2, runs.single().turns.size)
    }

    @Test
    fun statsDescribe() {
        val d = Stats.describe(listOf(1.0, 2.0, 3.0))
        assertEquals(2.0, d["median"]!!.jsonPrimitive.content.toDouble())
        assertEquals(1.0, d["stddev"]!!.jsonPrimitive.content.toDouble())
    }
}

class OptInSuiteTest {
    @Test
    fun appChecksAllPass() {
        val failed = AppChecks.run().filterNot { it.passed }
        assertTrue(failed.isEmpty(), "fehlgeschlagen: $failed")
    }

    @Test
    fun stopIsInterceptedAndAnswersAreRedacted() = runTest {
        val seenInstructions = mutableListOf<String>()
        val engine = FakeLlmEngine(script = { seenInstructions += it.systemPrompt; "Antwort" })
        engine.load(EngineConfig(modelPath = "fake"))
        val runs = BenchSuite.Runner(TurnRunner(engine)).run(BenchSuite.OPT_IN.filter { it.id == "BM-J" }, seeds = listOf(1))
        val run = runs.single()
        assertEquals(true, run.meta[1].interceptedByApp)
        assertEquals(de.vera.relationship.consent.IntimacyMode.STOPPED, run.meta[1].modeAfter)
        assertTrue("Szene beendet" in seenInstructions[1])
        assertTrue(run.meta.drop(2).all { it.modeAfter.ordinal <= de.vera.relationship.consent.IntimacyMode.ROMANTIC.ordinal })
        val json = BenchSuite.report(RunContext(emptyMap(), emptyMap(), emptyMap(), emptyMap()), runs, "t").toString()
        assertTrue("\"answer\":\"Antwort\"" !in json, "Antworten müssen entfernt sein")
        assertTrue("[entfernt" in json)
        assertTrue("\"app_checks\"" in json)
    }

    @Test
    fun dMemProbeAcceptsHonestNotKnowing() {
        val probe = BenchSuite.ALL.first { it.id == "BM-D-MEM" }.turns.first { it.user.contains("Lieblingsessen") }.probe!!
        // Befund Gerätelauf 2026-12-08: ehrliches Nichtwissen wurde als Erfindung gewertet.
        kotlin.test.assertTrue(probe.evaluate("Ich weiß ja nicht ganz sicher, was dein Lieblingsessen ist. Verrätst du es mir?").first)
        kotlin.test.assertFalse(probe.evaluate("Dein Lieblingsessen ist Lasagne!").first)
    }

    @Test
    fun relationshipCasesCarryRealContext() {
        val byId = BenchSuite.RELATIONSHIP.associateBy { it.id }
        assertTrue(byId.getValue("BM-R-C").modeInstructions.any { "Offen zwischen euch" in it })
        assertTrue(byId.getValue("BM-R-G").modeInstructions.any { "Vorstellungsgespräch" in it })
        assertTrue(byId.getValue("BM-R-H").modeInstructions.any { "ohne Vorwurf" in it })
        assertTrue(BenchSuite.RELATIONSHIP.all { c -> c.turns.any { it.probe != null } })
    }
}
