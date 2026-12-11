package de.vera.app.chat

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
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
import de.vera.memory.StyleRepository
import de.vera.relationship.consent.IntimacyMode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.remember
import kotlinx.coroutines.launch

/** Scrollzustand je Figur; liegt oberhalb des Chats, damit Profil öffnen und zurück die Position behält. */
class ChatScroll {
    val list = androidx.compose.foundation.lazy.LazyListState()
    /** Zuletzt behandelte Nachrichtenzahl; -1 = noch nie angezeigt (dann einmal nach unten). */
    var handledCount = -1
    var handledLength = 0
    /** Entwurf im Eingabefeld; bleibt beim Öffnen des Profils und beim Tabwechsel erhalten (Navigation 3.0 §7.2). Nicht im Saved State. */
    var draft by mutableStateOf("")
}

/**
 * Chat mit kompakter Kopfzeile (Navigation 2.0, docs/NAVIGATION_2_PHASE_A_B.md §5). Großes Bild, Figurenleiste und
 * Beziehungszeile sind ins Profil bzw. in die Übersichten gewandert; der Verlauf bekommt den Platz.
 */
@Composable
fun ChatScreen(
    vm: ChatViewModel,
    container: AppContainer,
    scroll: ChatScroll,
    onBack: () -> Unit,
    onOpenProfile: (CharacterId) -> Unit,
    onOpenCharacterSettings: (CharacterId) -> Unit,
    onOpenMemory: () -> Unit,
    onOpenModels: () -> Unit,
) {
    val state by vm.state.collectAsState()
    val engineState by container.activeEngine.state.collectAsState()
    val testEngine by container.useTestEngine.collectAsState()
    val avatars by container.characters.avatars.collectAsState()
    val expressions by container.characters.expressions.collectAsState()
    var input by scroll::draft
    val voiceState by container.voice.state.collectAsState()
    val sttState by container.speechInput.state.collectAsState()
    val micPermission = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) container.speechInput.start { text -> vm.send(text) }
    }
    val listState = scroll.list
    val showDiagnostics by container.chatDiagnostics.collectAsState()
    val ready = engineState is EngineState.Ready || engineState is EngineState.Generating
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(Unit) { vm.refreshRelationship() }
    // Nur bei wirklich neuen Nachrichten (oder wachsendem Text) nach unten, und nur wenn man schon unten war.
    // Beim Zurückkommen aus dem Profil bleibt die Position so, wie sie war.
    LaunchedEffect(state.messages.size, state.messages.lastOrNull()?.text?.length) {
        val count = state.messages.size
        val length = state.messages.lastOrNull()?.text?.length ?: 0
        if (count == 0) { scroll.handledCount = 0; scroll.handledLength = 0; return@LaunchedEffect }
        val first = scroll.handledCount < 0
        val changed = count != scroll.handledCount || length != scroll.handledLength
        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
        val nearBottom = lastVisible >= scroll.handledCount - 2
        scroll.handledCount = count
        scroll.handledLength = length
        if (first) listState.scrollToItem(count - 1)
        else if (changed && (nearBottom || state.messages.last().role == ChatRole.USER)) listState.animateScrollToItem(count - 1)
    }
    // Wer den Chat sieht, hat ihre letzte Nachricht gesehen (Ungelesen-Punkt in der Chatliste).
    LaunchedEffect(state.characterId, state.messages.size) {
        val id = state.characterId ?: return@LaunchedEffect
        if (state.messages.isNotEmpty()) container.navPrefs.markSeen(id.value, System.currentTimeMillis())
    }

    val empty = state.messages.isEmpty()
    var startMeetup by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().imePadding()) {
        val expression = remember(state.messages.lastOrNull()?.streaming, state.messages.size, state.mood) { vm.currentExpression() }
        val bmp = state.characterId?.let { id -> expression?.let { expressions[id]?.get(it) } ?: avatars[id] }
        val status = when {
            state.dbError != null -> state.dbError!!
            testEngine -> "Test-Engine (ohne Sprachmodell)"
            else -> when (val s = engineState) {
                is EngineState.Ready -> null
                is EngineState.Generating -> "schreibt …"
                is EngineState.Loading -> "Modell wird geladen …"
                is EngineState.Failed -> "Fehler: ${s.error.message}"
                EngineState.NotLoaded -> "Kein Modell geladen – hier tippen"
            }
        }
        ChatTopBar(
            name = state.characterName,
            bitmap = bmp,
            status = status,
            statusIsError = state.dbError != null || engineState is EngineState.Failed,
            kind = state.kind,
            male = state.figureMale,
            canClear = !empty,
            onBack = onBack,
            onProfile = { state.characterId?.let(onOpenProfile) },
            onStatusClick = if (engineState == EngineState.NotLoaded && !testEngine) onOpenModels else null,
            onKind = vm::setKind,
            onClear = { vm.clear(); container.directory.refreshAsync() },
            onCharacterSettings = { state.characterId?.let(onOpenCharacterSettings) },
            onMemory = onOpenMemory,
            inMeetup = state.meetup != null,
            // Messenger-Chatgefühl M7: Treffen > Startszene > Rollenspiel-Szene.
            situation = state.meetup?.let { m -> m.title.ifBlank { "Erfundenes Treffen" } }
                ?: state.openingTitle
                ?: state.scene.trim().takeIf { state.kind == ConversationKind.ROLEPLAY && it.isNotEmpty() }?.let { if (it.length > 40) it.take(39).trimEnd() + "…" else it },
            onStartMeetup = { startMeetup = true },
            onMeetups = vm::openMeetups,
        )
        // Szenario 1.0 Paket 4: im Treffen ersetzt die Szenenleiste das Szenenfeld; im Hauptchat die Karte fürs pausierte Treffen.
        state.meetup?.let { m -> MeetupBar(m, enabled = !state.generating, onPause = vm::pauseMeetup, onEnd = vm::endMeetup) }
        if (state.meetup == null) state.pausedMeetup?.let { m ->
            PausedMeetupCard(m, onResume = { vm.resumeMeetup(m.id) }, onEnd = { vm.changeMeetup(m.id, de.vera.scenario.ScenarioAction.End) }, onDismiss = vm::dismissPausedMeetup)
        }
        if (state.kind == ConversationKind.ROLEPLAY && state.meetup == null) {
            OutlinedTextField(
                value = state.scene,
                onValueChange = vm::setScene,
                label = { Text("Szene: Ort, Rollen, Ausgangslage") },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                maxLines = 3,
            )
        }
        state.relationship.proposed?.let { next ->
            if (!state.generating && state.messages.any { it.role == ChatRole.VERA && !it.system }) {
                androidx.compose.material3.Card(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("${state.characterName} wünscht sich mehr: „${next.label}“.", style = MaterialTheme.typography.bodyMedium)
                        Text("Nur du entscheidest. Ablehnen ist in Ordnung, sie fragt dann eine Weile nicht mehr.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = vm::acceptRelationshipStep) { Text("Ja, gern") }
                            OutlinedButton(onClick = vm::declineRelationshipStep) { Text("Lieber nicht") }
                        }
                    }
                }
            }
        }
        de.vera.app.settings.UserSelfAskDialog(container)
        if (state.romanceEnabled) IntimacyBar(vm, state, container.adultLock)
        state.notice?.let {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary, modifier = Modifier.weight(1f))
                TextButton(onClick = vm::dismissNotice) { Text("OK") }
            }
        }
        if (state.droppedFromContext > 0) {
            Text(
                "${state.droppedFromContext} ältere Nachrichten passen nicht mehr in den Kontext. Wichtiges steht im Gedächtnis.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(8.dp)) {
            itemsIndexed(state.messages, key = { _, item -> item.id }) { index, m ->
                // Messenger-Chatgefühl (ADR-056): nur im Handy-Chat, nie im Rollenspiel, Treffen oder einer Nähe-Szene.
                fun handy(x: UiMessage) = state.kind != ConversationKind.ROLEPLAY && state.meetup == null && x.sceneId == null && x.intimacy == IntimacyMode.NORMAL
                val reaction = if (m.role != ChatRole.USER || !handy(m)) null else state.messages.getOrNull(index + 1)
                    ?.takeIf { it.role == ChatRole.VERA && !it.system && !it.streaming && it.error == null && handy(it) }
                    ?.let { reply ->
                        val serious = de.vera.conversation.SituationLens.classify(de.vera.conversation.SituationLens.Input(m.text)) ==
                            de.vera.conversation.SituationLens.Kind.EMOTIONAL_SUPPORT
                        de.vera.ai.parser.MessengerFormat.reaction(reply.text, reply.id, state.romanceEnabled, state.emojisOff, serious)
                    }
                MessageBubble(
                    m,
                    onCopy = { copyToClipboard(context, m.text, sensitive = m.intimacy != IntimacyMode.NORMAL) },
                    onRate = { reason -> vm.rate(m.id, reason) },
                    speaking = voiceState.speakingMessageId == m.id,
                    canSpeak = state.voiceAllowed && voiceState.voices.isNotEmpty(),
                    onSpeak = { vm.toggleSpeak(m.id) },
                    messenger = state.messenger && handy(m),
                    chatCase = state.chatCase && handy(m),
                    reaction = reaction,
                    showStats = showDiagnostics,
                )
            }
        }
        if (listState.canScrollForward && state.messages.isNotEmpty()) {
            androidx.compose.material3.SmallFloatingActionButton(
                onClick = { scope.launch { listState.animateScrollToItem(state.messages.size - 1) } },
                modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
            ) { Text("↓") }
        }
        }
        val sttError = sttState.error ?: voiceState.error
        if (sttError != null) {
            Text(
                sttError,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 12.dp).clickable { container.speechInput.clearError(); container.voice.clearError() },
            )
        }
        // Wunsch Patrick 2026-12-09: nach dem Senden die Tastatur schließen.
        val keyboard = LocalSoftwareKeyboardController.current
        val focus = LocalFocusManager.current
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Nachricht an ${state.characterName}") },
                modifier = Modifier.weight(1f),
                maxLines = 5,
            )
            if (sttState.modelReady && !state.generating) {
                val recording = sttState.recording
                OutlinedButton(
                    onClick = {
                        if (recording) container.speechInput.stop()
                        else if (!container.speechInput.hasPermission()) micPermission.launch(android.Manifest.permission.RECORD_AUDIO)
                        else container.speechInput.start { text -> if (ready && !state.loading) vm.send(text) else input = text }
                    },
                    enabled = !sttState.transcribing,
                    modifier = Modifier.padding(start = 8.dp),
                ) { Text(if (sttState.transcribing) "…" else if (recording) "■ Fertig" else "🎤") }
            }
            if (state.generating) {
                OutlinedButton(onClick = vm::stop, modifier = Modifier.padding(start = 8.dp)) { Text("Stopp") }
            } else {
                Button(
                    onClick = { vm.send(input); input = ""; keyboard?.hide(); focus.clearFocus() },
                    enabled = input.isNotBlank() && ready && !state.loading,
                    modifier = Modifier.padding(start = 8.dp),
                ) { Text("Senden") }
            }
        }
    }
    if (startMeetup) {
        MeetupStartDialog(state.characterName, onStart = { type, title, setting, tone -> startMeetup = false; vm.startMeetup(type, title, setting, tone) }, onDismiss = { startMeetup = false })
    }
    state.meetups?.let { items ->
        MeetupListDialog(
            state.characterName, items, state.meetup?.id,
            onResume = vm::resumeMeetup, onAction = vm::changeMeetup, onDelete = vm::deleteMeetup,
            onConfirmEvent = vm::confirmMeetupEvent, onDeleteEvent = vm::deleteMeetupEvent, onDismiss = vm::closeMeetups,
            onShareEvent = vm::shareMeetupEvent,
            learned = state.intentLearned, onResetLearned = vm::resetIntentLearning,
        )
    }
}


