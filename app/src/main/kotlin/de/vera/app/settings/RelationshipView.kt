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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.vera.relationship.state.RelationshipRules
import de.vera.relationship.state.RelationshipState
import de.vera.relationship.state.Stage

/**
 * Sichtbarer Beziehungsfortschritt (Wunsch Patrick 2026-12-09, beantwortet BEZIEHUNGSSYSTEM §8 „Werte sichtbar?“ mit Ja).
 * Eigene Stufennamen, keine Punkte zum Kaufen: Fortschritt entsteht nur durch Gespräche und gemeinsame Zeit.
 */
@Composable
fun RelationshipProgress(r: RelationshipState, romanceAllowed: Boolean) {
    val p = RelationshipRules.progress(r, romanceAllowed)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(r.stage.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(p.next?.label ?: "höchste Stufe", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LinearProgressIndicator(progress = { p.fraction }, modifier = Modifier.fillMaxWidth().height(10.dp))
        when {
            p.next == null -> Text("Ihr seid auf der höchsten Stufe.", style = MaterialTheme.typography.labelMedium)
            p.waitingForYou -> Text(
                "Bereit für „${p.next!!.label}“. Sie spricht es an, du entscheidest.",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
            )
            p.missing.isNotEmpty() -> Text("Bis „${p.next!!.label}“: " + p.missing.joinToString(", "), style = MaterialTheme.typography.labelMedium)
        }
        Value("Vertrautheit", r.familiarity)
        Value("Vertrauen", r.trust)
        Value("Zuneigung", r.affection)
        Text("${r.conversationDays} Gesprächstage", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Text("Stufen", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
        Stage.entries.forEach { s ->
            val mark = when {
                s.ordinal < r.stage.ordinal -> "✓"
                s == r.stage -> "●"
                s.needsRomance && !romanceAllowed -> "🔒"
                else -> "○"
            }
            val note = when {
                s.needsRomance && !romanceAllowed && s.ordinal > r.stage.ordinal -> " · nur mit Romantik (Einstellungen)"
                else -> ""
            }
            Column(Modifier.padding(vertical = 2.dp)) {
                Text(
                    "$mark  ${s.label}$note",
                    style = if (s == r.stage) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
                    color = if (s.ordinal > r.stage.ordinal) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
                Text(s.about, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 22.dp))
            }
        }
        Text(
            "Die Beziehung wächst mit Gesprächstagen, Persönlichem, 👍 und gemeinsamen Erlebnissen. Grober Ton kostet Vertrauen. " +
                "Eine neue Stufe gibt es nur, wenn du zustimmst.",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Value(label: String, v: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(96.dp))
        LinearProgressIndicator(progress = { v / 100f }, modifier = Modifier.weight(1f).height(6.dp))
        Text(" $v", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(36.dp))
    }
}
