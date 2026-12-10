package de.vera.app.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.vera.ai.engine.EngineState
import de.vera.ai.engine.GenerationEvent
import de.vera.ai.engine.SamplingParams
import de.vera.ai.parser.HumanStyle
import de.vera.ai.prompt.CharacterBrief
import de.vera.ai.prompt.CharacterStyle
import de.vera.ai.prompt.ContextBudget
import de.vera.ai.prompt.PromptBuilder
import de.vera.ai.prompt.PromptInput
import de.vera.app.AppContainer
import de.vera.character.CharacterSettings
import de.vera.character.FigureSwitches
import de.vera.character.PreviewSituations
import de.vera.character.Area
import de.vera.character.Catalog
import de.vera.character.TraitComparison
import de.vera.character.ProfileCompiler
import de.vera.core.model.ConversationKind
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Vorschau (Charakter-Zentrale 3.0, Bereich 22): eine Testantwort mit den aktuellen, auch noch nicht gespeicherten
 * Einstellungen. Ohne Verlauf, ohne Gedächtnis, ohne Tagebuch und Beziehung; es wird nichts gespeichert.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterPreview(
    container: AppContainer,
    name: String,
    description: String,
    profileLines: List<String>,
    userAddress: String?,
    settings: CharacterSettings,
    romanceAllowed: Boolean,
) {
    val engine = container.activeEngine
    val engineState by engine.state.collectAsState()
    val ready = engineState is EngineState.Ready
    val scope = rememberCoroutineScope()
    val situations = remember(romanceAllowed) { PreviewSituations.available(romanceAllowed) }
    var message by remember { mutableStateOf(situations.first().message) }
    var answer by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var running by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    var showPrompt by remember { mutableStateOf(false) }
    var compareMode by remember { mutableStateOf(false) }
    var compareArea by remember { mutableStateOf(Area.HUMOR) }
    var compareKey by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    val compiled = remember(settings, romanceAllowed) {
        ProfileCompiler.compile(settings, ProfileCompiler.Context(romanceAllowed = romanceAllowed && FigureSwitches.romance(settings)))
    }
    DisposableEffect(Unit) {
        onDispose { running?.let { id -> scope.launch { engine.cancel(id) } }; job?.cancel() }
    }

    suspend fun generate(cfg: CharacterSettings, text: String, requestId: String, onText: (String) -> Unit): String =
        previewGenerate(container, name, description, profileLines, userAddress, cfg, romanceAllowed, text, requestId, onText)

    fun run() {
        val text = message.trim().ifEmpty { return }
        val requestId = "preview-" + UUID.randomUUID()
        answer = ""
        error = null
        running = requestId
        job = scope.launch {
            runCatching { answer = generate(settings, text, requestId) { answer = it } }
                .onFailure { if (it !is kotlinx.coroutines.CancellationException) error = it.message ?: it.javaClass.simpleName }
            running = null
        }
    }

    fun compare(def: de.vera.character.TraitDef) {
        val text = message.trim().ifEmpty { return }
        val variants = TraitComparison.variants(settings, def)
        results = variants.map { it.label to "" }
        error = null
        job = scope.launch {
            variants.forEachIndexed { i, v ->
                val requestId = "preview-" + UUID.randomUUID()
                running = requestId
                val r = runCatching {
                    generate(v.settings, text, requestId) { partial -> results = results.toMutableList().also { l -> l[i] = v.label to partial } }
                }
                if (r.exceptionOrNull() is kotlinx.coroutines.CancellationException) { running = null; return@launch }
                results = results.toMutableList().also { l -> l[i] = v.label to (r.getOrNull() ?: "(Fehler: ${r.exceptionOrNull()?.message})") }
            }
            running = null
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Vorschau", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Probier aus, wie sie mit den aktuellen Einstellungen antwortet, auch ungespeicherten. " +
                "Ohne Verlauf und Gedächtnis; es wird nichts gespeichert und die Beziehung ändert sich nicht.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!ready) {
            Text(
                if (engineState is EngineState.Generating) "Das Modell schreibt gerade woanders. Gleich noch mal versuchen."
                else "Zuerst ein Modell laden (im Chat oder unter ⚙ → Modell). Danach geht die Vorschau.",
                color = MaterialTheme.colorScheme.error,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !compareMode, onClick = { compareMode = false }, label = { Text("Eine Antwort") })
            FilterChip(selected = compareMode, onClick = { compareMode = true }, label = { Text("Eigenschaft vergleichen") })
        }
        if (compareMode) {
            Text(
                "Wähl eine Eigenschaft. Sie antwortet auf dieselbe Nachricht einmal mit jedem Wert, alles andere bleibt gleich.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text("Bereich", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Area.entries.filter { TraitComparison.testableTraits(it).isNotEmpty() }.forEach { a ->
                    FilterChip(selected = compareArea == a, onClick = { compareArea = a; compareKey = null; results = emptyList() }, label = { Text(a.label) })
                }
            }
            Text("Eigenschaft", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TraitComparison.testableTraits(compareArea).forEach { d ->
                    FilterChip(selected = compareKey == d.key, onClick = {
                        compareKey = d.key
                        results = emptyList()
                        message = TraitComparison.suggestedMessage(d)
                    }, label = { Text(d.label) })
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            situations.forEach { s -> FilterChip(selected = message == s.message, onClick = { message = s.message }, label = { Text(s.label) }) }
        }
        OutlinedTextField(message, { message = it.take(500) }, label = { Text("Deine Testnachricht") }, minLines = 2, maxLines = 5, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val def = compareKey?.let { Catalog.find(it) }
            if (compareMode) Button(enabled = ready && running == null && message.isNotBlank() && def != null, onClick = { def?.let(::compare) }) {
                Text(def?.let { "Vergleichen (${TraitComparison.variants(settings, it).size} Antworten)" } ?: "Erst eine Eigenschaft wählen")
            } else Button(enabled = ready && running == null && message.isNotBlank(), onClick = { run() }) { Text("Antwort testen") }
            if (running != null) OutlinedButton(onClick = { job?.cancel(); running?.let { id -> scope.launch { engine.cancel(id) } }; running = null }) { Text("Stopp") }
        }
        if (compareMode) results.forEach { (label, text) ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text(text.ifBlank { "…" }, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (compareMode && results.isNotEmpty() && running == null) Text(
            "Alle Antworten nutzen denselben Startwert, Unterschiede kommen also von der Einstellung. Ein kleines Modell zeigt nicht jede Feinheit.",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!compareMode) answer?.let { a ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(name.ifBlank { "Sie" }, style = MaterialTheme.typography.titleSmall)
                    Text(a.ifBlank { "…" }, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        TextButton(onClick = { showPrompt = !showPrompt }) { Text(if (showPrompt) "Profilzeilen ausblenden" else "Welche Profilzeilen dabei an die KI gingen") }
        if (showPrompt) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (compiled.isEmpty) Text("Keine: nur eigene Worte und Standard.", style = MaterialTheme.typography.bodySmall)
                    compiled.lines.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}

/**
 * Eine Testantwort mit genau diesen Einstellungen, ohne Verlauf und ohne etwas zu speichern (Vorschau, Eigenschaften-Test,
 * Chat-Einstieg). [onText] bekommt den bisherigen Text während des Schreibens.
 */
suspend fun previewGenerate(
    container: AppContainer, name: String, description: String, profileLines: List<String>, userAddress: String?,
    cfg: CharacterSettings, romanceAllowed: Boolean, text: String, requestId: String, onText: (String) -> Unit,
): String {
    val engine = container.activeEngine
    val c = ProfileCompiler.compile(cfg, ProfileCompiler.Context(romanceAllowed = romanceAllowed && FigureSwitches.romance(cfg)))
    val window = container.lastLoadConfig?.maxContextTokens ?: ContextBudget().contextWindow
    val built = PromptBuilder(budget = ContextBudget(contextWindow = window)).build(
        PromptInput(
            requestId = requestId,
            character = CharacterBrief(name.ifBlank { "VERA" }, (listOf(description) + profileLines).filter { it.isNotBlank() }.joinToString("\n")),
            kind = ConversationKind.COMPANION,
            userAddress = userAddress ?: container.userSelf.state.value.name,
            userGender = container.userSelf.state.value.gender,
            history = emptyList(),
            userMessage = text,
            characterLines = c.lines,
            characterStyle = c.style.let { CharacterStyle(it.tone, it.emojis, it.questions, it.length, it.thoughts, it.thoughtsOff) },
            // Gleicher Startwert (seed) für alle Läufe: Unterschiede kommen dann von der Einstellung, nicht vom Zufall.
            sampling = SamplingParams.CHAT_DEFAULT.let { d -> d.copy(temperature = FigureSwitches.temperature(cfg, d.temperature)) },
        ),
    )
    val out = StringBuilder()
    var failure: String? = null
    engine.generate(built.request).collect { e ->
        when (e) {
            is GenerationEvent.Token -> { out.append(e.text); onText(out.toString()) }
            is GenerationEvent.Error -> failure = e.error.message ?: "Fehler beim Erzeugen"
            is GenerationEvent.Truncate -> { out.setLength(e.keepChars.coerceAtMost(out.length)); onText(out.toString()) }
            else -> Unit
        }
    }
    failure?.let { throw IllegalStateException(it) }
    return HumanStyle.polish(out.toString())
}