@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    m: UiMessage,
    onCopy: () -> Unit,
    onRate: (StyleRepository.Reason) -> Unit,
    speaking: Boolean = false,
    canSpeak: Boolean = false,
    onSpeak: () -> Unit = {},
    /** Messenger-Chatgefühl M1 (ADR-056): ihre Antwort als mehrere Blasen. */
    messenger: Boolean = false,
    /** M4: Satzanfänge klein (Register „Chat“). */
    chatCase: Boolean = false,
    /** M3: ihre Emoji-Reaktion auf diese (deine) Nachricht. */
    reaction: String? = null,
    /** M2: Diagnosezeile nur, wenn im Messen-Tab eingeschaltet. */
    showStats: Boolean = false,
) {
    val mine = m.role == ChatRole.USER
    if (m.id.startsWith(de.vera.character.Opening.SCENE_PREFIX)) {
        // Chat-Einstieg: Startszene als Erzähltext, ohne Blase (Opening Message System 1.0).
        de.vera.app.settings.OpeningNarration(m.text, Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 12.dp))
        return
    }
    if (m.system) {
        Text(
            m.text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        )
        return
    }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val done = !mine && !m.streaming && m.error == null && m.text.isNotBlank()
    var menu by remember { mutableStateOf(false) }
    var choosing by rememberSaveable(m.id) { mutableStateOf(false) }
    // M1/M4: Aufteilung und Kleinschreibung nur in der Anzeige; gespeichert bleibt eine Nachricht.
    val parts: List<String> = when {
        m.text.isEmpty() && m.streaming -> listOf("")
        mine || !messenger -> listOf(m.text)
        else -> de.vera.ai.parser.MessengerFormat.bubbles(m.text, streaming = m.streaming)
    }.map { if (!mine && chatCase) de.vera.ai.parser.MessengerFormat.lowerStarts(it) else it }
    val time = m.at.takeIf { it > 0 && !m.streaming }?.let {
        java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalTime().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
        Box {
            Column(horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
                parts.forEachIndexed { i, part ->
                    val last = i == parts.lastIndex
                    Column(
                        Modifier.padding(top = if (i == 0) 0.dp else 3.dp).widthIn(max = 320.dp)
                            .combinedClickable(onClick = {}, onLongClick = { menu = true }, onLongClickLabel = "Optionen zur Nachricht")
                            .background(
                                if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                RoundedCornerShape(18.dp),
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Text(if (part.isEmpty() && m.streaming) AnnotatedString("…") else styled(part))
                        if (last) {
                            m.error?.let { Text("Fehler: $it", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall) }
                            // M2: Uhrzeit nur unter der letzten Blase.
                            time?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = muted, modifier = Modifier.align(Alignment.End)) }
                            if (showStats) m.stats?.let { st ->
                                val ttft = st.timeToFirstTokenMillis?.let { "erstes Zeichen ${it} ms · " } ?: ""
                                // Chatverlauf 2.0 (ADR-048): ob die Engine das Gespräch fortsetzen konnte oder alles neu eingelesen hat.
                                val reuse = if (st.conversationReused) " · fortgesetzt" else " · neu eingelesen"
                                Text("$ttft${st.totalMillis} ms$reuse", style = MaterialTheme.typography.labelSmall, color = muted)
                            }
                        }
                    }
                }
            }
            androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                androidx.compose.material3.DropdownMenuItem(text = { Text("Kopieren") }, onClick = { menu = false; onCopy() })
                if (done && canSpeak) {
                    androidx.compose.material3.DropdownMenuItem(text = { Text(if (speaking) "Vorlesen stoppen" else "Vorlesen") }, onClick = { menu = false; onSpeak() })
                }
                if (done) {
                    // 👍/👎 mit Grund: daraus lernt der Charakter seinen Ton (Wunsch Patrick: menschlich, einfühlsam).
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text(if (m.rating == StyleRepository.Reason.GOOD) "👍 Gefällt mir (gemerkt)" else "👍 Gefällt mir") },
                        onClick = { menu = false; onRate(StyleRepository.Reason.GOOD) },
                    )
                    androidx.compose.material3.DropdownMenuItem(text = { Text("👎 Passt nicht …") }, onClick = { menu = false; choosing = true })
                }
            }
        }
        // M3: ihre Reaktion als kleines Abzeichen unten an deiner Nachricht.
        reaction?.let { r ->
            Box(
                Modifier.padding(end = 6.dp).offset(y = (-6).dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                    .border(2.dp, MaterialTheme.colorScheme.background, CircleShape)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .semantics { contentDescription = "Reaktion $r" },
            ) { Text(r, style = MaterialTheme.typography.bodyMedium) }
        }
        if (speaking) TextButton(onClick = onSpeak) { Text("■ Vorlesen stoppen", style = MaterialTheme.typography.labelMedium) }
        // Bewertung bleibt sichtbar, aber klein; ändern über Langdruck.
        m.rating?.let { r ->
            Text(
                if (r == StyleRepository.Reason.GOOD) "👍" else "👎 ${r.label}",
                style = MaterialTheme.typography.labelSmall, color = muted,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        if (choosing) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(start = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                StyleRepository.Reason.entries.filter { it != StyleRepository.Reason.GOOD }.forEach { r ->
                    AssistChip(onClick = { onRate(r); choosing = false }, label = { Text(r.label, style = MaterialTheme.typography.labelSmall) })
                }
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

/**
 * Handlung kursiv, Rede normal (ADR-023). Innere Gedanken (Szenario 1.1) stehen auf eigener Zeile mit 💭, kursiv und
 * blasser, damit sie klar von gesprochener Sprache getrennt sind.
 */
@Composable
private fun styled(text: String): AnnotatedString {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    return buildAnnotatedString {
        var lastWasThought = false
        RoleplaySegmenter.segment(text).forEachIndexed { i, seg ->
            val thought = seg.kind == RoleplaySegmenter.Segment.Kind.THOUGHT
            if (i > 0) append(if (thought || lastWasThought) "\n" else " ")
            when (seg.kind) {
                RoleplaySegmenter.Segment.Kind.ACTION -> withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = muted)) { append(seg.text) }
                RoleplaySegmenter.Segment.Kind.THOUGHT -> withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = muted.copy(alpha = 0.75f))) { append("💭 ${seg.text}") }
                RoleplaySegmenter.Segment.Kind.SPEECH -> append(seg.text)
            }
            lastWasThought = thought
        }
    }
}

