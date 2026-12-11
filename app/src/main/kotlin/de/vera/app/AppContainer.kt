package de.vera.app

import android.content.Context
import de.vera.ai.engine.LlmEngine
import de.vera.ai.engine.fake.FakeLlmEngine
import de.vera.ai.engine.litertlm.LiteRtLmEngine
import de.vera.ai.prompt.PromptBuilder
import de.vera.app.data.Characters
import de.vera.app.data.VeraDatabase
import de.vera.app.models.ModelRegistry
import de.vera.app.resources.ResourceMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Manuelle Abhängigkeitsverwaltung (ADR: kein DI-Framework in Phase 2).
 * Lebt so lange wie der Prozess; Engines bleiben über Bildschirmwechsel geladen.
 */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val modelRegistry = ModelRegistry(appContext)
    /** Verschlüsselte Datenbank (Charaktere, Verläufe, Gedächtnis), wird beim ersten Zugriff geöffnet. */
    val database = VeraDatabase(appContext)
    /** Bildimport 2.0: ein gemeinsamer Lese- und Prüfweg für alle Charakterbilder. */
    val imageImporter = de.vera.app.data.ImageImporter(appContext)
    val characters = Characters(appContext, database, imageImporter)
    /** Navigation 2.0: Favoriten, Anheften, Archiv, gesehen (docs/NAVIGATION_2_PHASE_A_B.md). */
    val navPrefs = de.vera.app.data.NavPrefs(appContext)
    val userSelf = de.vera.app.data.UserSelf(appContext)
    val gallery = de.vera.app.data.Gallery(appContext, imageImporter)
    val directory by lazy { de.vera.app.data.Directory(characters, database, navPrefs, appScope) }
    val intimacy = de.vera.app.data.IntimacyPrefs(appContext)
    val adultLock = de.vera.app.data.AdultLock(appContext)
    /** Zählt hoch, wenn 18+-Einstellungen einer Figur gespeichert werden; der Chat lädt sie dann neu (ADR-040). */
    val adultRevision = kotlinx.coroutines.flow.MutableStateFlow(0)
    val privacyGuard = de.vera.app.data.PrivacyGuard(appContext)
    val proactive = de.vera.app.notify.Proactive(appContext)
    val resourceMonitor = ResourceMonitor(appContext)
    /**
     * Zustand und Job der Messläufe leben im Prozess, nicht im ViewModel: So läuft ein Messlauf weiter, auch wenn
     * Android die Activity beim Minimieren schließt (MeasureService hält den Prozess wach).
     */
    val measureUi = MutableStateFlow(de.vera.app.resources.ResourcesUiState())
    @Volatile var measureJob: kotlinx.coroutines.Job? = null
    /** Sprachausgabe (Piper über sherpa-onnx) und Spracheingabe (Whisper), beide offline (ADR-032). */
    val voice by lazy { de.vera.app.voice.VoiceManager(appContext) }
    val speechInput by lazy { de.vera.app.voice.SpeechInput(appContext) }
    val promptBuilder = PromptBuilder()

    val liteRtEngine = LiteRtLmEngine()

    /** Test-Engine ohne Modell: prüft Oberfläche und Streaming auf dem Gerät, bevor ein Modell da ist. */
    val fakeEngine = FakeLlmEngine(
        script = { "*nickt* Ich bin die Test-Engine ohne Sprachmodell. Du hast geschrieben: „${it.userMessage}“" },
        chunkSize = 3,
        delayPerChunkMillis = 25,
    )

    private val _useTestEngine = MutableStateFlow(false)
    val useTestEngine: StateFlow<Boolean> = _useTestEngine.asStateFlow()

    /** Zweite Laufzeit für GGUF-Modelle (Vorschlag 7, ADR-034). */
    val llamaEngine = de.vera.ai.engine.llamacpp.LlamaCppEngine()

    private val _useLlama = MutableStateFlow(false)
    /** true, wenn das zuletzt geladene Modell ein GGUF ist (llama.cpp), sonst LiteRT-LM. */
    val useLlama: StateFlow<Boolean> = _useLlama.asStateFlow()

    /** Die Laufzeit, die zum Modellformat passt. Lädt man in die andere, wird die bisherige entladen (Speicher). */
    suspend fun engineForFormat(gguf: Boolean): LlmEngine {
        val other: LlmEngine = if (gguf) liteRtEngine else llamaEngine
        if (other.state.value !is de.vera.ai.engine.EngineState.NotLoaded) other.unload()
        _useLlama.value = gguf
        return if (gguf) llamaEngine else liteRtEngine
    }

    val modelEngine: LlmEngine get() = if (_useLlama.value) llamaEngine else liteRtEngine

    val activeEngine: LlmEngine get() = if (_useTestEngine.value) fakeEngine else modelEngine

    suspend fun setUseTestEngine(enabled: Boolean) {
        if (enabled) fakeEngine.load(de.vera.ai.engine.EngineConfig(modelPath = "test")) else fakeEngine.unload()
        _useTestEngine.value = enabled
    }

    private val chatUiPrefs by lazy { appContext.getSharedPreferences("vera_chat_ui", Context.MODE_PRIVATE) }
    private val _chatDiagnostics by lazy { MutableStateFlow(chatUiPrefs.getBoolean("diagnose", false)) }
    /** Messenger-Chatgefühl M2 (ADR-056): Diagnosezeile (ms, „neu eingelesen“) unter ihren Antworten zeigen. Standard aus, Schalter im Messen-Tab. */
    val chatDiagnostics: StateFlow<Boolean> by lazy { _chatDiagnostics.asStateFlow() }

    fun setChatDiagnostics(on: Boolean) {
        chatUiPrefs.edit().putBoolean("diagnose", on).apply()
        _chatDiagnostics.value = on
    }

    /** Zuletzt erfolgreich verwendete Ladekonfiguration (für Neuladen mit anderer Kontextgröße, Test G). */
    @Volatile var lastLoadConfig: de.vera.ai.engine.EngineConfig? = null

    /** Kürzungsdiagnose (Szenario 1.0 Paket 6): Teile des letzten Chat-Prompts, Anzeige im Messen-Tab. Nur Zahlen. */
    data class PromptParts(val parts: Map<String, Int>, val dropped: Int, val window: Int)
    val lastPromptParts = kotlinx.coroutines.flow.MutableStateFlow<PromptParts?>(null)
    /** Chatverlauf 2.0 (ADR-048, A1): (fortgesetzt, alle) Antworten seit App-Start. Fortgesetzt = Verlauf nicht neu eingelesen. */
    val engineReuse = kotlinx.coroutines.flow.MutableStateFlow(0 to 0)
    /** Conversation Integrity P6: letzte 50 Chat-Züge ohne Texte (nur IDs, Zahlen, Prüfsummen), Export im Messen-Tab. */
    val turnDiagnostics = de.vera.conversation.TurnDiagnostics()

    /** Messwerte des letzten Ladevorgangs (Kaltstart, RAM vor/nach), gehen in jeden Bericht. */
    @Volatile var lastLoadInfo: Map<String, String> = emptyMap()

    /** Anzahl Ladevorgänge seit Prozessstart; der erste gilt als Kaltstart. */
    @Volatile var loadsSinceProcessStart: Int = 0

    val processStartMillis: Long = android.os.SystemClock.elapsedRealtime()

    val cacheDir: String = appContext.cacheDir.absolutePath
    val nativeLibraryDir: String = appContext.applicationInfo.nativeLibraryDir
}
