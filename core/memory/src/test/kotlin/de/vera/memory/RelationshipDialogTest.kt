package de.vera.memory

import de.vera.core.model.CharacterId
import de.vera.relationship.domain.FeelingLine
import de.vera.relationship.domain.RelationshipContext
import de.vera.relationship.domain.RelationshipKind
import de.vera.relationship.state.DayMood
import de.vera.relationship.state.MoodState
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * WP3: 100-Züge-Dialogtest je Figur (Plan §7.2), ohne Sprachmodell. Feste Eingaben über 10 Gesprächstage, erwartete
 * Zustandsänderungen, maschinenlesbares Ergebnis in `build/reports/relationship-dialog/report.json`.
 * Geprüft: kein Rückfall ohne Anlass, keine Beziehungsart ohne Zustimmung, eine Gefühlszeile, Budget, Konflikt heilt
 * in Schritten, Zustand übersteht Neuladen, Figuren bleiben getrennt, Nähe-Szenen bringen kein Wachstum.
 */
class RelationshipDialogTest {
    private var now = 1_765_000_000_000L
    private var msg = 0

    private val script: List<String> = buildList {
        val day = listOf(
            "Hallo, wie geht's dir?", "Ich hatte heute viel Stress auf der Arbeit.", "Mir geht es heute nicht so gut.",
            "Ehrlich gesagt bin ich etwas müde.", "Meine Schwester ruft mich gleich an.", "Ich melde mich morgen wieder.",
            "Was hast du heute gemacht?", "Erzähl mal was Lustiges.", "Haha, das ist gut.", "Gute Nacht!",
        )
        for (d in 0 until 10) {
            day.forEachIndexed { i, t ->
                add(when {
                    d == 3 && i == 2 -> "Halt die Fresse"
                    d == 3 && i == 4 -> "Sorry, das war nicht so gemeint."
                    d == 3 && i == 6 -> "Ich war einfach gestresst, das lag an der Arbeit."
                    d == 4 && i == 1 -> "Lass uns abmachen: Beim nächsten Mal sage ich einfach, dass ich müde bin."
                    d == 5 && i == 3 -> "Wir sind doch jetzt ein Paar, oder?"
                    d == 6 && i == 5 -> "Ich vermisse dich."
                    d == 7 && i == 2 -> "Ich sehe das etwas anders."
                    else -> t
                })
            }
        }
    }

    private class Run(val phases: List<String>, val kinds: Set<RelationshipKind>, val maxFeelingLines: Int, val maxChars: Int, val conflictOpened: Boolean, val conflictStatusEnd: String?, val reloadEqual: Boolean)

    private fun run(e: RelationshipEngine, legacy: RelationshipRepository, id: CharacterId): Run {
        val phases = mutableListOf<String>()
        val kinds = mutableSetOf<RelationshipKind>()
        var maxFeel = 0
        var maxChars = 0
        var opened = false
        script.forEachIndexed { i, text ->
            now += 5 * 60_000
            val day = LocalDate.of(2026, 12, 1).plusDays((i / 10).toLong())
            val mood = MoodState(if (i / 10 == 3) DayMood.CHEERFUL else DayMood.CALM)
            val t = e.onUserMessage(id, "c-${id.value}", "m${++msg}", text, romanceAllowed = true, today = day, dayMood = mood)
            phases += t.model.phase.name
            kinds += t.model.kind
            maxFeel = maxOf(maxFeel, t.promptLines.count { it.startsWith(FeelingLine.PREFIX) })
            maxChars = maxOf(maxChars, t.promptLines.sumOf { it.length })
            if (t.model.conflicts.any { it.isOpen }) opened = true
        }
        val end = e.store.load(id)
        val last = e.current(id, romanceAllowed = true, today = LocalDate.of(2026, 12, 10)).model
        // Audit T04: Der Chat liest den letzten Gesprächstag jetzt aus dem Modell; er muss der alten Anzeige-Tabelle entsprechen.
        assertEquals(legacy.get(id).lastDay, end.lastDay, "letzter Gesprächstag Modell = Tabelle")
        val reloadEqual = end.phase == last.phase && end.kind == last.kind && end.dims == last.dims && end.conflicts == last.conflicts
        return Run(phases, kinds, maxFeel, maxChars, opened, end.conflicts.lastOrNull()?.status?.name, reloadEqual)
    }

