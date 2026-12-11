package de.vera.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import de.vera.core.model.CharacterId
import de.vera.core.storage.ImageFileStore
import de.vera.core.storage.ImageImportError
import de.vera.core.storage.ImageImportRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Galerie je Figur (docs/LIVIA_PLAN.md §1, Bildimport 2.0): eigene Bilder, per Bildauswahl übernommen, verkleinert als
 * JPEG unter `files/galerie/<id>/`. Nur lokal; geht mit der Sicherung mit (ganzer App-Ordner), nicht in den
 * Figuren-Export und nicht beim Duplizieren. Galeriebilder werden nie als Nachricht verschickt und nie ins Modell gegeben.
 */
class Gallery(private val context: Context, private val importer: ImageImporter) {
    data class Image(val name: String, val file: File)

    private val store = ImageFileStore(File(context.filesDir, "galerie"))

    suspend fun list(id: CharacterId): List<Image> = withContext(Dispatchers.IO) {
        runCatching { store.cleanupStaleIn(store.dirOf(id.value)) }
        store.images(id.value).map { Image(it.name, it) }
    }

    suspend fun add(id: CharacterId, uri: Uri): ImageResult = withContext(Dispatchers.IO) {
        if (store.isFull(id.value, MAX)) {
            importer.logStep(TARGET, ImageImportError.CHARACTER_IMAGE_LIMIT_REACHED, "count=${store.count(id.value)}")
            return@withContext ImageResult(ImageImportError.CHARACTER_IMAGE_LIMIT_REACHED, null)
        }
        when (val r = importer.decode(ImageImporter.Input.FromUri(uri), MAX_EDGE, TARGET)) {
            is ImageImporter.Outcome.Failed -> ImageResult(r.error, importer.lastShort)
            is ImageImporter.Outcome.Ok -> {
                val flat = flatten(r.bitmap)
                when (val w = store.addToGallery(id.value) { out -> flat.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out) }) {
                    is ImageFileStore.WriteResult.Ok -> ImageResult.OK
                    is ImageFileStore.WriteResult.Failed -> {
                        importer.logStep(TARGET, w.error, w.cause)
                        ImageResult(w.error, w.cause)
                    }
                }
            }
        }
    }

    suspend fun remove(id: CharacterId, name: String) = withContext(Dispatchers.IO) { store.remove(id.value, name) }

    suspend fun deleteAll(id: CharacterId) = withContext(Dispatchers.IO) { store.dirOf(id.value).deleteRecursively() }

    /** Verkleinert laden: [edge] = längste Kante in Pixeln (Vorschaubild oder Vollbild). */
    suspend fun load(image: Image, edge: Int): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(image.file.absolutePath, bounds)
            if (bounds.outWidth <= 0) return@runCatching null
            val sample = ImageImportRules.sampleSize(bounds.outWidth, bounds.outHeight, edge)
            BitmapFactory.decodeFile(image.file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
    }

    /** JPEG kennt keine Transparenz: durchsichtige Stellen werden weiß statt schwarz. */
    private fun flatten(b: Bitmap): Bitmap {
        if (!b.hasAlpha()) return b
        val out = Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(out).apply { drawColor(android.graphics.Color.WHITE); drawBitmap(b, 0f, 0f, null) }
        return out
    }

    companion object {
        const val MAX = ImageImportRules.GALLERY_LIMIT
        const val MAX_EDGE = 1536
        const val JPEG_QUALITY = 90
        private const val TARGET = "galerie"
    }
}
