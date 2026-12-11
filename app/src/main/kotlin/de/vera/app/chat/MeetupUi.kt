package de.vera.app.chat

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.vera.scenario.Scenario
import de.vera.scenario.ScenarioAction
import de.vera.scenario.ScenarioPrompt
import de.vera.scenario.ScenarioStatus
import de.vera.scenario.ScenarioType

/**
 * Szenario 1.0 Paket 4 (Konzept §9): Bedienung für erfundene Treffen. Startdialog, Szenenleiste im Treffen, Karte im
 * Hauptchat für ein pausiertes Treffen und die Übersicht „Gemeinsame Erlebnisse“. Alles ist als Fiktion gekennzeichnet.
 */

/** Szenenleiste im Treffen: Titel, Vorlage, Ort/Phase und die Knöpfe Pause und Beenden. Ersetzt dort das Szenenfeld. */
@Composable
fun MeetupBar(m: MeetupUi, enabled: Boolean, onPause: () -> Unit, onEnd: () -> Unit) {
    var confirmEnd by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${m.title} · ${m.typeLabel}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOf(m.location, m.phaseLabel).filter { it.isNotBlank() }.joinToString(" · ") + " · erfunden",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(onClick = onPause, enabled = enabled) { Text("Pause") }
            TextButton(onClick = { confirmEnd = true }, enabled = enabled) { Text("Beenden") }
        }
    }
    if (confirmEnd) {
        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            title = { Text("Treffen beenden?") },
            text = { Text("Das Treffen „${m.title}“ endet. Es bleibt als erfundene gemeinsame Geschichte in der Übersicht, mit kurzem Rückblick.") },
            confirmButton = { Button(onClick = { confirmEnd = false; onEnd() }) { Text("Beenden") } },
            dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text("Weiterspielen") } },
        )
    }
}

/** Karte im Hauptchat: ein pausiertes Treffen fortsetzen oder beenden. Einmal je Öffnen, wegwischbar. */
@Composable
fun PausedMeetupCard(m: MeetupUi, onResume: () -> Unit, onEnd: () -> Unit, onDismiss: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text("${m.title} (${m.typeLabel}) ist pausiert.", style = MaterialTheme.typography.bodyMedium)
            if (m.location.isNotBlank()) Text("Zuletzt: ${m.location}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = onResume) { Text("Fortsetzen") }
                OutlinedButton(onClick = onEnd) { Text("Beenden") }
                TextButton(onClick = onDismiss) { Text("Später") }
            }
        }
    }
}

