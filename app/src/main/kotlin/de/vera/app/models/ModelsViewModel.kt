package de.vera.app.models

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.vera.ai.engine.Backend
import de.vera.ai.engine.EngineConfig
import de.vera.ai.engine.EngineState
import de.vera.ai.engine.LoadResult
import de.vera.app.AppContainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch

data class ModelsUiState(
    val importing: Boolean = false,
    val importProgress: Float = 0f,
    val message: String? = null,
    val loadingId: String? = null,
    val loadedId: String? = null,
    val lastLoad: String? = null,
    val backend: Backend = Backend.GPU,
    /** Freigabe Patrick 2026-12-08 (Benchmark): Gemma 4 E4B, GPU, MTP, Kontext 8192. */
    val contextTokens: Int = 8192,
    /** Multi-Token-Prediction (Vorausraten) beim nächsten Laden anfordern. */
    val speculative: Boolean = true,  // Gerätemessung 2026-12-08: Gemma 4 E4B GPU +20–40 % Tempo, gleiche Qualität
)

class ModelsViewModel(private val container: AppContainer) : ViewModel() {
    val models = container.modelRegistry.models
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val engineState: StateFlow<EngineState> = container.useLlama
        .flatMapLatest { if (it) container.llamaEngine.state else container.liteRtEngine.state }
        .stateIn(viewModelScope, SharingStarted.Eagerly, container.modelEngine.state.value)
    val useTestEngine = container.useTestEngine

    private val _ui = MutableStateFlow(ModelsUiState())
    val ui: StateFlow<ModelsUiState> = _ui.asStateFlow()

    private var importJob: Job? = null

    /** Merkt sich das zuletzt geladene Modell samt Einstellungen und lädt es beim App-Start automatisch. */
    private val prefs = container.appContext.getSharedPreferences("vera_modell", android.content.Context.MODE_PRIVATE)

    init {
        _ui.update {
            it.copy(
                backend = prefs.getString("backend", null)?.let { b -> Backend.entries.firstOrNull { e -> e.name == b } } ?: it.backend,
                contextTokens = prefs.getInt("context", it.contextTokens),
                speculative = prefs.getBoolean("mtp", it.speculative),
            )
        }
        val lastId = prefs.getString("modelId", null)
        if (lastId != null && container.modelEngine.state.value is EngineState.NotLoaded) {
            models.value.firstOrNull { it.id == lastId }?.let { load(it) }
        }
    }

    fun setBackend(b: Backend) = _ui.update { it.copy(backend = b) }
    fun setContext(tokens: Int) = _ui.update { it.copy(contextTokens = tokens) }
    fun setSpeculative(on: Boolean) = _ui.update { it.copy(speculative = on) }
    fun dismissMessage() = _ui.update { it.copy(message = null) }

    fun setTestEngine(enabled: Boolean) {
        viewModelScope.launch { container.setUseTestEngine(enabled) }
    }

    fun import(uri: Uri, expectedSha: String) {
        if (_ui.value.importing) return
        _ui.update { it.copy(importing = true, importProgress = 0f, message = null) }
        importJob = viewModelScope.launch {
            val result = try {
                container.modelRegistry.import(uri, expectedSha) { p -> _ui.update { it.copy(importProgress = p) } }
            } finally {
                _ui.update { it.copy(importing = false) }
            }
            val msg = when (result) {
                is ModelRegistry.ImportResult.Success -> buildString {
                    append("Importiert: ${result.entry.displayName}\nSHA-256: ${result.entry.sha256}")
                    when (result.entry.verified) {
                        true -> append("\nPrüfsumme bestätigt.")
                        null -> append("\nKeine erwartete Prüfsumme angegeben. Bitte mit der Angabe der Modellquelle vergleichen.")
                        false -> Unit
                    }
                }
                is ModelRegistry.ImportResult.Failure -> result.message
            }
            _ui.update { it.copy(message = msg) }
        }
    }

