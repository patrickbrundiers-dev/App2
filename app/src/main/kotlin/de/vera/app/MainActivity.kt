package de.vera.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import de.vera.app.chat.ChatScreen
import de.vera.app.chat.ChatViewModel
import de.vera.app.models.ModelsScreen
import de.vera.app.models.ModelsViewModel
import de.vera.app.privacy.PrivacyScreen
import de.vera.app.resources.ResourcesScreen
import de.vera.app.resources.ResourcesViewModel
import de.vera.app.settings.CharacterEditScreen
import de.vera.app.settings.MemoryScreen
import de.vera.app.settings.IntimacySettingsScreen
import de.vera.app.settings.SettingsScreen
import de.vera.app.settings.SettingsTarget
import de.vera.app.ui.VeraTheme
import de.vera.core.model.CharacterId
import de.vera.app.characters.CharacterDetailScreen
import de.vera.app.characters.CharacterListScreen
import de.vera.app.chat.ChatScroll
import de.vera.app.chats.ChatListScreen
import de.vera.app.data.Directory
import de.vera.app.nav.Dest
import de.vera.app.nav.Tab
import de.vera.app.nav.VeraBottomBar
import de.vera.app.nav.rememberNavigator
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as VeraApplication).container
        val crash = de.vera.app.crash.CrashLog.read(this)
        noteNotification(intent)
        setContent {
            VeraTheme {
                var report by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(crash) }
                val r = report
                if (r != null) de.vera.app.crash.CrashScreen(r) { de.vera.app.crash.CrashLog.clear(this@MainActivity); report = null }
                else VeraRoot(container)
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        noteNotification(intent)
    }

    /** Conversation Integrity P4: Öffnen über die Benachrichtigung merken (einmalig, nicht erneut nach Drehen). */
    private fun noteNotification(intent: android.content.Intent?) {
        if (intent?.getBooleanExtra(de.vera.app.notify.Proactive.EXTRA_FROM_NOTIFICATION, false) != true) return
        intent.removeExtra(de.vera.app.notify.Proactive.EXTRA_FROM_NOTIFICATION)
        (application as VeraApplication).container.proactive.fromNotification.value = true
    }
}


private class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when (modelClass) {
        ChatViewModel::class.java -> ChatViewModel(container)
        ModelsViewModel::class.java -> ModelsViewModel(container)
        ResourcesViewModel::class.java -> ResourcesViewModel(container)
        else -> error("Unbekanntes ViewModel: $modelClass")
    } as T
}

/**
 * Navigation 2.0 (docs/NAVIGATION_2_PHASE_A_B.md): untere Leiste Chats · Charaktere · Ich, Backstack je Bereich
 * ohne Bibliothek. Start im zuletzt benutzten Chat, Zurück führt eine Ebene zurück.
 */