/** Startdialog: Vorlage wählen, Titel, Ausgangslage und Ton anpassen. Hinweis „erfunden, kein echtes Treffen“. */
@Composable
fun MeetupStartDialog(name: String, onStart: (ScenarioType, String, String, String) -> Unit, onDismiss: () -> Unit) {
    var type by remember { mutableStateOf(ScenarioType.CAFE) }
    var title by remember { mutableStateOf(ScenarioPrompt.template(ScenarioType.CAFE).title) }
    var setting by remember { mutableStateOf(ScenarioPrompt.template(ScenarioType.CAFE).setting) }
    var tone by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Gemeinsames Erlebnis mit $name") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ScenarioPrompt.TEMPLATES.forEach { t ->
                        FilterChip(
                            selected = type == t.type,
                            onClick = { type = t.type; title = t.title; setting = t.setting },
                            label = { Text(t.type.label) },
                        )
                    }
                }
                OutlinedTextField(title, { title = it.take(Scenario.MAX_TITLE) }, label = { Text("Titel") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(setting, { setting = it.take(Scenario.MAX_SETTING) }, label = { Text("Ausgangslage (optional)") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(tone, { tone = it.take(Scenario.MAX_TONE) }, label = { Text("Stimmung (optional, z. B. gemütlich)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text(ScenarioPrompt.FICTION_NOTICE, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { Button(enabled = title.isNotBlank(), onClick = { onStart(type, title, setting, tone) }) { Text("Starten") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

/**
 * Übersicht „Gemeinsame Erlebnisse“: laufend, pausiert, beendet, archiviert. Je Treffen der letzte Stand, der Rückblick
 * und die Ereignisse (bestätigen oder löschen), dazu Fortsetzen, Beenden, Archivieren, Wieder öffnen und Löschen.
 */
@Composable
fun MeetupListDialog(
    name: String,
    items: List<MeetupItem>,
    currentId: String?,
    onResume: (String) -> Unit,
    onAction: (String, ScenarioAction) -> Unit,
    onDelete: (String) -> Unit,
    onConfirmEvent: (String) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onDismiss: () -> Unit,
    onShareEvent: (memoryId: String, partnerId: String, witnessed: Boolean) -> Unit = { _, _, _ -> },
    learned: String? = null,
    onResetLearned: () -> Unit = {},
) {
    var confirmDelete by remember { mutableStateOf<MeetupItem?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Gemeinsame Erlebnisse mit $name") },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Alles hier ist erfunden: gemeinsame Geschichten, keine echten Treffen.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (learned != null) Text(learned, style = MaterialTheme.typography.labelSmall)
                if (items.isEmpty()) Text("Noch keine. Schreib zum Beispiel „Lass uns ins Café gehen“ oder starte eins über das Menü.")
                items.forEach { m ->
                    HorizontalDivider()
                    Text("${m.title} · ${m.typeLabel}", style = MaterialTheme.typography.titleSmall)
                    Text(statusLabel(m.status) + listOf(m.phaseLabel, m.location).filter { it.isNotBlank() }.joinToString(" · ", prefix = " · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (m.situation.isNotBlank()) Text("Zuletzt: ${m.situation}", style = MaterialTheme.typography.bodySmall)
                    if (m.summary.isNotBlank()) Text("Rückblick: ${m.summary}", style = MaterialTheme.typography.bodySmall)
                    m.events.forEach { e ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text((if (e.confirmed) "• " else "• (Vorschlag) ") + e.content, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            if (!e.confirmed) TextButton(onClick = { onConfirmEvent(e.memoryId) }) { Text("Stimmt") }
                            TextButton(onClick = { onDeleteEvent(e.memoryId) }) { Text("Löschen") }
                        }
                        // Drei Figuren Paket 3: nur bestätigte Ereignisse, nur an verbundene Figuren, nie automatisch.
                        if (e.confirmed) m.partners.forEach { (pid, pname) ->
                            if (m.knownBy[e.memoryId].orEmpty().contains(pid)) {
                                Text("  $pname weiß davon", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else Row(Modifier.horizontalScroll(rememberScrollState())) {
                                TextButton(onClick = { onShareEvent(e.memoryId, pid, false) }) { Text("$pname erfährt davon") }
                                TextButton(onClick = { onShareEvent(e.memoryId, pid, true) }) { Text("$pname war dabei") }
                            }
                        }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        when (m.status) {
                            ScenarioStatus.ACTIVE -> if (m.id != currentId) OutlinedButton(onClick = { onResume(m.id) }) { Text("Öffnen") }
                            ScenarioStatus.PAUSED -> {
                                Button(onClick = { onResume(m.id) }) { Text("Fortsetzen") }
                                OutlinedButton(onClick = { onAction(m.id, ScenarioAction.End) }) { Text("Beenden") }
                            }
                            ScenarioStatus.ENDED -> {
                                OutlinedButton(onClick = { onAction(m.id, ScenarioAction.Reopen) }) { Text("Wieder öffnen") }
                                OutlinedButton(onClick = { onAction(m.id, ScenarioAction.Archive) }) { Text("Archivieren") }
                            }
                            ScenarioStatus.ARCHIVED -> OutlinedButton(onClick = { onAction(m.id, ScenarioAction.Reopen) }) { Text("Wieder öffnen") }
                        }
                        if (m.id != currentId) TextButton(onClick = { confirmDelete = m }) { Text("Löschen") }
                    }
                }
            }
        },
        confirmButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Intuitive Chatsteuerung Phase 3: Gelerntes sichtbar und löschbar.
                if (learned != null) TextButton(onClick = onResetLearned) { Text("Gelerntes vergessen") }
                TextButton(onClick = onDismiss) { Text("Schließen") }
            }
        },
    )
    confirmDelete?.let { m ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("„${m.title}“ löschen?") },
            text = { Text("Nachrichten, Stand, Rückblick und Ereignisse dieses Treffens werden gelöscht. Das lässt sich nicht rückgängig machen.") },
            confirmButton = { Button(onClick = { confirmDelete = null; onDelete(m.id) }) { Text("Löschen") } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Abbrechen") } },
        )
    }
}

private fun statusLabel(s: ScenarioStatus) = when (s) {
    ScenarioStatus.ACTIVE -> "läuft"
    ScenarioStatus.PAUSED -> "pausiert"
    ScenarioStatus.ENDED -> "beendet"
    ScenarioStatus.ARCHIVED -> "archiviert"
}
