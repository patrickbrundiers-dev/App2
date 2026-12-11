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
fun SettingsScreen(container: AppContainer, onBack: (() -> Unit)?, onOpen: (SettingsTarget) -> Unit) {
    val list by container.characters.list.collectAsState()
    val activeId by container.characters.activeId.collectAsState()
    val name = list.firstOrNull { it.id == activeId }?.name ?: "VERA"
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        if (onBack != null) TextButton(onClick = onBack) { Text("← Zurück") }
        Text("Ich und Einstellungen", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(bottom = 8.dp))
        container.database.notice?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp)) }
        SetAsideSection(container)
        Section("Über dich")
        UserSelfSection(container)
        Section("Charakter")
        Entry("Gedächtnis von $name", "Ansehen, korrigieren, löschen, gelernten Stil zurücksetzen") { onOpen(SettingsTarget.MEMORY) }
        ImportCharacterEntry(container)
        Entry("Nähe und Intimmodus", "Romantik und Intimmodus erlauben, Themen ausschließen (alles standardmäßig aus)") { onOpen(SettingsTarget.INTIMACY) }
        Section("Technik")
        Entry("Stimme und Sprachnachrichten", "Frauenstimme importieren, automatisch vorlesen, Spracheingabe") { onOpen(SettingsTarget.VOICE) }
        Entry("Sie meldet sich von selbst", "Morgens und abends eine Nachricht von ihr (Benachrichtigung)") { onOpen(SettingsTarget.NOTIFY) }
        Entry("Modelle", "Importieren, laden, Rechenweg, Kontext, Test-Engine") { onOpen(SettingsTarget.MODELS) }
        Entry("Messen", "Ressourcen, Benchmark, Datenbank-Test") { onOpen(SettingsTarget.MEASURE) }
        Section("Anzeige")
        val navState by container.navPrefs.state.collectAsState()
        androidx.compose.foundation.layout.Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Nachrichtenvorschau verbergen", style = MaterialTheme.typography.bodyLarge)
                Text("Chatliste und Startseite zeigen dann keinen Nachrichtentext", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            androidx.compose.material3.Switch(checked = navState.hidePreviews, onCheckedChange = container.navPrefs::setHidePreviews)
        }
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

/**
 * Figur aus einer „.vera-figur“-Datei importieren (ADR-038, Charakter-System 4.0): erst lesen und eine Vorschau zeigen,
 * dann als neue Figur anlegen oder eine gleichnamige ersetzen. Fehler ändern nichts an bestehenden Figuren.
 */
@Composable
private fun ImportCharacterEntry(container: AppContainer) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var result by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var preview by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<de.vera.character.ImportPreview?>(null) }
    val list by container.characters.list.collectAsState()
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            result = null
            when (val r = container.characters.readImport(uri)) {
                is de.vera.character.ImportResult.Ok -> preview = de.vera.character.ImportPreview.of(r, list.map { it.name })
                is de.vera.character.ImportResult.Failed -> result = "Import nicht möglich: " + r.reason
            }
        }
    }
    Entry("Figur importieren", "Aus einer exportierten Datei (.vera-figur), ohne Gedächtnis, Verlauf und 18+-Bereich") { launcher.launch(arrayOf("*/*")) }
    result?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(vertical = 4.dp)) }
    preview?.let { p ->
        val same = list.firstOrNull { it.name.equals(p.character.name, ignoreCase = true) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { preview = null },
            title = { Text("Figur importieren?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    p.summary.forEach { (k, v) -> Text("$k: $v", style = MaterialTheme.typography.bodySmall) }
                    if (p.notes.isNotEmpty() || p.conflicts.isNotEmpty()) {
                        Text("Hinweise", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                        (p.notes + p.conflicts).take(12).forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    }
                    if (same != null) Text(
                        "Es gibt schon eine Figur „${same.name}“. Ersetzen übernimmt Profil und Einstellungen; Bild, Verlauf, Gedächtnis, Beziehung " +
                            "und 18+-Bereich bleiben, der alte Stand bleibt als Version „Vor Import“.",
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp),
                    )
                }
            },
            confirmButton = {
                androidx.compose.foundation.layout.Row {
                    if (same != null) TextButton(onClick = {
                        preview = null
                        scope.launch { result = if (container.characters.commitImport(p.character, same.id) != null) "„${same.name}“ aktualisiert." else "Import konnte nicht abgeschlossen werden." }
                    }) { Text("Ersetzen") }
                    TextButton(onClick = {
                        preview = null
                        scope.launch {
                            result = runCatching { container.characters.commitImport(p.character) }.getOrNull()
                                ?.let { "„${p.character.name}“ als neue Figur angelegt." } ?: "Import konnte nicht abgeschlossen werden."
                        }
                    }) { Text(if (same != null) "Als neue Figur" else "Importieren") }
                }
            },
            dismissButton = { TextButton(onClick = { preview = null }) { Text("Abbrechen") } },
        )
    }
}
