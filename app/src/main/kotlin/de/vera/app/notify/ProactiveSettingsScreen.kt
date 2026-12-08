package de.vera.app.notify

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.vera.app.AppContainer

@Composable
fun ProactiveSettingsScreen(container: AppContainer, onBack: () -> Unit) {
    val p = container.proactive
    val st by p.settings.collectAsState()
    var hint by remember { mutableStateOf<String?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) p.update { it.copy(enabled = true) } else hint = "Ohne Erlaubnis für Benachrichtigungen kann sie sich nicht melden."
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack) { Text("← Einstellungen") }
        Text("Sie meldet sich von selbst", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Morgens und abends kann sie dir eine kurze Nachricht schicken, so wie eine Freundin, die an dich denkt. " +
                "Den Text schreibt sie, während die App offen ist; angezeigt wird er später als Benachrichtigung. Alles bleibt auf dem Handy. " +
                "Hast du in den letzten 3 Stunden geschrieben, meldet sie sich nicht. Auf dem Sperrbildschirm steht nur „Neue Nachricht“. " +
                "Nach einem Neustart des Handys plant sie erst wieder, wenn du VERA einmal öffnest.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Einschalten", Modifier.weight(1f))
            Switch(checked = st.enabled, onCheckedChange = { on ->
                hint = null
                if (on && !p.canNotify()) permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                else p.update { it.copy(enabled = on) }
            })
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Morgens (um ${st.morningHour} Uhr)", Modifier.weight(1f))
            TextButton(onClick = { p.update { it.copy(morningHour = if (it.morningHour >= 10) 6 else it.morningHour + 1) } }, enabled = st.enabled) { Text("Zeit") }
            Switch(checked = st.morning, onCheckedChange = { v -> p.update { it.copy(morning = v) } }, enabled = st.enabled)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Abends (um ${st.eveningHour} Uhr)", Modifier.weight(1f))
            TextButton(onClick = { p.update { it.copy(eveningHour = if (it.eveningHour >= 22) 17 else it.eveningHour + 1) } }, enabled = st.enabled) { Text("Zeit") }
            Switch(checked = st.evening, onCheckedChange = { v -> p.update { it.copy(evening = v) } }, enabled = st.enabled)
        }
        p.nextSlot()?.let { (time, _) -> Text("Nächste Nachricht: ${time.toLocalDate()} um ${time.toLocalTime()} (± 15 Minuten)", style = MaterialTheme.typography.labelSmall) }
        hint?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}
