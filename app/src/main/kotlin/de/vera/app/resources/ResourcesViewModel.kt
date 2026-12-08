package de.vera.app.resources

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.vera.ai.engine.EngineState
import de.vera.app.AppContainer
import de.vera.app.bench.Exporter
import de.vera.bench.BenchmarkRunner
import de.vera.bench.DialogueRunner
import de.vera.bench.DialogueScenario
import de.vera.bench.RunContext
import de.vera.bench.TurnRunner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class ResourcesUiState(
    val snapshot: ResourceSnapshot? = null,
    val running: String? = null,
    val progress: String? = null,
    val lastReport: File? = null,
    val message: String? = null,
)

class ResourcesViewModel(private val container: AppContainer) : ViewModel() {
    private val _ui = MutableStateFlow(ResourcesUiState())
    val ui: StateFlow<ResourcesUiState> = _ui.asStateFlow()

    private var runJob: Job? = null

    init {
        viewModelScope.launch(Dispatchers.Default) {
            while (isActive) {
                val snap = container.resourceMonitor.snapshot()
                _ui.update { it.copy(snapshot = snap) }
                delay(2000)
            }
        }
    }

    private fun engineReady() = container.activeEngine.state.value is EngineState.Ready

    private fun runContext(): RunContext {
        val engine = container.activeEngine
        val state = engine.state.value
        val modelPath = (state as? EngineState.Ready)?.modelPath
        val entry = container.modelRegistry.models.value.firstOrNull { container.modelRegistry.fileOf(it).absolutePath == modelPath }
        return RunContext(
            device = Exporter.deviceInfo(),
            app = Exporter.appInfo(),
            model = buildMap {
                put("name", entry?.displayName ?: if (container.useTestEngine.value) "Test-Engine" else "unbekannt")
                entry?.let { put("sha256", it.sha256); put("size_bytes", it.sizeBytes.toString()); put("format", it.format.name) }
            },
            engine = buildMap {
                put("runtime", engine.info.runtimeName)
                put("runtime_version", engine.info.runtimeVersion)
                (state as? EngineState.Ready)?.let { put("backend", it.backend.name) }
            },
        )
    }

    fun runBenchmark(context: Context) = launchRun("Benchmark") {
        val started = Exporter.nowIso()
        val runner = BenchmarkRunner(TurnRunner(container.activeEngine, container.promptBuilder, probe = container.resourceMonitor.probe))
        val results = runner.run { p -> _ui.update { it.copy(progress = "${p.done}/${p.total} ${p.currentId ?: ""}") } }
        val json = BenchmarkRunner.report(runContext(), results, started).toString()
        withContext(Dispatchers.IO) { Exporter.write(context, "vera-benchmark", json) }
    }

    fun runDialogueTests(context: Context) = launchRun("Dialogtests") {
        val started = Exporter.nowIso()
        val scenarios = withContext(Dispatchers.IO) {
            val assets = context.assets
            assets.list("scenarios").orEmpty().filter { it.endsWith(".yaml") }.sorted()
                .map { name -> DialogueScenario.parse(assets.open("scenarios/$name").bufferedReader().readText()) }
        }
        val runner = DialogueRunner(TurnRunner(container.activeEngine, container.promptBuilder, probe = container.resourceMonitor.probe))
        val runs = scenarios.map { s -> s to runner.run(s) { p -> _ui.update { it.copy(progress = p) } } }
        val json = DialogueRunner.report(runContext(), runs, started).toString()
        withContext(Dispatchers.IO) { Exporter.write(context, "vera-dialog", json) }
    }

    private fun launchRun(name: String, block: suspend () -> File) {
        if (_ui.value.running != null) return
        if (!engineReady()) {
            _ui.update { it.copy(message = "Bitte zuerst unter „Modelle“ ein Modell laden oder die Test-Engine einschalten.") }
            return
        }
        _ui.update { it.copy(running = name, progress = null, message = null) }
        runJob = viewModelScope.launch {
            try {
                val file = block()
                _ui.update { it.copy(lastReport = file, message = "$name fertig: ${file.name}") }
            } catch (c: kotlinx.coroutines.CancellationException) {
                _ui.update { it.copy(message = "$name abgebrochen.") }
                throw c
            } catch (t: Throwable) {
                _ui.update { it.copy(message = "$name fehlgeschlagen: ${t.message ?: t.javaClass.simpleName}") }
            } finally {
                _ui.update { it.copy(running = null, progress = null) }
            }
        }
    }

    fun cancelRun() {
        runJob?.cancel()
    }

    fun share(context: Context) {
        _ui.value.lastReport?.let { Exporter.share(context, it) }
    }
}
