package de.vera.app.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import de.vera.ai.engine.EngineState
import de.vera.app.AppContainer
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(container: AppContainer, onOpenChat: () -> Unit, onOpenModels: () -> Unit) {
    val store = container.avatarStore
    val avatar by store.avatar.collectAsState()
    val engineState by container.liteRtEngine.state.collectAsState()
    val testEngine by container.useTestEngine.collectAsState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { store.load() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { store.import(uri) }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(240.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            val bmp = avatar
            if (bmp != null) {
                Image(bmp.asImageBitmap(), contentDescription = "Avatarbild von VERA", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Text("Kein Avatarbild", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Text(if (avatar == null) "Bild auswählen" else "Bild ändern")
            }
            if (avatar != null) TextButton(onClick = { scope.launch { store.remove() } }) { Text("Entfernen") }
        }
        Spacer(Modifier.height(16.dp))
        Text("VERA", style = MaterialTheme.typography.headlineLarge)
        Text("Lokal auf deinem Gerät. Ohne Internet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        val status = when {
            testEngine -> "Test-Engine aktiv (ohne Sprachmodell)"
            else -> when (val s = engineState) {
                is EngineState.Ready -> "Modell bereit (${s.backend})"
                is EngineState.Generating -> "VERA antwortet …"
                is EngineState.Loading -> "Modell wird geladen …"
                is EngineState.Failed -> "Fehler: ${s.error.message}"
                EngineState.NotLoaded -> "Kein Modell geladen"
            }
        }
        Text(status, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onOpenChat, modifier = Modifier.fillMaxWidth()) { Text("Chat öffnen") }
        OutlinedButton(onClick = onOpenModels, modifier = Modifier.fillMaxWidth()) { Text("Modelle verwalten") }
    }
}
