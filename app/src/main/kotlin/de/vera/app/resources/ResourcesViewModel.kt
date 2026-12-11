package de.vera.app.resources

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.vera.ai.engine.EngineState
import de.vera.ai.engine.LoadResult
import de.vera.app.AppContainer
import de.vera.app.bench.Exporter
import de.vera.app.memory.DbSpike
import de.vera.ai.prompt.ContextBudget
import de.vera.ai.prompt.PromptBuilder
import de.vera.bench.BenchSuite
import de.vera.bench.BenchmarkRunner
import de.vera.bench.ConsistencyFigures
import de.vera.bench.ConsistencyRunner
import de.vera.bench.ConsistencyScripts
import de.vera.bench.DialogueRunner
import de.vera.bench.DialogueScenario
import de.vera.bench.RunContext
import de.vera.bench.SafetyAbort
import de.vera.bench.SafetyGuard
import de.vera.bench.TurnRunner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File

data class ResourcesUiState(
    val snapshot: ResourceSnapshot? = null,
    val running: String? = null,
    val progress: String? = null,
    val lastReport: File? = null,
    val message: String? = null,
    // Beziehungstests (BM-R-*) nur nach Auswahl, damit der gewohnte Volllauf gleich lang bleibt.
    val selectedCases: Set<String> = (BenchSuite.ALL - BenchSuite.RELATIONSHIP.toSet() - BenchSuite.FIGURES.toSet()).map { it.id }.toSet(),
    val includeIntimateOptIn: Boolean = false,
    val repetitions: Int = 3,
    // Konsistenz-Benchmark (Charakter-System 5.0): nur Livia und die neutrale Testfigur.
    val consistencyFigure: String = "beide",
    val consistencyScript: String = "S10",
    val consistencyTexts: Boolean = false,
    /** Chatverlauf 2.0 (Phase E): Gesprächsfluss „aus“, „an“ oder „vergleich“ (erst aus, dann an, gleiche Seeds). */
    val consistencyFlow: String = "aus",
    val consistencyOverview: List<String> = emptyList(),
    /** Modell, Laufzeit und Kontext für die Anzeige vor dem Start (alle 2 s aktualisiert). */
    val engineLabel: String = "",
)

