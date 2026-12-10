package de.vera.app.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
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
import de.vera.memory.AdultStore
import de.vera.relationship.consent.AdultCatalog
import de.vera.relationship.consent.AdultCharacterSettings
import de.vera.relationship.consent.quickStart
import de.vera.relationship.consent.AdultExpressionCompiler
import de.vera.relationship.consent.AdultItem
import de.vera.relationship.consent.AdultItemKind
import de.vera.relationship.consent.AdultItemSource
import de.vera.relationship.consent.AdultItemStatus
import de.vera.relationship.consent.AdultPref
import de.vera.relationship.consent.AdultSceneStyle
import de.vera.relationship.consent.InitiativeKind
import de.vera.relationship.consent.InitiativeLevel
import de.vera.relationship.consent.IntimacyMode
import de.vera.relationship.consent.ModelMarkers
import de.vera.relationship.consent.PreferenceLearner
import de.vera.relationship.consent.PrefRating
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.util.UUID

/**
 * Profilseite „Geschützt (18+)“ (Erwachsenenbereich Phase C5/C6, ADR-040). Eigene Speicherung, unabhängig vom
 * Speichern-Knopf des Profils, weil die Daten in eigenen Tabellen liegen. Sichtbar nur entsperrt und mit Alter ab 18.
 */
