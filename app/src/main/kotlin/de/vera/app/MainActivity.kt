package de.vera.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import de.vera.app.chat.ChatScreen
import de.vera.app.chat.ChatViewModel
import de.vera.app.home.HomeScreen
import de.vera.app.models.ModelsScreen
import de.vera.app.models.ModelsViewModel
import de.vera.app.privacy.PrivacyScreen
import de.vera.app.resources.ResourcesScreen
import de.vera.app.resources.ResourcesViewModel
import de.vera.app.ui.VeraTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as VeraApplication).container
        setContent { VeraTheme { VeraRoot(container) } }
    }
}

private enum class Tab(val label: String, val symbol: String) {
    HOME("VERA", "♡"), CHAT("Chat", "✎"), MODELS("Modelle", "◆"), MEASURE("Messen", "≋"), PRIVACY("Datenschutz", "⚿")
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

@Composable
private fun VeraRoot(container: AppContainer) {
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    val factory = Factory(container)
    val chatVm: ChatViewModel = viewModel(factory = factory)
    val modelsVm: ModelsViewModel = viewModel(factory = factory)
    val resourcesVm: ResourcesViewModel = viewModel(factory = factory)
    val measuring = resourcesVm.ui.collectAsState().value.running != null
    KeepAwakeWhileMeasuring(measuring)

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Text(t.symbol) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                Tab.HOME -> HomeScreen(container, onOpenChat = { tab = Tab.CHAT }, onOpenModels = { tab = Tab.MODELS })
                Tab.CHAT -> ChatScreen(chatVm, container)
                Tab.MODELS -> ModelsScreen(modelsVm)
                Tab.MEASURE -> ResourcesScreen(resourcesVm)
                Tab.PRIVACY -> PrivacyScreen()
            }
        }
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
