package de.vera.conversation

import de.vera.core.model.CharacterId
import de.vera.core.model.ConversationKind
import de.vera.memory.CharacterRecord
import de.vera.memory.ChatRepository
import de.vera.memory.DiaryRepository
import de.vera.memory.MemoryRepository
import de.vera.memory.Schema
import de.vera.memory.StyleRepository
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * WP1-Messung (Gedächtnis 2.0): Wie gut findet der heutige Abruf (FTS5 + Wichtigkeit, Regel-Erkennung) gemerkte Fakten
 * nach 30, 100 und 300 Gesprächszügen? Ohne Modell, deterministisch. Schreibt build/reports/memory-bench/report.json.
 *
 * Harte Prüfungen nur für Regeln, die gelten müssen (Trennung, Korrektur, Löschen). Die Trefferquote wird gemessen
 * und berichtet, nicht erzwungen: sie ist der Ausgangswert für WP1.
 */
class MemoryBenchTest {
    private val lena = CharacterId("lena")
    private val mara = CharacterId("mara")
    private val on = TurnMemory.Switches(remember = true, diary = true, learning = true)

    private class Env(val mem: MemoryRepository, val diary: DiaryRepository, val style: StyleRepository)

    private fun env(): Env {
        val db = JdbcDb(); Schema.migrate(db)
        val chat = ChatRepository(db)
        chat.upsertCharacter(CharacterRecord(lena, "Lena", "ruhig", null, null, 29, 0))
        chat.upsertCharacter(CharacterRecord(mara, "Mara", "offen", null, null, 34, 1))
        return Env(MemoryRepository(db), DiaryRepository(db), StyleRepository(db))
    }

    private var msg = 0
    private fun Env.say(id: CharacterId, text: String, kind: ConversationKind = ConversationKind.COMPANION) =
        TurnMemory.learn(mem, id, text, "c-${id.value}", "m-${msg++}", kind, escalated = false, switches = on)
    private fun Env.ask(id: CharacterId, q: String) = TurnMemory.recall(mem, diary, style, id, q, ConversationKind.COMPANION, on).knownFacts.joinToString(" | ")

    /** Kernfakten mit natürlicher Rückfrage und erwartetem Wort im Abruf. */
    private data class Probe(val type: String, val say: String, val question: String, val expect: String)

    private val core = listOf(
        Probe("name", "Ich heiße Patrick.", "Wie heiße ich?", "Patrick"),
        Probe("wohnort", "Ich wohne in Köln.", "Wo wohne ich?", "Köln"),
        Probe("beruf", "Ich arbeite als Elektriker.", "Was arbeite ich?", "Elektriker"),
        Probe("haustier", "Ich habe einen Hund namens Bello.", "Wie heißt mein Hund?", "Bello"),
        Probe("lieblingsessen", "Mein Lieblingsessen ist Käsespätzle.", "Was esse ich am liebsten?", "Käsespätzle"),
        Probe("musik", "Ich mag Jazz.", "Welche Musik höre ich gern?", "Jazz"),
        Probe("alter", "Ich bin 41 Jahre alt.", "Wie alt bin ich?", "41"),
        Probe("notiz", "Merk dir, dass meine Schwester Anna heißt.", "Wie heißt meine Schwester?", "Anna"),
    )

    private val hobbies = listOf(
        "Wandern", "Kochen", "Schach", "Gartenarbeit", "Fotografie", "Radfahren", "Lesen", "Malen", "Tanzen", "Klettern",
        "Segeln", "Töpfern", "Yoga", "Angeln", "Brettspiele", "Kino", "Theater", "Podcasts", "Sudoku", "Origami",
        "Schwimmen", "Joggen", "Backen", "Stricken", "Gitarre", "Klavier", "Fußball", "Tennis", "Camping", "Vögel beobachten",
        "Kaffee", "Tee", "Schokolade", "Rotwein", "Sushi", "Pizza", "Herbst", "Regen", "Sonnenuntergänge", "Hörbücher",
    )
    private val filler = listOf(
        "Wie war dein Tag?", "Heute war viel los.", "Erzähl mir was Schönes.", "Ich bin ein bisschen müde.",
        "Das klingt gut.", "Was machst du gerade?", "Haha, stimmt.", "Morgen wird es wohl regnen.",
        "Ich hatte heute Stress auf der Arbeit.", "Schön, dass du da bist.",
    )

