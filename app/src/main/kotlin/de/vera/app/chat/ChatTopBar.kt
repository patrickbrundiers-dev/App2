package de.vera.app.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.vera.app.ui.VeraAvatar
import de.vera.core.model.ConversationKind

/**
 * Kompakte Chat-Kopfzeile (docs/NAVIGATION_2_PHASE_A_B.md §5): Zurück, kleines Bild, Name, Statuszeile, Menü.
 * Bild und Name sind zusammen eine Tippfläche zum Profil.
 */
@Composable
fun ChatTopBar(
    name: String,
    bitmap: android.graphics.Bitmap?,
    status: String?,
    statusIsError: Boolean,
    kind: ConversationKind,
    /** Begleiterin 2.0 (B4): männliche Figur heißt im Menü „Begleiter“. */
    male: Boolean = false,
    canClear: Boolean,
    onBack: () -> Unit,
    onProfile: () -> Unit,
    onStatusClick: (() -> Unit)?,
    onKind: (ConversationKind) -> Unit,
    onClear: () -> Unit,
    onCharacterSettings: () -> Unit,
    onMemory: () -> Unit,
    /** Szenario 1.0 Paket 4: Gerade läuft ein erfundenes Treffen (dann keine Gesprächsart, kein „Neues Gespräch“). */
    inMeetup: Boolean = false,
    /** Messenger-Chatgefühl M7 (ADR-056): aktuelle Situation (Treffen, Startszene, Rollenspiel-Szene) unter dem Namen. */
    situation: String? = null,
    onStartMeetup: () -> Unit = {},
    onMeetups: () -> Unit = {},
) {
    var menu by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    Column {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = "Zurück" }) { Text("←", style = MaterialTheme.typography.titleLarge) }
            Row(
                Modifier.weight(1f).clickable(role = Role.Button, onClickLabel = "Profil von $name öffnen", onClick = onProfile).padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VeraAvatar(bitmap, name, 36.dp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    // Status („schreibt …“, Fehler, kein Modell) geht vor; sonst die Situation in Akzentfarbe.
                    val fallback = if (inMeetup) "Erfundenes Treffen" else if (kind == ConversationKind.ROLEPLAY) "Rollenspiel" else null
                    val sub = status ?: situation ?: fallback
                    if (sub != null) {
                        Text(
                            sub,
                            style = MaterialTheme.typography.labelMedium,
                            color = when {
                                statusIsError -> MaterialTheme.colorScheme.error
                                status == null && situation != null -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = if (onStatusClick != null) Modifier.clickable(onClick = onStatusClick) else Modifier,
                        )
                    }
                }
            }
            Box {
                TextButton(onClick = { menu = true }, modifier = Modifier.semantics { contentDescription = "Chatmenü" }) { Text("⋮", style = MaterialTheme.typography.titleLarge) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Profil ansehen") }, onClick = { menu = false; onProfile() })
                    HorizontalDivider()
                    if (!inMeetup) {
                        Text("Gesprächsart", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                        // Begleiterin 2.0 (B4): Bezeichnung nach Geschlecht der Figur und ein Satz, was die Art bedeutet.
                        ConversationKind.entries.forEach { k ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text((if (k == kind) "✓ " else "    ") + de.vera.conversation.CompanionMode.label(k, male))
                                        Text(
                                            "    " + de.vera.conversation.CompanionMode.hint(k),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                },
                                onClick = { menu = false; onKind(k) },
                            )
                        }
                        DropdownMenuItem(text = { Text("Gemeinsames Erlebnis starten …") }, onClick = { menu = false; onStartMeetup() })
                        HorizontalDivider()
                    }
                    DropdownMenuItem(text = { Text("Gemeinsame Erlebnisse") }, onClick = { menu = false; onMeetups() })
                    if (!inMeetup) DropdownMenuItem(text = { Text("Neues Gespräch …") }, enabled = canClear, onClick = { menu = false; confirmClear = true })
                    DropdownMenuItem(text = { Text("Einstellungen von $name") }, onClick = { menu = false; onCharacterSettings() })
                    DropdownMenuItem(text = { Text("Gedächtnis") }, onClick = { menu = false; onMemory() })
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Neues Gespräch beginnen?") },
            text = { Text("Der bisherige Chatverlauf mit $name wird geleert. Gedächtnis, Tagebuch und eure Beziehung bleiben.") },
            confirmButton = { Button(onClick = { confirmClear = false; onClear() }) { Text("Neu beginnen") } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Abbrechen") } },
        )
    }
}


