package de.vera.app.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.vera.app.AppContainer
import de.vera.core.model.CharacterId
import de.vera.memory.RelationshipEngine
import de.vera.relationship.domain.ConflictStatus
import de.vera.relationship.domain.Dimension
import de.vera.relationship.domain.Phase
import de.vera.relationship.domain.RelationshipKind
import de.vera.relationship.state.RelationshipState
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/**
 * Beziehungsübersicht (Beziehungssystem 2.0, Phase 5, ADR-043). Die Phase steht in Worten da. Zahlen und Balken gibt es
 * nur mit „Werte anzeigen“, Standard aus (W1). Dazu kommen die gemeinsame Geschichte mit „Stimmt nicht“ und „Löschen“,
 * Vorschläge zum Bestätigen und offene Versprechen. [onChanged] meldet den neuen Stand an Chat oder Profil.
 */
@Composable
fun RelationshipOverview(
    container: AppContainer,
    characterId: CharacterId,
    romanceAllowed: Boolean,
    characterName: String,
    onChanged: (RelationshipState) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<RelationshipEngine.Overview?>(null) }
    var showValues by rememberSaveable { mutableStateOf(false) }
    fun reload() = scope.launch { data = container.database.use { it.relationship.engine.overview(characterId, romanceAllowed) } }
    fun act(block: (RelationshipEngine) -> RelationshipEngine.Turn) = scope.launch {
        val t = container.database.use { block(it.relationship.engine) }
        onChanged(t.display)
        data = container.database.use { it.relationship.engine.overview(characterId, romanceAllowed) }
    }
    LaunchedEffect(characterId, romanceAllowed) { reload() }
    val o = data ?: run { Text("Lädt …", style = MaterialTheme.typography.labelMedium); return }
    val m = o.model
    val kind = if (romanceAllowed) m.kind else RelationshipKind.FRIENDSHIP

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("${m.phase.label} · ${kind.label}", style = MaterialTheme.typography.titleSmall)
        Text(phaseText(m.phase), style = MaterialTheme.typography.bodySmall)
        if (m.isGuarded) {
            Text("$characterName ist gerade etwas vorsichtiger. Eure Beziehung als Ganzes bleibt.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        m.conflicts.lastOrNull { it.isOpen }?.let { c ->
            Text("Offen: ${c.description} · ${conflictText(c.status)}", style = MaterialTheme.typography.labelMedium)
        }

        m.proposedKind?.takeIf { romanceAllowed }?.let { k ->
            Text("$characterName wünscht sich mehr: ${k.label}. Du entscheidest.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { act { it.acceptProposal(characterId, romanceAllowed) } }) { Text("Ja") }
                TextButton(onClick = { act { it.declineProposal(characterId, romanceAllowed) } }) { Text("Noch nicht") }
            }
        }

        if (o.pending.isNotEmpty()) {
            Text("Stimmt das?", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
            o.pending.forEach { e ->
                Text("${e.type.label}: ${e.description}", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { act { it.confirm(characterId, e.id, romanceAllowed) } }) { Text("Ja, war so") }
                    TextButton(onClick = { act { it.correct(characterId, e.id, delete = true, romanceAllowed = romanceAllowed) } }) { Text("Nein") }
                }
            }
        }

        if (o.promises.isNotEmpty()) {
            Text("Offene Versprechen", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
            o.promises.forEach { Text("• ${it.description}", style = MaterialTheme.typography.bodySmall) }
        }

        Text("Eure gemeinsame Geschichte", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
        if (o.timeline.isEmpty()) {
            Text("Noch nichts Besonderes. Das entsteht aus euren Gesprächen.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val fmt = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
        o.timeline.forEach { e ->
            Column(Modifier.padding(vertical = 2.dp)) {
                Text("${fmt.format(Date(e.createdAt))} · ${e.type.label}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (e.description.isNotBlank() && e.description != e.type.label) Text(e.description, style = MaterialTheme.typography.bodySmall)
                Row {
                    TextButton(onClick = { act { it.correct(characterId, e.id, delete = false, romanceAllowed = romanceAllowed) } }) { Text("Stimmt nicht") }
                    TextButton(onClick = { act { it.correct(characterId, e.id, delete = true, romanceAllowed = romanceAllowed) } }) { Text("Löschen") }
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Werte anzeigen", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
            Switch(checked = showValues, onCheckedChange = { showValues = it })
        }
        if (showValues) {
            Text("Interne Werte der Figur, keine Bewertung von dir.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Dimension.entries.filter { it != Dimension.ATTRACTION || romanceAllowed }.forEach { d -> Value(d.label, m.dims[d], d.describe(m.dims[d])) }
            Text("Phasen", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
            Phase.entries.forEach { p ->
                val mark = when {
                    p.ordinal < m.phase.ordinal -> "✓"
                    p == m.phase -> "●"
                    else -> "○"
                }
                Text("$mark  ${p.label}", style = MaterialTheme.typography.bodySmall)
            }
        }
        Text(
            "Die Beziehung wächst durch Persönliches, ehrliche Gespräche, gehaltene Versprechen und gemeinsame Erlebnisse. " +
                "Pausen kosten nichts. Romantik schlägt $characterName höchstens vor, entscheiden tust du.",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun phaseText(p: Phase) = when (p) {
    Phase.GETTING_TO_KNOW -> "Ihr lernt euch gerade kennen."
    Phase.BECOMING_FAMILIAR -> "Ihr werdet miteinander vertraut und habt erste gemeinsame Themen."
    Phase.BUILDING_TRUST -> "Ihr baut Vertrauen auf, durch ehrliche Gespräche und gemeinsame Erlebnisse."
    Phase.EMOTIONAL_CLOSENESS -> "Ihr steht euch nah und teilt Persönliches."
    Phase.ESTABLISHED -> "Eure Verbindung ist gefestigt. Auch Meinungsverschiedenheiten haben Platz."
    Phase.LONG_HISTORY -> "Ihr habt eine lange gemeinsame Geschichte."
}

private fun conflictText(s: ConflictStatus) = when (s) {
    ConflictStatus.OPEN -> "noch nicht besprochen"
    ConflictStatus.ACKNOWLEDGED -> "angesprochen"
    ConflictStatus.DISCUSSING -> "ihr redet darüber"
    ConflictStatus.REPAIR_IN_PROGRESS -> "auf gutem Weg"
    ConflictStatus.RESOLVED -> "geklärt"
    ConflictStatus.CLOSED_WITHOUT_RESOLUTION -> "offen gelassen"
}

@Composable
private fun Value(label: String, v: Int, words: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(120.dp))
        LinearProgressIndicator(progress = { v / 100f }, modifier = Modifier.weight(1f).height(6.dp))
        Text(" $words", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(110.dp))
    }
}
