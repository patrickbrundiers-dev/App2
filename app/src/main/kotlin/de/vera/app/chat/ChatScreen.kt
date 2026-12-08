package de.vera.app.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import de.vera.ai.parser.RoleplaySegmenter
import de.vera.app.AppContainer
import de.vera.core.model.ChatRole
import de.vera.core.model.ConversationKind

@Composable
fun ChatScreen(vm: ChatViewModel, container: AppContainer) {
    val state by vm.state.collectAsState()
    val engineState by container.activeEngine.state.collectAsState()
    var input by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val ready = engineState is de.vera.ai.engine.EngineState.Ready || engineState is de.vera.ai.engine.EngineState.Generating

    LaunchedEffect(state.messages.size, state.messages.lastOrNull()?.text?.length) {
        if (state.messages.isNotEmpty()) listState.animateScrollToItem(state.messages.size - 1)
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            KIND_LABELS.forEach { (kind, label) ->
                FilterChip(selected = state.kind == kind, onClick = { vm.setKind(kind) }, label = { Text(label) })
            }
            TextButton(onClick = vm::clear) { Text("Neu") }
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
        if (!ready && !state.generating) {
            Text(
                "Kein Modell geladen. Unter „Modelle“ ein Modell importieren und laden, oder dort die Test-Engine einschalten.",
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(12.dp),
            )
        }
        if (state.droppedFromContext > 0) {
            Text(
                "${state.droppedFromContext} ältere Nachrichten passen nicht mehr in den Kontext.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, contentPadding = androidx.compose.foundation.layout.PaddingValues(8.dp)) {
            items(state.messages, key = { it.id }) { MessageBubble(it) }
        }
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Nachricht an VERA") },
                modifier = Modifier.weight(1f),
                maxLines = 5,
            )
            if (state.generating) {
                OutlinedButton(onClick = vm::stop, modifier = Modifier.padding(start = 8.dp)) { Text("Stopp") }
            } else {
                Button(
                    onClick = { vm.send(input); input = "" },
                    enabled = input.isNotBlank() && ready,
                    modifier = Modifier.padding(start = 8.dp),
                ) { Text("Senden") }
            }
        }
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
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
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