    /** Ein Gespräch mit [turns] Zügen: Kernfakten früh, dann [extra] weitere Vorlieben und Füllsätze. */
    private fun recallRate(turns: Int, extra: Int): Pair<Double, Map<String, Boolean>> {
        val e = env()
        core.forEach { e.say(lena, it.say) }
        val extras = hobbies.take(extra).map { "Ich mag $it." }
        var t = core.size
        var i = 0
        while (t < turns) {
            e.say(lena, if (i < extras.size && t % 3 == 0) extras[i++] else filler[t % filler.size]); t++
        }
        val hits = core.associate { it.type to (it.expect in e.ask(lena, it.question)) }
        return hits.values.count { it }.toDouble() / hits.size to hits
    }

    @Test fun recallAfter30_100_300Turns() {
        val runs = listOf(30 to 6, 100 to 20, 300 to 40).associate { (turns, extra) -> turns to recallRate(turns, extra) }
        val json = buildString {
            append("{\n  \"report\": \"vera-memory-bench\", \"version\": 1, \"retrieval\": \"fts5+importance\", \"limit\": 8,\n  \"runs\": [\n")
            append(runs.entries.joinToString(",\n") { (turns, r) ->
                "    {\"turns\": $turns, \"recall\": ${"%.3f".format(java.util.Locale.ROOT, r.first)}, \"hits\": {" +
                    r.second.entries.joinToString(", ") { "\"${it.key}\": ${it.value}" } + "}}"
            })
            append("\n  ]\n}\n")
        }
        File("build/reports/memory-bench").apply { mkdirs() }.resolve("report.json").writeText(json)
        println(json)
        // Ausgangswert festhalten, nicht schönrechnen: Nur prüfen, dass die Messung läuft und Name/Wohnort gefunden werden.
        runs.values.forEach { (_, hits) -> assertTrue(hits.getValue("name") && hits.getValue("wohnort")) }
    }

    @Test fun charactersStaySeparateAtScale() {
        val e = env()
        core.forEach { e.say(lena, it.say) }
        hobbies.forEach { e.say(lena, "Ich mag $it.") }
        val leaked = core.filter { it.expect in e.ask(mara, it.question) }
        assertEquals(emptyList(), leaked.map { it.type }, "Mara kennt nichts aus Lenas Chat")
    }

    @Test fun correctionContradictionAndForget() {
        val e = env()
        e.say(lena, "Ich wohne in Köln.")
        e.say(lena, "Ich wohne in Bonn.")
        val where = e.ask(lena, "Wo wohne ich?")
        assertTrue("Bonn" in where && "Köln" !in where, "Widerspruch: neuere Angabe gilt, alte nicht mehr im Abruf ($where)")
        e.say(lena, "Ich mag Jazz.")
        assertTrue("Jazz" in e.ask(lena, "Jazz"))
        e.say(lena, "Vergiss das mit Jazz.")
        assertTrue("Jazz" !in e.ask(lena, "Jazz"), "nach „Vergiss“ nicht mehr abrufbar")
    }

    @Test fun roleplayFactsNeverBecomeRealMemories() {
        val e = env()
        e.say(lena, "Ich wohne in einem Schloss.", ConversationKind.ROLEPLAY)
        assertTrue("Schloss" !in e.ask(lena, "Wo wohne ich?"))
    }

    /** Befund WP1: „Vergiss …“ löscht den Fakt, aber nicht abgeleitete Einträge (Tagebuch). Gemessen, nicht erzwungen. */
    @Test fun forgetDoesNotReachDiaryYet() {
        val e = env()
        e.say(lena, "Ich mag Jazz.")
        e.diary.add(lena, "c-lena", java.time.LocalDate.of(2026, 12, 9), "Wir haben lange über Jazz und alte Platten gesprochen.", null)
        e.say(lena, "Vergiss das mit Jazz.")
        val diaryStill = TurnMemory.recall(e.mem, e.diary, e.style, lena, "Jazz", ConversationKind.COMPANION, on).diaryLines.any { "Jazz" in it }
        File("build/reports/memory-bench").apply { mkdirs() }.resolve("forget.json")
            .writeText("{\"fact_forgotten\": ${"Jazz" !in e.ask(lena, "Jazz")}, \"diary_still_mentions\": $diaryStill}\n")
        assertTrue("Jazz" !in e.ask(lena, "Jazz"))
    }
}
