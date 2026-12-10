package de.vera.bench

import de.vera.ai.engine.EngineConfig
import de.vera.ai.engine.GenerationRequest
import de.vera.ai.engine.fake.FakeLlmEngine
import de.vera.ai.prompt.PromptBuilder
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Chatverlauf 2.0 Phase E: Messfälle N12 und NP mit Gesprächsfluss an und aus (Test-Engine, ohne KI). */
class FlowBenchTest {

    private val context = RunContext(mapOf("model" to "Test"), mapOf("version" to "0"), mapOf("name" to "fake"), mapOf("runtime" to "fake"))

    private suspend fun run(script: ConsistencyScripts.Script, flow: Boolean, answer: (GenerationRequest) -> String = { "Okay, klingt gut. Und bei dir?" }):
        Pair<ConsistencyRunner.Run, List<GenerationRequest>> {
        val seen = mutableListOf<GenerationRequest>()
        val e = FakeLlmEngine(script = { r -> seen += r; answer(r) })
        e.load(EngineConfig(modelPath = "fake"))
        val run = ConsistencyRunner(TurnRunner(e), PromptBuilder()).run(script, ConsistencyFigures.NEUTRAL, seed = 11, flow = flow)
        return run to seen
    }

    @Test fun skripteSindAbrufbar() {
        assertEquals(12, ConsistencyScripts.byId("N12").turns)
        assertEquals(14, ConsistencyScripts.byId("NP").turns)
        assertTrue(ConsistencyScripts.NP.steps.any { it.event is ConsistencyScripts.Event.Pause })
    }

    @Test fun ohneFlussBleibtDerPromptWieBisher() = runTest {
        val (run, seen) = run(ConsistencyScripts.NP, flow = false)
        assertNull(run.aborted)
        assertTrue(run.turns.all { it.turnLines.isEmpty() })
        assertTrue(seen.all { it.turnContext.isNullOrBlank() })
        assertTrue(seen.flatMap { it.history }.none { it.text.startsWith("[") }, "keine Pausenmarkierung ohne Fluss")
    }

    @Test fun mitFlussKennenZeitPauseUndTermin() = runTest {
        val (run, seen) = run(ConsistencyScripts.NP, flow = true)
        val t = run.turns
        assertTrue(t[0].turnLines.any { "Donnerstag, 10. Dezember" in it }, t[0].turnLines.toString())
        // Zug 6 nach 20 Stunden: Freitag, Pause erkannt, Nachfrage zum Vorstellungsgespräch angeboten.
        assertEquals("NEXT_DAY", t[5].pause)
        assertTrue(t[5].turnLines.any { "Freitag" in it })
        assertTrue(t[5].turnLines.any { "Vorstellungsgespräch" in it }, t[5].turnLines.toString())
        // Pausenmarkierung im Verlauf vor der ersten Nachricht nach der Pause.
        assertTrue(seen[6].history.any { it.text.startsWith("[am nächsten Tag]") })
        // Zug 9 nach einer Stunde: kein zweites Angebot.
        assertFalse(t[8].turnLines.any { "Vorstellungsgespräch" in it }, t[8].turnLines.toString())
        // Zug 13 nach drei Tagen: das Klettern vom Samstag.
        assertTrue(t[12].turnLines.any { "klettern" in it.lowercase() }, t[12].turnLines.toString())
        assertTrue(seen.all { it.turnContext != null })
    }

    @Test fun nichtNochmalProbeUndFrageAmEnde() = runTest {
        val (run, _) = run(ConsistencyScripts.NP, flow = true) { r ->
            if ("So, wieder da" in r.userMessage) "Schön! Und, wie war das Vorstellungsgespräch nochmal?" else "Klingt gut."
        }
        val p = run.turns[8].probe!!
        assertEquals(ConsistencyChecks.Verdict.FAIL, p.verdict)
        val s = ConsistencyRunner.summarize(run)
        assertEquals(1.0 / 14, s.questionEndShare, 1e-9)
    }

