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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.RadioButton
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.remember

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
    val expressions by container.characters.expressions.collectAsState()
    var input by rememberSaveable { mutableStateOf("") }
    val voiceState by container.voice.state.collectAsState()
    val sttState by container.speechInput.state.collectAsState()
    val micPermission = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) container.speechInput.start { text -> vm.send(text) }
    }
    val listState = rememberLazyListState()
    val ready = engineState is EngineState.Ready || engineState is EngineState.Generating

    LaunchedEffect(Unit) { vm.refreshRelationship() }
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
                val expression = remember(state.messages.lastOrNull()?.streaming, state.messages.size, state.mood) { vm.currentExpression() }
                val bmp = state.characterId?.let { id -> expression?.let { expressions[id]?.get(it) } ?: avatars[id] }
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
            var showRelationship by remember { mutableStateOf(false) }
            val progress = de.vera.relationship.state.RelationshipRules.progress(state.relationship, state.romanceEnabled)
            Column(
                Modifier.clickable { showRelationship = true }.padding(horizontal = 48.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Beziehung: ${state.relationship.stage.label} · Stimmung: ${state.mood.label}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                if (progress.next != null) {
                    androidx.compose.material3.LinearProgressIndicator(progress = { progress.fraction }, modifier = Modifier.fillMaxWidth().height(4.dp))
                }
            }
            if (showRelationship) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { showRelationship = false },
                    title = { Text("Beziehung mit ${state.characterName}") },
                    text = {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            de.vera.app.settings.RelationshipProgress(state.relationship, state.romanceEnabled)
                        }
                    },
                    confirmButton = { TextButton(onClick = { showRelationship = false }) { Text("Schließen") } },
                )
            }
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
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, contentPadding = PaddingValues(8.dp)) {
            items(state.messages, key = { it.id }) { m ->
                MessageBubble(
                    m,
                    onRate = { reason -> vm.rate(m.id, reason) },
                    speaking = voiceState.speakingMessageId == m.id,
                    canSpeak = voiceState.voices.isNotEmpty(),
                    onSpeak = { vm.toggleSpeak(m.id) },
                )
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
private fun MessageBubble(
    m: UiMessage,
    onRate: (StyleRepository.Reason) -> Unit,
    speaking: Boolean = false,
    canSpeak: Boolean = false,
    onSpeak: () -> Unit = {},
) {
    val mine = m.role == ChatRole.USER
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
        if (!mine && !m.streaming && m.error == null && m.text.isNotBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (canSpeak) androidx.compose.material3.TextButton(onClick = onSpeak) { Text(if (speaking) "■" else "🔊") }
                RatingRow(m.rating, onRate)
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

/** 👍/👎 mit Grund: daraus lernt der Charakter seinen Ton (Wunsch Patrick: menschlich, einfühlsam). */
@Composable
private fun RatingRow(current: StyleRepository.Reason?, onRate: (StyleRepository.Reason) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp)) {
        val liked = current == StyleRepository.Reason.GOOD
        val disliked = current != null && !liked
        TextButton(onClick = { onRate(StyleRepository.Reason.GOOD) }) { Text(if (liked) "👍 gemerkt" else "👍", style = MaterialTheme.typography.labelMedium) }
        TextButton(onClick = { choosing = !choosing }) { Text(if (disliked) "👎 ${current!!.label}" else "👎", style = MaterialTheme.typography.labelMedium) }
    }
    if (choosing) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(start = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            StyleRepository.Reason.entries.filter { it != StyleRepository.Reason.GOOD }.forEach { r ->
                AssistChip(onClick = { onRate(r); choosing = false }, label = { Text(r.label, style = MaterialTheme.typography.labelSmall) })
            }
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
    var askScene by remember { mutableStateOf(false) }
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
                } + (state.sceneCeiling?.let { " · Szene bis „${name(it)}“" } ?: ""),
                style = MaterialTheme.typography.labelMedium,
            )
            when {
                inScene && mode == IntimacyMode.PAUSED -> {
                    AssistChip(onClick = vm::continueScene, label = { Text("Weiter") })
                    AssistChip(onClick = vm::endScene, label = { Text("Szene beenden") })
                    Button(onClick = vm::stopScene) { Text("Stopp") }
                }
                inScene -> {
                    Button(onClick = vm::stopScene) { Text("Stopp") }
                    AssistChip(onClick = vm::pause, label = { Text("Pause") })
                    AssistChip(onClick = vm::endScene, label = { Text("Szene beenden") })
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
                        AssistChip(
                            onClick = { askScene = true },
                            label = { Text(if (state.sceneSuggested) "Szene starten? ✨" else "Szene starten …") },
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
    if (askScene) SceneStartDialog(state, unlocked || !lockOn, onDismiss = { askScene = false }) { ceiling, age, setting ->
        askScene = false
        vm.startScene(ceiling, age, setting)
    }
    state.sceneEnded?.let { SceneEndDialog(onAnswer = vm::answerSceneEnd, onDismiss = vm::dismissSceneEnd) }
}

/** Szenenrahmen festlegen (Entscheidung E1): Obergrenze, Ort/Stimmung, Alter der eigenen Rolle. */
@Composable
private fun SceneStartDialog(state: ChatUiState, unlocked: Boolean, onDismiss: () -> Unit, onStart: (IntimacyMode, Int?, String) -> Unit) {
    val options = IntimacyMode.LADDER.filter { it.rank >= IntimacyMode.ROMANTIC.rank && it.rank <= state.offerCeiling.rank && (unlocked || !it.isAdult) }
    var ceiling by remember { mutableStateOf(options.lastOrNull() ?: IntimacyMode.ROMANTIC) }
    var age by remember { mutableStateOf("") }
    var setting by remember { mutableStateOf("") }
    var confirmed by remember { mutableStateOf(false) }
    val ageOk = (age.toIntOrNull() ?: 0) >= 18
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Szene mit ${state.characterName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("Die Szene beginnt romantisch. ${state.characterName} darf sie selbst langsam weiterführen, aber nie über die Grenze, die du hier wählst. „Stopp“, „Nein“ oder „Pause“ wirken sofort.")
                Text("Höchstens bis:", style = MaterialTheme.typography.labelMedium)
                options.forEach { m ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = ceiling == m, onClick = { ceiling = m })
                        Text(de.vera.relationship.consent.ModelMarkers.nameOf(m))
                    }
                }
                if (!unlocked && state.offerCeiling.isAdult) Text("Für „erotisch“ und „explizit“ zuerst 18+ entsperren.", style = MaterialTheme.typography.labelSmall)
                OutlinedTextField(setting, { setting = it.take(300) }, label = { Text("Ort und Stimmung (freiwillig)") })
                Text("${state.characterName}: " + (state.characterAge?.let { "$it Jahre" } ?: "kein Alter im Profil, die Szene startet nicht"))
                OutlinedTextField(
                    age, { age = it.filter(Char::isDigit).take(3) }, label = { Text("Alter deiner Rolle") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(confirmed, { confirmed = it })
                    Text("Alle Figuren in dieser Szene sind erwachsen und fiktiv.")
                }
            }
        },
        confirmButton = {
            TextButton(enabled = confirmed && ageOk && options.isNotEmpty(), onClick = { onStart(ceiling, age.toIntOrNull(), setting.trim()) }) { Text("Szene starten") }
        },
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
