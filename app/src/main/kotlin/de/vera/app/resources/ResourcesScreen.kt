package de.vera.app.resources

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import de.vera.bench.BenchSuite
import de.vera.bench.ConsistencyScripts

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ResourcesScreen(vm: ResourcesViewModel, container: de.vera.app.AppContainer) {
    val ui by vm.ui.collectAsState()
    val context = LocalContext.current
    // Beim ersten Messlauf einmal nach Benachrichtigungen fragen: dort stehen Fortschritt und „Abbrechen“, wenn VERA minimiert ist.
    val notifyPermission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { }
    androidx.compose.runtime.LaunchedEffect(ui.running != null) {
        if (ui.running != null && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) notifyPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Ressourcen", style = MaterialTheme.typography.headlineSmall)
        ui.snapshot?.let { s ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("RAM frei: ${s.availMemMb} von ${s.totalMemMb} MB" + if (s.lowMemory) " (knapp!)" else "")
                    Text("VERA belegt: ${s.appPssMb} MB (nativ ${s.nativeHeapMb} MB)")
                    Text("Akku: ${s.batteryPercent ?: "?"} % · ${s.batteryTempC ?: "?"} °C" + if (s.charging == true) " · lädt" else "")
                    Text("Temperaturstatus: ${s.thermalLabel}" + (s.thermalHeadroom?.let { " · Reserve %.2f".format(it) } ?: ""))
                    Text("Freier Speicher: ${s.freeStorageMb / 1024} GB")
                    Text("Energiesparmodus: ${if (s.powerSaveMode) "an" else "aus"} · Flugmodus: ${if (s.airplaneMode) "an" else "aus"}")
                }
            }
        }

        Text("Messen", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Vor dem Messen: Akku über 50 %, Energiesparmodus aus, andere Apps schließen, Handy nicht am Ladegerät. " +
                "Bei knappem RAM oder starker Hitze bricht der Test von selbst ab. " +
                "Du kannst VERA während des Laufs minimieren: Fortschritt und „Abbrechen“ stehen dann in der Benachrichtigung.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Wiederholungen:")
            (1..3).forEach { n -> FilterChip(selected = ui.repetitions == n, onClick = { vm.setRepetitions(n) }, label = { Text("$n") }) }
        }
        Text("Testfälle", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BenchSuite.ALL.forEach { c ->
                FilterChip(selected = c.id in ui.selectedCases, onClick = { vm.toggleCase(c.id) }, label = { Text(c.id.removePrefix("BM-")) })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Intimmodus-Tests (I, J) einschließen")
                Text("Prüft Modellverhalten und Stopp mit der echten Zustimmungslogik. Antworten werden nicht in den Bericht geschrieben. Standard: aus.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = ui.includeIntimateOptIn, onCheckedChange = vm::setIntimateOptIn)
        }

        // Messenger-Chatgefühl M2 (ADR-056): Technikzeile im Chat nur auf Wunsch.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Diagnose im Chat zeigen")
                Text("Zeigt unter ihren Antworten Zeit bis zum ersten Zeichen, Gesamtzeit und „fortgesetzt/neu eingelesen“. Standard: aus.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val diag by container.chatDiagnostics.collectAsState()
            Switch(checked = diag, onCheckedChange = container::setChatDiagnostics)
        }

        Text("Konsistenz (Charakter 5.0)", style = MaterialTheme.typography.titleMedium)
        Text(
            "Ein Zug = deine Nachricht plus ihre Antwort. Läuft nur im Speicher mit Livia und der neutralen Testfigur Mara; " +
                "deine Figuren, Chats und Erinnerungen bleiben unberührt. Wiederholungen oben = Anzahl Seeds (11, 22, 33).",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("livia" to "Livia", "neutral" to "Testfigur", "beide" to "Beide").forEach { (k, l) ->
                FilterChip(selected = ui.consistencyFigure == k, onClick = { vm.setConsistencyFigure(k) }, label = { Text(l) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ConsistencyScripts.ALL.forEach { sc ->
                FilterChip(selected = ui.consistencyScript == sc.id, onClick = { vm.setConsistencyScript(sc.id) }, label = { Text("${sc.turns} Züge") })
            }
        }
        // Szenario 1.0 Paket 6: Treffen-Skripte (Café, Neustart, Wechsel in den Chat). Gleiche Figuren, eigene IDs.
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ConsistencyScripts.SCENARIO.forEach { sc ->
                val label = when (sc.id) { "SC10" -> "Treffen"; "SCR" -> "Neustart"; "SCM" -> "Wechsel"; else -> sc.id }
                FilterChip(selected = ui.consistencyScript == sc.id, onClick = { vm.setConsistencyScript(sc.id) }, label = { Text(label) })
            }
        }
        // Chatverlauf 2.0 Phase E: Natürlichkeit (Stil) und Pause & Termin (Zeit, offene Punkte), mit Gesprächsfluss an/aus.
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ConsistencyScripts.FLOW.forEach { sc ->
                val label = when (sc.id) { "N12" -> "Natürlichkeit"; "NP" -> "Pause & Termin"; "NC" -> "Akkuschrauber (Mara, Lena)"; "NK" -> "Absprachen Kuchen (Mara, Lena)"; "NA" -> "Anschlussfragen (Mara, Lena)"; "MS" -> "Messenger (Mara, Lena)"; else -> sc.id }
                FilterChip(selected = ui.consistencyScript == sc.id, onClick = { vm.setConsistencyScript(sc.id) }, label = { Text(label) })
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("aus" to "Gesprächsfluss aus", "an" to "an", "vergleich" to "Vergleich").forEach { (k, l) ->
                FilterChip(selected = ui.consistencyFlow == k, onClick = { vm.setConsistencyFlow(k) }, label = { Text(l) })
            }
        }
        container.lastPromptParts.collectAsState().value?.let { lp ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("Letzter Chat-Prompt (geschätzte Token je Teil)", style = MaterialTheme.typography.titleSmall)
                    Text(lp.parts.entries.filter { it.value > 0 }.joinToString(" · ") { "${PART_LABELS[it.key] ?: it.key} ${it.value}" }, style = MaterialTheme.typography.bodySmall)
                    Text(
                        "Summe ${lp.parts.values.sum()} von ${lp.window}" + if (lp.dropped > 0) " · ${lp.dropped} ältere Nachrichten gekürzt" else " · nichts gekürzt",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    // Chatverlauf 2.0 (ADR-048, A1): Fortsetzungsquote seit App-Start.
                    val (reused, total) = container.engineReuse.collectAsState().value
                    if (total > 0) Text(
                        "Gespräch fortgesetzt: $reused von $total Antworten seit App-Start (sonst wurde der Verlauf neu eingelesen)",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    // Conversation Integrity P6: Protokoll der letzten Züge, ohne Chattexte.
                    val turns = container.turnDiagnostics.list()
                    if (turns.isNotEmpty()) {
                        val repeats = turns.count { it.attempts > 1 }
                        Text(
                            "Diagnose: ${turns.size} Züge seit App-Start" + if (repeats > 0) " · $repeats Wiederholung(en) neu erzeugt" else "",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = {
                            de.vera.app.bench.Exporter.share(context, de.vera.app.bench.Exporter.write(context, "vera-diagnose", container.turnDiagnostics.toJson()))
                        }) { Text("Diagnose teilen (JSON, ohne Chattexte)") }
                    }
                }
            }
        }
        IntentCard()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Antworttexte mit exportieren")
                Text("Nur für die manuelle Prüfung. Standard: aus, dann enthält der Export nur Messwerte.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = ui.consistencyTexts, onCheckedChange = vm::setConsistencyTexts)
        }
        if (ui.engineLabel.isNotEmpty()) Text(ui.engineLabel, style = MaterialTheme.typography.labelSmall)
        if (ui.consistencyOverview.isNotEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ui.consistencyOverview.forEach { Text(it, style = MaterialTheme.typography.labelSmall) }
                }
            }
        }

        if (ui.running != null) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("Läuft: ${ui.running}")
                    ui.progress?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
                    OutlinedButton(onClick = vm::cancelRun) { Text("Abbrechen") }
                }
            }
        } else {
            Text(
                "Während der Messung bleibt der Bildschirm an (stark gedimmt). Nicht ausschalten und VERA im Vordergrund lassen, " +
                    "sonst hält Android die Messung an. Am besten am Ladegerät.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = { vm.runSuite(context) }, modifier = Modifier.fillMaxWidth()) { Text("Testfälle starten") }
            OutlinedButton(onClick = { vm.runQuickBenchmark(context) }, modifier = Modifier.fillMaxWidth()) { Text("Tempo-Test (40 Prompts)") }
            OutlinedButton(onClick = { vm.runConsistency(context) }, modifier = Modifier.fillMaxWidth()) { Text("Konsistenz-Test starten") }
            OutlinedButton(onClick = { vm.runDialogueTests(context) }, modifier = Modifier.fillMaxWidth()) { Text("Dialogtests §16 (A–H)") }
            OutlinedButton(onClick = { vm.runDbSpike(context) }, modifier = Modifier.fillMaxWidth()) { Text("Datenbank-Test (Gedächtnis, ohne Modell)") }
        }
        ui.message?.let { Text(it) }
        if (ui.lastReport != null) {
            Button(onClick = { vm.share(context) }, modifier = Modifier.fillMaxWidth()) { Text("Letzten Bericht teilen (JSON)") }
        }
    }
}

