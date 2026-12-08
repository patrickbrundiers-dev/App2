package de.vera.ai.engine.litertlm

import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.SamplerConfig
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import com.google.ai.edge.litertlm.Backend as LrtBackend
import com.google.ai.edge.litertlm.EngineConfig as LrtEngineConfig

/**
 * [LlmEngine] auf Basis von LiteRT-LM (Modelle im Format `.litertlm`).
 *
 * - Pro Anfrage eine neue `Conversation`: Systemprompt und (gekürzter) Verlauf kommen aus `ai:prompt`,
 *   damit Verlauf, Branches und Gedächtnis allein in VERAs Datenbank liegen.
 * - GPU wird zuerst versucht; schlägt das fehl, fällt die Engine auf CPU zurück (ADR-004).
 * - Keine Netzwerkzugriffe: Das Modell kommt ausschließlich aus einer lokalen Datei.
 */
class LiteRtLmEngine(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : LlmEngine {

    override val info = EngineInfo(runtimeName = "LiteRT-LM", runtimeVersion = RUNTIME_VERSION)

    private val _state = MutableStateFlow<EngineState>(EngineState.NotLoaded)
    override val state: StateFlow<EngineState> = _state.asStateFlow()

    private val lock = Mutex()
    @Volatile private var engine: Engine? = null
    @Volatile private var loaded: EngineState.Ready? = null
    private val running = ConcurrentHashMap<String, Conversation>()

    override suspend fun load(config: EngineConfig): LoadResult = withContext(Dispatchers.IO) {
        lock.withLock {
            closeEngine()
            if (!File(config.modelPath).isFile) {
                return@withLock fail(EngineError.ModelNotFound("Modelldatei nicht gefunden: ${config.modelPath}"))
            }
            _state.value = EngineState.Loading(config.modelPath)
            val order = when (config.backend) {
                Backend.GPU -> listOf(Backend.GPU, Backend.CPU)
                Backend.NPU -> listOf(Backend.NPU, Backend.GPU, Backend.CPU)
                Backend.CPU -> listOf(Backend.CPU)
            }
            val errors = mutableListOf<String>()
            for (backend in order) {
                val start = System.nanoTime()
                try {
                    val e = Engine(
                        LrtEngineConfig(
                            modelPath = config.modelPath,
                            backend = backend.toLiteRt(config.nativeLibraryDir),
                            maxNumTokens = config.maxContextTokens,
                            cacheDir = config.cacheDir,
                        ),
                    )
                    e.initialize()
                    engine = e
                    val ready = EngineState.Ready(config.modelPath, backend)
                    loaded = ready
                    _state.value = ready
                    return@withLock LoadResult.Success(backend, (System.nanoTime() - start) / 1_000_000)
                } catch (c: CancellationException) {
                    throw c
                } catch (t: Throwable) {
                    // Auch UnsatisfiedLinkError (fehlende OpenCL-Bibliothek) landet hier.
                    errors += "$backend: ${t.message ?: t.javaClass.simpleName}"
                }
            }
            fail(EngineError.LoadFailed(errors.joinToString("; ")))
        }
    }

    override fun generate(request: GenerationRequest): Flow<GenerationEvent> = flow {
        val e = engine
        val ready = loaded
        if (e == null || ready == null) {
            emit(GenerationEvent.Error(EngineError.NotLoaded))
            return@flow
        }
        val conversation = try {
            e.createConversation(
                ConversationConfig(
                    systemInstruction = Contents.of(request.systemPrompt),
                    initialMessages = request.history.map {
                        when (it.role) {
                            ChatRole.USER -> Message.user(it.text)
                            ChatRole.VERA -> Message.model(it.text)
                        }
                    },
                    samplerConfig = SamplerConfig(
                        topK = request.sampling.topK,
                        topP = request.sampling.topP,
                        temperature = request.sampling.temperature,
                        seed = request.sampling.seed,
                    ),
                ),
            )
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            emit(GenerationEvent.Error(EngineError.GenerationFailed("Gespräch konnte nicht angelegt werden: ${t.message}")))
            return@flow
        }

        running[request.requestId] = conversation
        _state.value = EngineState.Generating(request.requestId)
        val start = System.nanoTime()
        var firstTokenNanos: Long? = null
        var chunks = 0
        var cancelled = false
        try {
            conversation.sendMessageAsync(request.userMessage, maxOutputToken = request.maxNewTokens)
                .collect { message ->
                    val text = message.toString()
                    if (text.isNotEmpty()) {
                        if (firstTokenNanos == null) firstTokenNanos = System.nanoTime()
                        chunks++
                        emit(GenerationEvent.Token(text))
                    }
                }
            cancelled = !running.containsKey(request.requestId)
            emit(
                GenerationEvent.Done(
                    GenerationStats(
                        timeToFirstTokenMillis = firstTokenNanos?.let { (it - start) / 1_000_000 },
                        totalMillis = (System.nanoTime() - start) / 1_000_000,
                        chunkCount = chunks,
                        // Version 0.18 meldet keinen Abbruchgrund; "max_tokens" ist erst ab neueren Versionen sichtbar.
                        finishReason = if (cancelled) "cancelled" else null,
                    ),
                ),
            )
        } catch (c: CancellationException) {
            runCatching { conversation.cancelProcess() }
            throw c
        } catch (t: Throwable) {
            if (running.containsKey(request.requestId)) {
                emit(GenerationEvent.Error(EngineError.GenerationFailed(t.message ?: t.javaClass.simpleName)))
            } else {
                emit(GenerationEvent.Done(GenerationStats(null, (System.nanoTime() - start) / 1_000_000, chunks, "cancelled")))
            }
        } finally {
            running.remove(request.requestId)
            runCatching { conversation.close() }
            if (_state.value is EngineState.Generating) _state.value = ready
        }
    }.flowOn(dispatcher)

    override suspend fun cancel(requestId: String) {
        running.remove(requestId)?.let { runCatching { it.cancelProcess() } }
    }

    override suspend fun unload() = withContext(Dispatchers.IO) {
        lock.withLock { closeEngine() }
        _state.value = EngineState.NotLoaded
    }

    private fun closeEngine() {
        running.values.forEach { runCatching { it.cancelProcess() } }
        running.clear()
        engine?.let { runCatching { it.close() } }
        engine = null
        loaded = null
    }

    private fun fail(error: EngineError): LoadResult.Failure {
        _state.value = EngineState.Failed(error)
        return LoadResult.Failure(error)
    }

    private fun Backend.toLiteRt(nativeLibraryDir: String?): LrtBackend = when (this) {
        Backend.CPU -> LrtBackend.CPU()
        Backend.GPU -> LrtBackend.GPU()
        Backend.NPU -> LrtBackend.NPU(nativeLibraryDir.orEmpty())
    }

    companion object {
        /** Muss zu `litertlm` in gradle/libs.versions.toml passen. */
        const val RUNTIME_VERSION = "0.18.1"
    }
}
