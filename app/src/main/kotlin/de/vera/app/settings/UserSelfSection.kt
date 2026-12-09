package de.vera.app.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.vera.ai.prompt.UserGender
import de.vera.app.AppContainer
import de.vera.app.data.UserSelf

/** Felder „Über dich“: Name (Anrede, wenn die Figur keine eigene hat) und Geschlecht. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserSelfFields(name: String, gender: UserGender?, onName: (String) -> Unit, onGender: (UserGender?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = name, onValueChange = { onName(it.take(40)) }, singleLine = true,
            label = { Text("Wie sollen Figuren dich nennen?") }, modifier = Modifier.fillMaxWidth(),
        )
        Text("Du bist", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            UserSelf.LABELS.forEach { (g, label) -> FilterChip(selected = gender == g, onClick = { onGender(g) }, label = { Text(label) }) }
        }
        Text(
            "Gilt für alle Figuren. Ohne Angabe nimmt keine Figur ein Geschlecht an. Eine eigene Anrede je Figur (Charakter-Zentrale) geht vor.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Abschnitt in „Ich und Einstellungen“; speichert sofort. */
@Composable
fun UserSelfSection(container: AppContainer) {
    val st by container.userSelf.state.collectAsState()
    var name by remember(st.name) { mutableStateOf(st.name.orEmpty()) }
    Column(Modifier.padding(vertical = 8.dp)) {
        UserSelfFields(
            name, st.gender,
            onName = { name = it; container.userSelf.save(it, st.gender) },
            onGender = { container.userSelf.save(name, it) },
        )
    }
}

/** Einmalige Abfrage beim ersten Chat, solange „Über dich“ noch nie beantwortet wurde. */
@Composable
fun UserSelfAskDialog(container: AppContainer) {
    val st by container.userSelf.state.collectAsState()
    if (st.asked) return
    var name by remember { mutableStateOf(st.name.orEmpty()) }
    var gender by remember { mutableStateOf(st.gender) }
    AlertDialog(
        onDismissRequest = { container.userSelf.dismiss() },
        title = { Text("Kurz zu dir") },
        text = { UserSelfFields(name, gender, { name = it }, { gender = it }) },
        confirmButton = { TextButton(onClick = { container.userSelf.save(name, gender) }) { Text("Speichern") } },
        dismissButton = { TextButton(onClick = { container.userSelf.dismiss() }) { Text("Später") } },
    )
}
