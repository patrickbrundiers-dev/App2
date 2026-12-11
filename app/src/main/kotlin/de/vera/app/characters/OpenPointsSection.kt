package de.vera.app.characters

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.vera.app.AppContainer
import de.vera.conversation.TimeLens
import de.vera.core.model.CharacterId
import de.vera.memory.ChatEventStore
import kotlinx.coroutines.launch

/**
 * „Offene Punkte“ auf der Profilseite (Chatverlauf 2.0 Phase D, Entscheidung D2, ADR-048): Termine, Vorhaben, Neuigkeiten
 * und Zusagen, die sich die Figur aus dem Chat notiert hat. Standardmäßig zugeklappt. Je Punkt „erledigt“ und „löschen“.
 * Nur Punkte aus dem Handy-Chat; Fiktion aus Rollenspiel und Treffen gibt es hier nicht.
 */
@Composable
fun OpenPointsSection(container: AppContainer, id: CharacterId, name: String) {
    var open by remember(id) { mutableStateOf(false) }
    var items by remember(id) { mutableStateOf<List<ChatEventStore.Event>>(emptyList()) }
    var version by remember(id) { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(id, open, version) {
        if (open) items = runCatching { container.database.use { h -> ChatEventStore(h.db).open(id) } }.getOrDefault(emptyList())
    }
    fun act(block: (ChatEventStore) -> Unit) = scope.launch {
        runCatching { container.database.use { h -> block(ChatEventStore(h.db)) } }
        version++
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Offene Punkte", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                TextButton(onClick = { open = !open }) { Text(if (open) "Zuklappen" else "Anzeigen") }
            }
            if (!open) {
                Text("Termine und Vorhaben, die $name sich aus euren Chats gemerkt hat.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else if (items.isEmpty()) {
                Text("Gerade nichts offen.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                val now = System.currentTimeMillis()
                items.forEach { e ->
                    Column(Modifier.fillMaxWidth()) {
                        val whenText = e.occursAt?.let { TimeLens.relativeDayAny(it, now) } ?: "ohne Datum"
                        Text("${e.type.label} · $whenText", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(e.summary, style = MaterialTheme.typography.bodyMedium)
                        Row {
                            TextButton(onClick = { act { it.setStatus(e.id, ChatEventStore.Status.DONE) } }) { Text("Erledigt") }
                            TextButton(onClick = { act { it.delete(e.id) } }) { Text("Löschen") }
                        }
                    }
                }
            }
        }
    }
}