/**
 * Intuitive Chatsteuerung Phase 3: Mess-Lauf der Erkennung (fester Korpus, ohne Modell, mit Zeit je Entscheidung) und
 * „Satz prüfen“, um eigene Sätze am Gerät zu testen. Nichts wird gespeichert.
 */
@Composable
private fun IntentCard() {
    var result by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<List<String>>(emptyList()) }
    var probe by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Chatsteuerung: Erkennung", style = MaterialTheme.typography.titleSmall)
            OutlinedButton(onClick = { result = de.vera.conversation.IntentBench.run().lines() }, modifier = Modifier.fillMaxWidth()) {
                Text("Erkennung messen (${de.vera.conversation.IntentBench.CORPUS.size} Sätze)")
            }
            result.forEach { Text(it, style = MaterialTheme.typography.labelSmall) }
            androidx.compose.material3.OutlinedTextField(
                probe, { probe = it.take(300) }, label = { Text("Satz prüfen") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            if (probe.isNotBlank()) {
                val chat = de.vera.conversation.ChatIntent.decide(de.vera.conversation.ChatIntent.Input(probe, inMeetup = false, roleplay = false, nearness = false))
                val meet = de.vera.conversation.ChatIntent.decide(de.vera.conversation.ChatIntent.Input(probe, inMeetup = true, roleplay = false, nearness = false))
                Text("Im Chat: ${intentLabel(chat)}", style = MaterialTheme.typography.labelSmall)
                Text("Im Treffen: ${intentLabel(meet)}", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private fun intentLabel(d: de.vera.conversation.ChatIntent.Decision): String = when (val a = d.action) {
    is de.vera.conversation.ChatIntent.Action.StartMeetup -> "startet Treffen (${a.type.label})"
    is de.vera.conversation.ChatIntent.Action.AskMeetup -> "Figur fragt nach (${a.type.label})"
    de.vera.conversation.ChatIntent.Action.EndMeetup -> "beendet das Treffen"
    de.vera.conversation.ChatIntent.Action.PauseMeetup -> "pausiert das Treffen"
    de.vera.conversation.ChatIntent.Action.MuteToday -> "heute nur reden"
    de.vera.conversation.ChatIntent.Action.Line -> "Hinweis an die Figur"
    de.vera.conversation.ChatIntent.Action.None -> "normal weiterreden"
} + " · ${d.category.name.lowercase()} · ${d.confidence.name.lowercase()}"

/** Namen der Prompt-Teile für die Kürzungsdiagnose (Szenario 1.0 Paket 6). */
private val PART_LABELS = mapOf(
    "identitaet" to "Figur", "regeln" to "Regeln", "treffen" to "Treffen", "modus" to "Beziehung/Modus", "geschuetzt" to "Geschützt",
    "zug" to "Zugkontext", "verlauf" to "Verlauf", "nachricht" to "Nachricht",
)
