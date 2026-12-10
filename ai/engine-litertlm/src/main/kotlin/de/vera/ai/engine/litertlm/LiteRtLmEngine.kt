package de.vera.ai.engine.litertlm

import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.NoRepeatNgramConfig
import com.google.ai.edge.litertlm.RepetitionPenaltyConfig
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.SpeculativeDecodingConfig
import com.google.ai.edge.litertlm.SpeculativeDecodingMode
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
import de.vera.ai.engine.RepetitionDetector
import de.vera.ai.engine.SamplingParams
import de.vera.core.model.ChatMessage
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
import kotlinx.coroutines.flow.takeWhile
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
 * - Systemprompt und (gekürzter) Verlauf kommen aus `ai:prompt`, damit Verlauf, Branches und Gedächtnis
 *   allein in VERAs Datenbank liegen. Passt der Verlauf exakt zum laufenden Gespräch, wird es fortgesetzt
 *   (spart das erneute Einlesen); sonst entsteht ein neues Gespräch.
 * - Sampler-Strafen gegen Wiederholungen plus App-seitiger Schleifenschutz ([RepetitionDetector]).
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
                // Mit MTP zuerst; lehnt das Modell oder Backend es ab, ohne MTP auf demselben Backend weiter.
                val mtpOptions = if (config.speculativeDecoding) listOf(true, false) else listOf(false)
                for (mtp in mtpOptions) {
                    val start = System.nanoTime()
                    try {
                        val cfg = LrtEngineConfig(
                            modelPath = config.modelPath,
                            backend = backend.toLiteRt(config.nativeLibraryDir),
                            maxNumTokens = config.maxContextTokens,
                            cacheDir = config.cacheDir,
                            speculativeDecodingConfig = if (mtp) SpeculativeDecodingConfig(mode = SpeculativeDecodingMode.ADAPTIVE) else null,
                        )
                        val e = Engine(cfg)
                        e.initialize()
                        engine = e
                        lrtConfig = cfg
                        // Befund 2026-12-08: Die App speichert Modelle unter einer ID, daher den Originalnamen prüfen.
                        freshEnginePerConversation = needsFreshEngine(config.modelName ?: config.modelPath)
                        modelLabel = config.modelName ?: config.modelPath
                        val ready = EngineState.Ready(config.modelPath, backend)
                        loaded = ready
                        _state.value = ready
                        return@withLock LoadResult.Success(backend, (System.nanoTime() - start) / 1_000_000, speculativeDecoding = mtp)
                    } catch (c: CancellationException) {
                        throw c
                    } catch (t: Throwable) {
                        // Auch UnsatisfiedLinkError (fehlende OpenCL-Bibliothek) landet hier.
                        errors += "$backend${if (mtp) "+MTP" else ""}: ${t.message ?: t.javaClass.simpleName}"
                    }
                }
            }
            fail(EngineError.LoadFailed(errors.joinToString("; ")))
        }
    }

    override fun generate(request: GenerationRequest): Flow<GenerationEvent> = flow {
        val ready = loaded
        if (engine == null || ready == null) {
            emit(GenerationEvent.Error(EngineError.NotLoaded))
            return@flow
        }
        val start = System.nanoTime()
        val prepared = try {
            lock.withLock { prepareConversation(request) }
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            val error = EngineError.GenerationFailed("Gespräch konnte nicht angelegt werden: ${t.message}")
            if (engine == null) { loaded = null; _state.value = EngineState.Failed(error) }
            emit(GenerationEvent.Error(error))
            return@flow
        }
        val conversation = prepared.conversation

        running[request.requestId] = conversation
        _state.value = EngineState.Generating(request.requestId)
        var firstTokenNanos: Long? = null
        var chunks = 0
        val answer = StringBuilder()
        var loopCut: Int? = null
        var completedCleanly = false
        try {
            // Strafen je Modell (Gemma ohne, siehe SamplingParams.forModel). Ändert nur das Senden, nicht den Fortsetzungs-Schlüssel.
            val p = request.sampling.forModel(modelLabel)
            conversation.sendMessageAsync(
                userText(request),
                repetitionPenaltyConfig = RepetitionPenaltyConfig(
                    repetitionPenalty = p.repetitionPenalty.toFloat(),
                    presencePenalty = p.presencePenalty.toFloat(),
                    windowSize = p.penaltyWindow,
                ),
                noRepeatNgramConfig = if (p.noRepeatNgramSize > 0) NoRepeatNgramConfig(p.noRepeatNgramSize, p.penaltyWindow) else null,
                maxOutputToken = request.maxNewTokens,
            ).takeWhile { loopCut == null }
                .collect { message ->
                    val text = message.toString()
                    if (text.isNotEmpty()) {
                        if (firstTokenNanos == null) firstTokenNanos = System.nanoTime()
                        chunks++
                        answer.append(text)
                        emit(GenerationEvent.Token(text))
                        // Schutz unabhängig vom Sampler: Schleife erkennen, abbrechen, Antwort kürzen.
                        RepetitionDetector.loopCut(answer.toString())?.let { cut ->
                            loopCut = cut
                            runCatching { conversation.cancelProcess() }
                        }
                    }
                }
            val cancelled = !running.containsKey(request.requestId)
            loopCut?.let { emit(GenerationEvent.Truncate(it)) }
            completedCleanly = !cancelled && loopCut == null
            emit(
                GenerationEvent.Done(
                    GenerationStats(
                        timeToFirstTokenMillis = firstTokenNanos?.let { (it - start) / 1_000_000 },
                        totalMillis = (System.nanoTime() - start) / 1_000_000,
                        chunkCount = chunks,
                        // Version 0.20 meldet keinen Abbruchgrund; "max_tokens" ist erst ab neueren Versionen sichtbar.
                        finishReason = when {
                            loopCut != null -> "repetition"
                            cancelled -> "cancelled"
                            else -> null
                        },
                        engineRecreated = prepared.engineRecreated,
                        conversationReused = prepared.reused,
                    ),
                ),
            )
        } catch (c: CancellationException) {
            runCatching { conversation.cancelProcess() }
            throw c
        } catch (t: Throwable) {
            val elapsed = (System.nanoTime() - start) / 1_000_000
            val ttft = firstTokenNanos?.let { (it - start) / 1_000_000 }
            val cut = loopCut
            when {
                // cancelProcess() nach erkannter Schleife beendet den Stream ggf. mit Fehler: kein echter Fehler.
                cut != null -> {
                    emit(GenerationEvent.Truncate(cut))
                    emit(GenerationEvent.Done(GenerationStats(ttft, elapsed, chunks, "repetition", prepared.engineRecreated, prepared.reused)))
                }
                running.containsKey(request.requestId) ->
                    emit(GenerationEvent.Error(EngineError.GenerationFailed(t.message ?: t.javaClass.simpleName)))
                else -> emit(GenerationEvent.Done(GenerationStats(ttft, elapsed, chunks, "cancelled", prepared.engineRecreated, prepared.reused)))
            }
        } finally {
            running.remove(request.requestId)
            // Conversation Integrity P5 (Befund K5): nur das eigene Gespräch anfassen. Hat inzwischen eine andere Anfrage
            // (Messlauf, Tagebuch) ein neues Gespräch angelegt, darf dieser Verlauf nicht an deren Gespräch landen.
            val own = active?.takeIf { it.conversation === conversation }
            if (completedCleanly) {
                // Gespräch offen lassen: Die nächste Anfrage mit genau diesem Verlauf setzt es fort.
                own?.transcript = request.history + ChatMessage(ChatRole.USER, request.userMessage) +
                    ChatMessage(ChatRole.VERA, answer.toString())
            } else if (own != null) {
                // Abgebrochene oder gekürzte Antworten weichen vom Zustand im Modell ab: Gespräch verwerfen.
                closeActiveConversation()
            }
            if (_state.value is EngineState.Generating) _state.value = ready
        }
    }.flowOn(dispatcher)

    private class ActiveConversation(
        val conversation: Conversation,
        val systemPrompt: String,
        val sampling: SamplingParams,
        @Volatile var transcript: List<ChatMessage>?,
    )

    /** Nachricht an das Modell: Zugkontext als Hintergrund vor deiner Nachricht (gleiches Format wie llama.cpp). */
    internal fun userText(request: GenerationRequest): String =
        request.turnContext?.takeIf { it.isNotBlank() }?.let { "(Hintergrund für deine Antwort, nicht wiederholen:\n$it)\n\n${request.userMessage}" }
            ?: request.userMessage

    private class Prepared(val conversation: Conversation, val reused: Boolean, val engineRecreated: Boolean)

    @Volatile private var active: ActiveConversation? = null
    @Volatile private var lrtConfig: LrtEngineConfig? = null
    @Volatile private var conversationsOnEngine = 0
    @Volatile private var freshEnginePerConversation = false
    @Volatile private var modelLabel: String? = null

    /**
     * Setzt das laufende Gespräch fort, wenn Systemprompt, Sampler und Verlauf exakt passen; sonst neues Gespräch.
     *
     * Hybride Modelle mit rekurrentem Zustand (Qwen3.5) setzen diesen Zustand beim neuen Gespräch auf derselben
     * Engine nicht sicher zurück (Hinweis der litert-community-Modellkarte: „Create a new Engine per conversation").
     * Für sie wird die Engine vor jedem weiteren neuen Gespräch neu erstellt.
     */
    private fun prepareConversation(request: GenerationRequest): Prepared {
        val current = active
        // Chatverlauf 2.0 (ADR-048, Messung N12 auf build-393): Der Zugkontext ändert sich fast jeden Zug. Im Systemprompt
        // verhinderte er die Fortsetzung (1 von 12 statt 11 von 12, erstes Wort nach 2,5 s statt 0,3 s). Er steht jetzt wie
        // bei llama.cpp vor deiner Nachricht ([userText]); der Systemprompt bleibt stabil.
        val system = request.systemPrompt
        if (current != null && current.conversation.isAlive && current.systemPrompt == system &&
            current.sampling == request.sampling && current.transcript == request.history
        ) {
            return Prepared(current.conversation, reused = true, engineRecreated = false)
        }
        closeActiveConversation()
        var recreated = false
        val config = lrtConfig
        if (config != null && conversationsOnEngine > 0 && freshEnginePerConversation) {
            engine?.let { runCatching { it.close() } }
            engine = null
            val e = Engine(config)
            e.initialize()
            engine = e
            conversationsOnEngine = 0
            recreated = true
        }
        val e = engine ?: error("Kein Modell geladen")
        val conversation = e.createConversation(
            ConversationConfig(
                systemInstruction = Contents.of(system),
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
        conversationsOnEngine++
        active = ActiveConversation(conversation, system, request.sampling, transcript = null)
        return Prepared(conversation, reused = false, engineRecreated = recreated)
    }

    private fun closeActiveConversation() {
        active?.let { runCatching { it.conversation.close() } }
        active = null
    }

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
        closeActiveConversation()
        conversationsOnEngine = 0
        lrtConfig = null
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
        /** Modelle mit rekurrentem Zustand (Gated DeltaNet), die pro neuem Gespräch eine frische Engine brauchen. */
        fun needsFreshEngine(modelPath: String): Boolean =
            File(modelPath).name.lowercase().let { it.contains("qwen3.5") || it.contains("qwen3_5") || it.contains("qwen3-5") }

        /** Muss zu `litertlm` in gradle/libs.versions.toml passen. */
        const val RUNTIME_VERSION = "0.20.0"
    }
}
