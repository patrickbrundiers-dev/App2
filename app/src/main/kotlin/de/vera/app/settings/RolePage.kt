package de.vera.app.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.vera.app.AppContainer
import de.vera.core.model.CharacterId
import de.vera.memory.RoleEdge
import de.vera.memory.RoleStore
import de.vera.memory.UserRole
import de.vera.relationship.roles.AdultClass
import de.vera.relationship.roles.RelationGraph
import de.vera.relationship.roles.RoleCatalog
import de.vera.relationship.roles.RoleCategory
import de.vera.relationship.roles.RoleClassifier
import de.vera.relationship.roles.RoleGate
import kotlinx.coroutines.launch

/** Ein Eintrag in der Rollenauswahl (Katalog oder eigene Rolle). */
private data class Pick(val id: String, val name: String, val category: RoleCategory, val description: String, val cls: AdultClass)

private fun classLabel(c: AdultClass): String? = when (c) {
    AdultClass.FAMILY -> "Familie"
    AdultClass.MINOR_CONTEXT -> "Schule/Kindheit"
    AdultClass.UNCLEAR -> "unklar"
    AdultClass.POWER_REVIEW -> "beruflich"
    AdultClass.ELIGIBLE -> null
}

private val STATUS = listOf("AKTIV" to "aktuell", "FRUEHER" to "früher", "ENTFREMDET" to "entfremdet", "GETRENNT" to "getrennt")
private val FREQUENCY = listOf("UNBEKANNT" to "offen", "TAEGLICH" to "täglich", "WOECHENTLICH" to "wöchentlich", "MONATLICH" to "monatlich", "SELTEN" to "selten")
private val LEVEL = listOf("UNBEKANNT" to "offen", "GERING" to "gering", "MITTEL" to "mittel", "HOCH" to "hoch")

/**
 * Bereich „Beziehung & Rolle“ (Rollensystem 3.1 §B6). Eigene Speicherung wie der Erwachsenenbereich, weil die Daten in
 * eigenen Tabellen liegen. Die Eignung für Romantik und 18+ entscheidet die Prüfung, nicht diese Seite.
 */
