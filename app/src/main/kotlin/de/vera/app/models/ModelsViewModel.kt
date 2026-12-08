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
import kotlinx.coroutines.launch

data class ModelsUiState(
    val importing: Boolean = false,
    val importProgress: Float = 0f,
    val message: String? = null,
    val loadingId: String? = null,
    val loadedId: String? = null,
    val lastLoad: String? = null,
    val backend: Backend = Backend.GPU,
    val contextTokens: Int = 4096,
)

class ModelsViewModel(private val container: AppContainer) : ViewModel() {
    val models = container.modelRegistry.models
    val engineState: StateFlow<EngineState> = container.liteRtEngine.state
    val useTestEngine = container.useTestEngine

    private val _ui = MutableStateFlow(ModelsUiState())
    val ui: StateFlow<ModelsUiState> = _ui.asStateFlow()

    private var importJob: Job? = null

    fun setBackend(b: Backend) = _ui.update { it.copy(backend = b) }
    fun setContext(tokens: Int) = _ui.update { it.copy(contextTokens = tokens) }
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
        if (entry.format != ModelEntry.Format.LITERTLM) {
            _ui.update { it.copy(message = "GGUF-Modelle laufen erst mit der llama.cpp-Laufzeit (in Arbeit).") }
            return
        }
        val ui = _ui.value
        _ui.update { it.copy(loadingId = entry.id, message = null) }
        viewModelScope.launch {
            val result = container.liteRtEngine.load(
                EngineConfig(
                    modelPath = container.modelRegistry.fileOf(entry).absolutePath,
                    backend = ui.backend,
                    maxContextTokens = ui.contextTokens,
                    cacheDir = container.cacheDir,
                    nativeLibraryDir = container.nativeLibraryDir,
                ),
            )
            _ui.update {
                when (result) {
                    is LoadResult.Success -> it.copy(
                        loadingId = null,
                        loadedId = entry.id,
                        lastLoad = "Geladen in ${result.loadMillis} ms mit ${result.backend}" +
                            if (result.backend != ui.backend) " (Ausweichpfad, ${ui.backend} nicht verfügbar)" else "",
                    )
                    is LoadResult.Failure -> it.copy(loadingId = null, loadedId = null, message = "Laden fehlgeschlagen: ${result.error.message}")
                }
            }
        }
    }

    fun unload() {
        viewModelScope.launch {
            container.liteRtEngine.unload()
            _ui.update { it.copy(loadedId = null, lastLoad = null) }
        }
    }

    fun delete(entry: ModelEntry) {
        viewModelScope.launch {
            if (_ui.value.loadedId == entry.id) {
                container.liteRtEngine.unload()
                _ui.update { it.copy(loadedId = null, lastLoad = null) }
            }
            container.modelRegistry.delete(entry)
        }
    }
}
