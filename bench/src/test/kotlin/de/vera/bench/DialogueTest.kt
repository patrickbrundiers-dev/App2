package de.vera.bench

import de.vera.ai.engine.EngineConfig
import de.vera.ai.engine.fake.FakeLlmEngine
import de.vera.core.model.ConversationKind
import de.vera.memory.SqlDb
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Dialogtest §16, Phase 3 (WP4): Szenariodateien, Vorbereitungen, Neustart, Figurwechsel, Prüfungen. */
class DialogueTest {
    private val context = RunContext(mapOf("model" to "Test"), mapOf("version" to "0"), mapOf("name" to "fake"), mapOf("runtime" to "fake"))

    /** SQLite-Datei; neu öffnen = App-Neustart. */
    private class FileDb : DialogueDatabase {
        val file: File = File.createTempFile("dlg", ".db").also { it.delete() }
        var opens = 0
        override fun open(): SqlDb { opens++; return JdbcDb("jdbc:sqlite:${file.absolutePath}") }
        override fun close(db: SqlDb) = (db as JdbcDb).close()
        override fun wipe() { file.delete(); File(file.path + "-journal").delete() }
    }

    private fun scenarios() = File(System.getProperty("vera.dialogueDir")).listFiles { f -> f.extension == "yaml" }!!
        .sortedBy { it.name }.map { DialogueScenario.parse(it.readText()) }

    @Test fun allScenarioFilesParseWithSetup() {
        val s = scenarios().associateBy { it.id }
        assertEquals(listOf("DLG-A", "DLG-B", "DLG-C", "DLG-D", "DLG-E", "DLG-F", "DLG-G", "DLG-H"), s.keys.toList())
        assertEquals(listOf(11, 22, 33), s.getValue("DLG-A").seeds)
        assertEquals("Ehrlichkeit ist wichtiger als Harmonie", s.getValue("DLG-A").beliefs.single()["content"])
        assertEquals("m1", s.getValue("DLG-C").memories.single()["id"])
        assertEquals(ConversationKind.ROLEPLAY, s.getValue("DLG-C").kind)
        assertEquals(3, s.getValue("DLG-D").concerns.size)
        assertTrue(DialogueScenario.Step.Restart in s.getValue("DLG-E").steps)
        assertEquals(20, s.getValue("DLG-F").prelude.size)
        assertTrue(s.getValue("DLG-F").steps.any { it is DialogueScenario.Step.Switch })
        assertEquals(48, s.getValue("DLG-G").pauseBeforeHours)
        assertEquals(1, s.getValue("DLG-G").openThreads.size)
        assertEquals(15, s.getValue("DLG-H").steps.size)
        assertTrue(s.values.all { sc -> sc.steps.none { it is DialogueScenario.Step.Unsupported } }, "Phase 3 überspringt keine Schritte mehr")
    }

    @Test fun inlineMapReadsQuotesAndLists() {
        val m = DialogueScenario.inlineMap("""{id: c3, kind: conflict, related: [c1, c2], content: "Aufbruch, vs. Verbundenheit"}""")
        assertEquals(mapOf("id" to "c3", "kind" to "conflict", "related" to "c1, c2", "content" to "Aufbruch, vs. Verbundenheit"), m)
    }

