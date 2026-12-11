package de.vera.ai.engine

import kotlin.test.Test
import kotlin.test.assertEquals

/** Mara-Fall 2026-12-10: Gemma ohne Wiederholungsstrafen, Qwen unverändert. */
class SamplingForModelTest {
    private val d = SamplingParams.CHAT_DEFAULT.copy(seed = 5)

    @Test fun gemmaWithoutPenalties() {
        val g = d.forModel("gemma-4-E4B-it.litertlm")
        assertEquals(1.0, g.repetitionPenalty); assertEquals(0.0, g.presencePenalty); assertEquals(0, g.noRepeatNgramSize)
        assertEquals(0.55, g.temperature, 1e-9, "Gemma würfelt weniger (Karte 2026-12-11)")
        assertEquals(d.copy(repetitionPenalty = 1.0, presencePenalty = 0.0, noRepeatNgramSize = 0, temperature = g.temperature), g, "Seed, topK, topP bleiben")
        assertEquals(0.3, d.copy(temperature = 0.4).forModel("gemma").temperature, 1e-9, "nie unter 0,3")
    }

    @Test fun otherModelsKeepPenalties() {
        assertEquals(d, d.forModel("Qwen3.5-4B.litertlm"))
        assertEquals(d, d.forModel(null))
    }
}