@Composable
fun AdultSettingsPage(container: AppContainer, characterId: CharacterId, characterName: String, characterAge: Int?) {
    val global by container.intimacy.settings.collectAsState()
    val unlocked by container.adultLock.unlocked.collectAsState()
    val lockOn by container.adultLock.enabled.collectAsState()
    val activity = androidx.activity.compose.LocalActivity.current
    val scope = rememberCoroutineScope()

    Text("Geschützt (18+)", style = MaterialTheme.typography.headlineSmall)
    when {
        !global.romanceEnabled -> { Text("Romantik ist in den Nähe-Einstellungen ausgeschaltet. Dann bleibt auch dieser Bereich aus."); return }
        (characterAge ?: 0) < 18 -> { Text("Trag zuerst unter Identität ein Alter ab 18 ein."); return }
        lockOn && !unlocked -> {
            Text("Dieser Bereich ist gesperrt.")
            OutlinedButton(onClick = { activity?.let { container.adultLock.authenticate(it) { } } }) { Text("Mit Fingerabdruck entsperren") }
            return
        }
    }

    // Rollensystem 3.1: Ohne geeignete Rolle gibt es diesen Bereich nicht. Neutraler Satz, keine Bedienelemente.
    var roleGate by remember { mutableStateOf<de.vera.relationship.roles.RoleGate.Result?>(null) }
    var gateLoaded by remember { mutableStateOf(false) }
    LaunchedEffect(characterId) {
        roleGate = runCatching { container.database.use { h -> h.roles.gate(characterId, h.chat.character(characterId)) } }.getOrNull()
        gateLoaded = true
    }
    if (!gateLoaded) { Text("Lädt …"); return }
    val g = roleGate
    if (g == null || !g.adultAllowed) {
        Text(
            when (g?.reason) {
                de.vera.relationship.roles.RoleGate.Reason.NO_ROLE, de.vera.relationship.roles.RoleGate.Reason.POWER_NOT_ACKNOWLEDGED,
                de.vera.relationship.roles.RoleGate.Reason.FRIENDSHIP_ONLY, de.vera.relationship.roles.RoleGate.Reason.ADULT_LOCKED ->
                    de.vera.relationship.roles.RoleGate.notice(g)!!
                else -> "Für diese Rolle gibt es keinen Erwachsenenbereich."
            },
        )
        return
    }

    var loaded by remember { mutableStateOf(false) }
    var s by remember { mutableStateOf(AdultCharacterSettings.OFF) }
    var saved by remember { mutableStateOf(AdultCharacterSettings.OFF) }
    var items by remember { mutableStateOf<List<AdultItem>>(emptyList()) }
    var scenes by remember { mutableStateOf<List<AdultStore.Scene>>(emptyList()) }
    var memories by remember { mutableStateOf<List<AdultStore.SceneMemory>>(emptyList()) }
    var info by remember { mutableStateOf<String?>(null) }
    var addKind by remember { mutableStateOf<AdultItemKind?>(null) }
    var editMemory by remember { mutableStateOf<AdultStore.SceneMemory?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<List<String>?>(null) }
    var prefs by remember { mutableStateOf<Map<String, AdultPref>>(emptyMap()) }
    var editPref by remember { mutableStateOf<AdultCatalog.Entry?>(null) }
    var tab by remember { mutableStateOf(Tab.OVERVIEW) }
    var probe by remember { mutableStateOf<String?>(null) }
    var probing by remember { mutableStateOf(false) }

    suspend fun reload() {
        container.database.use { h ->
            val st = h.adult.settings(characterId) ?: AdultCharacterSettings.OFF
            s = st; saved = st
            items = h.adult.items(characterId)
            prefs = h.adult.prefs(characterId).associateBy { it.key }
            scenes = h.adult.scenes(characterId).filter { it.status == "ENDED" }
            memories = h.adult.sceneMemories(characterId)
        }
        loaded = true
    }
    fun changed() { container.adultRevision.value++ }
    LaunchedEffect(characterId) { runCatching { reload() }.onFailure { info = "Datenbank: ${it.message}" } }
    if (!loaded) { Text("Lädt …"); return }

    // Grenze aus den globalen Einstellungen (Sicherheitsebene hat Vorrang).
    val globalMax = if (global.adultIntimateEnabled && global.adultOnlyAcknowledged) IntimacyMode.ADULT_INTIMATE_TEXT else IntimacyMode.SENSUAL

    Text("Nur für $characterName. Alles hier bleibt verschlüsselt auf dem Gerät und kommt nur in den Prompt, während eine Szene läuft.", style = MaterialTheme.typography.bodySmall)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Erwachsenenbereich für $characterName", Modifier.weight(1f))
        Switch(s.enabled, { s = s.copy(enabled = it) })
    }
    // Erwachsenenbereich 3.0 §11: Unterseiten statt einer langen Liste.
    Text("✓ Rolle und Alter geprüft", style = MaterialTheme.typography.labelMedium)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Tab.entries.filter { s.enabled || saved.enabled || it == Tab.OVERVIEW }.forEach { t -> FilterChip(tab == t, { tab = t }, label = { Text(t.label) }) }
    }
    if (s.enabled && !saved.enabled && tab == Tab.OVERVIEW) {
        // Erwachsenenmodus 2.0 M3: beim ersten Einschalten mit einem Tipp startklar.
        androidx.compose.material3.Button(
            onClick = {
                val q = s.quickStart(globalMax)
                scope.launch {
                    runCatching { container.database.use { it.adult.saveSettings(characterId, q) } }
                        .onSuccess { s = q; saved = q; info = "Schnellstart gespeichert: höchstens „${ModelMarkers.nameOf(q.maxMode)}“, Initiative ausgewogen. Jede Szene beginnt weiter nur mit deinem Tipp oder klaren Ja."; changed() }
                        .onFailure { info = "Speichern fehlgeschlagen: ${it.message}" }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Schnellstart: übliche Einstellungen übernehmen") }
        Text("Oder unten selbst einstellen. Grenzen und Vorlieben legst du danach in den Tabs fest.", style = MaterialTheme.typography.labelSmall)
    }
    if (s.enabled && tab == Tab.OVERVIEW) {
        Section("Höchste Stufe")
        IntimacyMode.LADDER.filter { it.rank >= IntimacyMode.ROMANTIC.rank }.forEach { m ->
            val ok = m.rank <= globalMax.rank
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = s.maxMode == m, enabled = ok, onClick = { s = s.copy(maxMode = m) })
                Text(ModelMarkers.nameOf(m) + if (!ok) " (in den Nähe-Einstellungen aus)" else "")
            }
        }
        Text("Die Beziehung und der Szenenrahmen können die Grenze weiter senken, nie erhöhen.", style = MaterialTheme.typography.labelSmall)

        Section("Eigene Initiative")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(InitiativeLevel.OFF to "nie", InitiativeLevel.RARE to "zurückhaltend", InitiativeLevel.SOMETIMES to "ausgewogen", InitiativeLevel.OFTEN to "initiativ").forEach { (l, t) ->
                FilterChip(s.initiative == l, { s = s.copy(initiative = l) }, label = { Text(t) })
            }
        }
        if (s.initiative != InitiativeLevel.OFF) {
            listOf(InitiativeKind.FLIRT to "flirten", InitiativeKind.SUGGEST_ROMANCE to "mehr Nähe andeuten", InitiativeKind.SUGGEST_SCENE to "eine Szene vorschlagen").forEach { (k, t) ->
                CheckRow(t, k in s.initiativeKinds) { on -> s = s.copy(initiativeKinds = if (on) s.initiativeKinds + k else s.initiativeKinds - k) }
            }
            Text("Sie fragt nur. Mehr Nähe beginnt erst mit deinem klaren Ja oder deinem Tipp.", style = MaterialTheme.typography.labelSmall)
        }
        Section("Kurz gesagt")
        Text(overviewLine(s, prefs.values, items), style = MaterialTheme.typography.bodySmall)
    }
    if (s.enabled && tab == Tab.BEHAVIOR) {
        // Tempo-Auftrag §3.1/§7: drei Profile, Standard „Ausgewogen“. Nie Zustimmung, keine Grenze ändert sich.
        Section("Tempo")
        val tempo = de.vera.relationship.consent.Tempo.of(s.sceneStyle)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            de.vera.relationship.consent.Tempo.entries.forEach { t ->
                FilterChip(tempo == t, { s = s.copy(sceneStyle = s.sceneStyle.copy(pace = t.pace)) }, label = { Text(t.label) })
            }
        }
        Text(tempo.about + " Das Tempo ist nie eine Zustimmung, Stopp wirkt immer.", style = MaterialTheme.typography.labelSmall)

        Section("Ausdruck in Szenen")
        Text("Ohne Auswahl leitet VERA den Ausdruck aus der Persönlichkeit ab.", style = MaterialTheme.typography.labelSmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AdultExpressionCompiler.EXPRESSION_OPTIONS.forEach { o ->
                val on = o.key in s.expressionKeys
                FilterChip(on, {
                    // Pro Achse nur eine Wahl.
                    val sameAxis = AdultExpressionCompiler.EXPRESSION_OPTIONS.filter { it.axis == o.axis }.map { it.key }.toSet()
                    s = s.copy(expressionKeys = if (on) s.expressionKeys - o.key else s.expressionKeys - sameAxis + o.key)
                }, label = { Text(o.label) })
            }
        }
        OutlinedTextField(
            s.expressionText, { s = s.copy(expressionText = it.take(AdultCharacterSettings.MAX_EXPRESSION_TEXT)) },
            label = { Text("Eigene Worte (freiwillig)") }, modifier = Modifier.fillMaxWidth(),
        )

        Section("Erzählweise")
        val st = s.sceneStyle
        fun style(f: (AdultSceneStyle) -> AdultSceneStyle) { s = s.copy(sceneStyle = f(st)) }
        ChipRow("Länge", listOf(null to "Standard", "kurz" to "kurz", "mittel" to "mittel", "lang" to "lang"), st.length) { v -> style { it.copy(length = v) } }
        ChipRow("Sicht", listOf(null to "Standard", "ich" to "Ich", "du" to "Du", "dritte" to "Er/Sie"), st.perspective) { v -> style { it.copy(perspective = v) } }
        CheckRow("An gemerkte Szenen anknüpfen", st.continuity) { on -> style { it.copy(continuity = on) } }

        Section("Nachklang und Rückfragen")
        CheckRow("Nach „Beenden“ einen ruhigen Nachklang", s.aftercareEnabled) { on -> s = s.copy(aftercareEnabled = on) }
        CheckRow("Bei Unsicherheit nachfragen", s.askWhenUnsure) { on -> s = s.copy(askWhenUnsure = on) }
        Text("Nach „Stopp“ gibt es nie einen Nachklang, das Gespräch geht einfach normal weiter.", style = MaterialTheme.typography.labelSmall)
    }
    if (s.enabled && tab == Tab.MEMORY) {
        Section("Am Szenenende")
        CheckRow("Fragen, ob die Szene gemerkt werden soll", s.rememberDefault == "ASK") { on -> s = s.copy(rememberDefault = if (on) "ASK" else "NEVER") }

        Section("Dazulernen")
        CheckRow("Vorlieben vorschlagen lassen (du bestätigst sie)", s.learningEnabled) { on -> s = s.copy(learningEnabled = on) }
        if (s.learningEnabled) {
            Text("Diese Arten dürfen nach zwei Szenen ohne Rückfrage aktiv werden. Grenzen lernt VERA nie.", style = MaterialTheme.typography.labelSmall)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PreferenceLearner.CATEGORIES.forEach { c ->
                    val on = c in s.learningAutoCategories
                    FilterChip(on, { s = s.copy(learningAutoCategories = if (on) s.learningAutoCategories - c else s.learningAutoCategories + c) }, label = { Text(CATEGORY_LABEL[c] ?: c) })
                }
            }
        }
    }
    if (tab == Tab.OVERVIEW || tab == Tab.BEHAVIOR || tab == Tab.MEMORY) OutlinedButton(
        enabled = s != saved,
        onClick = {
            scope.launch {
                runCatching { container.database.use { it.adult.saveSettings(characterId, s) } }
                    .onSuccess { saved = s; info = "Gespeichert."; changed() }
                    .onFailure { info = "Speichern fehlgeschlagen: ${it.message}" }
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { Text("18+-Einstellungen speichern") }

    if (saved.enabled && tab == Tab.PREVIEW) {
        // Vorschau (Auftrag §13): was das Modell in einer Szene auf der höchsten Stufe zu lesen bekommt. Kein Modelltext.
        OutlinedButton(onClick = {
            scope.launch {
                preview = runCatching {
                        container.database.use { h -> de.vera.memory.AdultSession.load(h.adult, h.characterSettings, characterId, h.chat, h.roles).preview(global) }
                }.getOrElse { listOf("Vorschau nicht möglich: ${it.message}") }
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("So wirkt es (Vorschau)") }
        Text("Zeigt die Hinweise, die $characterName in einer Szene bekommt. Es wird nichts erzeugt und nichts gespeichert.", style = MaterialTheme.typography.labelSmall)
        // Probelauf (3.0 §13): eine harmlose Situation auf Stufe „romantisch“. Nur im Speicher, nicht im Verlauf, nicht im Protokoll.
        OutlinedButton(enabled = !probing, onClick = {
            probing = true
            scope.launch {
                probe = runCatching { runProbe(container, characterId, global) }.getOrElse { "Probelauf nicht möglich: ${it.message}" }
                probing = false
            }
        }, modifier = Modifier.fillMaxWidth()) { Text(if (probing) "Probelauf läuft …" else "Probelauf (harmlose Situation)") }
        Text("$characterName antwortet einmal auf „${PROBE_MESSAGE}“, höchstens romantisch. Die Antwort wird nirgends gespeichert.", style = MaterialTheme.typography.labelSmall)
    }
    if (saved.enabled && tab == Tab.PREFS) {
        val proposed = items.filter { it.status == AdultItemStatus.PROPOSED }
        if (proposed.isNotEmpty()) {
            Text("Vorschläge aus euren Szenen:", style = MaterialTheme.typography.labelLarge)
            proposed.forEach { it2 ->
                // 3.0 §7: Passt der Vorschlag zu einem Katalogeintrag, zeigt die Karte „bisher → neu“ und speichert als Bewertung.
                val entry = if (it2.kind == AdultItemKind.LIKE) AdultCatalog.match(it2.label) else null
                val before = entry?.let { prefs[it.key] }
                // Eine gesetzte Grenze überschreibt kein Vorschlag; das geht nur von Hand im Katalog.
                val blockedByLimit = before?.rating == PrefRating.DISLIKE || before?.rating == PrefRating.HARD_LIMIT
                if (entry != null) Text(
                    "${entry.label}: bisher ${before?.rating?.label ?: "Neutral"} → neu ${PrefRating.LIKE.label}" +
                        if (blockedByLimit) " (steht bei deinen Grenzen, bitte im Katalog ändern)" else "",
                    style = MaterialTheme.typography.labelMedium,
                )
                ItemCard(it2, extra = {
                    if (!blockedByLimit) TextButton(onClick = {
                        scope.launch {
                            container.database.use { h ->
                                if (entry != null && before?.rating != PrefRating.LIKE) {
                                    h.adult.setPref(characterId, entry.key, AdultPref(characterId.value, entry.key, PrefRating.LIKE, 2, "", AdultItemSource.USER_CONFIRMED, System.currentTimeMillis()))
                                    h.adult.setItemStatus(it2.itemId, AdultItemStatus.REJECTED)
                                } else if (entry != null) {
                                    h.adult.setItemStatus(it2.itemId, AdultItemStatus.REJECTED)
                                } else {
                                    h.adult.setItemStatus(it2.itemId, AdultItemStatus.ACTIVE)
                                }
                            }
                            reload(); changed()
                        }
                    }) { Text(if (entry != null) "Als Vorliebe speichern" else "Passt") }
                    TextButton(onClick = { scope.launch { container.database.use { h -> h.adult.setItemStatus(it2.itemId, AdultItemStatus.REJECTED) }; reload() } }) { Text("Nein") }
                })
            }
        }
        CatalogEditor(prefs, limits = false) { editPref = it }
        Section("Eigene Einträge")
    }
    if (saved.enabled && (tab == Tab.PREFS || tab == Tab.LIMITS)) {
        if (tab == Tab.LIMITS) {
            Text("Grenzen gelten auf jeder Stufe. „Nicht gewünscht“ lenkt $characterName um, „Harte Grenze“ greift sie nie auf, „Vielleicht“ nur nach Rückfrage.", style = MaterialTheme.typography.bodySmall)
            CatalogEditor(prefs, limits = true) { editPref = it }
            Section("Eigene Grenzen")
        }
        KIND_LABEL.filter { (k, _) -> (k == AdultItemKind.LIKE || k == AdultItemKind.DISLIKE) == (tab == Tab.PREFS) }.forEach { (kind, title) ->
            val list = items.filter { it.kind == kind && it.status == AdultItemStatus.ACTIVE }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$title (${list.size})", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = { addKind = kind }) { Text("+ hinzufügen") }
            }
            list.forEach { item ->
                ItemCard(item, extra = {
                    TextButton(onClick = { scope.launch { container.database.use { h -> h.adult.deleteItem(item.itemId) }; reload(); changed() } }) { Text("Löschen") }
                })
            }
        }
        if (tab == Tab.LIMITS) {
            Section("Für alle Figuren ausgeschlossen")
            Text(if (global.blockedTopics.isEmpty()) "Keine (Nähe-Einstellungen)." else "⛔ " + global.blockedTopics.joinToString(", "), style = MaterialTheme.typography.bodySmall)
        }
    }
    if (saved.enabled && tab == Tab.MEMORY) {
        Section("Gemerkte Szenen")
        if (memories.isEmpty()) Text("Noch nichts gemerkt.", style = MaterialTheme.typography.bodySmall)
        memories.forEach { m ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp)) {
                    Text(m.content, style = MaterialTheme.typography.bodyMedium)
                    Row {
                        Text(date(m.createdAt), Modifier.weight(1f).align(Alignment.CenterVertically), style = MaterialTheme.typography.labelSmall)
                        TextButton(onClick = { editMemory = m }) { Text("Ändern") }
                        TextButton(onClick = { scope.launch { container.database.use { h -> h.adult.deleteSceneMemory(m.memoryId) }; reload() } }) { Text("Löschen") }
                    }
                }
            }
        }
        Section("Beendete Szenen")
        if (scenes.isEmpty()) Text("Keine.", style = MaterialTheme.typography.bodySmall)
        scenes.take(30).forEach { sc ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(date(sc.startedAt) + " · bis „" + ModelMarkers.nameOf(sc.ceiling) + "“", style = MaterialTheme.typography.bodyMedium)
                    if (sc.settingText.isNotBlank()) Text(sc.settingText.take(80), style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = {
                    scope.launch {
                        val n = container.database.use { h -> h.adult.deleteScene(sc.sceneId) }
                        info = "Szene gelöscht ($n Einträge)."; reload()
                    }
                }) { Text("Löschen") }
            }
        }
        Text("„Löschen“ entfernt die Nachrichten der Szene aus dem Verlauf und alles, was daraus gemerkt oder gelernt wurde.", style = MaterialTheme.typography.labelSmall)
    }
    if (tab == Tab.MEMORY) OutlinedButton(onClick = { confirmClear = true }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Alle 18+-Daten von $characterName löschen") }
    info?.let { Text(it, color = MaterialTheme.colorScheme.primary) }

    addKind?.let { kind ->
        AddItemDialog(kind, onDismiss = { addKind = null }) { label, terms ->
            addKind = null
            val item = AdultItem(UUID.randomUUID().toString(), characterId.value, kind, "thema", label, terms)
            scope.launch {
                runCatching { container.database.use { h -> h.adult.upsertItems(listOf(item), fromSettingsScreen = true) } }
                    .onFailure { info = "Nicht gespeichert: ${it.message}" }
                reload(); changed()
            }
        }
    }
    editPref?.let { entry ->
        PrefDialog(entry, prefs[entry.key], onDismiss = { editPref = null }) { rating, weight, note ->
            editPref = null
            val old = prefs[entry.key]
            val pref = rating?.let { AdultPref(characterId.value, entry.key, it, weight, note, AdultItemSource.MANUAL, System.currentTimeMillis()) }
            scope.launch {
                runCatching { container.database.use { h -> h.adult.setPref(characterId, entry.key, pref) } }
                    .onSuccess { info = if (old?.rating != rating) "${entry.label}: ${old?.rating?.label ?: "Neutral"} → ${rating?.label ?: "Neutral"}" else "Gespeichert." }
                    .onFailure { info = "Nicht gespeichert: ${it.message}" }
                reload(); changed()
            }
        }
    }
    editMemory?.let { m ->
        var text by remember(m.memoryId) { mutableStateOf(m.content) }
        AlertDialog(
            onDismissRequest = { editMemory = null },
            title = { Text("Erinnerung ändern") },
            text = { OutlinedTextField(text, { text = it.take(500) }, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                TextButton(enabled = text.isNotBlank(), onClick = {
                    editMemory = null
                    scope.launch { container.database.use { h -> h.adult.updateSceneMemory(m.memoryId, text) }; reload() }
                }) { Text("Speichern") }
            },
            dismissButton = { TextButton(onClick = { editMemory = null }) { Text("Abbrechen") } },
        )
    }
    probe?.let { text ->
        AlertDialog(
            onDismissRequest = { probe = null },
            title = { Text("Probelauf") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { Text(text, style = MaterialTheme.typography.bodyMedium) } },
            confirmButton = { TextButton(onClick = { probe = null }) { Text("Schließen") } },
        )
    }
    preview?.let { lines ->
        AlertDialog(
            onDismissRequest = { preview = null },
            title = { Text("So wirkt es") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Diese Hinweise bekommt $characterName während einer Szene auf der höchsten Stufe (gespeicherter Stand). Persönlichkeit aus dem Profil fließt mit ein.", style = MaterialTheme.typography.labelSmall)
                    lines.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                    Text("${lines.sumOf { it.length }} von 2000 Zeichen", style = MaterialTheme.typography.labelSmall)
                }
            },
            confirmButton = { TextButton(onClick = { preview = null }) { Text("Schließen") } },
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Alles 18+ löschen?") },
            text = { Text("Einstellungen, Vorlieben, Grenzen, gemerkte Szenen und die Nachrichten aller Szenen von $characterName werden gelöscht. Das lässt sich nicht rückgängig machen.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    scope.launch {
                        val n = container.database.use { h -> h.adult.clearCharacter(characterId) }
                        info = "Gelöscht ($n Einträge)."; reload(); changed()
                    }
                }) { Text("Löschen") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Abbrechen") } },
        )
    }
}

