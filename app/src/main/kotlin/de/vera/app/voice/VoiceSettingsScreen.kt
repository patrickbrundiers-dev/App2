package de.vera.app.voice

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.vera.app.AppContainer

private const val PROBE = "*lächelt* Hallo, schön, dass du da bist. Wie war dein Tag? Erzähl mir alles, ich hab Zeit für dich."

/** Stimme und Sprachnachrichten (ADR-032). Nur Frauenstimmen sind vorgesehen (Wunsch Patrick); geprüft wird nur Sprache und Format. */
@Composable
fun VoiceSettingsScreen(container: AppContainer, onBack: () -> Unit) {
    val voice = container.voice
    val st by voice.state.collectAsState()
    val stt by container.speechInput.state.collectAsState()
    val pickVoice = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris -> if (uris.isNotEmpty()) voice.import(uris) }
    val pickStt = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris -> if (uris.isNotEmpty()) container.speechInput.import(uris) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack) { Text("← Einstellungen") }
        Text("Stimme", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Piper-Stimme importieren: die .onnx und die passende .onnx.json zusammen auswählen (lange drücken für Mehrfachauswahl). " +
                "Alles läuft auf dem Handy. Die Stimmung (fröhlich, zärtlich, traurig, flüsternd …) steuert Tempo, Tonhöhe, Lautstärke und Pausen.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(onClick = { pickVoice.launch(arrayOf("*/*")) }, enabled = st.busy == null) { Text("Stimme importieren") }
        st.busy?.let { Text(it) }
        st.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        st.voices.forEach { v ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = v.id == st.selectedId, onClick = { voice.select(v.id) })
                Column(Modifier.weight(1f)) {
                    Text(v.name)
                    Text("${v.sampleRate} Hz", style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = { voice.delete(v.id) }) { Text("Entfernen") }
            }
        }
        if (st.voices.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { if (st.speakingMessageId == "probe") voice.stop() else voice.speak("probe", PROBE) }) {
                    Text(if (st.speakingMessageId == "probe") "Stopp" else "Probe anhören")
                }
                OutlinedButton(onClick = { voice.speak("probe", "*flüstert* Ich bin ganz nah bei dir.") }) { Text("Flüstern") }
                OutlinedButton(onClick = { voice.speak("probe", "*seufzt* Das tut mir so leid. Ich bin da.") }) { Text("Traurig") }
            }
            st.lastTiming?.let { Text("Letzte Ausgabe: $it", style = MaterialTheme.typography.labelSmall) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Antworten automatisch vorlesen")
                    Text("Sonst über 🔊 an jeder Antwort.", style = MaterialTheme.typography.labelSmall)
                }
                Switch(checked = st.autoRead, onCheckedChange = voice::setAutoRead)
            }
        }

        Text("Sprachnachrichten", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 12.dp))
        Text(
            "Du sprichst, das Handy schreibt mit (Whisper), VERA antwortet. Die Aufnahme wird nie gespeichert. " +
                "Drei Dateien zusammen importieren: …encoder….onnx, …decoder….onnx und …tokens.txt (z. B. Whisper „small“ als int8). " +
                "Danach erscheint im Chat das Mikrofon. Das Mikrofon wird erst beim ersten Tippen darauf erfragt.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(onClick = { pickStt.launch(arrayOf("*/*")) }, enabled = stt.busy == null) { Text("Spracherkennung importieren") }
        stt.busy?.let { Text(it) }
        stt.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (stt.modelReady) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Eingerichtet: ${stt.modelName ?: "Whisper"}", Modifier.weight(1f))
                TextButton(onClick = container.speechInput::delete) { Text("Entfernen") }
            }
            stt.lastTiming?.let { Text("Letzte Erkennung: $it", style = MaterialTheme.typography.labelSmall) }
        }
    }
}
