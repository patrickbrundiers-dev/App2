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
import de.vera.app.AppContainer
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

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = onDone) { Text("← Zurück") }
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
        OutlinedTextField(
            description, { description = it }, label = { Text("Persönlichkeit und Art") },
            placeholder = { Text("z. B. ruhig, neugierig, trockener Humor, mag Bücher") }, minLines = 3, maxLines = 8, modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(address, { address = it }, label = { Text("Wie soll sie dich nennen? (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Text("Steckbrief", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        Text(
            "Alles freiwillig. Sie hält sich daran und erfindet nichts, was dem widerspricht.",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ProfileField(appearance, { appearance = it }, "Aussehen", "z. B. schlank, lange dunkle Haare, braune Augen")
        ProfileField(origin, { origin = it }, "Herkunft und Wohnort", "z. B. italienische Wurzeln, wohnt in Köln")
        ProfileField(job, { job = it }, "Beruf", "z. B. Brautmodenberaterin")
        ProfileField(hobbies, { hobbies = it }, "Hobbys", "z. B. Flohmärkte, sonntags bei ihrer Oma essen", lines = 2)
        ProfileField(backstory, { backstory = it }, "Wie ihr euch kennt", "z. B. Sie hat sich bei der Nummer vertan und dir geschrieben.", lines = 3)
        Text(
            "Jeder Charakter hat seinen eigenen Verlauf und sein eigenes Gedächtnis. Ohne Altersangabe bleibt der Intimmodus gesperrt.",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (saved) RelationshipSection(container, original.id)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(onClick = {
            val c = validated() ?: return@Button
            scope.launch {
                runCatching { chars.save(c) }.onSuccess {
                    chars.select(c.id)
                    onDone()
                }.onFailure { error = it.message }
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("Speichern") }
        if (saved && list.size > 1) {
            OutlinedButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) { Text("Charakter löschen") }
        }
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
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(onClick = { set(de.vera.relationship.state.Stage.STRANGERS) }) { Text("Neu kennenlernen") }
        OutlinedButton(onClick = { set(de.vera.relationship.state.Stage.FRIENDS) }) { Text("Freunde") }
        if (romance) OutlinedButton(onClick = { set(de.vera.relationship.state.Stage.PARTNERS) }) { Text("Paar") }
    }
}

@Composable
private fun ProfileField(value: String, onChange: (String) -> Unit, label: String, hint: String, lines: Int = 1) {
    OutlinedTextField(
        value, { onChange(it.take(de.vera.memory.CharacterProfile.MAX)) }, label = { Text(label) }, placeholder = { Text(hint) },
        singleLine = lines == 1, minLines = lines, maxLines = maxOf(lines, 4), modifier = Modifier.fillMaxWidth(),
    )
}
