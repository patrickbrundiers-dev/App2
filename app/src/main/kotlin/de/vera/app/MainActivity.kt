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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as VeraApplication).container
        setContent { VeraTheme { VeraRoot(container) } }
    }
}

private sealed interface Screen {
    data object Main : Screen
    data object Settings : Screen
    data class EditCharacter(val id: CharacterId?) : Screen
    data object Memory : Screen
    data object Intimacy : Screen
    data object Voice : Screen
    data object Notify : Screen
    data object Models : Screen
    data object Measure : Screen
    data object Privacy : Screen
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
 * Oberfläche nach der Modellfreigabe: Hauptbildschirm mit Avatar und Chat, alles Technische hinter
 * dem Zahnrad. Navigation ohne Bibliothek, Zurück-Taste führt eine Ebene zurück.
 */
@Composable
private fun VeraRoot(container: AppContainer) {
    var screen by remember { mutableStateOf<Screen>(Screen.Main) }
    val factory = Factory(container)
    val chatVm: ChatViewModel = viewModel(factory = factory)
    val modelsVm: ModelsViewModel = viewModel(factory = factory)
    val resourcesVm: ResourcesViewModel = viewModel(factory = factory)
    val measuring = resourcesVm.ui.collectAsState().value.running != null
    KeepAwakeWhileMeasuring(measuring)

    val toSettings = { screen = Screen.Settings }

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
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> { container.privacyGuard.onBackground(); container.voice.stop(); chatVm.onAppBackground() }
                androidx.lifecycle.Lifecycle.Event.ON_START -> {
                    if (container.privacyGuard.shouldRelock() && container.adultLock.unlocked.value) {
                        container.adultLock.lock()
                        activity?.let { a -> container.adultLock.authenticate(a) { } }
                    }
                    chatVm.takeProactive()
                    container.proactive.schedule()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    BackHandler(enabled = screen != Screen.Main) {
        screen = when (screen) {
            Screen.Settings -> Screen.Main
            is Screen.EditCharacter -> Screen.Main
            else -> Screen.Settings
        }
    }

    Scaffold { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (val s = screen) {
                Screen.Main -> ChatScreen(
                    chatVm, container,
                    onOpenSettings = toSettings,
                    onEditCharacter = { id -> screen = Screen.EditCharacter(id) },
                )
                Screen.Settings -> SettingsScreen(container, onBack = { screen = Screen.Main }) { target ->
                    screen = when (target) {
                        SettingsTarget.PROFILE -> Screen.EditCharacter(container.characters.activeId.value)
                        SettingsTarget.NEW_CHARACTER -> Screen.EditCharacter(null)
                        SettingsTarget.MEMORY -> Screen.Memory
                        SettingsTarget.INTIMACY -> Screen.Intimacy
                        SettingsTarget.VOICE -> Screen.Voice
                        SettingsTarget.NOTIFY -> Screen.Notify
                        SettingsTarget.MODELS -> Screen.Models
                        SettingsTarget.MEASURE -> Screen.Measure
                        SettingsTarget.PRIVACY -> Screen.Privacy
                    }
                }
                is Screen.EditCharacter -> CharacterEditScreen(
                    container, s.id, onDone = { screen = Screen.Main },
                    onOpenMemory = { screen = Screen.Memory },
                    onOpenVoice = { screen = Screen.Voice },
                    onOpenNotify = { screen = Screen.Notify },
                    onOpenIntimacy = { screen = Screen.Intimacy },
                )
                Screen.Memory -> MemoryScreen(container, onBack = toSettings)
                Screen.Intimacy -> IntimacySettingsScreen(container, onBack = toSettings)
                Screen.Voice -> de.vera.app.voice.VoiceSettingsScreen(container, onBack = toSettings)
                Screen.Notify -> de.vera.app.notify.ProactiveSettingsScreen(container, onBack = toSettings)
                Screen.Models -> WithBack(toSettings) { ModelsScreen(modelsVm) }
                Screen.Measure -> WithBack(toSettings) { ResourcesScreen(resourcesVm) }
                Screen.Privacy -> WithBack(toSettings) { PrivacyScreen(container) }
            }
        }
    }
}

@Composable
private fun WithBack(onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TextButton(onClick = onBack, modifier = Modifier.padding(start = 8.dp)) { Text("← Einstellungen") }
        Box(Modifier.weight(1f)) { content() }
    }
}

/**
 * Während einer Messung Bildschirm anlassen (ohne zusätzliche Berechtigung) und auf minimale Helligkeit
 * dimmen. Bei ausgeschaltetem Display friert Android bzw. ColorOS die App ein, und die Messung bliebe stehen.
 * Ein Vordergrunddienst bräuchte eine zusätzliche Berechtigung, die VERA bewusst nicht anfordert.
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