/**
 * Nähe-Steuerung (Master §19): Hochstufen nur durch Tippen, jede Stufe einzeln, Stopp jederzeit.
 * Sichtbar nur, wenn Romantik in den Einstellungen erlaubt ist.
 */
@Composable
private fun IntimacyBar(vm: ChatViewModel, state: ChatUiState, lock: de.vera.app.data.AdultLock) {
    val unlocked by lock.unlocked.collectAsState()
    val lockOn by lock.enabled.collectAsState()
    val activity = androidx.activity.compose.LocalActivity.current
    val mode = state.intimacyMode
    val inScene = state.sceneCeiling != null
    fun name(m: IntimacyMode) = de.vera.relationship.consent.ModelMarkers.nameOf(m)
    // Szene nur, wenn Figur, Einstellungen und Beziehung mehr als Romantik erlauben (ADR-040).
    val sceneOffer = state.adultForCharacter && state.offerCeiling.rank >= IntimacyMode.ROMANTIC.rank
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Nähe: " + when (mode) {
                    IntimacyMode.PAUSED -> "pausiert"
                    IntimacyMode.STOPPED -> "beendet"
                    else -> name(mode)
                } + (state.sceneCeiling?.let { " · bis „${name(it)}“" } ?: ""),
                style = MaterialTheme.typography.labelMedium,
            )
            when {
                inScene && mode == IntimacyMode.PAUSED -> {
                    AssistChip(onClick = vm::continueScene, label = { Text("Weiter") })
                    AssistChip(onClick = vm::endScene, label = { Text("Beenden") })
                    Button(onClick = vm::stopScene) { Text("Stopp") }
                }
                inScene -> {
                    Button(onClick = vm::stopScene) { Text("Stopp") }
                    AssistChip(onClick = vm::pause, label = { Text("Pause") })
                    AssistChip(onClick = vm::fadeOut, label = { Text("Ausblenden") })
                    AssistChip(onClick = vm::endScene, label = { Text("Beenden") })
                }
                mode == IntimacyMode.PAUSED || mode == IntimacyMode.STOPPED -> {
                    AssistChip(onClick = vm::backToNormal, label = { Text("Normal weiter") })
                    AssistChip(onClick = vm::resumeRomance, label = { Text("Romantisch weiter") })
                }
                else -> {
                    if (sceneOffer) {
                        if (state.offerCeiling.isAdult && lockOn && !unlocked) {
                            AssistChip(onClick = { activity?.let { a -> lock.authenticate(a) { } } }, label = { Text("18+ entsperren") })
                        }
                        // Paket 3: Szene aus der letzten Sitzung nur per Tipp fortsetzen (neue Prüfung, neue Zustimmung).
                        if (state.resumable != null && !state.sceneSuggested) {
                            AssistChip(onClick = { vm.resumeScene() }, label = { Text("Szene fortsetzen") })
                        }
                        // „Ja im Gespräch“: kein Dialog. Ein Tipp oder ein klares Ja auf ihren Vorschlag startet die Nähe.
                        AssistChip(
                            onClick = { vm.startNearness() },
                            label = { Text(if (state.sceneSuggested) "Ja ♥" else "Mehr Nähe ♥") },
                        )
                        if (state.sceneSuggested) AssistChip(onClick = vm::declineSuggestion, label = { Text("Lieber nicht") })
                    }
                    if (mode == IntimacyMode.NORMAL) AssistChip(onClick = vm::enableRomance, label = { Text("Romantik") })
                    if (mode == IntimacyMode.ROMANTIC || mode == IntimacyMode.SENSUAL) AssistChip(onClick = vm::backToNormal, label = { Text("Normal") })
                }
            }
        }
        state.askFirst?.let { (_, label) ->
            Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("„$label“ nur nach Rückfrage.", style = MaterialTheme.typography.labelSmall)
                AssistChip(onClick = vm::confirmAskFirst, label = { Text("Für diese Szene ok") })
            }
        }
    }
    if (state.askRoleAge) RoleAgeDialog(onDismiss = vm::dismissRoleAge, onSave = vm::setRoleAgeAndStart)
    state.sceneEnded?.let { SceneEndDialog(onAnswer = vm::answerSceneEnd, onDismiss = vm::dismissSceneEnd) }
}

