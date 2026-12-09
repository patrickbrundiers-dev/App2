package de.vera.app.models

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.vera.ai.engine.Backend
import de.vera.ai.engine.EngineState

@Composable
fun ModelsScreen(vm: ModelsViewModel) {
    val models by vm.models.collectAsState()
    val ui by vm.ui.collectAsState()
    val engine by vm.engineState.collectAsState()
    val testEngine by vm.useTestEngine.collectAsState()
    var expectedSha by rememberSaveable { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.import(uri, expectedSha)
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Modelle", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Modelle lädst du im Browser aus der offiziellen Quelle herunter und importierst die Datei hier. " +
                "VERA selbst hat keinen Internetzugang.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = expectedSha,
                    onValueChange = { expectedSha = it },
                    label = { Text("Erwartete SHA-256 (optional, von der Modellseite)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (ui.importing) {
                    LinearProgressIndicator(progress = { ui.importProgress }, modifier = Modifier.fillMaxWidth())
                    Text("Import und Prüfsumme: ${(ui.importProgress * 100).toInt()} %")
                    OutlinedButton(onClick = vm::cancelImport) { Text("Import abbrechen") }
                } else {
                    Button(onClick = { picker.launch(arrayOf("*/*")) }) { Text("Modelldatei importieren (.litertlm / .gguf)") }
                }
            }
        }

        ui.message?.let {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(it)
                    TextButton(onClick = vm::dismissMessage) { Text("OK") }
                }
            }
        }

        Text("Laden", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Backend.entries.forEach { b -> FilterChip(selected = ui.backend == b, onClick = { vm.setBackend(b) }, label = { Text(b.name) }) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(2048, 4096, 8192).forEach { c ->
                FilterChip(selected = ui.contextTokens == c, onClick = { vm.setContext(c) }, label = { Text("$c Token") })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Switch(checked = ui.speculative, onCheckedChange = vm::setSpeculative)
            Column {
                Text("Vorausraten (MTP)")
                Text("Schneller, wenn das Modell es unterstützt (z. B. Gemma 4 auf GPU). Gilt ab dem nächsten Laden.",
                    style = MaterialTheme.typography.labelSmall)
            }
        }
        val engineText = when (val s = engine) {
            is EngineState.Ready -> "Geladen (${s.backend})"
            is EngineState.Generating -> "Antwortet …"
            is EngineState.Loading -> "Lädt …"
            is EngineState.Failed -> "Fehler: ${s.error.message}"
            EngineState.NotLoaded -> "Nichts geladen"
        }
        Text("Status: $engineText")
        ui.lastLoad?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }

        if (models.isEmpty()) Text("Noch keine Modelle importiert.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        models.forEach { m ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(m.displayName, style = MaterialTheme.typography.titleSmall)
                    Text("${m.format} · ${m.sizeBytes / (1024 * 1024)} MB", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("SHA-256: ${m.sha256.take(16)}…", style = MaterialTheme.typography.labelSmall)
                    Text(
                        when (m.verified) { true -> "Prüfsumme bestätigt"; false -> "Prüfsumme abweichend"; null -> "Prüfsumme nicht verglichen" },
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val loading = ui.loadingId == m.id
                        Button(onClick = { vm.load(m) }, enabled = ui.loadingId == null) { Text(if (loading) "Lädt …" else "Laden") }
                        if (ui.loadedId == m.id) OutlinedButton(onClick = vm::unload) { Text("Entladen") }
                        TextButton(onClick = { vm.delete(m) }) { Text("Löschen") }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Test-Engine ohne Modell")
                Text("Prüft Oberfläche und Streaming, ohne echte KI.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = testEngine, onCheckedChange = vm::setTestEngine)
        }
    }
}