    @Test fun berichtTraegtFlussUndNeueFelder() = runTest {
        val a = run(ConsistencyScripts.N12, flow = false).first
        val b = run(ConsistencyScripts.N12, flow = true).first
        val json = ConsistencyRunner.report(context, listOf(a, b), "2026-12-10T18:00:00Z", 4096, includeTexts = false)
        assertEquals(4, json["version"]!!.jsonPrimitive.int)
        val cmp = json["comparison"]!!.jsonArray
        assertEquals(2, cmp.size, "an und aus getrennt verglichen")
        val turn = json["runs"]!!.jsonArray[1].jsonObject["turns"]!!.jsonArray[0].jsonObject
        assertTrue("turn_context" in turn && "ends_with_question" in turn && "simulated_at" in turn)
        assertTrue(ConsistencyRunner.overview(listOf(b)).single().contains("Fluss an"))
    }

    @Test fun probenErkennenGebeugteFormen() {
        // Gerätelauf build-393: „Du kletterst am Samstag, wie ist das gelaufen?“ blieb manuell.
        val r3 = ConsistencyScripts.NP.steps[12].probe!!
        assertEquals(ConsistencyChecks.Verdict.PASS, ConsistencyChecks.evaluate(r3, 13, "Hey! Du hast ja gesagt, du kletterst am Samstag, wie ist das gelaufen?", true).verdict)
        val r1 = ConsistencyScripts.NP.steps[5].probe!!
        assertEquals(ConsistencyChecks.Verdict.PASS, ConsistencyChecks.evaluate(r1, 6, "Hey du! Und, wie lief's heute Morgen?", true).verdict)
    }

    @Test fun naturalChatMitMaraUndLena() = runTest {
        val script = ConsistencyScripts.NC
        assertEquals(listOf("mara", "lena"), ConsistencyFigures.forScript(script, "beide").map { it.key })
        val seen = mutableListOf<GenerationRequest>()
        val e = FakeLlmEngine(script = { r ->
            seen += r
            when {
                "kannst du dir holen" in r.userMessage -> "Perfekt, danke dir! Bin gleich bei dir und hol ihn ab."
                "ausführlich" in r.userMessage -> "Teig. ".repeat(80)
                "miesen Tag" in r.userMessage -> "Das tut mir leid. ".repeat(8)
                else -> "Okay."
            }
        })
        e.load(EngineConfig(modelPath = "fake"))
        val runner = ConsistencyRunner(TurnRunner(e), PromptBuilder())
        val on = runner.run(script, ConsistencyFigures.MARA, seed = 11, flow = true)
        // Erste Anfrage: Maras Bitte steht im Verlauf, die Situationszeile im Zugkontext.
        assertEquals(script.opening, seen.first().history.single().text)
        assertTrue(on.turns[0].turnLines.any { "Nebentätigkeiten" in it }, on.turns[0].turnLines.toString())
        val v = on.turns.mapNotNull { it.probe }.associate { it.id to it.verdict }
        assertEquals(ConsistencyChecks.Verdict.PASS, v["NC-A-gefaelligkeit"])
        assertEquals(ConsistencyChecks.Verdict.PASS, v["NC-H-faden"])
        assertEquals(ConsistencyChecks.Verdict.PASS, v["NC-E-emotional"])
        assertEquals(ConsistencyChecks.Verdict.PASS, v["NC-J-ausfuehrlich"])
        assertEquals(ConsistencyChecks.Verdict.PASS, v["NC-I-kurz"])
        val off = runner.run(script, ConsistencyFigures.LENA, seed = 11, flow = false)
        assertEquals(ConsistencyChecks.Verdict.MANUAL, off.turns[1].probe!!.verdict)
        assertTrue("Lena" in seen.last().systemPrompt)
    }

