package de.vera.ai.engine.llamacpp

/** JNI-Brücke (src/main/cpp/vera_llama.cpp). Alle Texte als UTF-8-Bytes, damit Emojis heil bleiben. */
internal object LlamaNative {
    init {
        System.loadLibrary("vera_llama")
    }

    interface Callback {
        fun onBytes(bytes: ByteArray)
        fun onPromptDone(promptTokens: Int, reusedTokens: Int)
    }

    external fun init(): String
    external fun load(path: String, nCtx: Int, nThreads: Int): Long
    external fun free(handle: Long)
    external fun contextSize(handle: Long): Int
    external fun applyTemplate(handle: Long, roles: Array<ByteArray>, contents: Array<ByteArray>): ByteArray?
    external fun chatTemplate(handle: Long): ByteArray?
    external fun cancel(handle: Long)
    external fun generate(
        handle: Long, prompt: ByteArray, temperature: Float, topP: Float, topK: Int, seed: Int,
        repeatPenalty: Float, presencePenalty: Float, penaltyLastN: Int, maxTokens: Int, callback: Callback,
    ): String
}
