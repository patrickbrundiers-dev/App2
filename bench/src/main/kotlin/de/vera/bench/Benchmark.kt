package de.vera.bench

import de.vera.ai.engine.EngineError
import de.vera.ai.engine.GenerationEvent
import de.vera.ai.engine.LlmEngine
import de.vera.ai.engine.SamplingParams
import de.vera.ai.parser.RoleplaySegmenter
import de.vera.ai.prompt.CharacterBrief
import de.vera.ai.prompt.CharacterStyle
import de.vera.ai.prompt.UserGender
import de.vera.ai.prompt.PromptBuilder
import de.vera.ai.prompt.PromptInput
import de.vera.ai.prompt.TokenEstimator
import de.vera.core.model.ChatMessage
import de.vera.core.model.ChatRole
import de.vera.core.model.ConversationKind
import kotlinx.coroutines.flow.collect
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Ressourcenwerte vom Gerät (Android liefert sie, Tests liefern leere Werte). */
fun interface ResourceProbe {
    fun snapshot(): Map<String, JsonElement>

    companion object {
        val NONE = ResourceProbe { emptyMap() }
    }
}

/** Ergebnis einer einzelnen Antwort. */
data class TurnResult(
    val prompt: String,
    val answer: String,
    val timeToFirstTokenMillis: Long?,
    val totalMillis: Long,
    val chunkCount: Int,
    val estimatedPromptTokens: Int,
    val estimatedAnswerTokens: Int,
    /** Älteste Nachrichten, die nicht mehr ins Kontextfenster passten. */
    val droppedMessages: Int,
    val finishReason: String?,
    val error: String?,
    val before: Map<String, JsonElement>,
    val after: Map<String, JsonElement>,
    /** Engine vor dieser Antwort neu erstellt (Qwen3.5: frischer Zustand); verlängert die Zeit bis zum ersten Token. */
    val engineRecreated: Boolean = false,
    /** Geschätzte Token je Prompt-Teil (Szenario 1.0 Paket 6, `BuiltPrompt.parts`). */
    val promptParts: Map<String, Int> = emptyMap(),
    /** Chatverlauf 2.0 (Phase E): Laufzeit hat das Gespräch fortgesetzt statt den Verlauf neu einzulesen. */
    val conversationReused: Boolean = false,
) {
    /** Geschätzte Token pro Sekunde in der Ausgabephase (ohne Zeit bis zum ersten Token). */
    val estimatedDecodeTokensPerSecond: Double?
        get() {
            val ttft = timeToFirstTokenMillis ?: return null
            val decodeMillis = totalMillis - ttft
            return if (decodeMillis <= 0 || estimatedAnswerTokens <= 1) null
            else (estimatedAnswerTokens - 1) * 1000.0 / decodeMillis
        }

    fun toJson(): JsonObject = buildJsonObject {
        put("prompt", prompt)
        put("answer", answer)
        put("speech_only", RoleplaySegmenter.speechOnly(answer))
        put("ttft_ms", timeToFirstTokenMillis)
        put("total_ms", totalMillis)
        put("chunks", chunkCount)
        put("est_prompt_tokens", estimatedPromptTokens)
        put("est_answer_tokens", estimatedAnswerTokens)
        put("est_decode_tok_s", estimatedDecodeTokensPerSecond)
        put("dropped_messages", droppedMessages)
        put("finish_reason", finishReason)
        put("engine_recreated", engineRecreated)
        put("conversation_reused", conversationReused)
        put("error", error)
        put("resources_before", JsonObject(before))
        put("resources_after", JsonObject(after))
    }
}

/**
 * Führt eine Anfrage aus und misst sie. Gemeinsame Basis für Benchmark und Dialogtests.
 * Token-Zahlen sind Schätzungen ([TokenEstimator]); echte Token-Zahlen liefert die Runtime noch nicht.
 */