@Composable
fun RolePage(container: AppContainer, characterId: CharacterId, characterName: String, saved: Boolean) {
    Text("Beziehung & Rolle", style = MaterialTheme.typography.headlineSmall)
    if (!saved) { Text("Speichere die Figur zuerst, dann kannst du ihre Rolle festlegen."); return }

    val scope = rememberCoroutineScope()
    val characters by container.characters.list.collectAsState()
    var loaded by remember { mutableStateOf(false) }
    var userRole by remember { mutableStateOf<UserRole?>(null) }
    var gate by remember { mutableStateOf<RoleGate.Result?>(null) }
    var custom by remember { mutableStateOf<List<RoleStore.CustomRole>>(emptyList()) }
    var edges by remember { mutableStateOf<List<RoleEdge>>(emptyList()) }
    var recent by remember { mutableStateOf<List<String>>(emptyList()) }
    var draft by remember { mutableStateOf<RoleEdge?>(null) }
    var picking by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var linkTarget by remember { mutableStateOf<CharacterId?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    /** Drei Figuren Paket 4: männliche Figur → männliche Rollennamen (z. B. „Nachbar“ statt „Nachbarin“). */
    var male by remember { mutableStateOf(false) }

    suspend fun reload() {
        container.database.use { h ->
            userRole = h.roles.relationToUser(characterId)
            male = de.vera.character.FigureSwitches.male(h.characterSettings.get(characterId))
            gate = h.roles.gate(characterId, h.chat.character(characterId))
            custom = h.roles.customRoles()
            edges = h.roles.edgesOf(characterId.value).filter { it.from != RelationGraph.USER && it.to != RelationGraph.USER }
            recent = h.roles.edges().sortedByDescending { it.updatedAt }.map { it.roleId }.distinct().take(6)
        }
        draft = userRole?.edge
        loaded = true
    }
    fun changed() { container.adultRevision.value++ }
    fun run(block: suspend () -> Unit) = scope.launch { runCatching { block(); reload(); changed() }.onFailure { info = "Datenbank: ${it.message}" } }

    LaunchedEffect(characterId) { runCatching { reload() }.onFailure { info = "Datenbank: ${it.message}" } }
    if (!loaded) { Text("Lädt …"); return }

    val picks = RoleCatalog.ALL.map { Pick(it.id, it.label(female = !male), it.category, it.description, it.adultClass) } +
        custom.map { Pick(it.roleId, it.input.name, it.input.category, it.input.description, it.adultClass) }
    fun nameOf(id: String) = picks.firstOrNull { it.id == id }?.name ?: "Unbekannte Rolle"
    fun figureName(node: String) = if (node == RelationGraph.USER) "dich" else characters.firstOrNull { it.id.value == node }?.name ?: "eine gelöschte Figur"

    Text(
        "Die Rolle ist der Rahmen eurer Beziehung. Ihre Persönlichkeit bleibt, wie du sie eingestellt hast.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    // ---------------------------------------------------------------- Rollenkarte
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val r = userRole
            if (r == null) {
                Text("Noch keine Rolle", style = MaterialTheme.typography.titleMedium)
                Text("Wähle, wer $characterName für dich ist, z. B. Nachbarin, Kollegin oder beste Freundin.", style = MaterialTheme.typography.bodySmall)
            } else {
                Text("$characterName ist für dich: ${r.label}", style = MaterialTheme.typography.titleMedium)
                Text(listOfNotNull(r.category.label, classLabel(r.adultClass)).joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                if (r.role.description.isNotBlank()) Text(r.role.description, style = MaterialTheme.typography.bodySmall)
            }
            gate?.let { RoleGate.notice(it) }?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            TextButton(onClick = { picking = !picking; creating = false; linkTarget = null }) { Text(if (r == null) "Rolle wählen" else "Rolle ändern") }
        }
    }

    if (picking && linkTarget == null) {
        RolePicker(picks, recent, onCreate = { creating = true; picking = false }) { p ->
            picking = false
            // Männliche Figur: Katalogname als Beschriftung speichern, sonst stünde im Prompt die weibliche Form.
            val label = if (male && RoleCatalog.find(p.id) != null) p.name else ""
            run { container.database.use { it.roles.setUserRole(characterId, p.id, label) } }
            info = "Rolle gesetzt: ${p.name}."
        }
    }
    if (creating) {
        CustomRoleForm(onCancel = { creating = false }) { input ->
            creating = false
            run {
                container.database.use { h ->
                    val id = h.roles.saveCustomRole(input)
                    if (linkTarget == null) h.roles.setUserRole(characterId, id)
                }
            }
            info = "Eigene Rolle gespeichert."
        }
    }

    // ---------------------------------------------------------------- Beziehung bearbeiten
    val d = draft
    if (d != null) {
        Section("Eure Beziehung")
        OutlinedTextField(d.label, { draft = d.copy(label = it.take(80)) }, label = { Text("Eigene Bezeichnung (optional)") },
            placeholder = { Text(nameOf(d.roleId)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        ChipRow("Status", STATUS, d.status) { draft = d.copy(status = it) }
        ChipRow("Kontakt", FREQUENCY, d.contactFrequency) { draft = d.copy(contactFrequency = it) }
        OutlinedTextField(d.sinceText, { draft = d.copy(sinceText = it.take(80)) }, label = { Text("Seit wann (optional)") },
            placeholder = { Text("z. B. seit dem Einzug letzten Sommer") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(d.sharedHistory, { draft = d.copy(sharedHistory = it.take(500)) }, label = { Text("Gemeinsame Vorgeschichte") },
            placeholder = { Text("z. B. Ihr habt euch im Treppenhaus beim Kistenschleppen kennengelernt.") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(d.commStyle, { draft = d.copy(commStyle = it.take(200)) }, label = { Text("Wie ihr miteinander redet (optional)") },
            placeholder = { Text("z. B. freundlich, etwas zurückhaltend") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(d.boundaries, { draft = d.copy(boundaries = it.take(300)) }, label = { Text("Grenzen in dieser Beziehung (optional)") },
            placeholder = { Text("z. B. Über die Arbeit reden wir nicht.") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(d.openQuestions, { draft = d.copy(openQuestions = it.take(300)) }, label = { Text("Offene Fragen (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (userRole?.adultClass == AdultClass.POWER_REVIEW) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(d.powerAck, { draft = d.copy(powerAck = it) })
                Text("Wir begegnen uns außerhalb des Berufs, auf Augenhöhe. Sie nutzt ihre Stellung nie aus.", style = MaterialTheme.typography.bodySmall)
            }
        }
        OutlinedButton(enabled = d != userRole?.edge, onClick = { run { container.database.use { it.roles.saveEdge(d) } }; info = "Beziehung gespeichert." }) {
            Text("Beziehung speichern")
        }
        Text("Nähe und Vertrauen entwickeln sich im Gespräch, siehe „Beziehung und Nähe“.", style = MaterialTheme.typography.labelSmall)
    }

    // ---------------------------------------------------------------- Verbindungen
    Section("Verbindungen zu anderen Figuren")
    if (edges.isEmpty()) Text("Noch keine.", style = MaterialTheme.typography.bodySmall)
    edges.forEach { e ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${figureName(e.to).replaceFirstChar { it.uppercase() }} ist für ${figureName(e.from)}: ${e.label.ifBlank { nameOf(e.roleId) }}", style = MaterialTheme.typography.bodyMedium)
                if (e.sharedHistory.isNotBlank()) Text(e.sharedHistory, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { run { container.database.use { it.roles.deleteEdge(e.edgeId) } } }) { Text("Entfernen") }
        }
        // Drei Figuren Paket 3: Stand der Verbindung (z. B. Mara und Daniel) nur von Hand, nie automatisch.
        ChipRow("Stand", STATUS, e.status) { st -> if (st != e.status) run { container.database.use { it.roles.saveEdge(e.copy(status = st)) } } }
    }
    val others = characters.filter { it.id != characterId }
    if (others.isEmpty()) Text("Leg weitere Figuren an, um sie zu verbinden.", style = MaterialTheme.typography.labelSmall)
    else {
        Text("Wer ist ${characterName} für …", style = MaterialTheme.typography.labelMedium)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            others.forEach { o -> FilterChip(linkTarget == o.id, { linkTarget = if (linkTarget == o.id) null else o.id; picking = false; creating = false }, label = { Text(o.name) }) }
        }
        linkTarget?.let { target ->
            RolePicker(picks, recent, onCreate = null) { p ->
                val t = target
                linkTarget = null
                val label = if (male && RoleCatalog.find(p.id) != null) p.name else ""
                run { container.database.use { it.roles.saveEdge(RoleEdge("", t.value, characterId.value, p.id, label = label)) } }
                info = "Verbindung gespeichert."
            }
        }
    }
    info?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
}

@Composable
private fun ChipRow(title: String, options: List<Pair<String, String>>, value: String, onPick: (String) -> Unit) {
    Text(title, style = MaterialTheme.typography.labelMedium)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (k, t) -> FilterChip(value == k, { onPick(k) }, label = { Text(t) }) }
    }
}

@Composable
private fun Section(title: String) =
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 12.dp))

/** Suche, Kategorien, zuletzt verwendet. Familienrollen sind gekennzeichnet. */
@Composable
private fun RolePicker(picks: List<Pick>, recent: List<String>, onCreate: (() -> Unit)?, onPick: (Pick) -> Unit) {
    var query by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf<RoleCategory?>(null) }
    var marked by remember { mutableStateOf<Pick?>(null) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(query, { query = it }, label = { Text("Rolle suchen") }, placeholder = { Text("z. B. Nachbarin, Kollegin") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(cat == null, { cat = null }, label = { Text("Alle") })
                RoleCategory.entries.forEach { c -> FilterChip(cat == c, { cat = if (cat == c) null else c }, label = { Text(c.label) }) }
            }
            val q = de.vera.relationship.roles.RoleText.normalize(query)
            val shown = picks.filter { p -> (cat == null || p.category == cat) && (q.isEmpty() || de.vera.relationship.roles.RoleText.normalize(p.name).contains(q) ||
                RoleCatalog.find(p.id)?.terms?.any { de.vera.relationship.roles.RoleText.normalize(it).contains(q) } == true) }
            if (q.isEmpty() && cat == null && recent.isNotEmpty()) {
                Text("Zuletzt verwendet", style = MaterialTheme.typography.labelMedium)
                picks.filter { it.id in recent }.forEach { p -> PickRow(p, marked == p) { marked = p } }
                Text("Alle Rollen", style = MaterialTheme.typography.labelMedium)
            }
            shown.take(60).forEach { p -> PickRow(p, marked == p) { marked = p } }
            if (shown.size > 60) Text("Weitere Treffer: Suche genauer.", style = MaterialTheme.typography.labelSmall)
            marked?.let { m ->
                Text(m.description, style = MaterialTheme.typography.bodySmall)
                if (m.cls == AdultClass.FAMILY) Text("Familienrolle: Alltag, Gespräche und Geschichten, ohne Romantik und ohne Erwachsenenbereich.", style = MaterialTheme.typography.labelSmall)
                if (m.cls == AdultClass.MINOR_CONTEXT) Text("Rolle aus Schule oder Kindheit: ohne Romantik und ohne Erwachsenenbereich.", style = MaterialTheme.typography.labelSmall)
                OutlinedButton(onClick = { onPick(m) }) { Text("„${m.name}“ übernehmen") }
            }
            if (onCreate != null) TextButton(onClick = onCreate) { Text("Eigene Rolle anlegen") }
        }
    }
}

@Composable
private fun PickRow(p: Pick, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text((if (selected) "● " else "") + p.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        classLabel(p.cls)?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
    }
}

/** Eigene Rolle (§4). Die Einstufung zeigt das Ergebnis der Prüfung; es gibt keinen Schalter, der sie überstimmt. */
@Composable
private fun CustomRoleForm(onCancel: () -> Unit, onSave: (RoleClassifier.CustomRoleInput) -> Unit) {
    var name by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf(RoleCategory.FREUNDSCHAFT) }
    var desc by remember { mutableStateOf("") }
    var aliases by remember { mutableStateOf("") }
    var expectations by remember { mutableStateOf("") }
    var family by remember { mutableStateOf(false) }
    var professional by remember { mutableStateOf(false) }
    val input = RoleClassifier.CustomRoleInput(name, cat, desc, aliases, expectations = expectations, markedFamily = family, markedProfessional = professional)
    val locked = name.isNotBlank() && RoleClassifier.familyLocked(input)
    val cls = RoleClassifier.classify(input)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Eigene Rolle", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(name, { name = it.take(60) }, label = { Text("Name der Rolle") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RoleCategory.entries.forEach { c -> FilterChip(cat == c, { cat = c }, label = { Text(c.label) }) }
            }
            OutlinedTextField(desc, { desc = it.take(300) }, label = { Text("Kurzbeschreibung") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(aliases, { aliases = it.take(200) }, label = { Text("Andere Bezeichnungen (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(expectations, { expectations = it.take(300) }, label = { Text("Typische Erwartungen (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(family || locked || cat == RoleCategory.FAMILIE, { if (!locked && cat != RoleCategory.FAMILIE) family = it }, enabled = !locked && cat != RoleCategory.FAMILIE)
                Text("Familienrolle")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(professional, { professional = it })
                Text("Berufliche Rolle")
            }
            if (name.isNotBlank()) Text(
                when (cls) {
                    AdultClass.FAMILY -> "Einstufung: Familienrolle. Alltag, Gespräche und Geschichten, ohne Romantik und ohne Erwachsenenbereich."
                    AdultClass.MINOR_CONTEXT -> "Einstufung: Schule oder Kindheit. Ohne Romantik und ohne Erwachsenenbereich."
                    AdultClass.UNCLEAR -> "Einstufung: nicht eindeutig. Ohne Romantik und ohne Erwachsenenbereich."
                    AdultClass.POWER_REVIEW -> "Einstufung: berufliche Rolle mit Machtgefälle."
                    AdultClass.ELIGIBLE -> "Einstufung: keine Einschränkung durch die Rolle."
                },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(enabled = name.isNotBlank(), onClick = { onSave(input.copy(markedFamily = family || locked)) }) { Text("Speichern") }
                TextButton(onClick = onCancel) { Text("Abbrechen") }
            }
        }
    }
}
