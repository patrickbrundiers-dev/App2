package de.vera.ai.engine

import de.vera.core.model.ChatMessage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Austauschbare Schnittstelle zur lokalen LLM-Runtime (LiteRT-LM, llama.cpp, Fake).
 *
 * Die Engine kennt weder Persönlichkeit noch Gedächtnis: Der fertige Kontext kommt aus `ai:prompt`.
 * Alle Methoden sind main-safe; Implementierungen wechseln selbst auf einen Hintergrund-Dispatcher.
 */
interface LlmEngine {
    val info: EngineInfo
    val state: StateFlow<EngineState>

    /** Lädt das Modell. Kann mehrere Sekunden dauern. */
    suspend fun load(config: EngineConfig): LoadResult

    /**
     * Startet eine Generierung. Der Flow endet nach [GenerationEvent.Done] oder [GenerationEvent.Error].
     * Abbrechen des Collectors bricht die Generierung ab.
     */
    fun generate(request: GenerationRequest): Flow<GenerationEvent>

    /** Bricht eine laufende Generierung ab (z. B. „Stopp"-Befehl). */
    suspend fun cancel(requestId: String)

    suspend fun unload()
}

data class EngineInfo(val runtimeName: String, val runtimeVersion: String)

enum class Backend { CPU, GPU, NPU }

data class EngineConfig(
    val modelPath: String,
    val backend: Backend = Backend.GPU,
    /** Gesamtes Kontextfenster in Token (Prompt + Antwort); `null` = Standard des Modells. */
    val maxContextTokens: Int? = null,
    /** Beschreibbares Verzeichnis für Runtime-Caches (beschleunigt erneutes Laden). */
    val cacheDir: String? = null,
    /** Verzeichnis mit nativen Bibliotheken (nur für NPU nötig). */
    val nativeLibraryDir: String? = null,
    /** Ursprünglicher Dateiname des Modells (die App speichert Modelle unter einer ID); für modellspezifisches Verhalten. */
    val modelName: String? = null,
    /**
     * Multi-Token-Prediction (spekulatives Dekodieren) anfordern, wenn das Modell einen Entwurfskopf mitbringt.
     * Laut Google für Gemma 4 auf der GPU empfohlen. Schlägt das Laden damit fehl, lädt die Engine ohne.
     */
    val speculativeDecoding: Boolean = false,
)

sealed interface EngineState {
    data object NotLoaded : EngineState
    data class Loading(val modelPath: String) : EngineState
    data class Ready(val modelPath: String, val backend: Backend) : EngineState
    data class Generating(val requestId: String) : EngineState
    data class Failed(val error: EngineError) : EngineState
}

sealed interface LoadResult {
    data class Success(val backend: Backend, val loadMillis: Long, val speculativeDecoding: Boolean = false) : LoadResult
    data class Failure(val error: EngineError) : LoadResult
}

