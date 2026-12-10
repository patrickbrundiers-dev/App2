package de.vera.app.characters

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import de.vera.app.AppContainer
import de.vera.app.data.Gallery
import de.vera.core.storage.ImageImportError
import de.vera.core.model.CharacterId
import kotlinx.coroutines.launch

/** Galerie auf der Profilseite: eigene Bilder ansehen, hinzufügen, entfernen. Nur lokal, nie als Nachricht. */
@Composable
fun GallerySection(container: AppContainer, id: CharacterId, name: String) {
    val scope = rememberCoroutineScope()
    var images by remember(id) { mutableStateOf<List<Gallery.Image>>(emptyList()) }
    var thumbs by remember(id) { mutableStateOf<Map<String, Bitmap>>(emptyMap()) }
    var open by remember { mutableStateOf<Gallery.Image?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    suspend fun reload() {
        images = container.gallery.list(id)
        thumbs = images.mapNotNull { img -> (thumbs[img.name] ?: container.gallery.load(img, 320))?.let { img.name to it } }.toMap()
    }
    LaunchedEffect(id) { reload() }
    var busy by remember { mutableStateOf(false) }
    var diag by remember { mutableStateOf<String?>(null) }
    // Bildimport 2.0 (P6): derselbe Android-Bildauswahldialog wie beim Profilbild, nur Bilder.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            val r = container.gallery.add(id, uri)
            busy = false
            info = r.message() ?: "Bild übernommen."
            diag = r.diagnosis
            reload()
        }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Galerie", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
            val full = images.size >= Gallery.MAX
            TextButton(enabled = !busy, onClick = {
                // Limit vorher prüfen: kein Auswahldialog, wenn ohnehin nichts mehr hineinpasst.
                if (full) { info = ImageImportError.CHARACTER_IMAGE_LIMIT_REACHED.message(Gallery.MAX); diag = null }
                else picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) { Text(if (busy) "Wird übernommen …" else "＋ Bild") }
        }
        if (images.isEmpty()) {
            Text(
                "Noch keine Bilder. Bilder bleiben auf dem Gerät und werden nie als Nachricht verschickt.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(images, key = { it.name }) { img ->
                    val t = thumbs[img.name]
                    Box(
                        Modifier.size(96.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable(onClickLabel = "Bild groß ansehen") { open = img },
                    ) {
                        if (t != null) Image(remember(t) { t.asImageBitmap() }, contentDescription = "Bild von $name", contentScale = ContentScale.Crop, modifier = Modifier.size(96.dp))
                    }
                }
            }
        }
        if (images.isNotEmpty()) {
            Text("${images.size} von ${Gallery.MAX} Bildern", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        info?.let {
            val good = diag == null && (it == "Bild übernommen." || it == "Als Profilbild übernommen.")
            Text(it, style = MaterialTheme.typography.labelSmall, color = if (good) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
        }
        diag?.let { Text("Technisch: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    open?.let { img ->
        var full by remember(img) { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(img) { full = container.gallery.load(img, 1536) }
        Dialog(onDismissRequest = { open = null }) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                full?.let { b ->
                    Image(remember(b) { b.asImageBitmap() }, contentDescription = "Bild von $name", contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().clickable { open = null })
                }
                Row {
                    // Bildimport 2.0 (P8): Galeriebild als Profilbild; die Galerie behält ihr Bild.
                    TextButton(onClick = {
                        scope.launch {
                            val r = container.characters.importAvatarFromGallery(id, img.file)
                            info = r.message() ?: "Als Profilbild übernommen."
                            diag = r.diagnosis
                            open = null
                        }
                    }) { Text("Als Profilbild") }
                    TextButton(onClick = { scope.launch { container.gallery.remove(id, img.name); open = null; reload() } }) { Text("Entfernen") }
                    TextButton(onClick = { open = null }) { Text("Schließen") }
                }
            }
        }
    }
}
