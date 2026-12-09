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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.vera.app.AppContainer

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
        Section("Charakter")
        Entry("Profil von $name", "Name, Bild, Persönlichkeit, Anrede") { onOpen(SettingsTarget.PROFILE) }
        Entry("Gedächtnis von $name", "Ansehen, korrigieren, löschen, gelernten Stil zurücksetzen") { onOpen(SettingsTarget.MEMORY) }
        Entry("Neuer Charakter", "Eigenes Bild, Profil, Verlauf und Gedächtnis") { onOpen(SettingsTarget.NEW_CHARACTER) }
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