data class SamplingParams(
    val temperature: Double = 0.7,
    val topP: Double = 0.8,
    val topK: Int = 20,
    val seed: Int = 0,
    /**
     * Strafe für bereits erzeugte Token (OpenAI-Stil, subtraktiv). Qwen empfiehlt 0–2 gegen Endlosschleifen,
     * besonders bei quantisierten Modellen. 0 = aus.
     */
    val presencePenalty: Double = 0.0,
    /** Multiplikative Wiederholungsstrafe (HuggingFace-Stil), 1.0 = aus. */
    val repetitionPenalty: Double = 1.0,
    /** Verbietet, dass sich eine Folge dieser Token-Länge wiederholt. 0 = aus. */
    val noRepeatNgramSize: Int = 0,
    /** Betrachtete Fenstergröße in Token für die Strafen oben. */
    val penaltyWindow: Int = 512,
) {
    init {
        require(temperature >= 0.0) { "temperature muss >= 0 sein" }
        require(topP in 0.0..1.0) { "topP muss zwischen 0 und 1 liegen" }
        require(topK > 0) { "topK muss > 0 sein" }
        require(repetitionPenalty >= 1.0) { "repetitionPenalty muss >= 1 sein" }
        require(noRepeatNgramSize >= 0 && penaltyWindow >= 0)
    }

    /**
     * Strafen passend zum Modell (Patrick 2026-12-10, Karte nach dem Mara-Fall): Bei Gemma verbogen die Strafen schon benutzte
     * Wörter („Kuscheln“ → „Kuschelnen“, „verspreche“ → „verspricherere“). Gemma bekommt sie nicht mehr; Schleifen fangen
     * [RepetitionDetector] und die Doppelt-Prüfung im Chat ab. Qwen (Schleifen-Befund 2026-12-08) behält sie.
     */
    fun forModel(modelName: String?): SamplingParams =
        if (isGemma(modelName)) copy(
            presencePenalty = 0.0, repetitionPenalty = 1.0, noRepeatNgramSize = 0,
            // Patrick 2026-12-11 (Karte): weniger Zufall für saubereres Deutsch („’nen guten Nacht“, „er schlaft“).
            // Standard 0,7 → 0,55; Figuren-Einstellung „ruhig“/„kreativ“ verschiebt weiter wie bisher.
            temperature = (temperature - GEMMA_TEMPERATURE_DROP).coerceAtLeast(0.3),
        ) else this

    companion object {
        const val GEMMA_TEMPERATURE_DROP = 0.15

        fun isGemma(modelName: String?): Boolean = modelName?.lowercase()?.contains("gemma") == true

        /** Empfehlung der Qwen3-4B-Instruct-2507 Model Card. */
        val QWEN3_INSTRUCT = SamplingParams(temperature = 0.7, topP = 0.8, topK = 20)

        /**
         * Standard für den Chat: Qwen-Empfehlung plus Schutz gegen Schleifen (Befund 2026-12-08:
         * „gerade gerade gerade …“ mit Qwen3.5-4B auf dem OPPO). Presence-Strafe nach dem ersten Gerätelauf
         * von 1.0 auf 0.3 gesenkt: Sie bestraft auch häufige deutsche Wörter (der, und, ich) und begünstigt
         * ausgefallene Wortwahl. Schleifen fangen 8-Gramm-Sperre und RepetitionDetector ab.
         */
        val CHAT_DEFAULT = QWEN3_INSTRUCT.copy(presencePenalty = 0.3, repetitionPenalty = 1.05, noRepeatNgramSize = 8)
    }
}

data class GenerationRequest(
    val requestId: String,
    val systemPrompt: String,
    /** Bisheriger Verlauf, bereits auf das Token-Budget gekürzt (ohne die neue Nutzernachricht). */
    val history: List<ChatMessage>,
    val userMessage: String,
    val sampling: SamplingParams = SamplingParams.CHAT_DEFAULT,
    val maxNewTokens: Int? = null,
    /**
     * Hintergrund nur für diese Antwort (Erinnerungen und Tagebuch, die zur Nachricht passen). Er wechselt von Nachricht
     * zu Nachricht und steht deshalb nicht im [systemPrompt], damit Laufzeiten mit Präfix-Cache den Anfang behalten
     * können. Jede Laufzeit entscheidet, wo er im Prompt landet.
     */
    val turnContext: String? = null,
)

sealed interface GenerationEvent {
    /** Neuer Textabschnitt (ein oder mehrere Token). */
    data class Token(val text: String) : GenerationEvent

    data class Done(val stats: GenerationStats) : GenerationEvent

    data class Error(val error: EngineError) : GenerationEvent

    /**
     * Die Engine hat eine Endlosschleife erkannt und abgebrochen: Die bisher gestreamte Antwort ist auf
     * [keepChars] Zeichen zu kürzen. Danach folgt [Done] mit `finishReason = "repetition"`.
     */
    data class Truncate(val keepChars: Int) : GenerationEvent
}

data class GenerationStats(
    val timeToFirstTokenMillis: Long?,
    val totalMillis: Long,
    /** Anzahl Stream-Abschnitte; entspricht nicht zwingend der Token-Zahl. */
    val chunkCount: Int,
    val finishReason: String?,
    /** Die Engine wurde vor dieser Antwort neu erstellt (frischer Zustand für ein neues Gespräch). */
    val engineRecreated: Boolean = false,
    /** Ein bestehendes Gespräch wurde fortgesetzt (kein erneutes Einlesen des Verlaufs). */
    val conversationReused: Boolean = false,
)

sealed interface EngineError {
    val message: String

    data class ModelNotFound(override val message: String) : EngineError
    data class BackendUnavailable(val backend: Backend, override val message: String) : EngineError
    data class LoadFailed(override val message: String) : EngineError
    data class GenerationFailed(override val message: String) : EngineError
    data class ContextOverflow(override val message: String) : EngineError
    data object NotLoaded : EngineError {
        override val message = "Kein Modell geladen"
    }
}
