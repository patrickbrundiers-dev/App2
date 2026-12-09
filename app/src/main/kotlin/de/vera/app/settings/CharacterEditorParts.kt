package de.vera.app.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.vera.character.BehaviorRule
import de.vera.character.Catalog
import de.vera.character.Category
import de.vera.character.CharacterSettings
import de.vera.character.Frequency
import de.vera.character.Kind
import de.vera.character.Preset
import de.vera.character.Presets
import de.vera.character.ProfileCompiler
import de.vera.character.TraitDef
import de.vera.character.TraitValue
import java.util.UUID

/** Aufklappbarer Bereich einer Kategorie mit allen Eigenschaften (Charaktereditor 2.0, ADR-038). */
@Composable
fun CategorySection(
    category: Category,
    settings: CharacterSettings,
    onChange: (CharacterSettings) -> Unit,
    initiallyOpen: Boolean = false,
    note: String? = null,
) {
    var open by rememberSaveable(category.name) { mutableStateOf(initiallyOpen) }
    val defs = Catalog.of(category)
    val set = defs.count { settings.value(it.key) != null }
    val preset = Presets.find(settings.presetId)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth().clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(category.label, style = MaterialTheme.typography.titleMedium)
                    Text(if (set == 0) "nicht eingestellt" else "$set von ${defs.size} eingestellt", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(if (open) "▲" else "▼")
            }
            if (open) {
                Text(category.help, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                note?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error) }
                defs.forEach { def -> TraitEditor(def, settings.values[def.key], onChange = { v -> onChange(if (v == null) settings.without(def.key) else settings.copy(values = settings.values + (def.key to v))) }) }
                Row {
                    if (preset != null) TextButton(onClick = { onChange(settings.resetCategory(category, preset)) }) { Text("Auf Vorlage zurücksetzen") }
                    if (set > 0) TextButton(onClick = { onChange(settings.copy(values = settings.values.filterValues { Catalog.find(it.key)?.category != category })) }) { Text("Leeren") }
                }
            }
        }
    }
}