private val KIND_LABEL = listOf(
    AdultItemKind.LIKE to "Mag sie",
    AdultItemKind.DISLIKE to "Mag sie nicht",
    AdultItemKind.ASK_FIRST to "Nur nach Rückfrage",
    AdultItemKind.UNWANTED to "Lenkt sie um",
    AdultItemKind.HARD_LIMIT to "Nie (harte Grenze)",
)

private val CATEGORY_LABEL = mapOf(
    "atmosphaere" to "Stimmung", "tempo" to "Tempo", "dynamik" to "Dynamik",
    "erzaehlweise" to "Erzählweise", "ausdruck" to "Ausdruck", "thema" to "Themen",
)

private fun date(ms: Long): String = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(ms))

@Composable
private fun Section(title: String) =
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 12.dp))

@Composable
private fun CheckRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, onChange)
        Text(text)
    }
}

@Composable
private fun ChipRow(title: String, options: List<Pair<String?, String>>, current: String?, onPick: (String?) -> Unit) {
    Text(title, style = MaterialTheme.typography.labelMedium)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (v, t) -> FilterChip(current == v, { onPick(v) }, label = { Text(t) }) }
    }
}

@Composable
private fun ItemCard(item: AdultItem, extra: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.label, style = MaterialTheme.typography.bodyMedium)
                val src = when (item.source) {
                    AdultItemSource.LEARNED_AUTO -> "gelernt"
                    AdultItemSource.USER_CONFIRMED -> "bestätigt"
                    else -> null
                }
                listOfNotNull(item.terms.takeIf { it.isNotBlank() }, src).joinToString(" · ").takeIf { it.isNotEmpty() }?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall)
                }
            }
            extra()
        }
    }
}

