package de.vera.app.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import androidx.compose.material3.Card
import de.vera.app.AppContainer
import de.vera.character.Catalog
import de.vera.character.Category
import de.vera.character.CharacterSettings
import de.vera.character.ImportResult
import de.vera.character.Page
import de.vera.character.ProfileCompiler
import de.vera.core.model.CharacterId
import kotlinx.coroutines.launch

/**
 * Profil eines Charakters. [characterId] null = neuer Charakter.
 * Charaktere sind immer erwachsen (Master §19.2): Alter unter 18 lehnt die App ab.
 */
@Composable
fun CharacterEditScreen(container: AppContainer, characterId: CharacterId?, onDone: () -> Unit) {
    val chars = container.characters
    val list by chars.list.collectAsState()
    val avatars by chars.avatars.collectAsState()
    val original = remember(characterId) { characterId?.let { id -> list.firstOrNull { it.id == id } } ?: chars.draft() }
    val isNew = characterId == null || list.none { it.id == characterId }
    var name by rememberSaveable { mutableStateOf(original.name) }
    var description by rememberSaveable { mutableStateOf(original.description) }
    var address by rememberSaveable { mutableStateOf(original.userAddress.orEmpty()) }
    var age by rememberSaveable { mutableStateOf(original.age?.toString().orEmpty()) }
    var appearance by rememberSaveable { mutableStateOf(original.profile.appearance) }
    var origin by rememberSaveable { mutableStateOf(original.profile.origin) }
    var job by rememberSaveable { mutableStateOf(original.profile.job) }
    var hobbies by rememberSaveable { mutableStateOf(original.profile.hobbies) }
    var backstory by rememberSaveable { mutableStateOf(original.profile.backstory) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val saved = list.any { it.id == original.id }

    // Charaktereditor 2.0 (ADR-038): Einstellungen je Figur, 7 Seiten.
    var settings by remember { mutableStateOf(CharacterSettings()) }
    var loadedSettings by remember { mutableStateOf(CharacterSettings()) }
    var pageName by rememberSaveable { mutableStateOf<String?>(null) }
    val page = pageName?.let { n -> Page.entries.firstOrNull { it.name == n } }
    var showPresets by remember { mutableStateOf(false) }
    var showVersions by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<String?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    androidx.compose.runtime.LaunchedEffect(original.id) {
        if (!isNew) chars.settings(original.id).also { settings = it; loadedSettings = it }
    }
    val romanceAllowed = container.intimacy.settings.collectAsState().value.romanceEnabled
    val compiled = remember(settings, romanceAllowed) { ProfileCompiler.compile(settings, ProfileCompiler.Context(romanceAllowed = romanceAllowed)) }
    var baseline by remember { mutableStateOf(original) }
    val dirty = settings != loadedSettings || name != baseline.name || description != baseline.description ||
        address != baseline.userAddress.orEmpty() || age != baseline.age?.toString().orEmpty() ||
        appearance != baseline.profile.appearance || origin != baseline.profile.origin || job != baseline.profile.job ||
        hobbies != baseline.profile.hobbies || backstory != baseline.profile.backstory
    BackHandler(enabled = page != null || dirty) {
        if (page != null) pageName = null else confirmLeave = true
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch { info = if (chars.export(original.id, uri)) "Figur exportiert (ohne Gedächtnis, Verlauf und Bilder)." else "Export fehlgeschlagen." }
    }

    val expressions by chars.expressions.collectAsState()
    var pendingExpression by remember { mutableStateOf<de.vera.app.data.Expression?>(null) }
    val expressionPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val e = pendingExpression
        if (uri != null && e != null) scope.launch { if (!chars.importExpression(original.id, e, uri)) error = "Das Bild konnte nicht gelesen werden." }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { if (!chars.importAvatar(original.id, uri)) error = "Das Bild konnte nicht gelesen werden." }
    }

    fun validated(): de.vera.memory.CharacterRecord? {
        val ageValue = age.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
        return when {
            name.isBlank() -> { error = "Bitte einen Namen eingeben."; null }
            age.isNotBlank() && ageValue == null -> { error = "Alter bitte als Zahl."; null }
            ageValue != null && ageValue < 18 -> { error = "Charaktere sind immer erwachsen (mindestens 18)."; null }
            else -> original.copy(
                name = name.trim(), description = description.trim(), userAddress = address.trim().ifBlank { null }, age = ageValue,
                profile = de.vera.memory.CharacterProfile(appearance.trim(), origin.trim(), job.trim(), hobbies.trim(), backstory.trim()),
            )
        }
    }

    fun saveAll(thenDone: Boolean) {
        val c = validated() ?: return
        scope.launch {
            runCatching { chars.saveAll(c, settings) }.onSuccess {
                loadedSettings = settings
                baseline = c
                chars.select(c.id)
                if (thenDone) onDone() else info = "Gespeichert."
            }.onFailure { error = it.message }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = { if (page != null) pageName = null else if (dirty) confirmLeave = true else onDone() }) {
            Text(if (page != null) "← Übersicht" else "← Zurück")
        }
        when (page) {
            null, Page.OVERVIEW -> {
                Text(if (isNew) "Neuer Charakter" else "Profil", style = MaterialTheme.typography.headlineSmall)
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(160.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                        val bmp = avatars[original.id]
                        if (bmp != null) Image(bmp.asImageBitmap(), contentDescription = "Bild", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        else Text("Kein Bild", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            // Ein neuer Charakter wird vor dem Bild gespeichert, damit das Bild zugeordnet werden kann.
                            scope.launch {
                                if (!saved) { val c = validated() ?: return@launch; chars.save(c) }
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        }) { Text(if (avatars[original.id] == null) "Bild auswählen" else "Bild ändern") }
                        if (avatars[original.id] != null) TextButton(onClick = { scope.launch { chars.removeAvatar(original.id) } }) { Text("Entfernen") }
                    }
                }
                if (saved && avatars[original.id] != null) {
                    Text("Weitere Bilder (Gesichtsausdrücke)", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Optional. Das Bild im Chat wechselt passend zur Stimmung. Fehlt ein Ausdruck, bleibt das Hauptbild.",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        de.vera.app.data.Expression.entries.forEach { e ->
                            val img = expressions[original.id]?.get(e)
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable { pendingExpression = e; expressionPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (img != null) Image(img.asImageBitmap(), contentDescription = e.label, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    else Text("+", style = MaterialTheme.typography.headlineSmall)
                                }
                                Text(e.label, style = MaterialTheme.typography.labelSmall)
                                if (img != null) TextButton(onClick = { scope.launch { chars.removeExpression(original.id, e) } }) { Text("Entfernen", style = MaterialTheme.typography.labelSmall) }
                            }
                        }
                    }
                }
                OutlinedTextField(name, { name = it; error = null }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    age, { age = it.filter(Char::isDigit).take(3); error = null }, label = { Text("Alter (mindestens 18)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Vorlage: " + (de.vera.character.Presets.find(settings.presetId)?.name ?: "keine"),
                        style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { showPresets = true }) { Text("Vorlage wählen") }
                }
                OutlinedTextField(
                    search, { search = it }, label = { Text("Einstellung suchen") }, placeholder = { Text("z. B. Emojis, Humor, Kaffee") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                Catalog.search(search).take(8).forEach { d ->
                    Text(
                        "${d.label}  ·  ${d.category.page.label} › ${d.category.label}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.fillMaxWidth().clickable { pageName = d.category.page.name; search = "" }.padding(vertical = 6.dp),
                    )
                }
                val pages = Page.entries.filter { it != Page.OVERVIEW && it != Page.PROTECTED }
                val done = pages.count { p -> Catalog.of(p).any { c -> Catalog.of(c).any { settings.value(it.key) != null } } || (p == Page.RULES && settings.rules.isNotEmpty()) }
                Text("Eingestellt: $done von ${pages.size} Seiten (alles freiwillig)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                pages.forEach { p ->
                    Card(Modifier.fillMaxWidth().clickable { pageName = p.name }) {
                        Column(Modifier.padding(12.dp)) {
                            Text(p.label, style = MaterialTheme.typography.titleMedium)
                            Text(p.about, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Text(
                    "Geschützt (18+): kommt mit dem Erwachsenenbereich, nur nach Freigabe und Fingerabdruck.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ConflictList(compiled)
                if (saved) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = {
                            scope.launch { info = if (chars.duplicate(original.id) != null) "Kopie angelegt (ohne Bild, Verlauf und Gedächtnis)." else "Kopieren fehlgeschlagen." }
                        }) { Text("Duplizieren") }
                        TextButton(onClick = { exporter.launch("${original.name.ifBlank { "figur" }}.vera-figur") }) { Text("Exportieren") }
                        TextButton(onClick = { showVersions = true }) { Text("Frühere Version") }
                    }
                }
                Text(
                    "Jeder Charakter hat seinen eigenen Verlauf und sein eigenes Gedächtnis. Ohne Altersangabe bleibt der Intimmodus gesperrt.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Page.WHO -> {
                Text(page.label, style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(
                    description, { description = it }, label = { Text("Eigene Worte (Persönlichkeit und Art)") },
                    placeholder = { Text("z. B. ruhig, neugierig, trockener Humor, mag Bücher") }, minLines = 3, maxLines = 8, modifier = Modifier.fillMaxWidth(),
                )
                listOf(Category.BASE_TYPE, Category.PERSONALITY, Category.THINKING, Category.VALUES).forEach { CategorySection(it, settings, { s -> settings = s }) }
            }
            Page.SPEAKS -> {
                Text(page.label, style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(address, { address = it }, label = { Text("Wie soll sie dich nennen? (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                listOf(Category.COMMUNICATION, Category.EMOTIONS, Category.HUMOR, Category.INITIATIVE).forEach { CategorySection(it, settings, { s -> settings = s }) }
            }
            Page.LIFE -> {
                Text(page.label, style = MaterialTheme.typography.headlineSmall)
                Text("Steckbrief", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Alles freiwillig. Sie hält sich daran und erfindet nichts, was dem widerspricht.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ProfileField(appearance, { appearance = it }, "Aussehen", "z. B. schlank, lange dunkle Haare, braune Augen")
                ProfileField(origin, { origin = it }, "Herkunft und Wohnort", "z. B. italienische Wurzeln, wohnt in Köln")
                ProfileField(job, { job = it }, "Beruf", "z. B. Brautmodenberaterin")
                ProfileField(hobbies, { hobbies = it }, "Hobbys", "z. B. Flohmärkte, sonntags bei ihrer Oma essen", lines = 2)
                listOf(Category.INTERESTS, Category.HABITS).forEach { CategorySection(it, settings, { s -> settings = s }) }
            }
            Page.US -> {
                Text(page.label, style = MaterialTheme.typography.headlineSmall)
                ProfileField(backstory, { backstory = it }, "Wie ihr euch kennt", "z. B. Sie hat sich bei der Nummer vertan und dir geschrieben.", lines = 3)
                if (saved) RelationshipSection(container, original.id)
                CategorySection(Category.CLOSENESS, settings, { s -> settings = s })
                CategorySection(Category.CONFLICT, settings, { s -> settings = s })
                CategorySection(
                    Category.ROMANCE, settings, { s -> settings = s },
                    note = if (!romanceAllowed) "Romantik ist unter ⚙ „Nähe und Intimmodus“ aus. Diese Werte wirken erst, wenn du sie dort erlaubst." else null,
                )
            }
            Page.RULES -> {
                Text(page.label, style = MaterialTheme.typography.headlineSmall)
                RulesSection(settings) { s -> settings = s }
                CategorySection(Category.BOUNDARIES, settings, { s -> settings = s })
                CategorySection(Category.ROLEPLAY, settings, { s -> settings = s })
            }
            Page.PROTECTED -> Unit
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        info?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        Button(onClick = { saveAll(thenDone = page == null) }, modifier = Modifier.fillMaxWidth()) { Text("Speichern") }
        if (page == null && saved && list.size > 1) {
            OutlinedButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) { Text("Charakter löschen") }
        }
    }

    if (showPresets) {
        PresetDialog(
            onPick = { p ->
                // Werte der Vorlage, eigene Regeln bleiben. Freitext nur füllen, wenn er leer ist.
                settings = p.settings.copy(rules = p.settings.rules + settings.rules.filter { it.source == de.vera.character.Source.USER })
                if (description.isBlank()) description = p.description
                showPresets = false
            },
            onDismiss = { showPresets = false },
        )
    }
    if (showVersions) VersionsDialog(container, original.id, onRestored = {
        showVersions = false
        onDone() // Felder neu laden: Profil danach wieder öffnen.
    }, onDismiss = { showVersions = false })
    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("Änderungen speichern?") },
            text = { Text("Du hast Änderungen, die noch nicht gespeichert sind.") },
            confirmButton = { TextButton(onClick = { confirmLeave = false; saveAll(thenDone = true) }) { Text("Speichern") } },
            dismissButton = { TextButton(onClick = { confirmLeave = false; onDone() }) { Text("Verwerfen") } },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("${original.name} löschen?") },
            text = { Text("Bild, Profil, alle Gespräche und das ganze Gedächtnis dieses Charakters werden endgültig gelöscht.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch { chars.delete(original.id); onDone() }
                }) { Text("Endgültig löschen") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Abbrechen") } },
        )
    }
}

/** Beziehung im Profil: Stand ansehen, Startstufe wählen, zurücksetzen (docs/BEZIEHUNGSSYSTEM.md §6). */
@Composable
private fun RelationshipSection(container: AppContainer, id: CharacterId) {
    val scope = rememberCoroutineScope()
    val romance = container.intimacy.settings.collectAsState().value.romanceEnabled
    var rel by remember { mutableStateOf<de.vera.relationship.state.RelationshipState?>(null) }
    androidx.compose.runtime.LaunchedEffect(id) { rel = container.database.use { it.relationship.get(id) } }
    fun set(stage: de.vera.relationship.state.Stage?) = scope.launch {
        rel = container.database.use { h ->
            if (stage == null) { h.relationship.reset(id); h.relationship.get(id) }
            else h.relationship.update(id) { de.vera.relationship.state.RelationshipRules.startAt(stage, romance) }
        }
    }
    Text("Beziehung", style = MaterialTheme.typography.titleMedium)
    rel?.let { r -> RelationshipProgress(r, romance) }
    Text(
        "Hier kannst du direkt eine Stufe wählen.",
        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        de.vera.relationship.state.Stage.entries.filter { romance || !it.needsRomance }.forEach { st ->
            OutlinedButton(onClick = { set(st) }) { Text(if (st == de.vera.relationship.state.Stage.STRANGERS) "Neu kennenlernen" else st.label) }
        }
    }
}

/** Frühere gespeicherte Stände (letzte 10) zurückholen. Bild, Verlauf und Gedächtnis bleiben unberührt. */
@Composable
private fun VersionsDialog(container: AppContainer, id: CharacterId, onRestored: () -> Unit, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var versions by remember { mutableStateOf<List<de.vera.memory.CharacterSettingsRepository.Version>?>(null) }
    androidx.compose.runtime.LaunchedEffect(id) { versions = container.characters.versions(id) }
    val fmt = remember { java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", java.util.Locale.GERMANY) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Frühere Version") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val v = versions
                when {
                    v == null -> Text("Lädt …")
                    v.isEmpty() -> Text("Noch keine gespeicherten Versionen. Jedes Speichern legt eine an.")
                    else -> v.forEach { ver ->
                        Text(
                            "${fmt.format(java.util.Date(ver.createdAt))} · ${ver.label}",
                            modifier = Modifier.fillMaxWidth().clickable {
                                scope.launch { if (container.characters.restoreVersion(id, ver.id)) onRestored() }
                            }.padding(vertical = 8.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Schließen") } },
    )
}

@Composable
private fun ProfileField(value: String, onChange: (String) -> Unit, label: String, hint: String, lines: Int = 1) {
    OutlinedTextField(
        value, { onChange(it.take(de.vera.memory.CharacterProfile.MAX)) }, label = { Text(label) }, placeholder = { Text(hint) },
        singleLine = lines == 1, minLines = lines, maxLines = maxOf(lines, 4), modifier = Modifier.fillMaxWidth(),
    )
}