/** Ein Bedienelement passend zur Art der Eigenschaft. [onChange] mit null = Wert entfernen (neutraler Standard). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TraitEditor(def: TraitDef, value: TraitValue?, onChange: (TraitValue?) -> Unit) {
    val current = value?.takeIf { it.enabled }?.values.orEmpty()
    fun emit(values: List<String>) = onChange(values.takeIf { it.isNotEmpty() }?.let { TraitValue(def.key, it) })
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        when (val k = def.kind) {
            is Kind.Choice -> {
                Text(def.label, style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    k.options.forEach { o ->
                        val selected = o.key in current
                        FilterChip(selected = selected, onClick = { emit(if (selected) emptyList() else listOf(o.key)) }, label = { Text(o.label) })
                    }
                }
                if (def.help.isNotBlank()) Text(def.help, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            is Kind.Multi -> {
                Text(def.label + if (k.max < 20) " (höchstens ${k.max})" else "", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    k.options.forEach { o ->
                        val selected = o.key in current
                        FilterChip(
                            selected = selected,
                            enabled = selected || current.size < k.max,
                            onClick = { emit(if (selected) current - o.key else current + o.key) },
                            label = { Text(o.label) },
                        )
                    }
                }
            }
            is Kind.Scale -> {
                val step = current.firstOrNull()?.toIntOrNull() ?: 0
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(k.left, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Text(scaleLabel(step), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text(k.right, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                }
                Slider(
                    value = step.toFloat(), valueRange = -2f..2f, steps = 3,
                    onValueChange = { v -> val n = Math.round(v); if (n != step) emit(if (n == 0) emptyList() else listOf(n.toString())) },
                )
            }
            is Kind.Text -> {
                OutlinedTextField(
                value = current.firstOrNull().orEmpty(),
                onValueChange = { t -> onChange(if (t.isBlank()) null else TraitValue(def.key, listOf(t.take(k.maxLength)))) },
                label = { Text(def.label) }, placeholder = { Text(k.hint) },
                singleLine = !k.multiline && k.maxLength <= 100, minLines = if (k.multiline) 3 else 1, maxLines = if (k.multiline) 12 else 4,
                supportingText = if (k.multiline) ({ Text("${current.firstOrNull().orEmpty().length} / ${k.maxLength}") }) else null,
                modifier = Modifier.fillMaxWidth(),
            )
                if (def.help.isNotBlank()) Text(def.help, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun scaleLabel(step: Int) = when (step) { -2 -> "◀◀ sehr"; -1 -> "◀ eher"; 1 -> "eher ▶"; 2 -> "sehr ▶▶"; else -> "egal" }

/** Hinweise des Compilers: Widersprüche verständlich anzeigen (Auftrag §8.1). */
@Composable
fun ConflictList(compiled: ProfileCompiler.Compiled) {
    if (compiled.conflicts.isEmpty() && compiled.dropped.isEmpty()) return
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Hinweise", style = MaterialTheme.typography.titleSmall)
            compiled.conflicts.forEach { c ->
                val (mark, color) = when (c.severity) {
                    ProfileCompiler.Severity.INFO -> "ℹ" to MaterialTheme.colorScheme.onSurfaceVariant
                    ProfileCompiler.Severity.WARNING -> "⚠" to MaterialTheme.colorScheme.error
                    ProfileCompiler.Severity.BLOCKED -> "⛔" to MaterialTheme.colorScheme.error
                }
                Text("$mark ${c.message}", style = MaterialTheme.typography.bodySmall, color = color)
            }
            if (compiled.dropped.isNotEmpty()) {
                Text(
                    "ℹ Nicht alles passt in den Platz, den die KI pro Nachricht hat. Gerade weggelassen: ${compiled.dropped.joinToString()}. " +
                        "Vorlieben kommen trotzdem, wenn das Gespräch sie berührt.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Vorlage auswählen (Auftrag §4). */
@Composable
fun PresetDialog(
    onPick: (Preset) -> Unit,
    onDismiss: () -> Unit,
    own: List<de.vera.character.OwnTemplate> = emptyList(),
    onPickOwn: (de.vera.character.OwnTemplate) -> Unit = {},
    onDeleteOwn: (de.vera.character.OwnTemplate) -> Unit = {},
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Vorlage wählen") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Setzt Startwerte. Du kannst danach alles ändern. Deine eigenen Regeln bleiben erhalten.", style = MaterialTheme.typography.labelMedium)
                if (own.isNotEmpty()) {
                    Text("Eigene Vorlagen", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    own.forEach { t ->
                        androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Text(t.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).clickable { onPickOwn(t) }.padding(vertical = 6.dp))
                            TextButton(onClick = { onDeleteOwn(t) }) { Text("Löschen") }
                        }
                    }
                    Text("Mitgelieferte Vorlagen", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                }
                Presets.ALL.forEach { p ->
                    Column(Modifier.fillMaxWidth().clickable { onPick(p) }.padding(vertical = 4.dp)) {
                        Text(p.name, style = MaterialTheme.typography.titleSmall)
                        Text(p.about, style = MaterialTheme.typography.bodySmall)
                        Text(p.behavior, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

/** Eigene Wenn-Dann-Regeln (Auftrag §5). */
@Composable
fun RulesSection(settings: CharacterSettings, onChange: (CharacterSettings) -> Unit) {
    var editing by remember { mutableStateOf<BehaviorRule?>(null) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Eigene Verhaltensregeln", style = MaterialTheme.typography.titleMedium)
            Text(
                "Wenn … dann … Zum Beispiel: „Wenn sie unsicher ist“ → „fragt sie nach, statt etwas zu erfinden“. " +
                    "Deine Regeln gehen den Vorlagen vor. Regeln mit Eifersucht, Drohungen, Schuldgefühlen oder Kontrolle werden nicht verwendet.",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            settings.rules.forEach { r ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable { editing = r }) {
                        Text("Wenn ${r.trigger.removePrefix("wenn ").removePrefix("Wenn ")}", style = MaterialTheme.typography.bodyMedium)
                        Text("→ ${r.behavior} (${r.frequency.label})" + if (r.source == de.vera.character.Source.PRESET) " · aus Vorlage" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = r.enabled, onCheckedChange = { on -> onChange(settings.copy(rules = settings.rules.map { if (it.id == r.id) it.copy(enabled = on) else it })) })
                }
            }
            if (settings.rules.size < BehaviorRule.MAX_RULES) {
                TextButton(onClick = { editing = BehaviorRule(UUID.randomUUID().toString(), "", "") }) { Text("+ Regel hinzufügen") }
            }
        }
    }
    editing?.let { r ->
        RuleDialog(
            rule = r,
            isNew = settings.rules.none { it.id == r.id },
            onSave = { saved ->
                val rules = if (settings.rules.any { it.id == saved.id }) settings.rules.map { if (it.id == saved.id) saved else it } else settings.rules + saved
                onChange(settings.copy(rules = rules)); editing = null
            },
            onDelete = { onChange(settings.copy(rules = settings.rules.filter { it.id != r.id })); editing = null },
            onDismiss = { editing = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuleDialog(rule: BehaviorRule, isNew: Boolean, onSave: (BehaviorRule) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var trigger by remember { mutableStateOf(rule.trigger) }
    var behavior by remember { mutableStateOf(rule.behavior) }
    var exceptions by remember { mutableStateOf(rule.exceptions) }
    var frequency by remember { mutableStateOf(rule.frequency) }
    var priority by remember { mutableStateOf(rule.priority) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Neue Regel" else "Regel bearbeiten") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(trigger, { trigger = it.take(BehaviorRule.MAX_TEXT) }, label = { Text("Wenn … (Situation)") }, placeholder = { Text("z. B. sie anderer Meinung ist") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(behavior, { behavior = it.take(BehaviorRule.MAX_TEXT) }, label = { Text("… dann (Verhalten)") }, placeholder = { Text("z. B. erklärt sie ruhig ihren Standpunkt") }, modifier = Modifier.fillMaxWidth())
                Text("Wie oft", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Frequency.entries.forEach { f -> FilterChip(selected = frequency == f, onClick = { frequency = f }, label = { Text(f.label) }) }
                }
                OutlinedTextField(exceptions, { exceptions = it.take(BehaviorRule.MAX_TEXT) }, label = { Text("Ausnahmen (optional)") }, placeholder = { Text("z. B. nicht im Rollenspiel") }, modifier = Modifier.fillMaxWidth())
                Text("Wichtigkeit (wenn sich Regeln widersprechen)", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1 to "sehr wichtig", 3 to "normal", 5 to "nebensächlich").forEach { (p, l) -> FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(l) }) }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = trigger.isNotBlank() && behavior.isNotBlank(),
                onClick = {
                    onSave(rule.copy(trigger = trigger.trim(), behavior = behavior.trim(), exceptions = exceptions.trim(), frequency = frequency, priority = priority, source = de.vera.character.Source.USER))
                },
            ) { Text("Übernehmen") }
        },
        dismissButton = {
            Row {
                if (!isNew) TextButton(onClick = onDelete) { Text("Löschen") }
                TextButton(onClick = onDismiss) { Text("Abbrechen") }
            }
        },
    )
}