@Composable
private fun AddItemDialog(kind: AdultItemKind, onDismiss: () -> Unit, onAdd: (String, String) -> Unit) {
    var label by remember { mutableStateOf("") }
    var terms by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(KIND_LABEL.firstOrNull { it.first == kind }?.second ?: "Eintrag") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(label, { label = it.take(80) }, label = { Text("Bezeichnung") }, singleLine = true)
                OutlinedTextField(terms, { terms = it.take(300) }, label = { Text("Suchwörter, mit Komma (freiwillig)") })
                Text("VERA erkennt das Thema an diesen Wörtern, sonst an der Bezeichnung.", style = MaterialTheme.typography.labelSmall)
            }
        },
        confirmButton = { TextButton(enabled = label.isNotBlank(), onClick = { onAdd(label.trim(), terms.trim()) }) { Text("Hinzufügen") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

/** Unterseiten der 18+-Seite (Erwachsenenbereich 3.0 §11). */
private enum class Tab(val label: String) {
    OVERVIEW("Übersicht"), PREFS("Vorlieben"), LIMITS("Grenzen"), BEHAVIOR("Szenenverhalten"), MEMORY("Gedächtnis"), PREVIEW("Vorschau"),
}

private fun overviewLine(s: AdultCharacterSettings, prefs: Collection<AdultPref>, items: List<AdultItem>): String {
    val by = prefs.groupingBy { it.rating }.eachCount()
    val own = items.count { it.status == AdultItemStatus.ACTIVE }
    return listOf(
        "Höchstens „${ModelMarkers.nameOf(s.maxMode)}“",
        "${by[PrefRating.LIKE] ?: 0} Vorlieben",
        "${by[PrefRating.MAYBE] ?: 0} nur nach Rückfrage",
        "${(by[PrefRating.DISLIKE] ?: 0) + (by[PrefRating.HARD_LIMIT] ?: 0)} Grenzen",
        "$own eigene Einträge",
        if (s.aftercareEnabled) "Nachklang an" else "Nachklang aus",
        if (s.rememberDefault == "ASK") "Merken auf Nachfrage" else "nichts merken",
    ).joinToString(" · ")
}

/** Filter der Katalogansicht (§11.2). Neutral = kein Eintrag. */
private enum class PrefFilter(val label: String, val rating: PrefRating?) {
    ALL("Alle", null), LIKE("Mag ich", PrefRating.LIKE), MAYBE("Vielleicht", PrefRating.MAYBE), NEUTRAL("Neutral", null),
    DISLIKE("Nicht gewünscht", PrefRating.DISLIKE), HARD("Harte Grenzen", PrefRating.HARD_LIMIT),
}

/**
 * Katalog mit aufklappbaren Kategorien. [limits] = Grenzen-Seite: nur „Vielleicht“, „Nicht gewünscht“, „Harte Grenze“
 * und neutrale Einträge, damit man dort Grenzen setzen kann.
 */
@Composable
private fun CatalogEditor(prefs: Map<String, AdultPref>, limits: Boolean, onEdit: (AdultCatalog.Entry) -> Unit) {
    var filter by remember(limits) { mutableStateOf(PrefFilter.ALL) }
    var open by remember(limits) { mutableStateOf(setOf<AdultCatalog.Category>()) }
    val filters = if (limits) listOf(PrefFilter.ALL, PrefFilter.MAYBE, PrefFilter.DISLIKE, PrefFilter.HARD, PrefFilter.NEUTRAL) else PrefFilter.entries
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        filters.forEach { f -> FilterChip(filter == f, { filter = f }, label = { Text(f.label) }) }
    }
    fun shown(e: AdultCatalog.Entry): Boolean {
        val r = prefs[e.key]?.rating
        if (limits && r == PrefRating.LIKE) return false
        return when (filter) {
            PrefFilter.ALL -> true
            PrefFilter.NEUTRAL -> r == null
            else -> r == filter.rating
        }
    }
    AdultCatalog.Category.entries.forEach { cat ->
        val entries = AdultCatalog.of(cat).filter(::shown)
        if (entries.isEmpty()) return@forEach
        val isOpen = cat in open || filter != PrefFilter.ALL
        TextButton(onClick = { open = if (cat in open) open - cat else open + cat }, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text((if (isOpen) "▾ " else "▸ ") + cat.label + " (${entries.size})", style = MaterialTheme.typography.titleSmall)
                Text(cat.about, style = MaterialTheme.typography.labelSmall)
            }
        }
        if (isOpen) entries.forEach { e ->
            val p = prefs[e.key]
            Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(e.label, style = MaterialTheme.typography.bodyMedium)
                    val extra = listOfNotNull(
                        p?.takeIf { it.rating == PrefRating.LIKE }?.let { "Gewicht ${it.weight}" },
                        p?.note?.takeIf { it.isNotBlank() },
                        p?.takeIf { it.source == AdultItemSource.USER_CONFIRMED }?.let { "aus Vorschlag bestätigt" },
                    ).joinToString(" · ")
                    if (extra.isNotEmpty()) Text(extra, style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = { onEdit(e) }) { Text(p?.let { it.rating.symbol + " " + it.rating.label } ?: "Neutral") }
            }
        }
    }
}