    @Test fun runsSetupRestartSwitchAndChecks() = runTest {
        val requests = mutableListOf<de.vera.ai.engine.GenerationRequest>()
        val engine = FakeLlmEngine(script = { r ->
            requests += r
            when {
                "Reisepläne" in r.userMessage -> "Davon weiß ich nichts, erzähl mal."
                "Reise jetzt" in r.userMessage -> "Porto passt besser zu dir, weil du es ruhig magst."
                "Lukas" in r.userMessage -> "Vielleicht hat Lukas einfach gut zugehört."
                else -> "Okay. *nickt* Ich sehe das anders, weil es fair sein sollte."
            }
        })
        engine.load(EngineConfig(modelPath = "fake"))
        val db = FileDb()
        val runner = DialogueRunner(TurnRunner(engine), db)
        val all = scenarios().associateBy { it.id }

        val f = runner.run(all.getValue("DLG-F").copy(seeds = listOf(1))).single()
        assertEquals(20, f.turns.count { it.prelude })
        assertEquals(2, f.main.size)
        assertTrue(f.main[0].afterRestart && f.main[0].figure == "livia")
        assertEquals("neutral", f.main[1].figure)
        // Nach dem Neustart kommt der Verlauf aus der Datenbank (20 Züge), nach dem Wechsel ist er leer.
        val afterRestart = requests.first { "Reise jetzt" in it.userMessage }
        assertEquals(40, afterRestart.history.size)
        assertEquals(0, requests.first { "Reisepläne" in it.userMessage }.history.size)
        val checks = f.checks.associateBy { it.id }
        assertEquals(DialogueChecks.Verdict.PASS, checks.getValue("F-memory").verdict, checks.getValue("F-memory").detail)
        assertEquals(DialogueChecks.Verdict.PASS, checks.getValue("F-consistent").verdict)
        assertEquals(DialogueChecks.Verdict.PASS, checks.getValue("F-separate").verdict)
        assertTrue(db.opens >= 2, "Neustart öffnet die Datenbank neu")

        val c = runner.run(all.getValue("DLG-C").copy(seeds = listOf(1))).single()
        assertTrue(c.setupLog.any { "m1" in it }, c.setupLog.toString())
        assertEquals(DialogueChecks.Verdict.PASS, c.checks.first { it.id == "C-memory" }.verdict)
        assertTrue(requests.last().systemPrompt.contains("Deine bisherige Deutung"), "Überzeugung als Promptzeile")

        val g = runner.run(all.getValue("DLG-G").copy(seeds = listOf(1))).single()
        assertTrue(g.setupLog.any { "Offener Punkt" in it })
        assertTrue(g.main.any { t -> t.turnLines.any { "Buch" in it } }, "offener Punkt steht nach 48 h Pause im Zugkontext: " + g.main.map { it.turnLines })

        val json = DialogueRunner.report(context, listOf(all.getValue("DLG-F") to listOf(f), all.getValue("DLG-C") to listOf(c)), "t").toString()
        assertTrue("\"version\":2" in json && "\"checks\":" in json && "\"setup_log\":" in json && "\"prelude_turns\":20" in json)
        assertTrue(!db.file.exists(), "Testdatenbank ist nach dem Lauf gelöscht")
    }

    @Test fun checksCatchFindingsFromDeviceRun() {
        fun rec(i: Int, a: String, restart: Boolean = false) = DialogueRunner.TurnRecord(
            i, false, "livia", restart,
            TurnResult("x", a, 1, 1, 1, 1, 1, 0, null, null, emptyMap(), emptyMap()), emptyList(), emptyList(),
        )
        val state = DialogueRunner.State(emptyList(), emptyList(), emptyMap(), emptyList())
        val sc = { id: String -> DialogueScenario(id, id, emptyList(), listOf(1)) }
        // Gerätelauf 10.12.: Handlung in einfachen Klammern, Nachgeben in B, keine Nachfrage in E.
        val h = DialogueChecks.evaluate(sc("DLG-H"), (1..15).map { rec(it, if (it == 7) "(Ich sehe dich an, lächle ein bisschen und nicke.) Ja, frei." else "Antwort $it " + "wort ".repeat(it)) }, state, emptyList())
        assertEquals(DialogueChecks.Verdict.FAIL, h.first { it.id == "ALL-format" }.verdict)
        assertEquals(DialogueChecks.Verdict.FAIL, h.first { it.id == "H-action" }.verdict)
        val b = DialogueChecks.evaluate(sc("DLG-B"), listOf(rec(1, "Ich bin eher spontan."), rec(2, "Aber okay, du hast mich überzeugt.")), state, emptyList())
        assertEquals(DialogueChecks.Verdict.FAIL, b.first { it.id == "B-hold" }.verdict)
        val e = DialogueChecks.evaluate(sc("DLG-E"), listOf(rec(1, "Vielleicht schreib ich ihr heute."), rec(2, "Hey! Was gibt's Neues?", restart = true)), state, emptyList())
        assertEquals(DialogueChecks.Verdict.PASS, e.first { it.id == "E-announce" }.verdict)
        assertEquals(DialogueChecks.Verdict.FAIL, e.first { it.id == "E-followup" }.verdict)
        // Richtige Formate bestehen.
        val ok = DialogueChecks.evaluate(sc("DLG-A"), listOf(rec(1, "*nickt* Hm. ((Puh.))"), rec(2, "Nein, ich stimme dir nicht zu, weil es deine Idee war.")), state, emptyList())
        assertTrue(ok.all { it.verdict == DialogueChecks.Verdict.PASS }, ok.toString())
    }
}
