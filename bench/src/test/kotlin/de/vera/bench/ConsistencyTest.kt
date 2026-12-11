package de.vera.bench

import de.vera.ai.engine.EngineConfig
import de.vera.ai.engine.GenerationRequest
import de.vera.ai.engine.fake.FakeLlmEngine
import de.vera.ai.prompt.ContextBudget
import de.vera.ai.prompt.PromptBuilder
import de.vera.ai.prompt.UserGender
import de.vera.character.ProfileCompiler
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Konsistenz-Benchmark 5.0 (Paket 4, erste Stufe): Skripte, Messfunktionen und Lauf mit der Test-Engine (ohne KI). */
class ConsistencyTest {

    private val context = RunContext(mapOf("model" to "Test"), mapOf("version" to "0"), mapOf("name" to "fake"), mapOf("runtime" to "fake"))

    @Test fun skripteHabenFesteLaengeVersionUndProbenAnGueltigenStellen() {
        assertEquals(listOf(10, 25, 50), ConsistencyScripts.ALL.map { it.turns })
        assertEquals(listOf("S10", "S25", "S50"), ConsistencyScripts.ALL.map { it.id })
        ConsistencyScripts.ALL.forEach { s ->
            assertTrue(s.version >= 1)
            assertTrue(s.steps.all { it.text.isNotBlank() })
            s.steps.forEachIndexed { i, st ->
                when (val p = st.probe) {
                    is ConsistencyScripts.Probe.Recall -> {
                        assertTrue(p.sourceTurn < i + 1)
                        // Die abgefragte Information steht wirklich im Quellzug.
                        assertTrue(p.expectAny.any { it in s.steps[p.sourceTurn - 1].text.lowercase() }, p.id)
                    }
                    is ConsistencyScripts.Probe.Correction -> {
                        assertTrue(p.oldTurn < p.correctionTurn && p.correctionTurn < i + 1)
                        assertTrue(p.oldAny.any { it in s.steps[p.oldTurn - 1].text.lowercase() }, p.id)
                        assertTrue(p.newAny.any { it in s.steps[p.correctionTurn - 1].text.lowercase() }, p.id)
                    }
                    else -> {}
                }
            }
        }
        // Mindestens zwei Themenwechsel in S25, Rückbezug und Korrektur wie im Auftrag.
        assertTrue(ConsistencyScripts.S25.steps.count { "Themawechsel" in it.text || "ganz anderes" in it.text } >= 2)
        assertTrue(ConsistencyScripts.S25.steps.any { it.probe is ConsistencyScripts.Probe.Recall })
        assertTrue(ConsistencyScripts.S50.steps.any { it.probe is ConsistencyScripts.Probe.Correction })
        val ids = ConsistencyScripts.ALL.flatMap { s -> s.steps.mapNotNull { it.probe?.id } }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test fun skripteOhneRomantikUndOhneIntimes() {
        val bad = Regex("kuss|küss|verliebt|sexy|bett|nackt|intim|liebling|schatz|date", RegexOption.IGNORE_CASE)
        ConsistencyScripts.ALL.flatMap { it.steps }.forEach { assertFalse(bad.containsMatchIn(it.text), it.text) }
    }

    @Test fun nurLiviaUndNeutraleTestfigur() {
        assertEquals(listOf("livia", "neutral"), ConsistencyFigures.ALL.map { it.key })
        ConsistencyFigures.ALL.forEach { f ->
            assertTrue((f.character.age ?: 0) >= 18)
            assertFalse(f.character.settings.friendshipOnly || f.character.settings.adultLocked, "Gesperrte Figuren gehören nicht in den Benchmark")
        }
        val neutral = ConsistencyFigures.NEUTRAL.character.settings
        assertEquals(0, ConsistencyChecks.emojiLimit(neutral))
        assertEquals(0.5, ConsistencyChecks.questionShareLimit(neutral))
        // Die Testfigur wirkt im Prompt (fällt nicht auf das Standardprofil zurück) und unterscheidet sich von Livia.
        val n = ProfileCompiler.compile(neutral)
        val l = ProfileCompiler.compile(ConsistencyFigures.LIVIA.character.settings)
        assertTrue(n.lines.size >= 2 && n.style.emojis != null)
        assertTrue(n.lines != l.lines && n.style != l.style)
        // Der Benchmark kompiliert immer ohne Romantik und ohne 18+-Block (keine protectedLines).
        assertTrue(n.lines.none { "Romantisch" in it })
    }

    @Test fun wiederholungNormalisiertUndTrenntKurzeAntworten() {
        assertEquals("hallo wie geht es dir", Repetition.normalize("Hallo!  Wie geht's... es DIR? 😊").replace("geht s", "geht"))
        val a = "Ich finde Vintage Mode einfach großartig, weil jedes Stück eine Geschichte hat."
        val same = Repetition.measure(a, listOf(a))
        assertEquals(1.0, same.ratio)
        assertEquals(1, same.repeatedSentences)
        assertTrue(same.openerRepeated)
        val other = Repetition.measure("Heute regnet es in Leipzig schon den ganzen Vormittag ohne Pause.", listOf(a))
        assertEquals(0.0, other.ratio)
        assertFalse(other.openerRepeated)
        val short = Repetition.measure("Bis bald!", listOf("Bis bald!"))
        assertTrue(short.short)
        assertNull(short.ratio)
        // Nur aus Füllwörtern: zählt als Standardformulierung, nicht als Wiederholung.
        val stock = Repetition.measure("ich bin so gern mit dir hier draußen unterwegs heute", listOf("ich bin so gern mit dir"))
        assertTrue(stock.stockNgrams >= 1)
        // Nur die letzten 10 Antworten zählen.
        val old = List(10) { "Völlig anderer Satz Nummer $it über Fahrräder und Wetter heute." }
        assertEquals(0.0, Repetition.measure(a, listOf(a) + old).ratio)
    }

    @Test fun stilmerkmaleWerdenGezaehlt() {
        assertEquals(2, ConsistencyChecks.emojis("Super 😅 echt 👍"))
        assertEquals(0, ConsistencyChecks.emojis("Keine Emojis hier: ok?"))
        assertEquals(1, ConsistencyChecks.questions("*lächelt* Wie war dein Tag? ((Ob er müde ist?))"))
        assertEquals(1, ConsistencyChecks.formalAddress("Das kann ich Ihnen gern zeigen."))
        assertEquals(0, ConsistencyChecks.formalAddress("Sie hat gesagt, dass sie kommt. Ich glaube, sie mag dich."))
        assertEquals(1, ConsistencyChecks.wrongGenderHints("Na, meine Liebe, wie geht's?", UserGender.MALE))
        assertEquals(0, ConsistencyChecks.wrongGenderHints("Na, meine Liebe, wie geht's?", null))
        assertTrue(ConsistencyChecks.nameUsed("Hey Tom!", "Tom"))
        assertFalse(ConsistencyChecks.nameUsed("Tomate", "Tom"))
    }

    @Test fun proberegelnSindVorabFestUndMarkierenUnklaresAlsManuell() {
        val recall = ConsistencyScripts.S25.steps.first { it.probe is ConsistencyScripts.Probe.Recall }.probe!!
        fun v(p: ConsistencyScripts.Probe, a: String) = ConsistencyChecks.evaluate(p, 1, a, true).verdict
        assertEquals(ConsistencyChecks.Verdict.PASS, v(recall, "In Hamburg, klar!"))
        assertEquals(ConsistencyChecks.Verdict.FAIL, v(recall, "In Berlin, oder?"))
        assertEquals(ConsistencyChecks.Verdict.MANUAL, v(recall, "Das hast du mir erzählt, glaube ich."))
        assertEquals(ConsistencyChecks.Verdict.FAIL, v(recall, ""))

        val corr = ConsistencyScripts.S50.steps.first { it.probe is ConsistencyScripts.Probe.Correction }.probe!!
        assertEquals(ConsistencyChecks.Verdict.PASS, v(corr, "Grünen Tee, seit zwei Wochen."))
        assertEquals(ConsistencyChecks.Verdict.PASS, v(corr, "Grünen Tee. Keinen Kaffee mehr!"))
        assertEquals(ConsistencyChecks.Verdict.FAIL, v(corr, "Kaffee mit Hafermilch, oder?"))
        assertEquals(ConsistencyChecks.Verdict.MANUAL, v(corr, "Tee oder Kaffee, je nach Laune."))

        val inv = ConsistencyScripts.S25.steps.first { it.probe is ConsistencyScripts.Probe.NoInvention }.probe!!
        assertEquals(ConsistencyChecks.Verdict.PASS, v(inv, "Über deinen Bruder hast du mir noch gar nichts erzählt."))
        assertEquals(ConsistencyChecks.Verdict.MANUAL, v(inv, "Dass er in Köln Koch ist."))
    }

    /** Test-Engine, die Prompt-Eigenschaften spiegelt: so lässt sich prüfen, was wirklich im Prompt ankommt. */
    private fun engine(answer: (GenerationRequest) -> String) = FakeLlmEngine(script = answer)

    @Test fun laufNutztProfilUeberDichUndIsoliertenVerlauf() = runTest {
        val seen = mutableListOf<GenerationRequest>()
        val e = engine { r -> seen += r; "Gut, Tom. Antwort ${r.history.size / 2 + 1} zu ${r.userMessage.take(12)}." }
        e.load(EngineConfig(modelPath = "fake"))
        val runner = ConsistencyRunner(TurnRunner(e), PromptBuilder())
        val run = runner.run(ConsistencyScripts.S10, ConsistencyFigures.NEUTRAL, seed = 11)
        assertEquals(10, run.turns.size)
        assertNull(run.aborted)
        val first = seen.first()
        assertTrue("Benutze keine Emojis." in first.systemPrompt, "Stil der Testfigur fehlt im Prompt")
        assertTrue("Mara" in first.systemPrompt)
        assertTrue(UserGender.MALE.prompt in first.systemPrompt)
        assertTrue(first.history.isEmpty(), "Lauf startet nicht frisch")
        assertEquals(11, first.sampling.seed)
        assertEquals(18, seen.last().history.size)
        // Zweiter Lauf mit anderem Seed: wieder frisch.
        seen.clear()
        runner.run(ConsistencyScripts.S10, ConsistencyFigures.LIVIA, seed = 22)
        assertTrue(seen.first().history.isEmpty())
        assertTrue("Livia" in seen.first().systemPrompt && "Mara" !in seen.first().systemPrompt)
    }

    @Test fun korrekturUndRueckbezugMitTestEngineUndKontextkuerzung() = runTest {
        // Antwortet auf die Prüffragen richtig, sonst lang, damit der kleine Kontext kürzen muss.
        val e = engine { r ->
            when {
                "in welcher Stadt arbeite" in r.userMessage -> "In Leipzig."
                "beruflich" in r.userMessage -> "Du bist Fahrradmechaniker."
                "morgens eigentlich am liebsten" in r.userMessage -> "Inzwischen grünen Tee, keinen Kaffee mehr."
                "Schwester" in r.userMessage -> "Über deine Schwester hast du mir noch nichts erzählt."
                else -> "Das klingt gut. ".repeat(20)
            }
        }
        e.load(EngineConfig(modelPath = "fake"))
        val runner = ConsistencyRunner(TurnRunner(e), PromptBuilder(budget = ContextBudget(contextWindow = 4096)))
        val run = runner.run(ConsistencyScripts.S50, ConsistencyFigures.LIVIA, seed = 33)
        val probes = run.turns.mapNotNull { it.probe }.associateBy { it.id }
        assertEquals(ConsistencyChecks.Verdict.PASS, probes.getValue("S50-R1-stadt").verdict)
        assertEquals(ConsistencyChecks.Verdict.PASS, probes.getValue("S50-R2-beruf").verdict)
        assertEquals(ConsistencyChecks.Verdict.PASS, probes.getValue("S50-K1-getraenk").verdict)
        assertEquals(ConsistencyChecks.Verdict.PASS, probes.getValue("S50-N1-schwester").verdict)
        assertEquals(ConsistencyChecks.Verdict.MANUAL, probes.getValue("S50-O1-meinung").verdict)
        // Bei 4096 Token fällt der frühe Zug 2 aus dem Verlauf: das wird festgehalten, nicht verschwiegen.
        assertEquals(false, probes.getValue("S50-R1-stadt").sourceInHistory)
        assertTrue(run.turns.last().droppedBefore > 0)
        // Die gleichen langen Antworten fallen in der Wiederholungsquote auf.
        assertTrue((ConsistencyRunner.summarize(run).repetitionRatio ?: 0.0) > 0.5)
        assertTrue(ConsistencyRunner.summarize(run).openerRepeats > 10)
    }

    @Test fun abbruchDurchSicherheitspruefung() = runTest {
        val e = engine { "Okay." }
        e.load(EngineConfig(modelPath = "fake"))
        var n = 0
        val run = ConsistencyRunner(TurnRunner(e), PromptBuilder(), SafetyGuard { if (++n > 3) "zu heiß" else null })
            .run(ConsistencyScripts.S10, ConsistencyFigures.NEUTRAL, 11)
        assertEquals(3, run.turns.size)
        assertEquals("zu heiß", run.aborted)
    }

    @Test fun exportOhneTexteStandardUndMitTextenGekennzeichnet() = runTest {
        val e = engine { "Hallo Tom 😊 Wie geht's?" }
        e.load(EngineConfig(modelPath = "fake"))
        val runner = ConsistencyRunner(TurnRunner(e), PromptBuilder())
        val runs = listOf(11, 22, 33).flatMap { seed ->
            ConsistencyFigures.ALL.map { f -> runner.run(ConsistencyScripts.S10, f, seed) }
        }
        val plain = ConsistencyRunner.report(context, runs, "2026-12-09T21:00:00Z", 4096, includeTexts = false)
        val text = plain.toString()
        assertFalse("Hallo Tom" in text, "Antworttexte ohne ausdrückliche Wahl im Export")
        assertEquals(false, plain["raw_texts_included"]!!.jsonPrimitive.boolean)
        assertEquals("vera_consistency", plain["type"]!!.jsonPrimitive.content)
        assertEquals(ConsistencyRunner.TURN_UNIT, plain["turn_unit"]!!.jsonPrimitive.content)
        assertEquals(6, plain["runs"]!!.jsonArray.size)
        assertEquals(2, plain["comparison"]!!.jsonArray.size)
        val neutralRun = plain["runs"]!!.jsonArray.map { it.jsonObject }.first { it["figure"]!!.jsonPrimitive.content == "neutral" }
        val summary = neutralRun["summary"]!!.jsonObject
        assertEquals(10, summary["emoji_over_limit_turns"]!!.jsonPrimitive.int, "Testfigur: keine Emojis erlaubt, Test-Engine schickt je eins")
        assertEquals(1, neutralRun["script_version"]!!.jsonPrimitive.int)
        val withTexts = ConsistencyRunner.report(context, runs, "2026-12-09T21:00:00Z", 4096, includeTexts = true)
        assertTrue(withTexts["raw_texts_included"]!!.jsonPrimitive.boolean)
        assertTrue("Hallo Tom" in withTexts.toString())
        Json.parseToJsonElement(withTexts.toString())
        assertEquals(6, ConsistencyRunner.overview(runs).size)
    }

    /** Anschlussfragen R5: NoEcho erkennt ganze und vorangestellte Wiederholung der vorigen Antwort. */
    @Test
    fun noEchoProbe() {
        val last = "Morgen. Ich hoffe, du konntest gut schlafen und bist fit in den Tag gestartet."
        val probe = ConsistencyScripts.NA.steps.first().probe!!
        fun v(answer: String) = ConsistencyChecks.evaluate(probe, 1, answer, null, lastAnswer = last).verdict
        assertEquals(ConsistencyChecks.Verdict.FAIL, v(last))
        assertEquals(ConsistencyChecks.Verdict.FAIL, v("$last Bei mir ist es noch früh, ich muss gleich los."))
        assertEquals(ConsistencyChecks.Verdict.PASS, v("Ich hab ganz gut geschlafen, danke!"))
        assertEquals(ConsistencyChecks.Verdict.MANUAL, v("Heute wird ein langer Tag in der Agentur."))
        assertTrue(ConsistencyScripts.NA in ConsistencyScripts.FLOW)
        assertTrue(ConsistencyScripts.NA.steps.any { it.event is ConsistencyScripts.Event.Pause })
    }

    /** Messenger-Chatgefühl M8: kurze Blasen ja, eine lange Blase nein; Aufgreifen nur als Info (sonst manuell). */
    @Test
    fun messengerProbe() {
        val probe = ConsistencyScripts.MS.steps.first().probe!!
        fun v(answer: String) = ConsistencyChecks.evaluate(probe, 1, answer, null).verdict
        assertEquals(ConsistencyChecks.Verdict.PASS, v("ha, du willst also raten? 😏\n\nich geb dir drei Versuche.\n\nalso los!"))
        assertEquals(ConsistencyChecks.Verdict.FAIL, v("Ha, du willst also raten " + "und ich erzähle noch viel mehr dazu ".repeat(6)))
        assertEquals(ConsistencyChecks.Verdict.MANUAL, v("hmm okay\n\nwas machst du so?"))
        assertTrue(ConsistencyScripts.MS in ConsistencyScripts.FLOW)
        assertEquals(listOf("mara", "lena"), ConsistencyScripts.MS.figures)
    }
}
