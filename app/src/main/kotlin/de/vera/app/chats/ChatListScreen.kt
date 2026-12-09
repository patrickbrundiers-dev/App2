package de.vera.app.chats

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.vera.ai.parser.ChatPreview
import de.vera.app.AppContainer
import de.vera.app.data.Directory
import de.vera.app.ui.VeraAvatar
import de.vera.character.CharacterIndex
import de.vera.core.model.CharacterId
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * Tab „Chats“ (docs/NAVIGATION_2_PHASE_A_B.md §4): eine Zeile je Figur mit Verlauf, angeheftet oben, dann neueste zuerst.
 * Vorschau und Zeit stammen aus der tatsächlich letzten Nachricht.
 */
@Composable
fun ChatListScreen(
    container: AppContainer,
    onOpenChat: (CharacterId) -> Unit,
    onOpenProfile: (CharacterId) -> Unit,
    onDiscover: () -> Unit,
    onClearChat: (CharacterId) -> Unit,
) {
    val list by container.characters.list.collectAsState()
    val avatars by container.characters.avatars.collectAsState()
    val data by container.directory.data.collectAsState()
    val nav by container.navPrefs.state.collectAsState()
    val unlocked by container.adultLock.unlocked.collectAsState()
    LaunchedEffect(Unit) { container.directory.refresh() }

    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf<Directory.ChatRow?>(null) }

    val rows = remember(list, data, nav) { Directory.chatRows(list, data, nav) }
    fun preview(r: Directory.ChatRow) = ChatPreview.of(r.summary.lastText, r.summary.lastFromUser, r.summary.lastIntimate, unlocked)
    val q = CharacterIndex.norm(query)
    val matching = rows.filter { r -> q.isEmpty() || CharacterIndex.norm(r.character.name + " " + preview(r)).contains(q) }
    val active = matching.filter { !it.archived }
    val archived = matching.filter { it.archived }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (showArchived) "Archiviert" else "Chats", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            if (showArchived) TextButton(onClick = { showArchived = false }) { Text("Zurück zu Chats") }
            else if (rows.isNotEmpty()) TextButton(onClick = { searching = !searching; if (!searching) query = "" }, modifier = Modifier.semantics { contentDescription = "Chats durchsuchen" }) { Text("🔍") }
        }
        if (searching) {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                placeholder = { Text("Name oder Nachricht") }, shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        val shown = if (showArchived) archived else active
        when {
            !data.loaded -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { Text("Lade Chats …", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            data.error != null && rows.isEmpty() -> Empty("Die Chats ließen sich nicht laden: ${data.error}", "Erneut versuchen") { container.directory.refreshAsync() }
            rows.isEmpty() -> Empty("💬\n\nNoch keine Gespräche.\nSuch dir jemanden aus, mit dem du reden möchtest.", "Charaktere entdecken", onDiscover)
            shown.isEmpty() && query.isNotBlank() -> Empty("Kein Chat passt zu „${query.trim()}“.", "Suche löschen") { query = "" }
            else -> LazyColumn(Modifier.fillMaxSize()) {
                items(shown, key = { it.character.id.value }) { r ->
                    ChatRowItem(
                        row = r,
                        preview = preview(r),
                        bitmap = avatars[r.character.id],
                        onOpen = { onOpenChat(r.character.id) },
                        onProfile = { onOpenProfile(r.character.id) },
                        onPin = { container.navPrefs.togglePinned(r.character.id.value) },
                        onArchive = { container.navPrefs.setArchived(r.character.id.value, !r.archived) },
                        onClear = { confirmClear = r },
                    )
                    HorizontalDivider(Modifier.padding(start = 84.dp), color = MaterialTheme.colorScheme.surfaceVariant)
                }
                if (!showArchived && archived.isNotEmpty()) item(key = "archiv") {
                    Row(
                        Modifier.fillMaxWidth().clickable { showArchived = true }.padding(horizontal = 16.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Archiviert (${archived.size})", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Text("›", style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
        }
    }

    confirmClear?.let { r ->
        val name = r.character.name
        AlertDialog(
            onDismissRequest = { confirmClear = null },
            title = { Text("Chatverlauf löschen?") },
            text = { Text("Der Chatverlauf mit $name wird gelöscht. Ihr Profil, ihr Gedächtnis, das Tagebuch und eure Beziehung bleiben. Erinnerungen löschst du unter Ich → Gedächtnis.") },
            confirmButton = { Button(onClick = { confirmClear = null; onClearChat(r.character.id) }) { Text("Verlauf löschen") } },
            dismissButton = { TextButton(onClick = { confirmClear = null }) { Text("Abbrechen") } },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatRowItem(
    row: Directory.ChatRow,
    preview: String,
    bitmap: android.graphics.Bitmap?,
    onOpen: () -> Unit,
    onProfile: () -> Unit,
    onPin: () -> Unit,
    onArchive: () -> Unit,
    onClear: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val name = row.character.name
    Box {
        Row(
            Modifier.fillMaxWidth()
                .combinedClickable(onClickLabel = "Chat mit $name öffnen", onClick = onOpen, onLongClick = { menu = true })
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VeraAvatar(bitmap, name, 52.dp)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        name + if (row.pinned) "  📌" else "",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (row.unread) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        formatTime(row.summary.lastAt),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (row.unread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        preview,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (row.unread) Box(Modifier.padding(start = 8.dp).size(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).semantics { contentDescription = "ungelesen" })
                }
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("Öffnen") }, onClick = { menu = false; onOpen() })
            DropdownMenuItem(text = { Text(if (row.pinned) "Lösen" else "Anheften") }, onClick = { menu = false; onPin() })
            DropdownMenuItem(text = { Text(if (row.archived) "Zurückholen" else "Archivieren") }, onClick = { menu = false; onArchive() })
            DropdownMenuItem(text = { Text("Profil ansehen") }, onClick = { menu = false; onProfile() })
            DropdownMenuItem(text = { Text("Verlauf löschen …", color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; onClear() })
        }
    }
}

@Composable
private fun Empty(text: String, action: String, onAction: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Button(onClick = onAction) { Text(action) }
    }
}

/** Heute: Uhrzeit, gestern: „Gestern“, letzte 6 Tage: Wochentag, sonst Datum. */
internal fun formatTime(at: Long?, zone: ZoneId = ZoneId.systemDefault(), today: LocalDate = LocalDate.now(zone)): String {
    if (at == null) return ""
    val t = Instant.ofEpochMilli(at).atZone(zone)
    val d = t.toLocalDate()
    return when {
        d == today -> t.format(DateTimeFormatter.ofPattern("HH:mm"))
        d == today.minusDays(1) -> "Gestern"
        d.isAfter(today.minusDays(7)) -> d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.GERMAN)
        d.year == today.year -> t.format(DateTimeFormatter.ofPattern("d. MMM", Locale.GERMAN))
        else -> t.format(DateTimeFormatter.ofPattern("dd.MM.yy"))
    }
}
