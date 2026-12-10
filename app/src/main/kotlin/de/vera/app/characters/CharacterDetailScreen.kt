package de.vera.app.characters

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import de.vera.app.AppContainer
import de.vera.app.data.Directory
import de.vera.app.settings.RelationshipOverview
import de.vera.app.ui.VeraAvatar
import de.vera.character.Category
import de.vera.character.CharacterIndex
import de.vera.character.CharacterSettings
import de.vera.core.model.CharacterId
import de.vera.relationship.state.RelationshipState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Profilseite (docs/NAVIGATION_2_PHASE_A_B.md §6): gleicher Aufbau aus Charakterliste, Chatliste und Chatkopf.
 * Nur lesen; einzig „Favorit“ schreibt (in NavPrefs). Prompt-Freitext, Regeln, Grenzen und 18+ erscheinen hier nie.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterDetailScreen(
    container: AppContainer,
    id: CharacterId,
    onBack: () -> Unit,
    onChat: () -> Unit,
    onSettings: () -> Unit,
    onRelationshipChanged: (RelationshipState) -> Unit = {},
) {
    val list by container.characters.list.collectAsState()
    val avatars by container.characters.avatars.collectAsState()
    val data by container.directory.data.collectAsState()
    val nav by container.navPrefs.state.collectAsState()
    val record = list.firstOrNull { it.id == id }
    if (record == null) {
        // Figur wurde gelöscht (z. B. in der Zentrale): nichts anzeigen, zurück.
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val romance = container.intimacy.settings.collectAsState().value.romanceEnabled
    var relationship by remember(id) { mutableStateOf<RelationshipState?>(null) }
    LaunchedEffect(id, romance) {
        container.directory.refresh()
        relationship = runCatching { container.database.use { h -> h.relationship.engine.current(id, romance).display } }.getOrNull()
    }
    val settings = data.settings[id] ?: CharacterSettings()
    val card = remember(record, data, nav) { Directory.cards(listOf(record), data, nav).first() }
    val summary = data.summaries[id]
    val messages = summary?.messageCount ?: 0
    val favorite = id.value in nav.favorites
    val bitmap = avatars[id]
    var fullImage by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = "Zurück" }) { Text("←", style = MaterialTheme.typography.titleLarge) }
            Box(Modifier.weight(1f))
            TextButton(
                onClick = { container.navPrefs.toggleFavorite(id.value) },
                modifier = Modifier.semantics { contentDescription = if (favorite) "Favorit entfernen" else "Als Favorit markieren" },
            ) { Text(if (favorite) "★" else "☆", style = MaterialTheme.typography.titleLarge, color = if (favorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface) }
            Box {
                TextButton(onClick = { menu = true }, modifier = Modifier.semantics { contentDescription = "Mehr" }) { Text("⋮", style = MaterialTheme.typography.titleLarge) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Einstellungen") }, onClick = { menu = false; onSettings() })
                }
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            VeraAvatar(bitmap, record.name, 128.dp, Modifier.clickable(enabled = bitmap != null, onClickLabel = "Bild groß ansehen") { fullImage = true })
            Text(record.name + (record.age?.let { " · $it" } ?: ""), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            if (card.subtitle.isNotEmpty()) Text(card.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            if (card.tags.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                    card.tags.forEach { AssistChip(onClick = {}, label = { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) }) }
                }
            }
            // Nur echte Zahlen (Auftrag §2.4: keine erfundenen Bewertungen).
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Stat("$messages", if (messages == 1) "Nachricht" else "Nachrichten")
                val since = summary?.firstAt ?: data.createdAt[id]
                if (since != null) Stat(formatDate(since), "seit")
                relationship?.let { Stat(it.stage.label, "Beziehung") }
            }
            // Chat-Einstieg: Intro (Ausgangssituation) nur hier auf der Profilseite, nie als Chatnachricht.
            de.vera.character.Opening.intro(settings, record.name, record.userAddress)?.let { intro ->
                Section(intro.title ?: "Ausgangssituation", listOf(intro.text))
            }
            GallerySection(container, id, record.name)
            val p = record.profile
            Section("Über sie", listOfNotNull(
                p.backstory.takeIf { it.isNotBlank() }?.let { "Wie ihr euch kennt: $it" },
                p.appearance.takeIf { it.isNotBlank() }?.let { "Aussehen: $it" },
                p.job.takeIf { it.isNotBlank() }?.let { "Beruf: $it" },
                p.origin.takeIf { it.isNotBlank() }?.let { "Herkunft: $it" },
            ))
            Section("Persönlichkeit", listOf(CharacterIndex.labels(settings, Category.PERSONALITY).joinToString(", ")).filter { it.isNotBlank() })
            Section("Interessen", listOfNotNull(
                CharacterIndex.labels(settings, Category.INTERESTS).joinToString(", ").takeIf { it.isNotBlank() },
                p.hobbies.takeIf { it.isNotBlank() }?.let { "Hobbys: $it" },
            ))
            Section("So spricht sie", listOf(CharacterIndex.labels(settings, Category.COMMUNICATION).joinToString(", ")).filter { it.isNotBlank() })
            if (relationship != null) {
                // Beziehungsübersicht aus Beziehungssystem 2.0 Phase 5 (ADR-043): Worte, Geschichte, Vorschläge; Werte nur auf Wunsch.
                SectionCard("Ihr zwei") {
                    RelationshipOverview(container, id, romance, record.name, onChanged = { r -> relationship = r; onRelationshipChanged(r) })
                }
            }
            // Chatverlauf 2.0 (ADR-048, D2): Termine und Vorhaben aus dem Chat, zugeklappt, mit „erledigt“ und „löschen“.
            OpenPointsSection(container, id, record.name)
            Box(Modifier.padding(bottom = 8.dp))
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onChat, modifier = Modifier.weight(1f)) { Text(if (messages > 0) "Weiterchatten" else "Chat starten") }
            OutlinedButton(onClick = onSettings) { Text("Einstellungen") }
        }
    }

    if (fullImage && bitmap != null) {
        Dialog(onDismissRequest = { fullImage = false }) {
            val image = remember(bitmap) { bitmap.asImageBitmap() }
            Image(
                image, contentDescription = "Bild von ${record.name}", contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().clickable { fullImage = false },
            )
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Abschnitt mit „mehr“: zeigt erst 4 Zeilen. Leere Abschnitte entfallen. */
@Composable
private fun Section(title: String, lines: List<String>) {
    if (lines.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }
    SectionCard(title) {
        val text = lines.joinToString("\n")
        Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = if (expanded) Int.MAX_VALUE else 4, overflow = TextOverflow.Ellipsis)
        if (!expanded && (text.length > 160 || lines.size > 4)) TextButton(onClick = { expanded = true }) { Text("mehr") }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

private fun formatDate(at: Long): String =
    Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d. MMM yy", Locale.GERMAN))
