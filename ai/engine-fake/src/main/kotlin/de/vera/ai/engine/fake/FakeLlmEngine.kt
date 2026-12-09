package de.vera.ai.engine.fake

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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion

/**
 * Deterministische Test-Engine **ohne KI**. Nur für Unit-/UI-Tests und Entwicklung.
 * In der App wird sie ausschließlich in Debug-Builds und klar als „Test-Engine" gekennzeichnet angeboten.
 */
class FakeLlmEngine(
    private val script: (GenerationRequest) -> String = { "Test-Engine: Du hast „${it.userMessage}“ geschrieben." },
    private val chunkSize: Int = 4,
    private val delayPerChunkMillis: Long = 0,
) : LlmEngine {

    override val info = EngineInfo(runtimeName = "fake", runtimeVersion = "1")

    private val _state = MutableStateFlow<EngineState>(EngineState.NotLoaded)
    override val state: StateFlow<EngineState> = _state.asStateFlow()

    private val cancelled = mutableSetOf<String>()

    override suspend fun load(config: EngineConfig): LoadResult {
        _state.value = EngineState.Ready(config.modelPath, Backend.CPU)
        return LoadResult.Success(Backend.CPU, loadMillis = 0)
    }

    override fun generate(request: GenerationRequest): Flow<GenerationEvent> = flow {
        val ready = _state.value
        if (ready !is EngineState.Ready) {
            emit(GenerationEvent.Error(EngineError.NotLoaded))
            return@flow
        }
        _state.value = EngineState.Generating(request.requestId)
        val start = System.nanoTime()
        var first: Long? = null
        var chunks = 0
        for (piece in script(request).chunked(chunkSize)) {
            if (request.requestId in cancelled) break
            if (delayPerChunkMillis > 0) delay(delayPerChunkMillis)
            if (first == null) first = (System.nanoTime() - start) / 1_000_000
            chunks++
            emit(GenerationEvent.Token(piece))
        }
        val finish = if (request.requestId in cancelled) "cancelled" else "stop"
        emit(GenerationEvent.Done(GenerationStats(first, (System.nanoTime() - start) / 1_000_000, chunks, finish)))
    }.onCompletion {
        cancelled.remove(request.requestId)
        val s = _state.value
        if (s is EngineState.Generating) _state.value = EngineState.Ready("fake", Backend.CPU)
    }

    override suspend fun cancel(requestId: String) {
        cancelled += requestId
    }

    override suspend fun unload() {
        _state.value = EngineState.NotLoaded
    }
}
