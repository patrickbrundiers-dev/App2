package de.vera.app.characters

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.vera.app.AppContainer
import de.vera.app.data.Directory
import de.vera.character.CharacterIndex
import de.vera.core.model.CharacterId
import kotlinx.coroutines.launch

/**
 * Tab „Charaktere“ (docs/NAVIGATION_2_PHASE_A_B.md §3): Kartenraster mit Suche, Filterchips und Sortierung.
 * Antippen öffnet das Profil, langes Drücken ein kleines Menü.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CharacterListScreen(
    container: AppContainer,
    onOpenProfile: (CharacterId) -> Unit,
    onOpenChat: (CharacterId) -> Unit,
    onOpenSettings: (CharacterId) -> Unit,
    onNew: () -> Unit,
    onDeleted: (CharacterId) -> Unit = {},
) {
    val list by container.characters.list.collectAsState()
    val avatars by container.characters.avatars.collectAsState()
    val data by container.directory.data.collectAsState()
    val nav by container.navPrefs.state.collectAsState()
    LaunchedEffect(Unit) { container.directory.refresh() }

    var query by rememberSaveable { mutableStateOf("") }
    var filterLabel by rememberSaveable { mutableStateOf(CharacterIndex.Filter.All.label) }
    var sortMenu by remember { mutableStateOf(false) }
    val now = remember(data) { System.currentTimeMillis() }

    val cards = remember(list, data, nav) { Directory.cards(list, data, nav) }
    val filters = remember(cards) { CharacterIndex.availableFilters(cards, now) }
    val filter = filters.firstOrNull { it.label == filterLabel } ?: CharacterIndex.Filter.All
    val shown = remember(cards, query, filter, nav.sort) { CharacterIndex.apply(cards, query, filter, nav.sort, now) }
    val gridState = rememberLazyGridState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var confirmDelete by remember { mutableStateOf<CharacterIndex.Card?>(null) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Charaktere", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            TextButton(
                onClick = { container.navPrefs.setListMode(!nav.listMode) },
                modifier = Modifier.semantics { contentDescription = if (nav.listMode) "Als Raster zeigen" else "Als Liste zeigen" },
            ) { Text(if (nav.listMode) "▦" else "☰") }
            Box {
                TextButton(onClick = { sortMenu = true }, modifier = Modifier.semantics { contentDescription = "Sortieren" }) { Text("⇅") }
                DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                    CharacterIndex.Sort.entries.forEach { s ->
                        DropdownMenuItem(
                            text = { Text((if (s == nav.sort) "✓ " else "    ") + s.label) },
                            onClick = { container.navPrefs.setSort(s); sortMenu = false },
                        )
                    }
                }
            }
            Box {
                var addMenu by remember { mutableStateOf(false) }
                TextButton(onClick = { addMenu = true }, modifier = Modifier.semantics { contentDescription = "Neuer Charakter" }) {
                    Text("＋", style = MaterialTheme.typography.titleLarge)
                }
                DropdownMenu(expanded = addMenu, onDismissRequest = { addMenu = false }) {
                    DropdownMenuItem(text = { Text("Neue Figur anlegen") }, onClick = { addMenu = false; onNew() })
                    // Mitgelieferte Figuren: werden als neue Figur angelegt, bestehende bleiben unverändert.
                    de.vera.character.BuiltInFigures.ALL.forEach { f ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text("Mitgeliefert: ${f.title}")
                                    Text(f.teaser, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            },
                            onClick = {
                                addMenu = false
                                scope.launch { val id = container.characters.addBuiltIn(f); container.directory.refresh(); onOpenProfile(id) }
                            },
                        )
                    }
                    // Drei Figuren Paket 2: Paare (Mara und Daniel) zusammen anlegen, mit Partnerschaft im Rollennetz.
                    de.vera.character.BuiltInFigures.PAIRS.forEach { (a, b) ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text("Mitgeliefert: ${a.character.name} und ${b.character.name} (Paar)")
                                    Text("Beide neu, als Paar verbunden. Jede Figur hat eigenen Chat und eigenes Gedächtnis.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            },
                            onClick = {
                                addMenu = false
                                scope.launch { val id = container.characters.addBuiltInPair(a, b); container.directory.refresh(); onOpenProfile(id) }
                            },
                        )
                    }
                }
            }
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("🔍 Name, Interesse, Beruf …") },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            trailingIcon = if (query.isNotEmpty()) ({ TextButton(onClick = { query = "" }) { Text("✕") } }) else null,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        )
        if (filters.size > 1) {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filters, key = { it.label }) { f ->
                    FilterChip(selected = f == filter, onClick = { filterLabel = f.label }, label = { Text(f.label) })
                }
            }
        }
        if (list.isNotEmpty()) {
            Text(
                "${shown.size} von ${cards.size} · ${nav.sort.label}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        when {
            !data.loaded && list.isEmpty() -> Placeholders()
            data.error != null && list.isEmpty() -> Message("Die Charaktere ließen sich nicht laden: ${data.error}", "Erneut versuchen") { container.directory.refreshAsync() }
            list.isEmpty() -> Message("Noch keine Charaktere.", "Charakter erstellen", onNew)
            shown.isEmpty() -> Message(
                if (query.isNotBlank()) "Nichts gefunden für „${query.trim()}“." else "Keine Charaktere in diesem Filter.",
                "Suche und Filter zurücksetzen",
            ) { query = ""; filterLabel = CharacterIndex.Filter.All.label }
            else -> BoxWithConstraints(Modifier.fillMaxSize()) {
                val columns = if (nav.listMode) 1 else if (maxWidth >= 600.dp) 3 else 2
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    state = gridState,
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(if (nav.listMode) 4.dp else 12.dp),
                ) {
                    items(shown, key = { it.id }) { card ->
                        val id = CharacterId(card.id)
                        var menu by remember { mutableStateOf(false) }
                        Box {
                            if (nav.listMode) CharacterRow(card, avatars[id], { onOpenProfile(id) }, { menu = true }) { container.navPrefs.toggleFavorite(card.id) }
                            else CharacterCard(
                                card = card,
                                bitmap = avatars[id],
                                onClick = { onOpenProfile(id) },
                                onLongClick = { menu = true },
                                onToggleFavorite = { container.navPrefs.toggleFavorite(card.id) },
                            )
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(text = { Text(if (card.entry.lastUsedAt != null) "Weiterchatten" else "Chat starten") }, onClick = { menu = false; onOpenChat(id) })
                                DropdownMenuItem(text = { Text(if (card.entry.favorite) "Aus Favoriten entfernen" else "Zu Favoriten") }, onClick = { menu = false; container.navPrefs.toggleFavorite(card.id) })
                                DropdownMenuItem(text = { Text("Bearbeiten") }, onClick = { menu = false; onOpenSettings(id) })
                                DropdownMenuItem(text = { Text("Duplizieren") }, onClick = { menu = false; scope.launch { container.characters.duplicate(id); container.directory.refresh() } })
                                if (cards.size > 1) DropdownMenuItem(
                                    text = { Text("Löschen …", color = MaterialTheme.colorScheme.error) },
                                    onClick = { menu = false; confirmDelete = card },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    confirmDelete?.let { card ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("${card.entry.name} löschen?") },
            text = { Text("Das löscht ${card.entry.name} vollständig: Profil, Bilder, Chatverlauf, Gedächtnis, Tagebuch und Beziehung. Das lässt sich nicht rückgängig machen. Nur den Chat leeren geht unter Chats.") },
            confirmButton = {
                Button(onClick = {
                    confirmDelete = null
                    val id = CharacterId(card.id)
                    scope.launch { container.characters.delete(id); onDeleted(id) }
                }) { Text("Endgültig löschen") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Abbrechen") } },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CharacterRow(card: CharacterIndex.Card, bitmap: Bitmap?, onClick: () -> Unit, onLongClick: () -> Unit, onToggleFavorite: () -> Unit) {
    val name = card.entry.name
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClickLabel = "Profil von $name öffnen", onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        de.vera.app.ui.VeraAvatar(bitmap, name, de.vera.app.ui.VeraDimens.avatarList)
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(name + (card.entry.age?.let { " · $it" } ?: ""), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val line = card.subtitle.ifEmpty { card.tags.joinToString(" · ") }
            if (line.isNotEmpty()) Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        TextButton(
            onClick = onToggleFavorite,
            modifier = Modifier.size(48.dp).semantics { contentDescription = if (card.entry.favorite) "Favorit entfernen" else "Als Favorit markieren" },
            contentPadding = PaddingValues(0.dp),
        ) { Text(if (card.entry.favorite) "★" else "☆", style = MaterialTheme.typography.titleLarge, color = if (card.entry.favorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CharacterCard(
    card: CharacterIndex.Card,
    bitmap: Bitmap?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val name = card.entry.name
    Box(
        Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(onClickLabel = "Profil von $name öffnen", onClick = onClick, onLongClick = onLongClick),
    ) {
        if (bitmap != null) {
            val image = remember(bitmap) { bitmap.asImageBitmap() }
            Image(image, contentDescription = "Bild von $name", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Text(
                name.take(1).uppercase(),
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Center),
            )
        }
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().aspectRatio(2f)
                .background(Brush.verticalGradient(listOf(Color.Transparent, de.vera.app.ui.VeraColorsExtra.cardScrim))),
        )
        Column(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
            Text(
                name + (card.entry.age?.let { " · $it" } ?: ""),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = de.vera.app.ui.VeraColorsExtra.onScrim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (card.subtitle.isNotEmpty()) {
                Text(card.subtitle, style = MaterialTheme.typography.labelMedium, color = de.vera.app.ui.VeraColorsExtra.onScrimSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        TextButton(
            onClick = onToggleFavorite,
            modifier = Modifier.align(Alignment.TopEnd).size(48.dp)
                .semantics { contentDescription = if (card.entry.favorite) "Favorit entfernen" else "Als Favorit markieren" },
            contentPadding = PaddingValues(0.dp),
        ) {
            Text(if (card.entry.favorite) "★" else "☆", style = MaterialTheme.typography.titleLarge, color = if (card.entry.favorite) MaterialTheme.colorScheme.secondary else Color.White)
        }
    }
}

@Composable
private fun Placeholders() {
    LazyVerticalGrid(columns = GridCells.Fixed(2), contentPadding = PaddingValues(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(4) { Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) }
    }
}

@Composable
internal fun Message(text: String, action: String, onAction: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = onAction) { Text(action) }
    }
}