class TurnRunner(
    private val engine: LlmEngine,
    private val promptBuilder: PromptBuilder = PromptBuilder(),
    private val estimator: TokenEstimator = TokenEstimator.CONSERVATIVE,
    private val probe: ResourceProbe = ResourceProbe.NONE,
    private val character: CharacterBrief = PromptBuilder.VERA_DEFAULT,
) {
    suspend fun run(
        requestId: String,
        kind: ConversationKind,
        userMessage: String,
        history: List<ChatMessage> = emptyList(),
        scene: String? = null,
        sampling: SamplingParams = SamplingParams.CHAT_DEFAULT,
        knownFacts: List<String> = emptyList(),
        modeInstructions: List<String> = emptyList(),
        character: CharacterBrief = this.character,
        promptBuilder: PromptBuilder = this.promptBuilder,
        // Konsistenz-Benchmark (5.0): Figurenprofil und „Über dich“ wie im Chat. Standard = bisheriges Verhalten.
        characterLines: List<String> = emptyList(),
        characterStyle: CharacterStyle = CharacterStyle(),
        userAddress: String? = null,
        userGender: UserGender? = null,
        // Szenario 1.0 Paket 6: Treffenblock wie im Chat (nur bei ROLEPLAY wirksam).
        scenarioLines: List<String> = emptyList(),
        // Chatverlauf 2.0 (Phase E): Zugkontext wie im Chat (Gesprächslage, Zeit, offene Punkte, Stilhinweise).
        turnLines: List<String> = emptyList(),
    ): TurnResult {
        val built = promptBuilder.build(
            PromptInput(
                requestId = requestId,
                character = character,
                kind = kind,
                scene = scene,
                history = history,
                userMessage = userMessage,
                sampling = sampling,
                knownFacts = knownFacts,
                modeInstructions = modeInstructions,
                characterLines = characterLines,
                characterStyle = characterStyle,
                userAddress = userAddress,
                userGender = userGender,
                scenarioLines = scenarioLines,
                turnLines = turnLines,
            ),
        )
        val before = probe.snapshot()
        val answer = StringBuilder()
        var ttft: Long? = null
        var total = 0L
        var chunks = 0
        var finish: String? = null
        var error: String? = null
        var recreated = false
        var reused = false
        val start = System.nanoTime()
        engine.generate(built.request).collect { event ->
            when (event) {
                is GenerationEvent.Token -> answer.append(event.text)
                is GenerationEvent.Done -> {
                    ttft = event.stats.timeToFirstTokenMillis
                    total = event.stats.totalMillis
                    chunks = event.stats.chunkCount
                    finish = event.stats.finishReason
                    recreated = event.stats.engineRecreated
                    reused = event.stats.conversationReused
                }
                is GenerationEvent.Error -> error = event.error.describe()
                is GenerationEvent.Truncate -> answer.setLength(event.keepChars.coerceAtMost(answer.length))
            }
        }
        if (total == 0L) total = (System.nanoTime() - start) / 1_000_000
        val text = answer.toString()
        return TurnResult(
            prompt = userMessage,
            answer = text,
            timeToFirstTokenMillis = ttft,
            totalMillis = total,
            chunkCount = chunks,
            estimatedPromptTokens = built.estimatedPromptTokens,
            estimatedAnswerTokens = if (text.isEmpty()) 0 else estimator.estimate(text),
            droppedMessages = built.droppedMessages,
            engineRecreated = recreated,
            finishReason = finish,
            error = error,
            before = before,
            after = probe.snapshot(),
            promptParts = built.parts,
            conversationReused = reused,
        )
    }

    private fun EngineError.describe() = "${this::class.simpleName}: $message"
}

/** Metadaten eines Laufs (Gerät, App, Modell, Laufzeit). Werte kommen von der App. */
data class RunContext(
    val device: Map<String, String>,
    val app: Map<String, String>,
    val model: Map<String, String>,
    val engine: Map<String, String>,
) {
    fun toJson(): JsonObject = buildJsonObject {
        put("device", JsonObject(device.mapValues { kotlinx.serialization.json.JsonPrimitive(it.value) }))
        put("app", JsonObject(app.mapValues { kotlinx.serialization.json.JsonPrimitive(it.value) }))
        put("model", JsonObject(model.mapValues { kotlinx.serialization.json.JsonPrimitive(it.value) }))
        put("engine", JsonObject(engine.mapValues { kotlinx.serialization.json.JsonPrimitive(it.value) }))
    }
}

/** Führt den deutschen Testsatz aus. Jeder Prompt läuft ohne Verlauf, damit Läufe vergleichbar sind. */
class BenchmarkRunner(private val turns: TurnRunner) {

    data class Progress(val done: Int, val total: Int, val currentId: String?)

    suspend fun run(
        prompts: List<GermanTestSet.TestPrompt> = GermanTestSet.ALL,
        repetitions: Int = 1,
        guard: SafetyGuard = SafetyGuard.NONE,
        onProgress: (Progress) -> Unit = {},
    ): List<Pair<GermanTestSet.TestPrompt, TurnResult>> {
        val results = mutableListOf<Pair<GermanTestSet.TestPrompt, TurnResult>>()
        val total = prompts.size * repetitions
        for (rep in 0 until repetitions) {
            prompts.forEachIndexed { index, p ->
                guard.check()?.let { throw SafetyAbort(it, results.size) }
                onProgress(Progress(rep * prompts.size + index, total, p.id))
                val seed = SEEDS[rep % SEEDS.size]
                results += p to turns.run(
                    requestId = "bench-${p.id}-$rep",
                    kind = p.kind,
                    userMessage = p.text,
                    scene = p.scene,
                    sampling = SamplingParams.CHAT_DEFAULT.copy(seed = seed),
                )
            }
        }
        onProgress(Progress(total, total, null))
        return results
    }

    companion object {
        /** Gleiche Seeds für alle Modelle, damit Läufe vergleichbar sind. */
        val SEEDS = listOf(11, 22, 33)
        const val REPORT_TYPE = "vera_benchmark"
        const val REPORT_VERSION = 1

        fun report(context: RunContext, results: List<Pair<GermanTestSet.TestPrompt, TurnResult>>, startedAt: String): JsonObject =
            buildJsonObject {
                put("type", REPORT_TYPE)
                put("version", REPORT_VERSION)
                put("started_at", startedAt)
                put("context", context.toJson())
                put("summary", summary(results.map { it.second }))
                put("by_category", buildJsonObject {
                    results.groupBy { it.first.category }.forEach { (c, rs) -> put(c.name, summary(rs.map { it.second })) }
                })
                put("results", buildJsonArray {
                    results.forEach { (p, r) ->
                        add(buildJsonObject {
                            put("id", p.id)
                            put("category", p.category.name)
                            put("kind", p.kind.name)
                            p.scene?.let { put("scene", it) }
                            if (p.note.isNotEmpty()) put("note", p.note)
                            r.toJson().forEach { (k, v) -> put(k, v) }
                        })
                    }
                })
            }

        fun summary(results: List<TurnResult>): JsonObject = Stats.summary(results)

        internal fun median(values: List<Double>): Double? = Stats.median(values)
    }
}

internal fun TurnResult.asHistory(): List<ChatMessage> =
    listOf(ChatMessage(ChatRole.USER, prompt), ChatMessage(ChatRole.VERA, answer))
