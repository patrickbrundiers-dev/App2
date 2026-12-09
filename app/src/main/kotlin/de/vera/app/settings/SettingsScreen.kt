package de.vera.app.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.vera.app.AppContainer
import kotlinx.coroutines.launch

enum class SettingsTarget { PROFILE, MEMORY, NEW_CHARACTER, INTIMACY, VOICE, NOTIFY, MODELS, MEASURE, PRIVACY }

/** Versteckte Einstellungen hinter dem Zahnrad (Modelle und Messen sind kein Alltagswerkzeug). */
@Composable
fun SettingsScreen(container: AppContainer, onBack: () -> Unit, onOpen: (SettingsTarget) -> Unit) {
    val list by container.characters.list.collectAsState()
    val activeId by container.characters.activeId.collectAsState()
    val name = list.firstOrNull { it.id == activeId }?.name ?: "VERA"
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        TextButton(onClick = onBack) { Text("← Zurück") }
        Text("Einstellungen", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(bottom = 8.dp))
        container.database.notice?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp)) }
        SetAsideSection(container)
        Section("Charakter")
        Entry("Profil von $name", "Name, Bild, Persönlichkeit, Anrede") { onOpen(SettingsTarget.PROFILE) }
        Entry("Gedächtnis von $name", "Ansehen, korrigieren, löschen, gelernten Stil zurücksetzen") { onOpen(SettingsTarget.MEMORY) }
        Entry("Neuer Charakter", "Eigenes Bild, Profil, Verlauf und Gedächtnis") { onOpen(SettingsTarget.NEW_CHARACTER) }
        ImportCharacterEntry(container)
        Entry("Nähe und Intimmodus", "Romantik und Intimmodus erlauben, Themen ausschließen (alles standardmäßig aus)") { onOpen(SettingsTarget.INTIMACY) }
        Section("Technik")
        Entry("Stimme und Sprachnachrichten", "Frauenstimme importieren, automatisch vorlesen, Spracheingabe") { onOpen(SettingsTarget.VOICE) }
        Entry("Sie meldet sich von selbst", "Morgens und abends eine Nachricht von ihr (Benachrichtigung)") { onOpen(SettingsTarget.NOTIFY) }
        Entry("Modelle", "Importieren, laden, Rechenweg, Kontext, Test-Engine") { onOpen(SettingsTarget.MODELS) }
        Entry("Messen", "Ressourcen, Benchmark, Datenbank-Test") { onOpen(SettingsTarget.MEASURE) }
        Section("Daten")
        Entry("Datenschutz und Sicherung", "Berechtigungen, Sicherung erstellen und einspielen") { onOpen(SettingsTarget.PRIVACY) }
    }
}

@Composable
private fun Section(title: String) {
    Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
}

@Composable
private fun Entry(title: String, subtitle: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    HorizontalDivider()
}

/** Beiseitegelegte Datenbanken zurückholen (frühere Builds legten bei jedem Öffnungsfehler eine neue an). */
@Composable
private fun SetAsideSection(container: AppContainer) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var files by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(container.database.setAsideFiles()) }
    var result by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var restored by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    if (files.isEmpty() && result == null) return
    Section("Beiseitegelegte Datenbanken")
    Text(
        "Diese Dateien hat VERA früher beiseitegelegt, weil sie sich beim Start nicht öffnen ließen. " +
            "Beim Zurückholen wird die jetzige Datenbank nicht gelöscht, sondern ebenfalls aufgehoben.",
        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    files.forEach { f ->
        androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(f.name, style = MaterialTheme.typography.bodyMedium)
                Text("${f.length() / 1024} KB", style = MaterialTheme.typography.labelSmall)
            }
            TextButton(onClick = {
                scope.launch {
                    runCatching { container.database.restoreSetAside(f) }.fold(
                        { n -> result = "Zurückgeholt: $n Nachrichten. VERA startet neu."; restored = true },
                        { e -> result = "Ließ sich nicht öffnen: ${e.message}" },
                    )
                    files = container.database.setAsideFiles()
                }
            }) { Text("Zurückholen") }
        }
    }
    result?.let { Text(it, color = if (restored) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error) }
    if (restored) {
        TextButton(onClick = { de.vera.app.backup.BackupManager(context, container.database).restartApp() }) { Text("Jetzt neu starten") }
    }
}

/** Figur aus einer „.vera-figur“-Datei als neue Figur anlegen (Charaktereditor 2.0, ADR-038). */
@Composable
private fun ImportCharacterEntry(container: AppContainer) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var result by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            result = when (val r = container.characters.import(uri)) {
                is de.vera.character.ImportResult.Ok -> "„${r.character.name}“ importiert." + if (r.notes.isNotEmpty()) " " + r.notes.joinToString(" ") else ""
                is de.vera.character.ImportResult.Failed -> r.reason
            }
        }
    }
    Entry("Figur importieren", "Aus einer exportierten Datei (.vera-figur), ohne Gedächtnis und Verlauf") { launcher.launch(arrayOf("*/*")) }
    result?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(vertical = 4.dp)) }
}
