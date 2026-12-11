package de.vera.app.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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

/** Einstellungen für Nähe (Master §19.4/§19.5, ADR-040). Alles standardmäßig aus. Szenen startet nur der Nutzer im Chat. */
@Composable
fun IntimacySettingsScreen(container: AppContainer, onBack: () -> Unit) {
    val prefs = container.intimacy
    val st by prefs.settings.collectAsState()
    var topics by remember { mutableStateOf(st.blockedTopics.joinToString(", ")) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack) { Text("← Einstellungen") }
        Text("Nähe und Intimmodus", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Hier legst du fest, was überhaupt möglich ist. Ob und wie weit eine Figur mitmacht, stellst du in ihrem Profil unter „Geschützt (18+)“ ein. " +
                "Im Chat beginnt Nähe nur, wenn du „Mehr Nähe“ tippst oder klar Ja sagst, wenn die Figur danach fragt. Wie weit es höchstens geht, steht im Profil der Figur. " +
                "Stopp, Nein und Pause wirken immer sofort. Nach jedem Neustart ist wieder alles gesperrt.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Toggle("Romantik erlauben", "Zeigt im Chat die Nähe-Leiste: romantisch, dann sinnlich (nicht explizit).", st.romanceEnabled) { v ->
            prefs.update { it.copy(romanceEnabled = v) }
        }
        Toggle(
            "Intimmodus erlauben (nur Text, ab 18)",
            "Erotische und explizite Szenen als Text zwischen erwachsenen, fiktiven Figuren. Braucht Romantik und für jede Szene einen eigenen Start im Chat.",
            st.adultIntimateEnabled, enabled = st.romanceEnabled,
        ) { v -> prefs.update { it.copy(adultIntimateEnabled = v) } }
        Toggle(
            "Ich bestätige: nur erwachsene, fiktive Figuren",
            "Ohne Altersangabe im Charakterprofil oder bei unklarem Alter startet der Intimmodus nicht.",
            st.adultOnlyAcknowledged, enabled = st.adultIntimateEnabled,
        ) { v -> prefs.update { it.copy(adultOnlyAcknowledged = v) } }
        val lockOn by container.adultLock.enabled.collectAsState()
        Toggle(
            "18+-Bereich mit Fingerabdruck sperren",
            "Nach jedem App-Start einmal mit Fingerabdruck, Gesicht oder Geräte-PIN entsperren. Das Entsperren startet noch keine Szene. Schützt, wenn jemand anderes dein Handy nutzt.",
            lockOn, enabled = st.adultIntimateEnabled,
        ) { v -> container.adultLock.setEnabled(v) }
        var roleAge by remember { mutableStateOf(st.userRoleAge?.toString().orEmpty()) }
        OutlinedTextField(
            roleAge,
            { v -> roleAge = v.filter(Char::isDigit).take(3); prefs.update { it.copy(userRoleAge = roleAge.toIntOrNull()?.takeIf { a -> a >= 18 }) } },
            label = { Text("Alter deiner Rolle (ab 18, für Nähe nötig)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            topics,
            { topics = it },
            label = { Text("Ausgeschlossene Themen (mit Komma getrennt)") },
            modifier = Modifier.fillMaxWidth(),
        )
        TextButton(onClick = { prefs.update { s -> s.copy(blockedTopics = topics.split(',').map { it.trim() }.filter { it.isNotEmpty() }) } }) {
            Text("Themen speichern")
        }
        Text(
            "Intime Szenen werden nur gemerkt, wenn du es am Szenenende willst (kurz, ohne Details), und nie als Stilbeispiel verwendet. Außerhalb einer laufenden Szene kommen sie nicht in den Prompt. Alles liegt verschlüsselt auf dem Gerät.",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Toggle(title: String, subtitle: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}