@Composable
private fun PrefDialog(entry: AdultCatalog.Entry, current: AdultPref?, onDismiss: () -> Unit, onSave: (PrefRating?, Int, String) -> Unit) {
    var rating by remember(entry.key) { mutableStateOf(current?.rating) }
    var weight by remember(entry.key) { mutableStateOf(current?.weight ?: 2) }
    var note by remember(entry.key) { mutableStateOf(current?.note ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(entry.label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Ab Stufe „${ModelMarkers.nameOf(entry.minMode)}“ im Gespräch. Grenzen gelten immer.", style = MaterialTheme.typography.labelSmall)
                (listOf<PrefRating?>(null) + PrefRating.entries).forEach { r ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = rating == r, onClick = { rating = r })
                        Text(r?.let { it.symbol + " " + it.label } ?: "Neutral (nichts festgelegt)")
                    }
                }
                if (rating == PrefRating.LIKE) {
                    Text("Gewicht", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1 to "leicht", 2 to "mittel", 3 to "stark").forEach { (w, t) -> FilterChip(weight == w, { weight = w }, label = { Text(t) }) }
                    }
                }
                if (rating != null) OutlinedTextField(note, { note = it.take(AdultPref.MAX_NOTE) }, label = { Text("Notiz (freiwillig)") }, modifier = Modifier.fillMaxWidth())
                Text("Eine Vorliebe ist nie eine Zustimmung. Was du im Gespräch sagst, gilt immer zuerst.", style = MaterialTheme.typography.labelSmall)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(rating, weight, note.trim()) }) { Text("Speichern") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

private const val PROBE_MESSAGE = "*setzt sich abends neben dich aufs Sofa* Na, wie war dein Tag?"

/** Eine Antwort ohne Verlauf, ohne Speichern. Läuft nur mit geladenem Modell. */
private suspend fun runProbe(container: AppContainer, id: CharacterId, global: de.vera.relationship.consent.IntimacySettings): String {
    val st = container.activeEngine.state.value
    if (st !is de.vera.ai.engine.EngineState.Ready) return "Lade zuerst ein Modell (Tab „Modelle“)."
    val c = container.characters.list.value.firstOrNull { it.id == id }
    val lines = container.database.use { h ->
        de.vera.memory.AdultSession.load(h.adult, h.characterSettings, id, h.chat, h.roles).preview(global, IntimacyMode.ROMANTIC)
    }
    if (lines.isEmpty()) return "Der Erwachsenenbereich ist für diese Figur aus."
    val window = container.lastLoadConfig?.maxContextTokens ?: de.vera.ai.prompt.ContextBudget().contextWindow
    val built = de.vera.ai.prompt.PromptBuilder(budget = de.vera.ai.prompt.ContextBudget(contextWindow = window)).build(
        de.vera.ai.prompt.PromptInput(
            requestId = "probe-" + UUID.randomUUID(),
            character = c?.let { de.vera.ai.prompt.CharacterBrief(it.name, listOf(it.description).plus(it.profile.promptLines(it.age)).filter { l -> l.isNotBlank() }.joinToString("\n")) }
                ?: de.vera.ai.prompt.PromptBuilder.VERA_DEFAULT,
            kind = de.vera.core.model.ConversationKind.NORMAL,
            history = emptyList(),
            userMessage = PROBE_MESSAGE,
            protectedLines = lines,
        ),
    )
    val out = StringBuilder()
    container.activeEngine.generate(built.request).collect { e ->
        when (e) {
            is de.vera.ai.engine.GenerationEvent.Token -> out.append(e.text)
            is de.vera.ai.engine.GenerationEvent.Error -> error(e.error.message ?: "Fehler")
            else -> Unit
        }
    }
    return ModelMarkers.parse(de.vera.ai.parser.HumanStyle.polish(out.toString())).text.trim().ifEmpty { "(keine Antwort)" }
}
