package de.vera.app.privacy

import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun PrivacyScreen() {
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
        Text("• Modelle und Avatarbild liegen im privaten App-Speicher. Android-Cloud-Backup ist abgeschaltet.")
        Text("• Messberichte verlassen das Gerät nur, wenn du sie selbst über „Teilen“ weitergibst.")
        Text("• In dieser Version wird der Chatverlauf noch nicht gespeichert. Die verschlüsselte Datenbank kommt in Phase 3.")
        Text("Angeforderte Berechtigungen:", style = MaterialTheme.typography.titleSmall)
        if (permissions.isEmpty()) Text("keine") else permissions.forEach { Text("• $it", style = MaterialTheme.typography.labelSmall) }
    }
}
