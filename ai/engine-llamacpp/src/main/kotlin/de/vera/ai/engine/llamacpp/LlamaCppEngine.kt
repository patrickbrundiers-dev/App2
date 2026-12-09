package de.vera.ai.engine.llamacpp

import de.vera.ai.engine.Backend
import de.vera.ai.engine.EngineConfig
import de.vera.ai.engine.EngineError
import de.vera.ai.engine.EngineInfo
import de.vera.ai.engine.EngineState
import de.vera.ai.engine.GenerationEvent
import de.vera.ai.engine.GenerationRequest
import de.vera.ai.engine.GenerationStats
import de.vera.ai.engine.LlmEngine
import de.vera.ai.engine.LoadResult
import de.vera.core.model.ChatRole
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors

/**
 * llama.cpp als zweite Laufzeit (ADR-034) für GGUF-Modelle, z. B. 8–12B in Q4. Läuft auf der CPU
 * (die passende ARM-Variante wird beim Start gewählt). Ein einziger Rechen-Thread, damit Laden,
 * Erzeugen und Freigeben nie gleichzeitig passieren.
 */
class LlamaCppEngine : LlmEngine {
    override val info = EngineInfo("llama.cpp", "b12939")

    private val _state = MutableStateFlow<EngineState>(EngineState.NotLoaded)
    override val state: StateFlow<EngineState> = _state.asStateFlow()

    private val worker = Executors.newSingleThreadExecutor { Thread(it, "vera-llama").apply { priority = Thread.MAX_PRIORITY } }.asCoroutineDispatcher()
    @Volatile private var handle = 0L
    @Volatile private var currentRequest: String? = null
    @Volatile private var modelPath: String? = null
    var cpuVariant: String? = null
        private set

    override suspend fun load(config: EngineConfig): LoadResult = withContext(worker) {
        val file = File(config.modelPath)
        if (!file.exists()) return@withContext LoadResult.Failure(EngineError.ModelNotFound("Datei fehlt: ${file.name}"))
        _state.value = EngineState.Loading(config.modelPath)
        if (handle != 0L) { LlamaNative.free(handle); handle = 0L }
        val t0 = System.nanoTime()
        val variant = runCatching { LlamaNative.init() }.getOrElse {
            _state.value = EngineState.Failed(EngineError.LoadFailed("llama.cpp ließ sich nicht starten: ${it.message}"))
            return@withContext LoadResult.Failure(EngineError.LoadFailed("llama.cpp ließ sich nicht starten: ${it.message}"))
        }
        cpuVariant = variant
        // Leistungskerne: auf aktuellen Snapdragon-Chips 6–8; mehr Threads als große Kerne bremsen.
        val threads = (Runtime.getRuntime().availableProcessors() - 2).coerceIn(2, 6)
        val ctx = config.maxContextTokens ?: 4096
        val h = LlamaNative.load(file.absolutePath, ctx, threads)
        if (h == 0L) {
            val e = EngineError.LoadFailed("Das GGUF-Modell ließ sich nicht laden (zu wenig Speicher oder unbekanntes Format).")
            _state.value = EngineState.Failed(e)
            return@withContext LoadResult.Failure(e)
        }
        handle = h
        modelPath = config.modelPath
        _state.value = EngineState.Ready(config.modelPath, Backend.CPU)
        LoadResult.Success(Backend.CPU, (System.nanoTime() - t0) / 1_000_000)
    }

    override fun generate(request: GenerationRequest): Flow<GenerationEvent> = callbackFlow {
        val h = handle
        if (h == 0L) {
            trySend(GenerationEvent.Error(EngineError.NotLoaded)); close(); return@callbackFlow
        }
        currentRequest = request.requestId
        _state.value = EngineState.Generating(request.requestId)
        val start = System.nanoTime()
        var first: Long? = null
        var chunks = 0
        val roles = mutableListOf("system".toByteArray())
        val contents = mutableListOf(request.systemPrompt.toByteArray())
        for (m in request.history) {
            roles += (if (m.role == ChatRole.USER) "user" else "assistant").toByteArray()
            contents += m.text.toByteArray()
        }
        roles += "user".toByteArray()
        contents += request.userMessage.toByteArray()
        // Erst die eingebaute Vorlagen-Erkennung von llama.cpp, sonst eigene Formate nach Modellfamilie (ChatFormats).
        val prompt = LlamaNative.applyTemplate(h, roles.toTypedArray(), contents.toTypedArray())
            ?: ChatFormats.format(
                LlamaNative.chatTemplate(h)?.decodeToString(),
                roles.map { it.decodeToString() }.zip(contents.map { it.decodeToString() }),
            )?.toByteArray()
        if (prompt == null) {
            trySend(GenerationEvent.Error(EngineError.GenerationFailed("Das Modell hat keine bekannte Chatvorlage.")))
            finish(); close(); return@callbackFlow
        }
        val s = request.sampling
        val reason = LlamaNative.generate(
            h, prompt, s.temperature.toFloat(), s.topP.toFloat(), s.topK, s.seed,
            s.repetitionPenalty.toFloat(), s.presencePenalty.toFloat(), s.penaltyWindow, request.maxNewTokens ?: 1024,
            object : LlamaNative.Callback {
                override fun onBytes(bytes: ByteArray) {
                    if (first == null) first = (System.nanoTime() - start) / 1_000_000
                    chunks++
                    trySend(GenerationEvent.Token(String(bytes, Charsets.UTF_8)))
                }
                override fun onPromptDone(promptTokens: Int, reusedTokens: Int) = Unit
            },
        )
        when {
            reason.startsWith("error:") -> trySend(GenerationEvent.Error(EngineError.GenerationFailed(reason.removePrefix("error:"))))
            reason == "context" && chunks == 0 -> trySend(GenerationEvent.Error(EngineError.ContextOverflow("Der Verlauf passt nicht mehr in den Kontext.")))
            else -> trySend(GenerationEvent.Done(GenerationStats(first, (System.nanoTime() - start) / 1_000_000, chunks, reason)))
        }
        finish()
        close()
        awaitClose { }
    }.flowOn(worker)

    private fun finish() {
        currentRequest = null
        modelPath?.let { _state.value = EngineState.Ready(it, Backend.CPU) }
    }

    override suspend fun cancel(requestId: String) {
        if (currentRequest == requestId && handle != 0L) LlamaNative.cancel(handle)
    }

    override suspend fun unload() {
        handle.takeIf { it != 0L }?.let { LlamaNative.cancel(it) }
        withContext(worker) {
            if (handle != 0L) LlamaNative.free(handle)
            handle = 0L
            modelPath = null
            _state.value = EngineState.NotLoaded
        }
    }
}
