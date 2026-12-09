package de.vera.app.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.vera.app.AppContainer
import de.vera.memory.Confirmation
import de.vera.memory.MemoryCandidate
import de.vera.memory.MemoryItem
import de.vera.memory.MemoryOrigin
import de.vera.memory.MemoryPrompt
import de.vera.memory.MemoryScope
import de.vera.memory.MemoryType
import de.vera.memory.ProposalResult
import de.vera.memory.SourceType
import de.vera.memory.TextNormalizer
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/** „Was VERA über dich weiß“ (Detailplan §12): ansehen, korrigieren, als wichtig markieren, löschen. */
@Composable
fun MemoryScreen(container: AppContainer, onBack: () -> Unit) {
    val activeId by container.characters.activeId.collectAsState()
    val list by container.characters.list.collectAsState()
    val name = list.firstOrNull { it.id == activeId }?.name ?: "VERA"
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<MemoryItem>>(emptyList()) }
    var intimate by remember { mutableIntStateOf(0) }
    var styleCount by remember { mutableIntStateOf(0) }
    var newFact by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var confirmAll by remember { mutableStateOf(false) }
    var reloadTick by remember { mutableIntStateOf(0) }
    var diary by remember { mutableStateOf<List<de.vera.memory.DiaryRepository.Entry>>(emptyList()) }
    var showDiary by remember { mutableStateOf(false) }

    LaunchedEffect(activeId, reloadTick) {
        val r = container.database.use { h -> Triple(h.memory.list(activeId), h.memory.countIntimate(activeId), h.style.count(activeId)) }
        items = r.first
        intimate = r.second
        styleCount = r.third
        diary = container.database.use { it.diary.list(activeId) }
    }
    fun act(block: suspend () -> Unit) = scope.launch { block(); reloadTick++ }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        TextButton(onClick = onBack) { Text("← Zurück") }
        Text("Gedächtnis von $name", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Das merkt sich $name aus euren Gesprächen. Nur Dinge, die du selbst gesagt hast, gelten als bestätigt. " +
                "Gelöschtes ist sofort und vollständig weg. Im Rollenspiel wird nichts als Tatsache über dich gespeichert.",
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(newFact, { newFact = it }, label = { Text("Merk dir …") }, singleLine = true, modifier = Modifier.weight(1f))
            Button(enabled = newFact.isNotBlank(), onClick = {
                val text = newFact.trim()
                newFact = ""
                act {
                    val r = container.database.use { h ->
                        h.memory.propose(
                            MemoryCandidate(
                                activeId, MemoryType.FACT, MemoryScope.USER_REAL, text,
                                "user.notiz.${TextNormalizer.key(text).take(60)}", SourceType.USER_EXPLICIT, MemoryOrigin.USER_STATED,
                                confirmation = Confirmation.CONFIRMED, confidence = 1.0, importance = 0.8,
                            ),
                        )
                    }
                    message = if (r is ProposalResult.Rejected) "Nicht gespeichert: ${r.reason}" else null
                }
            }) { Text("Speichern") }
        }
        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (showDiary) OutlinedButton(onClick = { showDiary = false }) { Text("Fakten (${items.size})") }
            else Button(onClick = {}) { Text("Fakten (${items.size})") }
            if (showDiary) Button(onClick = {}) { Text("Tagebuch (${diary.size})") }
            else OutlinedButton(onClick = { showDiary = true }) { Text("Tagebuch (${diary.size})") }
        }
        if (showDiary) {
            Text(
                "$name schreibt nach längeren Gesprächen einen kurzen Eintrag, damit sie sich an Erlebnisse erinnert. Intime Szenen und Rollenspiele kommen nicht hinein.",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (diary.isEmpty()) Text("Noch keine Einträge.", modifier = Modifier.padding(vertical = 16.dp))
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(diary, key = { it.id }) { e ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(e.day.toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(e.summary)
                            TextButton(onClick = { act { container.database.use { it.diary.delete(e.id) } } }) { Text("Löschen") }
                        }
                    }
                }
            }
            if (diary.isNotEmpty()) OutlinedButton(onClick = { act { container.database.use { it.diary.deleteAll(activeId) } } }, modifier = Modifier.fillMaxWidth()) { Text("Tagebuch löschen") }
        } else {
        if (items.isEmpty()) Text("Noch nichts gespeichert.", modifier = Modifier.padding(vertical = 16.dp))
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(items, key = { it.memoryId }) { item ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(MemoryPrompt.lines(listOf(item)).firstOrNull() ?: item.content)
                        val date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(item.updatedAt))
                        val status = when {
                            item.confirmation == Confirmation.DISPUTED -> " · als falsch markiert, wird nicht verwendet"
                            item.importance >= 0.85 -> " · wichtig"
                            else -> ""
                        }
                        Text("$date · ${item.retrievalCount}× verwendet$status", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (item.confirmation == Confirmation.DISPUTED) {
                                TextButton(onClick = { act { container.database.use { it.memory.confirm(item.memoryId) } } }) { Text("Stimmt doch") }
                            } else {
                                TextButton(onClick = { act { container.database.use { it.memory.markDisputed(item.memoryId) } } }) { Text("Stimmt nicht") }
                            }
                            TextButton(onClick = { act { container.database.use { it.memory.setImportant(item.memoryId, item.importance < 0.85) } } }) {
                                Text(if (item.importance >= 0.85) "Nicht wichtig" else "Wichtig")
                            }
                            TextButton(onClick = { act { container.database.use { it.memory.delete(item.memoryId) } } }) { Text("Löschen") }
                        }
                    }
                }
            }
        }
        if (intimate > 0) {
            OutlinedButton(onClick = { act { container.database.use { it.memory.clearIntimate(activeId) } } }, modifier = Modifier.fillMaxWidth()) {
                Text("Intime Erinnerungen löschen ($intimate)")
            }
        }
        if (styleCount > 0) {
            OutlinedButton(onClick = { act { container.database.use { it.style.clear(activeId) } } }, modifier = Modifier.fillMaxWidth()) {
                Text("Gelernten Stil zurücksetzen ($styleCount Rückmeldungen)")
            }
        }
        if (items.isNotEmpty() || intimate > 0) {
            OutlinedButton(onClick = { confirmAll = true }, modifier = Modifier.fillMaxWidth()) { Text("Alles vergessen") }
        }
        }
    }

    if (confirmAll) {
        AlertDialog(
            onDismissRequest = { confirmAll = false },
            title = { Text("Alles vergessen?") },
            text = { Text("$name vergisst alles, was sie über dich gespeichert hat. Der Chatverlauf bleibt. Das lässt sich nicht rückgängig machen.") },
            confirmButton = { TextButton(onClick = { confirmAll = false; act { container.database.use { it.memory.deleteAll(activeId) } } }) { Text("Alles vergessen") } },
            dismissButton = { TextButton(onClick = { confirmAll = false }) { Text("Abbrechen") } },
        )
    }
}