    fun cancelImport() {
        importJob?.cancel()
        _ui.update { it.copy(importing = false, message = "Import abgebrochen.") }
    }

    fun load(entry: ModelEntry) {
        val gguf = entry.format == ModelEntry.Format.GGUF
        val ui = _ui.value
        _ui.update { it.copy(loadingId = entry.id, message = null) }
        viewModelScope.launch {
            val config = EngineConfig(
                modelPath = container.modelRegistry.fileOf(entry).absolutePath,
                backend = ui.backend,
                maxContextTokens = ui.contextTokens,
                cacheDir = container.cacheDir,
                nativeLibraryDir = container.nativeLibraryDir,
                modelName = entry.displayName,
                speculativeDecoding = ui.speculative,
            )
            val before = container.resourceMonitor.snapshot()
            val engine = container.engineForFormat(gguf)
            val result = engine.load(if (gguf) config.copy(backend = Backend.CPU, speculativeDecoding = false) else config)
            val after = container.resourceMonitor.snapshot()
            if (result is LoadResult.Success) {
                prefs.edit().putString("modelId", entry.id).putString("backend", ui.backend.name)
                    .putInt("context", ui.contextTokens).putBoolean("mtp", ui.speculative).apply()
                container.lastLoadConfig = config
                container.loadsSinceProcessStart++
                container.lastLoadInfo = mapOf(
                    "load_ms" to result.loadMillis.toString(),
                    "runtime" to engine.info.runtimeName + " " + engine.info.runtimeVersion,
                    "llama_cpu_variant" to (if (gguf) container.llamaEngine.cpuVariant ?: "?" else "-"),
                    "backend_requested" to (if (gguf) "CPU" else ui.backend.name),
                    "backend_used" to result.backend.name,
                    "context_tokens" to ui.contextTokens.toString(),
                    "mtp_requested" to ui.speculative.toString(),
                    "mtp_active" to result.speculativeDecoding.toString(),
                    "first_load_since_process_start" to (container.loadsSinceProcessStart == 1).toString(),
                    "avail_mem_mb_before_load" to before.availMemMb.toString(),
                    "avail_mem_mb_after_load" to after.availMemMb.toString(),
                    "app_pss_mb_before_load" to before.appPssMb.toString(),
                    "app_pss_mb_after_load" to after.appPssMb.toString(),
                )
            }
            _ui.update {
                when (result) {
                    is LoadResult.Success -> it.copy(
                        loadingId = null,
                        loadedId = entry.id,
                        lastLoad = "Geladen in ${result.loadMillis} ms mit ${result.backend}" +
                            (if (gguf) " über llama.cpp (${container.llamaEngine.cpuVariant ?: "?"})" else "") +
                            (if (!gguf && result.backend != ui.backend) " (Ausweichpfad, ${ui.backend} nicht verfügbar)" else "") +
                            when {
                                result.speculativeDecoding -> " · Vorausraten (MTP) aktiv"
                                ui.speculative -> " · MTP vom Modell nicht unterstützt, ohne geladen"
                                else -> ""
                            },
                    )
                    is LoadResult.Failure -> it.copy(loadingId = null, loadedId = null, message = "Laden fehlgeschlagen: ${result.error.message}")
                }
            }
        }
    }

    fun unload() {
        prefs.edit().remove("modelId").apply()
        viewModelScope.launch {
            container.modelEngine.unload()
            _ui.update { it.copy(loadedId = null, lastLoad = null) }
        }
    }

    fun delete(entry: ModelEntry) {
        if (prefs.getString("modelId", null) == entry.id) prefs.edit().remove("modelId").apply()
        viewModelScope.launch {
            if (_ui.value.loadedId == entry.id) {
                container.modelEngine.unload()
                _ui.update { it.copy(loadedId = null, lastLoad = null) }
            }
            container.modelRegistry.delete(entry)
        }
    }
}