@Composable
private fun VeraRoot(container: AppContainer) {
    val factory = Factory(container)
    val chatVm: ChatViewModel = viewModel(factory = factory)
    val modelsVm: ModelsViewModel = viewModel(factory = factory)
    val resourcesVm: ResourcesViewModel = viewModel(factory = factory)
    val measuring = resourcesVm.ui.collectAsState().value.running != null
    KeepAwakeWhileMeasuring(measuring)


    // 18+-Sperre: bei jedem App-Start einmal abfragen, wenn der Intimmodus erlaubt und die Sperre an ist.
    val activity = androidx.activity.compose.LocalActivity.current
    androidx.compose.runtime.LaunchedEffect(Unit) {
        val st = container.intimacy.settings.value
        if (activity != null && st.adultIntimateEnabled && container.adultLock.enabled.value && !container.adultLock.unlocked.value) {
            container.adultLock.authenticate(activity) { }
        }
    }
    // Mehr Schutz: kein Vorschaubild in „Letzte Apps“, keine Screenshots im entsperrten 18+-Bereich, Neu-Sperre nach Hintergrund.
    val unlocked by container.adultLock.unlocked.collectAsState()
    val guard by container.privacyGuard.settings.collectAsState()
    androidx.compose.runtime.LaunchedEffect(unlocked, guard) { activity?.let { container.privacyGuard.apply(it, unlocked) } }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                    container.privacyGuard.onBackground(); container.voice.stop()
                    // Während eines Messlaufs kein Tagebuch und keine eigene Nachricht vorbereiten: das Modell gehört dem Lauf.
                    if (container.measureUi.value.running == null) chatVm.onAppBackground()
                }
                androidx.lifecycle.Lifecycle.Event.ON_START -> {
                    if (container.privacyGuard.shouldRelock() && container.adultLock.unlocked.value) {
                        container.adultLock.lock()
                        activity?.let { a -> container.adultLock.authenticate(a) { } }
                    }
                    container.proactive.schedule()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val activeId by container.characters.activeId.collectAsState()
    val nav = rememberNavigator(startChat = activeId)
    val chatState by chatVm.state.collectAsState()
    // Conversation Integrity P4 (Befund K4): Die Meldung kommt nur in den Chat, wenn du über die Benachrichtigung öffnest,
    // und erst, wenn das Gespräch geladen ist (vorher bei jedem App-Start, an beliebiger Stelle).
    val fromNotification by container.proactive.fromNotification.collectAsState()
    androidx.compose.runtime.LaunchedEffect(fromNotification, chatState.conversationId, chatState.loading) {
        if (fromNotification && chatState.conversationId != null && !chatState.loading) {
            chatVm.takeProactive()
            container.proactive.fromNotification.value = false
        }
    }
    val navPrefs by container.navPrefs.state.collectAsState()
    val directory by container.directory.data.collectAsState()
    val characterList by container.characters.list.collectAsState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val chatScrolls = remember { mutableMapOf<CharacterId, ChatScroll>() }
    var pendingSwitch by remember { mutableStateOf<CharacterId?>(null) }

    BackHandler(enabled = nav.canGoBack) { nav.back() }

    // Chat einer anderen Figur öffnen, während eine Antwort läuft: erst fragen (die Antwort würde abbrechen).
    val openChat: (CharacterId) -> Unit = { id ->
        if (chatState.generating && id != activeId) pendingSwitch = id else nav.openChat(id)
    }
    val toTab: (Dest) -> Unit = { d -> nav.push(d) }
    val unread = remember(characterList, directory, navPrefs) { Directory.chatRows(characterList, directory, navPrefs).any { it.unread && !it.archived } }

    Scaffold(
        bottomBar = { if (nav.current.isRoot) VeraBottomBar(nav.tab, unread, nav::select) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (val d = nav.current) {
                Dest.Home -> de.vera.app.home.HomeScreen(
                    container,
                    onOpenChat = openChat,
                    onOpenProfile = { nav.push(Dest.Detail(it)) },
                    onAllCharacters = { nav.select(Tab.CHARACTERS) },
                    onAllChats = { nav.select(Tab.CHATS) },
                    onNewCharacter = { nav.push(Dest.Edit(null)) },
                )
                Dest.ChatList -> ChatListScreen(
                    container,
                    onOpenChat = openChat,
                    onOpenProfile = { nav.push(Dest.Detail(it)) },
                    onDiscover = { nav.select(Tab.CHARACTERS) },
                    onClearChat = { id ->
                        if (id == activeId) { chatVm.clear(); container.directory.refreshAsync() }
                        else scope.launch {
                            container.database.use { h -> h.chat.clearConversation(h.chat.currentConversation(id).conversationId) }
                            container.directory.refresh()
                        }
                    },
                )
                Dest.CharacterList -> CharacterListScreen(
                    container,
                    onOpenProfile = { nav.push(Dest.Detail(it)) },
                    onOpenChat = openChat,
                    onOpenSettings = { nav.push(Dest.Edit(it)) },
                    onNew = { nav.push(Dest.Edit(null)) },
                    onDeleted = { id -> nav.forget(id); chatScrolls.remove(id) },
                )
                Dest.Settings -> SettingsScreen(container, onBack = null) { target ->
                    nav.push(
                        when (target) {
                            SettingsTarget.PROFILE -> Dest.Edit(container.characters.activeId.value)
                            SettingsTarget.NEW_CHARACTER -> Dest.Edit(null)
                            SettingsTarget.MEMORY -> Dest.Memory
                            SettingsTarget.INTIMACY -> Dest.Intimacy
                            SettingsTarget.VOICE -> Dest.Voice
                            SettingsTarget.NOTIFY -> Dest.Notify
                            SettingsTarget.MODELS -> Dest.Models
                            SettingsTarget.MEASURE -> Dest.Measure
                            SettingsTarget.PRIVACY -> Dest.Privacy
                        },
                    )
                }
                is Dest.Chat -> {
                    // Figur aktivieren, falls nötig. Profil derselben Figur öffnen lädt nichts neu.
                    LaunchedEffect(d.id) { if (container.characters.activeId.value != d.id) container.characters.select(d.id) }
                    if (chatState.characterId == d.id) {
                        ChatScreen(
                            chatVm, container,
                            scroll = chatScrolls.getOrPut(d.id) { ChatScroll() },
                            onBack = { nav.back() },
                            onOpenProfile = { nav.push(Dest.Detail(it)) },
                            onOpenCharacterSettings = { nav.push(Dest.Edit(it)) },
                            onOpenMemory = { nav.push(Dest.Memory) },
                            onOpenModels = { nav.push(Dest.Models) },
                        )
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) { Text("Chat wird geöffnet …") }
                    }
                }
                is Dest.Detail -> CharacterDetailScreen(
                    container, d.id,
                    onBack = { nav.back() },
                    onChat = { openChat(d.id) },
                    onSettings = { nav.push(Dest.Edit(d.id)) },
                    onRelationshipChanged = { r -> if (d.id == activeId) chatVm.showRelationship(r) },
                )
                is Dest.Edit -> CharacterEditScreen(
                    container, d.id, onDone = { nav.back() },
                    onOpenMemory = { toTab(Dest.Memory) },
                    onOpenVoice = { toTab(Dest.Voice) },
                    onOpenNotify = { toTab(Dest.Notify) },
                    onOpenIntimacy = { toTab(Dest.Intimacy) },
                )
                Dest.Memory -> MemoryScreen(container, onBack = { nav.back() })
                Dest.Intimacy -> IntimacySettingsScreen(container, onBack = { nav.back() })
                Dest.Voice -> de.vera.app.voice.VoiceSettingsScreen(container, onBack = { nav.back() })
                Dest.Notify -> de.vera.app.notify.ProactiveSettingsScreen(container, onBack = { nav.back() })
                Dest.Models -> WithBack({ nav.back() }) { ModelsScreen(modelsVm) }
                Dest.Measure -> WithBack({ nav.back() }) { ResourcesScreen(resourcesVm, container) }
                Dest.Privacy -> WithBack({ nav.back() }) { PrivacyScreen(container) }
            }
        }
    }

    pendingSwitch?.let { id ->
        val name = characterList.firstOrNull { it.id == id }?.name ?: "der Figur"
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingSwitch = null },
            title = { Text("Antwort läuft noch") },
            text = { Text("${chatState.characterName} schreibt gerade. Wenn du jetzt zu $name wechselst, bricht die Antwort ab.") },
            confirmButton = { androidx.compose.material3.Button(onClick = { pendingSwitch = null; nav.openChat(id) }) { Text("Abbrechen und wechseln") } },
            dismissButton = { TextButton(onClick = { pendingSwitch = null }) { Text("Hierbleiben") } },
        )
    }
}

@Composable
private fun WithBack(onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TextButton(onClick = onBack, modifier = Modifier.padding(start = 8.dp)) { Text("← Zurück") }
        Box(Modifier.weight(1f)) { content() }
    }
}

/**
 * Während einer Messung Bildschirm anlassen (ohne zusätzliche Berechtigung) und auf minimale Helligkeit
 * dimmen. Bei ausgeschaltetem Display friert Android bzw. ColorOS die App ein, und die Messung bliebe stehen.
 * Seit 2026-12-10 hält zusätzlich MeasureService (Vordergrunddienst) den Lauf am Leben, wenn VERA minimiert ist.
 */
@Composable
private fun KeepAwakeWhileMeasuring(active: Boolean) {
    val view = LocalView.current
    DisposableEffect(active) {
        val window = (view.context as? android.app.Activity)?.window
        val previous = window?.attributes?.screenBrightness
        if (active) {
            view.keepScreenOn = true
            window?.let { w -> w.attributes = w.attributes.apply { screenBrightness = 0.01f } }
        }
        onDispose {
            view.keepScreenOn = false
            if (active && window != null && previous != null) {
                window.attributes = window.attributes.apply { screenBrightness = previous }
            }
        }
    }
}