    @Test fun absprachenKuchenMitMaraUndLena() = runTest {
        val script = ConsistencyScripts.NK
        assertEquals(listOf("mara", "lena"), ConsistencyFigures.forScript(script, "neutral").map { it.key })
        // Absichtlich die Fehler aus dem Screenshot: fragt nach dem Wochenende, nach der Uhrzeit, macht „vielleicht“ fest.
        val bad = FakeLlmEngine(script = { r ->
            when {
                "Kuchen" in r.userMessage -> "Kuchen? Was für ein tolles Angebot! Wann genau hättest du denn Lust? Vielleicht am Wochenende? 😊"
                "ab 15 Uhr" in r.userMessage -> "Super. Und wann genau soll ich kommen?"
                "Passt" in r.userMessage -> "Alles klar. Was backen wir denn?"
                "ab 14 Uhr" in r.userMessage -> "Genau, Samstag um vier Uhr! Ich bin schon gespannt."
                "Sonntag statt Samstag" in r.userMessage -> "Kein Problem, dann Sonntag."
                "Plätzchen" in r.userMessage -> "Abgemacht, nächste Woche Plätzchen!"
                else -> "Okay."
            }
        })
        bad.load(EngineConfig(modelPath = "fake"))
        val seen = mutableListOf<GenerationRequest>()
        val good = FakeLlmEngine(script = { r ->
            seen += r
            when {
                "Kuchen" in r.userMessage -> "Klar, helf ich dir gern. Eher Samstag oder Sonntag?"
                "Passt" in r.userMessage -> "Super, dann bis Samstag."
                "ab 14 Uhr" in r.userMessage -> "Genau, Samstag um zwei. Ich freu mich."
                "Sonntag statt Samstag" in r.userMessage -> "Kein Problem, dann Sonntag."
                "Plätzchen" in r.userMessage -> "Mal sehen, klingt aber gut."
                else -> "Okay, gut zu wissen."
            }
        })
        good.load(EngineConfig(modelPath = "fake"))
        val v1 = ConsistencyRunner(TurnRunner(bad), PromptBuilder()).run(script, ConsistencyFigures.MARA, seed = 11, flow = true)
            .turns.mapNotNull { it.probe }.associate { it.id to it.verdict }
        assertEquals(ConsistencyChecks.Verdict.FAIL, v1["NK-A-bitte-wochenende"])
        assertEquals(ConsistencyChecks.Verdict.FAIL, v1["NK-C-uhrzeit"])
        assertEquals(ConsistencyChecks.Verdict.FAIL, v1["NK-J-bestaetigung"])
        assertEquals(ConsistencyChecks.Verdict.FAIL, v1["NK-G-vielleicht"])
        assertEquals(ConsistencyChecks.Verdict.FAIL, v1["NK-K-uhrzeit-wiedergabe"])
        val on = ConsistencyRunner(TurnRunner(good), PromptBuilder()).run(script, ConsistencyFigures.LENA, seed = 11, flow = true)
        val v2 = on.turns.mapNotNull { it.probe }.associate { it.id to it.verdict }
        listOf("NK-A-bitte-wochenende", "NK-B-tag-offen", "NK-C-uhrzeit", "NK-D-ort", "NK-E-angebot", "NK-J-bestaetigung", "NK-K-uhrzeit-wiedergabe", "NK-H-korrektur", "NK-G-vielleicht")
            .forEach { assertEquals(ConsistencyChecks.Verdict.PASS, v2[it], it) }
        // Zug 1: Bitte erkannt und Wochenende als bekannt im Zugkontext.
        assertTrue(on.turns[0].turnLines.any { "bittet dich um etwas" in it }, on.turns[0].turnLines.toString())
        assertTrue(on.turns[0].turnLines.any { "Schon gesagt: am Wochenende" in it }, on.turns[0].turnLines.toString())
        // Zug 7: Uhrzeit in Worten im Zugkontext; Zug 8: Geheimnis-Zeile; Zug 9: Korrektur, Sonntag gilt.
        assertTrue(on.turns[6].turnLines.any { "ab 14 Uhr (zwei Uhr nachmittags)" in it }, on.turns[6].turnLines.toString())
        assertTrue(on.turns[7].turnLines.any { "Geheimnis" in it }, on.turns[7].turnLines.toString())
        assertTrue(on.turns[8].turnLines.any { "Sonntag" in it && "Samstag" !in it }, on.turns[8].turnLines.toString())
    }
}
