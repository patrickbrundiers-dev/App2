package de.vera.app.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.vera.app.AppContainer
import de.vera.app.data.Directory
import de.vera.app.ui.VeraAvatar
import de.vera.app.ui.VeraDimens
import de.vera.character.CharacterIndex
import de.vera.core.model.CharacterId

/** Abschnitte der Startseite; ausblendbar (Navigation 3.0 §3.2). */
enum class HomeSection(val label: String) { CONTINUE("Weiterchatten"), RECENT("Zuletzt verwendet"), FAVORITES("Favoriten"), NEW("Neu hinzugefügt") }

/**
 * Home (Navigation 3.0 §3): Weiterchatten, zuletzt verwendete, favorisierte und neue Figuren, Schnellzugriffe.
 * Abschnitte erscheinen nur mit Daten. Keine erfundenen Aktivitätswerte.
 */
@Composable
fun HomeScreen(
    container: AppContainer,
    onOpenChat: (CharacterId) -> Unit,
    onOpenProfile: (CharacterId) -> Unit,
    onAllCharacters: () -> Unit,
    onAllChats: () -> Unit,
    onNewCharacter: () -> Unit,
) {
    val list by container.characters.list.collectAsState()
    val avatars by container.characters.avatars.collectAsState()
    val data by container.directory.data.collectAsState()
    val nav by container.navPrefs.state.collectAsState()
    val unlocked by container.adultLock.unlocked.collectAsState()
    LaunchedEffect(Unit) { container.directory.refresh() }
    var customize by remember { mutableStateOf(false) }

    val now = remember(data) { System.currentTimeMillis() }
    val cards = remember(list, data, nav) { Directory.cards(list, data, nav) }
    val last = remember(list, data, nav) { Directory.chatRows(list, data, nav).firstOrNull { !it.archived } }
    val recent = remember(cards) { CharacterIndex.apply(cards.filter { it.entry.lastUsedAt != null }, "", CharacterIndex.Filter.All, CharacterIndex.Sort.RECENT, now).take(12) }
    val favorites = remember(cards) { CharacterIndex.apply(cards, "", CharacterIndex.Filter.Favorites, CharacterIndex.Sort.RECENT, now) }
    val newest = remember(cards) {
        if (cards.size < 2) emptyList()
        else CharacterIndex.apply(cards, "", CharacterIndex.Filter.All, CharacterIndex.Sort.ADDED, now).filter { now - it.entry.createdAt < NEW_WINDOW_MS }.take(8)
    }
    fun visible(s: HomeSection) = s.name !in nav.homeHidden

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(start = VeraDimens.screen, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("VERA", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                if (list.isNotEmpty()) TextButton(onClick = { customize = true }, modifier = Modifier.semantics { contentDescription = "Startseite anpassen" }) { Text("✎") }
            }
        }
        if (data.loaded && list.isEmpty()) {
            item {
                Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("Willkommen. Leg deinen ersten Charakter an, dann kann es losgehen.", textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = onNewCharacter) { Text("Charakter erstellen") }
                }
            }
        }
        if (last != null && visible(HomeSection.CONTINUE)) item {
            val name = last.character.name
            Card(
                Modifier.fillMaxWidth().padding(horizontal = VeraDimens.screen)
                    .clickable(role = Role.Button, onClickLabel = "Chat mit $name fortsetzen") { onOpenChat(last.character.id) },
                shape = RoundedCornerShape(VeraDimens.cardRadius),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    VeraAvatar(avatars[last.character.id], name, 56.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Weiterchatten mit $name", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            Directory.preview(last, unlocked, nav.hidePreviews),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text("›", style = MaterialTheme.typography.headlineSmall)
                }
            }
        }
        if (recent.isNotEmpty() && visible(HomeSection.RECENT)) item { Strip(HomeSection.RECENT.label, recent, avatars, onOpenProfile) }
        if (favorites.isNotEmpty() && visible(HomeSection.FAVORITES)) item { Strip(HomeSection.FAVORITES.label, favorites, avatars, onOpenProfile) }
        if (newest.isNotEmpty() && visible(HomeSection.NEW)) item { Strip(HomeSection.NEW.label, newest, avatars, onOpenProfile) }
        if (list.isNotEmpty()) item {
            Row(Modifier.fillMaxWidth().padding(horizontal = VeraDimens.screen), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onAllCharacters, modifier = Modifier.weight(1f)) { Text("Charaktere") }
                OutlinedButton(onClick = onAllChats, modifier = Modifier.weight(1f)) { Text("Chats") }
                OutlinedButton(onClick = onNewCharacter, modifier = Modifier.semantics { contentDescription = "Neuer Charakter" }) { Text("＋") }
            }
        }
    }

    if (customize) {
        AlertDialog(
            onDismissRequest = { customize = false },
            title = { Text("Startseite anpassen") },
            text = {
                Column {
                    HomeSection.entries.forEach { s ->
                        Row(
                            Modifier.fillMaxWidth().clickable { container.navPrefs.setHomeSection(s.name, !visible(s)) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = visible(s), onCheckedChange = { container.navPrefs.setHomeSection(s.name, it) })
                            Text(s.label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { customize = false }) { Text("Fertig") } },
        )
    }
}

@Composable
private fun Strip(
    title: String,
    cards: List<CharacterIndex.Card>,
    avatars: Map<CharacterId, android.graphics.Bitmap>,
    onOpen: (CharacterId) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = VeraDimens.screen))
        LazyRow(contentPadding = PaddingValues(horizontal = VeraDimens.screen), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(cards, key = { it.id }) { c ->
                val id = CharacterId(c.id)
                Column(
                    Modifier.widthIn(max = 80.dp).clickable(role = Role.Button, onClickLabel = "Profil von ${c.entry.name} öffnen") { onOpen(id) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    VeraAvatar(avatars[id], c.entry.name, 64.dp)
                    Text(c.entry.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private const val NEW_WINDOW_MS = 14L * 24 * 60 * 60 * 1000