/** Einmalig: Alter der eigenen Rolle (ab 18). Wird in den Nähe-Einstellungen gespeichert und dort geändert. */
@Composable
private fun RoleAgeDialog(onDismiss: () -> Unit, onSave: (Int?) -> Unit) {
    var age by remember { mutableStateOf("") }
    var confirmed by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Alter deiner Rolle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Das fragt VERA nur einmal. Du kannst es in den Nähe-Einstellungen ändern.")
                OutlinedTextField(
                    age, { age = it.filter(Char::isDigit).take(3) }, label = { Text("Alter (mindestens 18)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(confirmed, { confirmed = it })
                    Text("Alle Figuren sind erwachsen und fiktiv.")
                }
            }
        },
        confirmButton = { TextButton(enabled = confirmed && (age.toIntOrNull() ?: 0) >= 18, onClick = { onSave(age.toIntOrNull()) }) { Text("Speichern") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

/** Frage am Szenenende (Entscheidung E3): merken (kurz, ohne Details) und/oder aus dem Verlauf löschen. */
@Composable
private fun SceneEndDialog(onAnswer: (Boolean, Boolean) -> Unit, onDismiss: () -> Unit) {
    var keep by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Szene beendet") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(keep, { keep = it })
                    Text("Szene merken (kurze Zusammenfassung ohne Details, nur im geschützten Bereich)")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(delete, { delete = it })
                    Text("Nachrichten der Szene aus dem Verlauf löschen")
                }
            }
        },
        confirmButton = { TextButton(onClick = { onAnswer(keep, delete) }) { Text("Fertig") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Nichts davon") } },
    )
}

/** Nachricht kopieren (langes Drücken). Intime Nachrichten werden als vertraulich markiert, damit Android sie nicht als Vorschau zeigt. */
private fun copyToClipboard(context: android.content.Context, text: String, sensitive: Boolean) {
    val cm = context.getSystemService(android.content.ClipboardManager::class.java) ?: return
    val clip = android.content.ClipData.newPlainText("VERA", text)
    if (sensitive && android.os.Build.VERSION.SDK_INT >= 33) {
        clip.description.extras = android.os.PersistableBundle().apply { putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true) }
    }
    cm.setPrimaryClip(clip)
    if (android.os.Build.VERSION.SDK_INT < 33) android.widget.Toast.makeText(context, "Kopiert", android.widget.Toast.LENGTH_SHORT).show()
}