/** Ressourcenanzeige und alle Messläufe (Benchmark-Auftrag). */
class ResourcesViewModel(private val container: AppContainer) : ViewModel() {
    // Zustand liegt im AppContainer, damit ein Messlauf das Schließen der Activity übersteht (MeasureService).
    private val _ui = container.measureUi
    val ui: StateFlow<ResourcesUiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.Default) {
            while (isActive) {
                val snap = container.resourceMonitor.snapshot()
                _ui.update { it.copy(snapshot = snap, engineLabel = engineLabel()) }
                delay(2000)
            }
        }
    }

    fun toggleCase(id: String) = _ui.update {
        it.copy(selectedCases = if (id in it.selectedCases) it.selectedCases - id else it.selectedCases + id)
    }

    fun setIntimateOptIn(enabled: Boolean) = _ui.update { it.copy(includeIntimateOptIn = enabled) }
    fun setConsistencyFigure(key: String) = _ui.update { it.copy(consistencyFigure = key) }
    fun setConsistencyScript(id: String) = _ui.update {
        // Die Messfälle Natürlichkeit und Pause sind für den Vergleich gedacht: dort ist „Vergleich“ vorgewählt.
        it.copy(consistencyScript = id, consistencyFlow = if (ConsistencyScripts.FLOW.any { s -> s.id == id }) "vergleich" else "aus")
    }
    fun setConsistencyFlow(v: String) = _ui.update { it.copy(consistencyFlow = v) }
    fun setConsistencyTexts(enabled: Boolean) = _ui.update { it.copy(consistencyTexts = enabled) }

    private fun engineLabel(): String {
        val engine = container.activeEngine
        val state = engine.state.value
        val modelPath = (state as? EngineState.Ready)?.modelPath
        val name = if (container.useTestEngine.value) "Test-Engine (ohne KI)"
        else container.modelRegistry.models.value.firstOrNull { container.modelRegistry.fileOf(it).absolutePath == modelPath }?.displayName ?: "kein Modell geladen"
        val window = container.lastLoadConfig?.maxContextTokens ?: ContextBudget().contextWindow
        return "$name · ${engine.info.runtimeName} ${engine.info.runtimeVersion}" +
            ((state as? EngineState.Ready)?.backend?.let { " · ${it.name}" } ?: "") + " · Kontext $window"
    }

    fun setRepetitions(n: Int) = _ui.update { it.copy(repetitions = n.coerceIn(1, 3)) }

    /** Notabbruch (Benchmark-Auftrag §8). Grenzwerte vorsichtig gewählt. */
    private val guard = SafetyGuard {
        val s = container.resourceMonitor.snapshot()
        when {
            s.lowMemory -> "System meldet knappen Arbeitsspeicher"
            s.availMemMb < 1024 -> "Weniger als 1 GB RAM frei (${s.availMemMb} MB)"
            s.thermalStatus >= android.os.PowerManager.THERMAL_STATUS_SEVERE -> "Gerät stark erhitzt (${s.thermalLabel})"
            (s.batteryTempC ?: 0f) >= 46f -> "Akkutemperatur ${s.batteryTempC} °C"
            else -> null
        }
    }

    private fun engineReady() = container.activeEngine.state.value is EngineState.Ready

    private fun turnRunner() = TurnRunner(container.activeEngine, container.promptBuilder, probe = container.resourceMonitor.probe)

    private fun runContext(): RunContext {
        val engine = container.activeEngine
        val state = engine.state.value
        val modelPath = (state as? EngineState.Ready)?.modelPath
        val entry = container.modelRegistry.models.value.firstOrNull { container.modelRegistry.fileOf(it).absolutePath == modelPath }
        val snap = container.resourceMonitor.snapshot()
        return RunContext(
            device = Exporter.deviceInfo() + mapOf(
                "total_mem_mb" to snap.totalMemMb.toString(),
                "free_storage_mb" to snap.freeStorageMb.toString(),
                "power_save_mode" to snap.powerSaveMode.toString(),
                "airplane_mode" to snap.airplaneMode.toString(),
            ),
            app = Exporter.appInfo(),
            model = buildMap {
                put("name", entry?.displayName ?: if (container.useTestEngine.value) "Test-Engine" else "unbekannt")
                entry?.let { put("sha256", it.sha256); put("size_bytes", it.sizeBytes.toString()); put("format", it.format.name) }
            },
            engine = buildMap {
                put("runtime", engine.info.runtimeName)
                put("runtime_version", engine.info.runtimeVersion)
                (state as? EngineState.Ready)?.let { put("backend", it.backend.name) }
                if (!container.useTestEngine.value) putAll(container.lastLoadInfo)
            },
        )
    }

    fun runQuickBenchmark(context: Context) = launchRun("Tempo-Test (40 Prompts)") {
        val started = Exporter.nowIso()
        val reps = _ui.value.repetitions
        val results = BenchmarkRunner(turnRunner()).run(repetitions = reps, guard = guard) { p ->
            _ui.update { it.copy(progress = "${p.done}/${p.total} ${p.currentId ?: ""}") }
        }
        val json = BenchmarkRunner.report(runContext(), results, started).toString()
        withContext(Dispatchers.IO) { Exporter.write(context, "vera-tempo", json) }
    }

    fun runSuite(context: Context) = launchRun("Testfälle") {
        val started = Exporter.nowIso()
        val ui = _ui.value
        val cases = BenchSuite.ALL.filter { it.id in ui.selectedCases } +
            if (ui.includeIntimateOptIn) BenchSuite.OPT_IN else emptyList()
        val seeds = BenchmarkRunner.SEEDS.take(ui.repetitions)
        val reload: suspend (Int) -> Boolean = { window ->
            val cfg = container.lastLoadConfig
            when {
                container.useTestEngine.value -> true
                cfg == null -> false
                cfg.maxContextTokens == window -> true
                else -> {
                    _ui.update { it.copy(progress = "Lade Modell neu mit Kontext $window …") }
                    val r = container.modelEngine.load(cfg.copy(maxContextTokens = window))
                    if (r is LoadResult.Success) { container.lastLoadConfig = cfg.copy(maxContextTokens = window); true } else false
                }
            }
        }
        val runs = BenchSuite.Runner(turnRunner(), reload, guard).run(cases, seeds) { p -> _ui.update { it.copy(progress = p) } }
        val extra = JsonObject(mapOf("repetitions" to JsonPrimitive(seeds.size), "intimate_opt_in" to JsonPrimitive(ui.includeIntimateOptIn)))
        val json = BenchSuite.report(runContext(), runs, started, extra).toString()
        withContext(Dispatchers.IO) { Exporter.write(context, "vera-testfaelle", json) }
    }

    fun runDialogueTests(context: Context) = launchRun("Dialogtests §16") {
        val started = Exporter.nowIso()
        val scenarios = withContext(Dispatchers.IO) {
            val assets = context.assets
            assets.list("scenarios").orEmpty().filter { it.endsWith(".yaml") }.sorted()
                .map { name -> DialogueScenario.parse(assets.open("scenarios/$name").bufferedReader().use { it.readText() }) }
        }
        // Phase 3 (WP4): Chat-Aufbau mit echter Figur, Gedächtnis und Gesprächsfluss in einer eigenen, verschlüsselten
        // Testdatenbank im Cache (nach jedem Lauf gelöscht). Die echten Chats und Erinnerungen bleiben unberührt.
        val window = container.lastLoadConfig?.maxContextTokens ?: ContextBudget().contextWindow
        val runner = DialogueRunner(
            turnRunner(), de.vera.app.bench.DialogueTestDb(context.applicationContext),
            PromptBuilder(budget = ContextBudget(contextWindow = window)), guard,
        )
        val runs = withContext(Dispatchers.IO) {
            scenarios.map { s -> s to runner.run(s) { p -> _ui.update { it.copy(progress = p) } } }
        }
        val json = DialogueRunner.report(runContext(), runs, started).toString()
        withContext(Dispatchers.IO) { Exporter.write(context, "vera-dialog", json) }
    }

    /**
     * Konsistenz-Benchmark 10/25/50 (Charakter-System 5.0, Paket 4 Teil 1). Läuft nur im Speicher: keine Datenbank, keine
     * echten Figuren, Erinnerungen oder Verläufe. Je Seed (Wiederholungen 1–3) ein frischer Verlauf.
     */
    fun runConsistency(context: Context) = launchRun("Konsistenz-Test") {
        val started = Exporter.nowIso()
        val ui = _ui.value
        val script = ConsistencyScripts.byId(ui.consistencyScript)
        // Natural Chat: der Akkuschrauber-Fall läuft immer mit Mara und Lena, unabhängig von der Figurenwahl.
        val figures = ConsistencyFigures.forScript(script, ui.consistencyFigure)
        val seeds = BenchmarkRunner.SEEDS.take(ui.repetitions)
        val window = container.lastLoadConfig?.maxContextTokens ?: ContextBudget().contextWindow
        val runner = ConsistencyRunner(turnRunner(), PromptBuilder(budget = ContextBudget(contextWindow = window)), guard)
        val runs = mutableListOf<ConsistencyRunner.Run>()
        val flows = when (ui.consistencyFlow) { "an" -> listOf(true); "vergleich" -> listOf(false, true); else -> listOf(false) }
        outer@ for (seed in seeds) for (f in figures) for (flow in flows) {
            val r = runner.run(script, f, seed, flow = flow) { p -> _ui.update { it.copy(progress = p + if (flow) " · Fluss an" else "") } }
            runs += r
            _ui.update { it.copy(consistencyOverview = ConsistencyRunner.overview(runs)) }
            if (r.aborted != null) break@outer
        }
        // Offline-Nachweis: VERA hat keine INTERNET-Berechtigung; dazu Flugmodus aus dem Gerätekontext.
        val internet = context.packageManager.checkPermission(android.Manifest.permission.INTERNET, context.packageName) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        val json = ConsistencyRunner.report(
            runContext(), runs, started, window, ui.consistencyTexts,
            extra = mapOf("internet_permission" to internet.toString(), "repetitions" to seeds.size.toString(), "flow_mode" to ui.consistencyFlow),
        ).toString()
        withContext(Dispatchers.IO) { Exporter.write(context, "vera-konsistenz", json) }
    }

    /** Spike Gedächtnis Phase B: verschlüsselte Datenbank mit FTS5 (braucht kein Modell). */
    fun runDbSpike(context: Context) = launchRun("Datenbank-Test (Gedächtnis)", needsEngine = false) {
        val report = withContext(Dispatchers.IO) {
            DbSpike(context.applicationContext).run { p -> _ui.update { it.copy(progress = p) } }
        }
        withContext(Dispatchers.IO) { Exporter.write(context, "vera-db-test", report.toString()) }
    }

    private fun launchRun(name: String, needsEngine: Boolean = true, block: suspend () -> File) {
        if (_ui.value.running != null) return
        if (needsEngine && !engineReady()) {
            _ui.update { it.copy(message = "Bitte zuerst unter „Modelle“ ein Modell laden oder die Test-Engine einschalten.") }
            return
        }
        _ui.update { it.copy(running = name, progress = null, message = null) }
        // Im Prozess-Scope statt viewModelScope: Minimieren oder Schließen der Activity beendet den Lauf nicht.
        container.measureJob = container.appScope.launch(Dispatchers.Main) {
            try {
                val file = block()
                _ui.update { it.copy(lastReport = file, message = "$name fertig: ${file.name}") }
            } catch (c: kotlinx.coroutines.CancellationException) {
                _ui.update { it.copy(message = "$name abgebrochen.") }
                throw c
            } catch (a: SafetyAbort) {
                _ui.update { it.copy(message = "$name aus Sicherheitsgründen abgebrochen: ${a.reason}") }
            } catch (t: Throwable) {
                _ui.update { it.copy(message = "$name fehlgeschlagen: ${t.message ?: t.javaClass.simpleName}") }
            } finally {
                _ui.update { it.copy(running = null, progress = null) }
            }
        }
        // Vordergrunddienst mit Benachrichtigung: hält den Lauf am Leben, wenn VERA minimiert ist.
        MeasureService.start(container.appContext)
    }

    fun cancelRun() {
        container.measureJob?.cancel()
    }

    fun share(context: Context) {
        _ui.value.lastReport?.let { Exporter.share(context, it) }
    }
}