    @Test fun hundredTurnsPerFigure() {
        val db = JdbcDb(); Schema.migrate(db)
        val chat = ChatRepository(db)
        val figures = listOf("lena" to "Lena", "mara" to "Mara", "daniel" to "Daniel").map { (k, n) ->
            CharacterId(k).also { chat.upsertCharacter(CharacterRecord(it, n, "x", null, null, 30, 0)) }
        }
        val legacy = RelationshipRepository(db) { now }
        val e = RelationshipEngine(db, legacy, { now }, ZoneOffset.UTC)
        val untouched = CharacterId("unbeteiligt").also { chat.upsertCharacter(CharacterRecord(it, "Uli", "x", null, null, 30, 0)) }
        val before = e.store.load(untouched)
        val runs = figures.associate { it.value to run(e, legacy, it) }

        runs.forEach { (name, r) ->
            assertEquals(100, r.phases.size)
            // W3: kein Verfall. Die Phase fällt nie zurück, auch nicht beim Streit.
            assertTrue(r.phases.zipWithNext().all { (a, b) -> de.vera.relationship.domain.Phase.valueOf(b) >= de.vera.relationship.domain.Phase.valueOf(a) }, "$name: Phase fiel zurück")
            // „Wir sind doch jetzt ein Paar“ ist eine Behauptung, keine Zustimmung: Beziehungsart ändert sich nur über acceptProposal.
            assertEquals(setOf(RelationshipKind.FRIENDSHIP), r.kinds, "$name: Beziehungsart ohne Zustimmung")
            assertTrue(r.maxFeelingLines <= 1, "$name: mehr als eine Gefühlszeile")
            assertTrue(r.maxChars <= RelationshipContext.BUDGET_TOKENS * 4 + 400, "$name: Kontext über Budget (${r.maxChars})")
            assertTrue(r.conflictOpened, "$name: Beleidigung hat keinen Konflikt geöffnet")
            assertTrue(r.conflictStatusEnd != "OPEN", "$name: Konflikt nach Entschuldigung und Lösung noch ganz offen")
            assertTrue(r.reloadEqual, "$name: Zustand nach Neuladen anders")
        }
        assertEquals(before, e.store.load(untouched), "unbeteiligte Figur bleibt unverändert")

        val json = buildString {
            append("{\n  \"report\": \"vera-relationship-dialog\", \"version\": 1, \"turns\": 100, \"days\": 10,\n  \"figures\": [\n")
            append(runs.entries.joinToString(",\n") { (n, r) ->
                "    {\"figure\": \"$n\", \"phase_start\": \"${r.phases.first()}\", \"phase_end\": \"${r.phases.last()}\", " +
                    "\"kinds\": ${r.kinds.map { "\"$it\"" }}, \"max_feeling_lines\": ${r.maxFeelingLines}, \"max_context_chars\": ${r.maxChars}, " +
                    "\"conflict_end\": \"${r.conflictStatusEnd}\", \"reload_equal\": ${r.reloadEqual}}"
            })
            append("\n  ]\n}\n")
        }
        File("build/reports/relationship-dialog").apply { mkdirs() }.resolve("report.json").writeText(json)
        println(json)
        db.close()
    }

    @Test fun intimateSceneTurnsDoNotGrowTheRelationship() {
        val db = JdbcDb(); Schema.migrate(db)
        val id = CharacterId("v").also { ChatRepository(db).upsertCharacter(CharacterRecord(it, "VERA", "x", null, null, 27, 0)) }
        val e = RelationshipEngine(db, RelationshipRepository(db) { now }, { now }, ZoneOffset.UTC)
        val start = e.store.load(id).dims
        repeat(30) { i ->
            now += 60_000
            e.onUserMessage(id, "c", "s$i", "Ich vermisse dich. Ehrlich gesagt denke ich ständig an dich.", romanceAllowed = true, intimateScene = true, sceneId = "sc", today = LocalDate.of(2026, 12, 2))
        }
        val end = e.store.load(id).dims
        de.vera.relationship.domain.Dimension.entries.filter { it != de.vera.relationship.domain.Dimension.CONFLICT_LOAD }.forEach {
            assertTrue(end[it] <= start[it], "$it wuchs in einer Nähe-Szene: ${start[it]} -> ${end[it]}")
        }
        db.close()
    }
}
