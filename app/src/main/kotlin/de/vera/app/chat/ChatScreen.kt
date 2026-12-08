package de.vera.app.chat

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.vera.ai.engine.EngineState
import de.vera.ai.parser.RoleplaySegmenter
import de.vera.app.AppContainer
import de.vera.core.model.CharacterId
import de.vera.core.model.ChatRole
import de.vera.core.model.ConversationKind

/**
 * Hauptbildschirm: Avatar des aktiven Charakters in der Mitte, darunter der Chat.
 * Modelle, Messen und Datenschutz liegen in den Einstellungen (Zahnrad).
 */
@Composable
fun ChatScreen(
    vm: ChatViewModel,
    container: AppContainer,
    onOpenSettings: () -> Unit,
    onEditCharacter: (CharacterId?) -> Unit,
) {
    val state by vm.state.collectAsState()
    val engineState by container.activeEngine.state.collectAsState()
    val testEngine by container.useTestEngine.collectAsState()
    val characters by container.characters.list.collectAsState()
    val activeId by container.characters.activeId.collectAsState()
    val avatars by container.characters.avatars.collectAsState()
    var input by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val ready = engineState is EngineState.Ready || engineState is EngineState.Generating

    LaunchedEffect(state.messages.size, state.messages.lastOrNull()?.text?.length) {
        if (state.messages.isNotEmpty()) listState.animateScrollToItem(state.messages.size - 1)
    }

    val empty = state.messages.isEmpty()
    val avatarSize by animateDpAsState(if (empty) 220.dp else 88.dp, label = "avatar")

    Column(Modifier.fillMaxSize().imePadding()) {
        // Kopfzeile: Charakterwahl und Einstellungen.
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (characters.size > 1) characters.forEach { c ->
                    SmallAvatar(
                        bitmap = avatars[c.id],
                        letter = c.name.take(1),
                        selected = c.id == activeId,
                        onClick = { container.characters.select(c.id) },
                    )
                }
                TextButton(onClick = { onEditCharacter(null) }) { Text("+ Charakter") }
            }
            TextButton(onClick = onOpenSettings) { Text("⚙", style = MaterialTheme.typography.titleLarge) }
        }

        // Avatar in der Mitte.
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(avatarSize).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onEditCharacter(state.characterId) },
                contentAlignment = Alignment.Center,
            ) {
                val bmp = state.characterId?.let { avatars[it] }
                if (bmp != null) {
                    Image(bmp.asImageBitmap(), contentDescription = "Bild von ${state.characterName}", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Text(
                        if (empty) "Tippen, um ein Bild\nauszuwählen" else state.characterName.take(1),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = if (empty) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.headlineMedium,
                    )
                }
            }
            Text(state.characterName, style = if (empty) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium)
            val status = when {
                state.dbError != null -> state.dbError!!
                testEngine -> "Test-Engine (ohne Sprachmodell)"
                else -> when (val s = engineState) {
                    is EngineState.Ready -> "bereit"
                    is EngineState.Generating -> "schreibt …"
                    is EngineState.Loading -> "Modell wird geladen …"
                    is EngineState.Failed -> "Fehler: ${s.error.message}"
                    EngineState.NotLoaded -> "Kein Modell geladen. Einstellungen → Modelle"
                }
            }
            Text(
                status,
                style = MaterialTheme.typography.labelMedium,
                color = if (state.dbError != null || engineState is EngineState.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KIND_LABELS.forEach { (kind, label) ->
                FilterChip(selected = state.kind == kind, onClick = { vm.setKind(kind) }, label = { Text(label) })
            }
            TextButton(onClick = vm::clear, enabled = !empty) { Text("Neues Gespräch") }
        }
        if (state.kind == ConversationKind.ROLEPLAY) {
            OutlinedTextField(
                value = state.scene,
                onValueChange = vm::setScene,
                label = { Text("Szene: Ort, Rollen, Ausgangslage") },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                maxLines = 3,
            )
        }
        if (state.droppedFromContext > 0) {
            Text(
                "${state.droppedFromContext} ältere Nachrichten passen nicht mehr in den Kontext. Wichtiges steht im Gedächtnis.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, contentPadding = PaddingValues(8.dp)) {
            items(state.messages, key = { it.id }) { MessageBubble(it) }
        }
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Nachricht an ${state.characterName}") },
                modifier = Modifier.weight(1f),
                maxLines = 5,
            )
            if (state.generating) {
                OutlinedButton(onClick = vm::stop, modifier = Modifier.padding(start = 8.dp)) { Text("Stopp") }
            } else {
                Button(
                    onClick = { vm.send(input); input = "" },
                    enabled = input.isNotBlank() && ready && !state.loading,
                    modifier = Modifier.padding(start = 8.dp),
                ) { Text("Senden") }
            }
        }
    }
}

@Composable
private fun SmallAvatar(bitmap: android.graphics.Bitmap?, letter: String, selected: Boolean, onClick: () -> Unit, size: Dp = 40.dp) {
    val ring = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Box(
        Modifier.size(size).clip(CircleShape).border(2.dp, ring, CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) Image(bitmap.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Text(letter.uppercase())
    }
}

private val KIND_LABELS = listOf(
    ConversationKind.NORMAL to "Alltag",
    ConversationKind.COMPANION to "Begleiterin",
    ConversationKind.ROLEPLAY to "Rollenspiel",
)

@Composable
private fun MessageBubble(m: UiMessage) {
    val mine = m.role == ChatRole.USER
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
        Column(
            Modifier.widthIn(max = 320.dp)
                .background(
                    if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    RoundedCornerShape(16.dp),
                )
                .padding(12.dp),
        ) {
            val text = if (m.text.isEmpty() && m.streaming) AnnotatedString("…") else styled(m.text)
            Text(text)
            m.error?.let { Text("Fehler: $it", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall) }
            m.stats?.let { s ->
                val ttft = s.timeToFirstTokenMillis?.let { "erstes Zeichen ${it} ms · " } ?: ""
                Text("$ttft${s.totalMillis} ms", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        m.memoryNote?.let {
            Text(
                it,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp).widthIn(max = 320.dp),
            )
        }
    }
}

/** Handlung kursiv, Gedanken kursiv und blasser, Rede normal (ADR-023). */
@Composable
private fun styled(text: String): AnnotatedString {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    return buildAnnotatedString {
        RoleplaySegmenter.segment(text).forEachIndexed { i, seg ->
            if (i > 0) append(" ")
            when (seg.kind) {
                RoleplaySegmenter.Segment.Kind.ACTION -> withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = muted)) { append(seg.text) }
                RoleplaySegmenter.Segment.Kind.THOUGHT -> withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = muted.copy(alpha = 0.7f))) { append("(${seg.text})") }
                RoleplaySegmenter.Segment.Kind.SPEECH -> append(seg.text)
            }
        }
    }
}
