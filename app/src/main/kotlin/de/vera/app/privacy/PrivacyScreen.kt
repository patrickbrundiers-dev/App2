package de.vera.app.privacy

import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import de.vera.app.backup.BackupManager
import kotlinx.coroutines.launch

@Composable
fun PrivacyScreen(container: de.vera.app.AppContainer) {
    val context = LocalContext.current
    // Selbstprüfung zur Laufzeit: welche Berechtigungen hat die installierte App tatsächlich?
    val permissions = remember {
        context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions?.toList().orEmpty()
    }
    val hasInternet = "android.permission.INTERNET" in permissions

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Datenschutz", style = MaterialTheme.typography.headlineSmall)
        Text(
            if (hasInternet) "Achtung: Diese Installation hat eine Internetberechtigung. Das sollte nie der Fall sein."
            else "Diese App hat keine Internetberechtigung. Android verhindert damit jede Verbindung nach außen.",
            color = if (hasInternet) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        )
        Text("• Die KI läuft vollständig auf diesem Gerät. Es gibt keine Cloud, kein Konto und keine Telemetrie.")
        Text("• Modelle und Bilder liegen im privaten App-Speicher. Android-Cloud-Backup ist abgeschaltet.")
        Text("• Charaktere, Chatverläufe und Gedächtnis liegen in einer verschlüsselten Datenbank (SQLCipher, AES-256). Der Schlüssel ist durch den Schlüsselspeicher des Geräts geschützt.")
        Text("• Messberichte und Sicherungen verlassen die App nur, wenn du sie selbst speicherst oder teilst.")

        HorizontalDivider()
        ProtectionSection(container)
        HorizontalDivider()
        BackupSection(container)
        HorizontalDivider()

        Text("Angeforderte Berechtigungen:", style = MaterialTheme.typography.titleSmall)
        if (permissions.isEmpty()) Text("keine") else permissions.forEach { Text("• $it", style = MaterialTheme.typography.labelSmall) }
    }
}

@Composable
private fun BackupSection(container: de.vera.app.AppContainer) {
    val context = LocalContext.current
    val manager = remember { BackupManager(context, container.database) }
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var pendingRestore by remember { mutableStateOf<Uri?>(null) }
    var restored by remember { mutableStateOf(false) }
    var needsPassword by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) { needsPassword = manager.hasAdultData() }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            status = runCatching { manager.export(uri, password) }.fold(
                { s -> "Sicherung gespeichert: ${s.files} Dateien, ${s.bytes / 1024} KB" + if (s.encrypted) ", verschlüsselt." else ", unverschlüsselt." },
                { e -> "Sicherung fehlgeschlagen: ${e.message}" },
            )
            busy = false
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingRestore = uri
    }

    Text("Sicherung", style = MaterialTheme.typography.titleMedium)
    Text(
        "Speichert Charaktere mit Bildern, Chatverläufe, Gedächtnis und Einstellungen in eine Datei, die du nach einer Neuinstallation wieder einspielst. " +
            "Modelle sind nicht enthalten (mehrere GB), die importierst du danach neu. " +
            "Speichere die Datei außerhalb der App, zum Beispiel in „Downloads“ oder auf dem PC.",
        style = MaterialTheme.typography.bodyMedium,
    )
    OutlinedTextField(
        value = password,
        onValueChange = { password = it },
        label = { Text("Passwort (empfohlen, optional)") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        if (password.isEmpty() && needsPassword) "Pflicht: Es gibt Daten aus dem geschützten 18+-Bereich, deshalb geht die Sicherung nur mit Passwort."
        else if (password.isEmpty()) "Ohne Passwort kann jeder mit Zugriff auf die Datei deine Chats und das Gedächtnis lesen, denn der Datenbankschlüssel liegt dann ungeschützt in der Datei."
        else "Ohne dieses Passwort lässt sich die Sicherung nicht wiederherstellen. Es wird nirgends gespeichert.",
        style = MaterialTheme.typography.labelSmall,
        color = if (password.isEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(enabled = !busy && !(needsPassword && password.isEmpty()), onClick = { exportLauncher.launch(manager.suggestedFileName()) }) { Text("Sicherung erstellen") }
        OutlinedButton(enabled = !busy, onClick = { importLauncher.launch(arrayOf("*/*")) }) { Text("Sicherung einspielen") }
    }
    status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

    pendingRestore?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("Sicherung einspielen?") },
            text = {
                Text(
                    "Charaktere, Chatverläufe, Gedächtnis und Einstellungen auf diesem Gerät werden durch die Sicherung ersetzt. " +
                        "Importierte Modelle bleiben erhalten. Ist die Sicherung verschlüsselt, muss oben das Passwort stehen.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestore = null
                    busy = true
                    scope.launch {
                        runCatching { manager.restore(uri, password) }.fold(
                            { restored = true },
                            { e -> status = "Wiederherstellung fehlgeschlagen: ${e.message}" },
                        )
                        busy = false
                    }
                }) { Text("Einspielen") }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text("Abbrechen") } },
        )
    }
    if (restored) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Wiederhergestellt") },
            text = { Text("VERA startet jetzt neu, damit die eingespielten Daten geladen werden.") },
            confirmButton = { TextButton(onClick = { manager.restartApp() }) { Text("Neu starten") } },
        )
    }
}

@Composable
private fun ProtectionSection(container: de.vera.app.AppContainer) {
    val guard = container.privacyGuard
    val st by guard.settings.collectAsState()
    Text("Schutz", style = MaterialTheme.typography.titleSmall)
    ProtectionToggle("Kein Vorschaubild in „Letzte Apps“", "In der App-Übersicht sieht man nur eine leere Fläche statt deines Chats.", st.hideInRecents) { v ->
        guard.update { it.copy(hideInRecents = v) }
    }
    ProtectionToggle("Bildschirmfotos immer sperren", "Im entsperrten 18+-Bereich sind Bildschirmfotos und Aufnahmen immer gesperrt. Hier auch sonst.", st.secureAlways) { v ->
        guard.update { it.copy(secureAlways = v) }
    }
    ProtectionToggle("18+ nach 5 Minuten im Hintergrund wieder sperren", "Sonst gilt die Freigabe bis zum nächsten App-Start.", st.relockMinutes >= 0) { v ->
        guard.update { it.copy(relockMinutes = if (v) 5 else -1) }
    }
}

@Composable
private fun ProtectionToggle(title: String, hint: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title)
            Text(hint, style = MaterialTheme.typography.labelSmall)
        }
        androidx.compose.material3.Switch(checked = checked, onCheckedChange = onChange)
    }
}
