package de.vera.app.resources

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import de.vera.bench.BenchSuite

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ResourcesScreen(vm: ResourcesViewModel) {
    val ui by vm.ui.collectAsState()
    val context = LocalContext.current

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
                "Bei knappem RAM oder starker Hitze bricht der Test von selbst ab.",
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
            OutlinedButton(onClick = { vm.runDialogueTests(context) }, modifier = Modifier.fillMaxWidth()) { Text("Dialogtests §16 (A–H)") }
            OutlinedButton(onClick = { vm.runDbSpike(context) }, modifier = Modifier.fillMaxWidth()) { Text("Datenbank-Test (Gedächtnis, ohne Modell)") }
        }
        ui.message?.let { Text(it) }
        if (ui.lastReport != null) {
            Button(onClick = { vm.share(context) }, modifier = Modifier.fillMaxWidth()) { Text("Letzten Bericht teilen (JSON)") }
        }
    }
}
