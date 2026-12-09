package de.vera.ai.engine.fake

import de.vera.ai.engine.EngineConfig
import de.vera.ai.engine.EngineError
import de.vera.ai.engine.EngineState
import de.vera.ai.engine.GenerationEvent
import de.vera.ai.engine.GenerationRequest
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class FakeLlmEngineTest {

    private fun request(id: String = "r1") =
        GenerationRequest(requestId = id, systemPrompt = "s", history = emptyList(), userMessage = "Hallo")

    @Test
    fun generateWithoutLoadReturnsNotLoaded() = runTest {
        val events = FakeLlmEngine().generate(request()).toList()
        assertEquals(listOf<GenerationEvent>(GenerationEvent.Error(EngineError.NotLoaded)), events)
    }

    @Test
    fun streamsScriptAndFinishes() = runTest {
        val engine = FakeLlmEngine(script = { "abcdefghij" }, chunkSize = 3)
        engine.load(EngineConfig(modelPath = "x"))
        val events = engine.generate(request()).toList()
        val text = events.filterIsInstance<GenerationEvent.Token>().joinToString("") { it.text }
        assertEquals("abcdefghij", text)
        val done = assertIs<GenerationEvent.Done>(events.last())
        assertEquals(4, done.stats.chunkCount)
        assertEquals("stop", done.stats.finishReason)
        assertIs<EngineState.Ready>(engine.state.value)
    }

    @Test
    fun cancelStopsStream() = runTest {
        val engine = FakeLlmEngine(script = { "x".repeat(100) }, chunkSize = 1)
        engine.load(EngineConfig(modelPath = "x"))
        val tokens = mutableListOf<GenerationEvent>()
        engine.generate(request("c")).collect {
            tokens += it
            if (tokens.size == 5) engine.cancel("c")
        }
        val done = assertIs<GenerationEvent.Done>(tokens.last())
        assertEquals("cancelled", done.stats.finishReason)
        assertEquals(5, tokens.count { it is GenerationEvent.Token })
    }
}
