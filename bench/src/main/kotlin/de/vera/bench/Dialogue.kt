package de.vera.bench

import de.vera.ai.engine.SamplingParams
import de.vera.core.model.ChatMessage
import de.vera.core.model.ConversationKind
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Dialogszenario aus den YAML-Dateien in `tests/dialogue/scenarios` (Auftrag §16.8).
 *
 * Phase 2 liest nur, was ohne Gedächtnis und Überzeugungen ausführbar ist: Nutzerzüge und Seeds.
 * Schritte wie `restart_app` und `switch_character` sowie das `setup` werden protokolliert,
 * aber erst ab Phase 3 wirklich ausgeführt. Die Prüfungen (`checks`) wertet die Auswertung aus.
 */
data class DialogueScenario(
    val id: String,
    val title: String,
    val steps: List<Step>,
    val seeds: List<Int>,
) {
    sealed interface Step {
        data class User(val text: String) : Step
        data class Unsupported(val raw: String) : Step
    }

    companion object {
        /** Bewusst kleiner Leser für das feste Format der Szenariodateien (kein allgemeiner YAML-Parser). */
        fun parse(yaml: String): DialogueScenario {
            val lines = yaml.lines()
            fun scalar(key: String) = lines.firstOrNull { it.startsWith("$key:") }
                ?.substringAfter(":")?.trim()?.trim('"') ?: error("Feld '$key' fehlt")

            val steps = mutableListOf<Step>()
            val start = lines.indexOfFirst { it.trimEnd() == "turns:" }
            if (start >= 0) {
                for (line in lines.drop(start + 1)) {
                    if (line.isNotEmpty() && !line.startsWith(" ")) break
                    val t = line.trim()
                    if (!t.startsWith("- ")) continue
                    val item = t.removePrefix("- ").trim()
                    steps += if (item.startsWith("user:")) {
                        Step.User(unquote(item.removePrefix("user:").trim()))
                    } else {
                        Step.Unsupported(item)
                    }
                }
            }
            val seeds = lines.firstOrNull { it.startsWith("seeds:") }
                ?.substringAfter("[")?.substringBefore("]")
                ?.split(",")?.mapNotNull { it.trim().toIntOrNull() }
                .orEmpty()
            return DialogueScenario(scalar("id"), scalar("title"), steps, seeds.ifEmpty { listOf(0) })
        }

        private fun unquote(s: String): String =
            if (s.length >= 2 && s.startsWith('"') && s.endsWith('"')) s.substring(1, s.length - 1).replace("\\\"", "\"") else s
    }
}

/** Spielt Szenarien Zug für Zug ab, je Seed ein eigener Verlauf. */
class DialogueRunner(private val turns: TurnRunner) {

    data class SeedRun(val seed: Int, val turns: List<TurnResult>, val skipped: List<String>)

    suspend fun run(
        scenario: DialogueScenario,
        kind: ConversationKind = ConversationKind.COMPANION,
        onProgress: (String) -> Unit = {},
    ): List<SeedRun> = scenario.seeds.map { seed ->
        val history = mutableListOf<ChatMessage>()
        var windowStart = 0
        val results = mutableListOf<TurnResult>()
        val skipped = mutableListOf<String>()
        scenario.steps.forEachIndexed { i, step ->
            when (step) {
                is DialogueScenario.Step.User -> {
                    onProgress("${scenario.id} Seed $seed Zug ${i + 1}")
                    val r = turns.run(
                        requestId = "${scenario.id}-$seed-$i",
                        kind = kind,
                        userMessage = step.text,
                        history = history.drop(windowStart),
                        sampling = SamplingParams.CHAT_DEFAULT.copy(seed = seed),
                    )
                    results += r
                    history += r.asHistory()
                    windowStart += r.droppedMessages
                }
                is DialogueScenario.Step.Unsupported -> skipped += step.raw
            }
        }
        SeedRun(seed, results, skipped)
    }

    companion object {
        const val REPORT_TYPE = "vera_dialogue"
        const val REPORT_VERSION = 1

        fun report(context: RunContext, runs: List<Pair<DialogueScenario, List<SeedRun>>>, startedAt: String): JsonObject =
            buildJsonObject {
                put("type", REPORT_TYPE)
                put("version", REPORT_VERSION)
                put("started_at", startedAt)
                put("phase_note", "Phase 2: ohne Gedächtnis, Überzeugungen und Neustart-Schritte (setup/restart_app/switch_character werden übersprungen).")
                put("context", context.toJson())
                put("scenarios", buildJsonArray {
                    runs.forEach { (s, seedRuns) ->
                        add(buildJsonObject {
                            put("id", s.id)
                            put("title", s.title)
                            put("runs", buildJsonArray {
                                seedRuns.forEach { run ->
                                    add(buildJsonObject {
                                        put("seed", run.seed)
                                        put("skipped_steps", buildJsonArray { run.skipped.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } })
                                        put("turns", buildJsonArray { run.turns.forEach { add(it.toJson()) } })
                                    })
                                }
                            })
                        })
                    }
                })
            }
    }
}
