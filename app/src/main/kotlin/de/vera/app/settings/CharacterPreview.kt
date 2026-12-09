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
    val compiled = remember(settings, romanceAllowed) {
        ProfileCompiler.compile(settings, ProfileCompiler.Context(romanceAllowed = romanceAllowed && FigureSwitches.romance(settings)))
    }
    DisposableEffect(Unit) {
        onDispose { running?.let { id -> scope.launch { engine.cancel(id) } }; job?.cancel() }
    }

    fun run() {
        val text = message.trim().ifEmpty { return }
        val requestId = "preview-" + UUID.randomUUID()
        answer = ""
        error = null
        running = requestId
        job = scope.launch {
            runCatching {
                val window = container.lastLoadConfig?.maxContextTokens ?: ContextBudget().contextWindow
                val built = PromptBuilder(budget = ContextBudget(contextWindow = window)).build(
                    PromptInput(
                        requestId = requestId,
                        character = CharacterBrief(name.ifBlank { "VERA" }, (listOf(description) + profileLines).filter { it.isNotBlank() }.joinToString("\n")),
                        kind = ConversationKind.COMPANION,
                        userAddress = userAddress,
                        history = emptyList(),
                        userMessage = text,
                        characterLines = compiled.lines,
                        characterStyle = compiled.style.let { CharacterStyle(it.tone, it.emojis, it.questions, it.length) },
                        sampling = SamplingParams.CHAT_DEFAULT.let { d -> d.copy(temperature = FigureSwitches.temperature(settings, d.temperature)) },
                    ),
                )
                val out = StringBuilder()
                engine.generate(built.request).collect { e ->
                    when (e) {
                        is GenerationEvent.Token -> { out.append(e.text); answer = out.toString() }
                        is GenerationEvent.Error -> error = e.error.message ?: "Fehler beim Erzeugen"
                        is GenerationEvent.Truncate -> { out.setLength(e.keepChars.coerceAtMost(out.length)); answer = out.toString() }
                        is GenerationEvent.Done -> answer = HumanStyle.polish(out.toString())
                        else -> Unit
                    }
                }
            }.onFailure { if (it !is kotlinx.coroutines.CancellationException) error = it.message ?: it.javaClass.simpleName }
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
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            situations.forEach { s -> FilterChip(selected = message == s.message, onClick = { message = s.message }, label = { Text(s.label) }) }
        }
        OutlinedTextField(message, { message = it.take(500) }, label = { Text("Deine Testnachricht") }, minLines = 2, maxLines = 5, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = ready && running == null && message.isNotBlank(), onClick = { run() }) { Text("Antwort testen") }
            if (running != null) OutlinedButton(onClick = { running?.let { id -> scope.launch { engine.cancel(id) } } }) { Text("Stopp") }
        }
        answer?.let { a ->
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
