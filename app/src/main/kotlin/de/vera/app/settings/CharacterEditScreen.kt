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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.layout.Spacer
import de.vera.app.AppContainer
import de.vera.character.Catalog
import de.vera.character.Category
import de.vera.character.CharacterSettings
import de.vera.character.Area
import de.vera.character.Group
import de.vera.character.Presets
import de.vera.character.ProfileCompiler
import de.vera.core.model.CharacterId
import kotlinx.coroutines.launch

/**
 * Charakter-Zentrale 3.0 (docs/CHARAKTERZENTRALE_PHASE_A.md §4, freigegeben 2026-12-09): Kopfzeile, Suche, Übersicht
 * mit 8 Gruppen und je Bereich eine eigene Unterseite. [characterId] null = neuer Charakter.
 * Charaktere sind immer erwachsen (Master §19.2): Alter unter 18 lehnt die App ab.
 */
@Composable
fun CharacterEditScreen(
    container: AppContainer,
    characterId: CharacterId?,
    onDone: () -> Unit,
    onOpenMemory: () -> Unit = {},
    onOpenVoice: () -> Unit = {},
    onOpenNotify: () -> Unit = {},
    onOpenIntimacy: () -> Unit = {},
) {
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

    var settings by remember { mutableStateOf(CharacterSettings()) }
    var loadedSettings by remember { mutableStateOf(CharacterSettings()) }
    var areaName by rememberSaveable { mutableStateOf<String?>(null) }
    var previewOpen by rememberSaveable { mutableStateOf(false) }
    val area = areaName?.let { n -> Area.entries.firstOrNull { it.name == n } }
    var showPresets by remember { mutableStateOf(false) }
    var showVersions by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<String?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    var templateName by remember { mutableStateOf<String?>(null) }
    val ownTemplates by chars.templates.collectAsState()
    var storage by remember { mutableStateOf<de.vera.app.data.Characters.Storage?>(null) }
    androidx.compose.runtime.LaunchedEffect(Unit) { chars.loadTemplates() }
    androidx.compose.runtime.LaunchedEffect(original.id) {
        if (!isNew) chars.settings(original.id).also { settings = it; loadedSettings = it }
    }
    val voiceSt by container.voice.state.collectAsState()
    val notifySt by container.proactive.settings.collectAsState()
    val romanceAllowed = container.intimacy.settings.collectAsState().value.romanceEnabled
    val compiled = remember(settings, romanceAllowed) { ProfileCompiler.compile(settings, ProfileCompiler.Context(romanceAllowed = romanceAllowed)) }
    var baseline by remember { mutableStateOf(original) }
    val profileDirty = name != baseline.name || description != baseline.description ||
        address != baseline.userAddress.orEmpty() || age != baseline.age?.toString().orEmpty() ||
        appearance != baseline.profile.appearance || origin != baseline.profile.origin || job != baseline.profile.job ||
        hobbies != baseline.profile.hobbies || backstory != baseline.profile.backstory
    val dirty = settings != loadedSettings || profileDirty
    BackHandler(enabled = previewOpen || area != null || dirty) {
        if (previewOpen) previewOpen = false else if (area != null) areaName = null else confirmLeave = true
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch { info = if (chars.export(original.id, uri)) "Figur exportiert (ohne Gedächtnis, Verlauf und Bilder)." else "Export fehlgeschlagen." }
    }

    val expressions by chars.expressions.collectAsState()
    var imageBusy by remember { mutableStateOf(false) }
    var imageDiag by remember { mutableStateOf<String?>(null) }
    var pendingExpression by remember { mutableStateOf<de.vera.app.data.Expression?>(null) }
    val expressionPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val e = pendingExpression
        if (uri != null && e != null) scope.launch {
            imageBusy = true
            val r = chars.importExpression(original.id, e, uri)
            imageBusy = false
            error = r.message(); imageDiag = r.diagnosis
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            imageBusy = true
            // Bildimport 2.0: eigener Grund je Fehler statt „konnte nicht gelesen werden“.
            val r = chars.importAvatar(original.id, uri)
            imageBusy = false
            error = r.message(); imageDiag = r.diagnosis
        }
    }

    fun validated(): de.vera.memory.CharacterRecord? {
        val ageValue = age.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
        return when {
            name.isBlank() -> { error = "Bitte einen Namen eingeben (Bereich Identität)."; null }
            age.isNotBlank() && ageValue == null -> { error = "Alter bitte als Zahl."; null }
            ageValue != null && ageValue < 18 -> { error = "Charaktere sind immer erwachsen (mindestens 18)."; null }
            // Bildimport 2.0 (B6): das Profilbild verwaltet der Bildimport. Den aktuellen Stand nehmen, nicht den beim Öffnen.
            else -> original.copy(
                avatarFile = list.firstOrNull { it.id == original.id }?.avatarFile ?: original.avatarFile,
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
                error = null
                chars.select(c.id)
                if (thenDone) onDone() else info = "Gespeichert."
            }.onFailure { error = it.message }
        }
    }

    /** Zahl der eingestellten Angaben je Bereich (für Status und Fortschritt). */
    fun countOf(a: Area): Int {
        val fromCatalog = a.categories.sumOf { c -> Catalog.of(c).count { settings.value(it.key) != null } }
        val extra = when (a) {
            Area.IDENTITY -> listOf(name, age, description, origin, job).count { it.isNotBlank() }
            Area.VOICE -> if (voiceSt.figures[original.id.value]?.isDefault == false) 1 else 0
            Area.APPEARANCE -> (if (avatars[original.id] != null) 1 else 0) + (expressions[original.id]?.size ?: 0) + (if (appearance.isNotBlank()) 1 else 0)
            Area.COMMUNICATION -> if (address.isNotBlank()) 1 else 0
            Area.REACTIONS -> settings.rules.count { it.enabled }
            Area.INTERESTS -> if (hobbies.isNotBlank()) 1 else 0
            Area.RELATIONSHIP -> if (backstory.isNotBlank()) 1 else 0
            else -> 0
        }
        return fromCatalog + extra
    }
    fun changed(a: Area): Boolean = a.categories.any { c -> Catalog.of(c).any { settings.values[it.key] != loadedSettings.values[it.key] } } ||
        (a == Area.REACTIONS && settings.rules != loadedSettings.rules) ||
        (a == Area.IDENTITY && (name != baseline.name || age != baseline.age?.toString().orEmpty() || description != baseline.description || origin != baseline.profile.origin || job != baseline.profile.job)) ||
        (a == Area.APPEARANCE && appearance != baseline.profile.appearance) ||
        (a == Area.COMMUNICATION && address != baseline.userAddress.orEmpty()) ||
        (a == Area.INTERESTS && hobbies != baseline.profile.hobbies) ||
        (a == Area.RELATIONSHIP && backstory != baseline.profile.backstory)

    @Composable
    fun Explain(lines: List<String>) {
        if (lines.isEmpty()) return
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("So wirkt es", style = MaterialTheme.typography.titleSmall)
                lines.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }

    @Composable
    fun Categories(a: Area) {
        a.categories.forEach { c ->
            CategorySection(
                c, settings, { s -> settings = s }, initiallyOpen = a.categories.size == 1,
                note = if (c == Category.ROMANCE && !romanceAllowed) "Romantik ist unter ⚙ „Nähe und Intimmodus“ aus. Diese Werte wirken erst, wenn du sie dort erlaubst." else null,
            )
        }
        Explain(a.categories.flatMap { ProfileCompiler.explain(settings, it, ProfileCompiler.Context(romanceAllowed = romanceAllowed)) })
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // ---------------------------------------------------------------- Kopfzeile
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { if (previewOpen) previewOpen = false else if (area != null) areaName = null else if (dirty) confirmLeave = true else onDone() }) {
                Text(if (area != null || previewOpen) "← Übersicht" else "← Zurück")
            }
            Spacer(Modifier.weight(1f))
            if (dirty) Text("● ungespeichert", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            Box {
                TextButton(onClick = { menuOpen = true }) { Text("⋮", style = MaterialTheme.typography.titleLarge) }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Vorlage wählen") }, onClick = { menuOpen = false; showPresets = true })
                    if (saved) {
                        DropdownMenuItem(text = { Text("Duplizieren") }, onClick = {
                            menuOpen = false
                            scope.launch { info = if (chars.duplicate(original.id) != null) "Kopie angelegt (ohne Bild, Verlauf und Gedächtnis)." else "Kopieren fehlgeschlagen." }
                        })
                        DropdownMenuItem(text = { Text("Exportieren") }, onClick = { menuOpen = false; exporter.launch("${original.name.ifBlank { "figur" }}.vera-figur") })
                        DropdownMenuItem(text = { Text("Frühere Version") }, onClick = { menuOpen = false; showVersions = true })
                    }
                    DropdownMenuItem(text = { Text("Profil zurücksetzen") }, onClick = { menuOpen = false; confirmReset = true })
                    if (saved && list.size > 1) DropdownMenuItem(text = { Text("Charakter löschen") }, onClick = { menuOpen = false; confirmDelete = true })
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                val bmp = avatars[original.id]
                if (bmp != null) Image(bmp.asImageBitmap(), contentDescription = "Bild", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else Text(name.take(1).ifBlank { "?" }, style = MaterialTheme.typography.headlineSmall)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    (name.ifBlank { if (isNew) "Neuer Charakter" else "Ohne Namen" }) + (age.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.titleLarge,
                )
                val setAreas = Area.entries.count { countOf(it) > 0 }
                Text(
                    "Vorlage: " + (Presets.find(settings.presetId)?.name ?: "keine") + " · $setAreas Bereiche eingestellt",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (area == null && !previewOpen) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = saved, onClick = {
                if (dirty) confirmLeave = true else { chars.select(original.id); onDone() }
            }) { Text("Chat öffnen") }
            OutlinedButton(onClick = { previewOpen = true }) { Text("Vorschau") }
        }

        if (settings.adultLocked && !settings.friendshipOnly && (area == null || area == Area.ADULT)) {
            Text(
                "🔒 Für diese Figur gibt es fest keinen Erwachsenenbereich. Romantik bleibt über das Beziehungssystem möglich.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
            )
        }
        if (settings.friendshipOnly && (area == null || area == Area.ADULT || Category.ROMANCE in area.categories)) {
            Text(
                "🔒 Diese Figur ist fest als Freundschaft angelegt. Romantik und Erwachsenenbereich sind für sie dauerhaft aus und lassen sich nicht einschalten.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
            )
        }
        if (previewOpen) CharacterPreview(
            container, name.trim(), description.trim(),
            de.vera.memory.CharacterProfile(appearance.trim(), origin.trim(), job.trim(), hobbies.trim(), backstory.trim()).promptLines(age.trim().toIntOrNull()),
            address.trim().ifBlank { null }, settings, romanceAllowed,
        ) else when (area) {
            // ---------------------------------------------------------------- Übersicht
            null -> {
                OutlinedTextField(
                    search, { search = it }, label = { Text("Einstellung suchen") }, placeholder = { Text("z. B. Humor, Emojis, Kaffee, Grenzen") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                val q = search.trim().lowercase()
                if (q.length >= 2) {
                    val hits = Catalog.search(q).map { d -> "${d.label}  ·  ${Area.of(d.category).label}" to Area.of(d.category) } +
                        Area.entries.filter { q in it.label.lowercase() || q in it.about.lowercase() }.map { "${it.label}  ·  Bereich" to it }
                    if (hits.isEmpty()) Text("Nichts gefunden.", style = MaterialTheme.typography.bodySmall)
                    hits.distinct().take(10).forEach { (label, a) ->
                        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth().clickable { areaName = a.name; search = "" }.padding(vertical = 6.dp))
                    }
                }
                ConflictList(compiled)
                Group.entries.forEach { g ->
                    Text(g.label.uppercase(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
                    Area.of(g).forEach { a ->
                        val n = countOf(a)
                        val status = when (a) {
                            Area.VOICE -> if (voiceSt.figures[original.id.value]?.isDefault == false) "eigene Stimme" else "wie alle Figuren"
                            Area.NOTIFY -> when {
                                settings.single("melden.aktiv") == "aus" -> "aus für diese Figur"
                                !notifySt.enabled -> "aus für alle"
                                else -> "an"
                            }
                            Area.ADULT -> if (!saved) "erst nach dem Speichern" else if ((original.age ?: 0) < 18) "braucht ein Alter ab 18" else "geschützt, mit Fingerabdruck"
                            Area.ROMANCE -> if (!romanceAllowed) "aus: für alle ausgeschaltet" else if (settings.single("romantik.figur") == "aus") "aus für diese Figur" else if (n == 0) "Standard" else "eingerichtet · $n"
                            Area.MEMORY, Area.AI, Area.DATA -> a.about
                            Area.ROLE -> if (!saved) "erst nach dem Speichern" else "Rolle, Vorgeschichte, Verbindungen"
                            else -> if (n == 0) "Standard" else "eingerichtet · $n"
                        }
                        Card(Modifier.fillMaxWidth().clickable(enabled = a != Area.ADULT || saved) { areaName = a.name }) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(a.label + if (changed(a)) " ●" else "", style = MaterialTheme.typography.titleMedium)
                                    Text(status, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(if (a == Area.ADULT) "🔒" else "›", style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                }
            }

            // ---------------------------------------------------------------- Unterseiten
            Area.IDENTITY -> {
                Text(area.label, style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(name, { name = it; error = null }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    age, { age = it.filter(Char::isDigit).take(3); error = null }, label = { Text("Alter (mindestens 18)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                )
                ProfileField(origin, { origin = it }, "Herkunft und Wohnort", "z. B. italienische Wurzeln, wohnt in Köln")
                ProfileField(job, { job = it }, "Beruf", "z. B. Brautmodenberaterin")
                OutlinedTextField(
                    description, { description = it }, label = { Text("Eigene Worte (geht so an die KI)") },
                    placeholder = { Text("z. B. ruhig, neugierig, trockener Humor, mag Bücher") }, minLines = 3, maxLines = 8, modifier = Modifier.fillMaxWidth(),
                )
                CategorySection(Category.DETAILS, settings, { s -> settings = s })
                CategorySection(Category.PUBLIC, settings, { s -> settings = s }, initiallyOpen = true)
                Explain(ProfileCompiler.explain(settings, Category.DETAILS))
                Text(
                    "Ohne Altersangabe bleibt der Intimmodus gesperrt. Jeder Charakter hat seinen eigenen Verlauf und sein eigenes Gedächtnis.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Area.APPEARANCE -> {
                Text(area.label, style = MaterialTheme.typography.headlineSmall)
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(160.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                        val bmp = avatars[original.id]
                        if (bmp != null) Image(bmp.asImageBitmap(), contentDescription = "Bild", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        else Text("Kein Bild", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(enabled = !imageBusy, onClick = {
                            // Ein neuer Charakter wird vor dem Bild gespeichert, damit das Bild zugeordnet werden kann.
                            scope.launch {
                                if (!saved) { val c = validated() ?: return@launch; chars.save(c) }
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        }) { Text(if (imageBusy) "Bild wird übernommen …" else if (avatars[original.id] == null) "Bild auswählen" else "Bild ändern") }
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
                ProfileField(appearance, { appearance = it }, "Aussehen (für die KI)", "z. B. schlank, lange dunkle Haare, braune Augen")
                Text(
                    "Nicht verfügbar: 3D-Avatar, Posen, Gesten und Animationen. VERA zeigt Bilder; das Bild wechselt nach Stimmung.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Area.VOICE -> {
                Text(area.label, style = MaterialTheme.typography.headlineSmall)
                FigureVoiceSection(container, original.id, saved, onOpenVoice)
            }
            Area.COMMUNICATION -> {
                Text(area.label, style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(address, { address = it }, label = { Text("Wie soll sie dich nennen? (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Categories(area)
            }
            Area.REACTIONS -> {
                Text(area.label, style = MaterialTheme.typography.headlineSmall)
                Categories(area)
                Text("Eigene Regeln", style = MaterialTheme.typography.titleMedium)
                RulesSection(settings) { s -> settings = s }
                Explain(ProfileCompiler.explainRules(settings))
            }
            Area.INTERESTS -> {
                Text(area.label, style = MaterialTheme.typography.headlineSmall)
                ProfileField(hobbies, { hobbies = it }, "Hobbys (eigene Worte)", "z. B. Flohmärkte, sonntags bei ihrer Oma essen", lines = 2)
                Categories(area)
            }
            Area.RELATIONSHIP -> {
                Text(area.label, style = MaterialTheme.typography.headlineSmall)
                ProfileField(backstory, { backstory = it }, "Wie ihr euch kennt", "z. B. Sie hat sich bei der Nummer vertan und dir geschrieben.", lines = 3)
                if (saved) RelationshipSection(container, original.id)
                Categories(area)
            }
            Area.MEMORY -> {
                Text(area.label, style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Sie merkt sich, was du ihr erzählst, führt ein Tagebuch eurer Gespräche und lernt aus 👍/👎 deinen Geschmack. " +
                        "Alles gehört nur zu dieser Figur.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                CategorySection(Category.MEMORY_SWITCHES, settings, { s -> settings = s }, initiallyOpen = true)
                OutlinedButton(enabled = saved, onClick = { chars.select(original.id); onOpenMemory() }) { Text("Gedächtnis ansehen und bearbeiten") }
            }
            Area.BOUNDARIES -> {
                Text(area.label, style = MaterialTheme.typography.headlineSmall)
                val global = container.intimacy.settings.collectAsState().value.blockedTopics
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Deine Grenzen für alle Figuren", style = MaterialTheme.typography.titleSmall)
                        Text(if (global.isEmpty()) "Keine ausgeschlossenen Themen." else global.joinToString(), style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = onOpenIntimacy) { Text("Ändern unter „Nähe und Intimmodus“") }
                    }
                }
                Categories(area)
            }
            Area.AI -> {
                Text(area.label, style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Das geht zusätzlich zu den festen Regeln (menschlich schreiben, ehrlich sein, Grenzen) an die KI. " +
                        "Platz: ${compiled.estimatedTokens} von ${ProfileCompiler.DEFAULT_BUDGET} Token (geschätzt).",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CategorySection(Category.AI_TUNING, settings, { s -> settings = s }, initiallyOpen = true)
                ConflictList(compiled)
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (compiled.isEmpty) Text("Noch nichts eingestellt: Sie verhält sich nach den eigenen Worten und dem Standard.", style = MaterialTheme.typography.bodySmall)
                        compiled.lines.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                        listOfNotNull(compiled.style.tone, compiled.style.length, compiled.style.emojis, compiled.style.questions).forEach {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            Area.NOTIFY -> {
                Text(area.label, style = MaterialTheme.typography.headlineSmall)
                val globalNotify = notifySt
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Für alle Figuren", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (!globalNotify.enabled) "Aus. Solange das aus ist, meldet sich keine Figur."
                            else listOfNotNull(
                                "morgens um ${globalNotify.morningHour} Uhr".takeIf { globalNotify.morning },
                                "abends um ${globalNotify.eveningHour} Uhr".takeIf { globalNotify.evening },
                            ).joinToString(" und ").ifBlank { "an, aber keine Zeit gewählt" },
                            style = MaterialTheme.typography.bodySmall,
                        )
                        TextButton(onClick = onOpenNotify) { Text("Ändern") }
                    }
                }
                Categories(area)
            }
            Area.DATA -> {
                Text(area.label, style = MaterialTheme.typography.headlineSmall)
                Text("Speichern legt jedes Mal eine Version an; die letzten 10 kannst du zurückholen.", style = MaterialTheme.typography.bodySmall)
                if (saved) {
                    androidx.compose.runtime.LaunchedEffect(original.id) { storage = runCatching { chars.storage(original.id) }.getOrNull() }
                    storage?.let { st ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp)) {
                                Text("Was zu ihr gespeichert ist", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${st.memories} Erinnerungen · ${st.diary} Tagebucheinträge · ${st.feedback} Bewertungen · ${st.versions} frühere Versionen",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Text("Alles liegt verschlüsselt nur auf diesem Handy.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                OutlinedButton(onClick = { templateName = "" }) { Text("Als eigene Vorlage speichern") }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { showPresets = true }) { Text("Vorlage wählen") }
                    if (saved) {
                        TextButton(onClick = { showVersions = true }) { Text("Frühere Version") }
                        TextButton(onClick = {
                            scope.launch { info = if (chars.duplicate(original.id) != null) "Kopie angelegt (ohne Bild, Verlauf und Gedächtnis)." else "Kopieren fehlgeschlagen." }
                        }) { Text("Duplizieren") }
                        TextButton(onClick = { exporter.launch("${original.name.ifBlank { "figur" }}.vera-figur") }) { Text("Exportieren") }
                    }
                }
                TextButton(onClick = { confirmReset = true }) { Text("Profil zurücksetzen") }
                if (saved && list.size > 1) OutlinedButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) { Text("Charakter löschen") }
            }
            Area.OPENING -> {
                Text(area.label, style = MaterialTheme.typography.headlineSmall)
                OpeningSection(
                    container, name.trim(), description.trim(),
                    de.vera.memory.CharacterProfile(appearance.trim(), origin.trim(), job.trim(), hobbies.trim(), backstory.trim()).promptLines(age.trim().toIntOrNull()),
                    address.trim().ifBlank { null }, knownBefore = backstory.isNotBlank(), settings = settings, romanceAllowed = romanceAllowed,
                    onChange = { s -> settings = s }, characterId = original.id.takeIf { saved },
                )
            }
            Area.ADULT -> AdultSettingsPage(container, original.id, name.ifBlank { original.name }, original.age)
            Area.ROLE -> RolePage(container, original.id, name.ifBlank { original.name }, saved)
            else -> {
                Text(area.label, style = MaterialTheme.typography.headlineSmall)
                Categories(area)
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (error != null) imageDiag?.let { Text("Technisch: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        info?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        Button(onClick = { saveAll(thenDone = false) }, enabled = dirty || isNew, modifier = Modifier.fillMaxWidth()) { Text("Speichern") }
    }

    if (showPresets) {
        PresetDialog(
            onPick = { p ->
                // Werte der Vorlage, eigene Regeln bleiben. Eigene Worte nur füllen, wenn sie leer sind.
                settings = p.settings.copy(rules = p.settings.rules + settings.rules.filter { it.source == de.vera.character.Source.USER })
                if (description.isBlank()) description = p.description
                showPresets = false
            },
            onDismiss = { showPresets = false },
            own = ownTemplates,
            onPickOwn = { t ->
                settings = t.settings.copy(presetId = null)
                showPresets = false
                info = "Eigene Vorlage „${t.name}“ übernommen. Wirksam nach „Speichern“."
            },
            onDeleteOwn = { t -> scope.launch { chars.deleteTemplate(t.id) } },
        )
    }
    if (templateName != null) {
        AlertDialog(
            onDismissRequest = { templateName = null },
            title = { Text("Als eigene Vorlage speichern") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Gespeichert werden nur die Einstellungen und Regeln, nicht Name, Bilder, Verlauf oder Gedächtnis.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(templateName.orEmpty(), { templateName = it.take(de.vera.character.OwnTemplates.MAX_NAME) }, label = { Text("Name der Vorlage") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(enabled = !templateName.isNullOrBlank(), onClick = {
                    val n = templateName.orEmpty()
                    templateName = null
                    scope.launch { info = if (chars.saveTemplate(n, settings)) "Vorlage „$n“ gespeichert. Du findest sie unter „Vorlage wählen“." else "Es gibt schon ${de.vera.character.OwnTemplates.MAX} eigene Vorlagen. Lösch zuerst eine." }
                }) { Text("Speichern") }
            },
            dismissButton = { TextButton(onClick = { templateName = null }) { Text("Abbrechen") } },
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
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Profil zurücksetzen?") },
            text = { Text("Alle Einstellungen und eigenen Regeln werden geleert. Name, Alter, Bilder, Steckbrief, Verlauf und Gedächtnis bleiben. Wirksam erst nach „Speichern“; frühere Versionen bleiben abrufbar.") },
            confirmButton = { TextButton(onClick = { confirmReset = false; settings = CharacterSettings() }) { Text("Zurücksetzen") } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Abbrechen") } },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("${original.name} löschen?") },
            text = { Text("Endgültig gelöscht werden: Bilder, Profil, alle Gespräche, das ganze Gedächtnis, Tagebuch, Bewertungen, Beziehung, frühere Versionen und ihre Stimmwahl. Eigene Vorlagen und Exporte bleiben.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch { chars.delete(original.id); container.voice.setFigureVoice(original.id.value, de.vera.app.voice.VoiceManager.FigureVoice()); onDone() }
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
    androidx.compose.runtime.LaunchedEffect(id) { rel = container.database.use { it.relationship.engine.current(id, romance).display } }
    // Beziehungssystem 2.0 (ADR-042): Startstufe setzt Phase, Beziehungsart und Grundwerte; null = zurücksetzen.
    fun set(stage: de.vera.relationship.state.Stage?) = scope.launch {
        rel = container.database.use { h ->
            // Erwachsenenmodus 2.0 M5: offen oder heimlich verliebt startet mit höherer Anziehung (nur bei erlaubter Romantik).
            val figure = h.characterSettings.get(id)
            val feelings = figure.single("romantik.gefuehle").takeIf { de.vera.character.FigureSwitches.romance(figure) }
            h.relationship.engine.startAt(id, stage, romance, feelings).display
        }
    }
    Text("Beziehung", style = MaterialTheme.typography.titleMedium)
    val name = container.characters.list.collectAsState().value.firstOrNull { it.id == id }?.name ?: "Sie"
    // Neu laden, wenn sich der Stand ändert (Startstufe, Zurücksetzen): der Schlüssel erzwingt eine frische Übersicht.
    androidx.compose.runtime.key(rel) { RelationshipOverview(container, id, romance, name, onChanged = { rel = it }) }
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

/**
 * Stimme je Figur (Charakter-Zentrale 3.0). Stimmen selbst werden einmal für alle importiert; hier wählt man, welche
 * davon diese Figur benutzt, wie schnell sie spricht und ob ihre Antworten von selbst vorgelesen werden.
 * Wirkt sofort (liegt nur auf dem Gerät, nicht im Export).
 */
@Composable
private fun FigureVoiceSection(container: AppContainer, id: CharacterId, saved: Boolean, onOpenVoice: () -> Unit) {
    val voice = container.voice
    val st by voice.state.collectAsState()
    val fig = st.figures[id.value] ?: de.vera.app.voice.VoiceManager.FigureVoice()
    if (!saved) {
        Text("Erst speichern, dann kannst du ihr eine eigene Stimme geben.", style = MaterialTheme.typography.bodyMedium)
        return
    }
    if (st.voices.isEmpty()) {
        Text("Noch keine Stimme auf dem Handy. Stimmen importierst du einmal für alle Figuren.", style = MaterialTheme.typography.bodyMedium)
        OutlinedButton(onClick = onOpenVoice) { Text("Stimme importieren") }
        return
    }
    val global = st.voices.firstOrNull { it.id == st.selectedId }
    Text("Welche Stimme hat sie?", style = MaterialTheme.typography.titleSmall)
    Row(Modifier.fillMaxWidth().clickable { voice.setFigureVoice(id.value, fig.copy(voiceId = null)) }, verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.RadioButton(selected = fig.voiceId == null || st.voices.none { it.id == fig.voiceId }, onClick = { voice.setFigureVoice(id.value, fig.copy(voiceId = null)) })
        Text("Wie alle Figuren" + (global?.let { " (${it.name})" } ?: ""))
    }
    st.voices.forEach { v ->
        Row(Modifier.fillMaxWidth().clickable { voice.setFigureVoice(id.value, fig.copy(voiceId = v.id)) }, verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.RadioButton(selected = fig.voiceId == v.id, onClick = { voice.setFigureVoice(id.value, fig.copy(voiceId = v.id)) })
            Text(v.name)
        }
    }
    Text("Sprechtempo: " + when {
        fig.speed < 0.93f -> "ruhiger"
        fig.speed > 1.07f -> "schneller"
        else -> "normal"
    } + " (${(fig.speed * 100).toInt()} %)", style = MaterialTheme.typography.titleSmall)
    var speed by remember(fig.speed) { mutableStateOf(fig.speed) }
    androidx.compose.material3.Slider(
        value = speed, onValueChange = { speed = it }, onValueChangeFinished = { voice.setFigureVoice(id.value, fig.copy(speed = speed)) },
        valueRange = de.vera.app.voice.VoiceManager.FigureVoice.MIN_SPEED..de.vera.app.voice.VoiceManager.FigureVoice.MAX_SPEED,
    )
    Text("Die Stimmung (fröhlich, zärtlich, traurig, flüsternd) verändert das Tempo zusätzlich.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text("Antworten von selbst vorlesen", style = MaterialTheme.typography.titleSmall)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(null to "wie alle (" + (if (st.autoRead) "an" else "aus") + ")", true to "an", false to "aus").forEach { (value, label) ->
            androidx.compose.material3.FilterChip(selected = fig.autoRead == value, onClick = { voice.setFigureVoice(id.value, fig.copy(autoRead = value)) }, label = { Text(label) })
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { if (st.speakingMessageId == "probe") voice.stop() else voice.speak("probe", "*lächelt* Hallo, schön, dass du da bist. Wie war dein Tag?", characterId = id.value) }) {
            Text(if (st.speakingMessageId == "probe") "Stopp" else "Probe anhören")
        }
        if (!fig.isDefault) TextButton(onClick = { voice.setFigureVoice(id.value, de.vera.app.voice.VoiceManager.FigureVoice()) }) { Text("Wie alle Figuren") }
    }
    st.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    Text("Wirkt sofort. Bleibt nur auf diesem Handy und geht nicht mit in den Export.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    TextButton(onClick = onOpenVoice) { Text("Stimmen importieren und verwalten (für alle)") }
}
