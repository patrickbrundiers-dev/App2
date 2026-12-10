package de.vera.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import de.vera.core.model.CharacterId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Galerie je Figur (docs/LIVIA_PLAN.md §1): eigene Bilder, per Dateiauswahl übernommen, verkleinert als JPEG unter
 * `files/galerie/<id>/`. Nur lokal; geht mit der Sicherung mit (ganzer App-Ordner), nicht in den Figuren-Export und
 * nicht beim Duplizieren. Galeriebilder werden nie als Nachricht verschickt und nie ins Modell gegeben.
 */
class Gallery(private val context: Context) {
    data class Image(val name: String, val file: File)

    private fun dir(id: CharacterId) = File(File(context.filesDir, "galerie"), id.value.replace(Regex("[^A-Za-z0-9_-]"), "_"))

    suspend fun list(id: CharacterId): List<Image> = withContext(Dispatchers.IO) {
        dir(id).listFiles { f -> f.isFile && f.name.endsWith(".jpg") }.orEmpty()
            .sortedBy { it.lastModified() }.map { Image(it.name, it) }
    }

    /** false = kein lesbares Bild oder Galerie voll ([MAX]). */
    suspend fun add(id: CharacterId, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val d = dir(id).apply { mkdirs() }
        if ((d.listFiles()?.size ?: 0) >= MAX) return@withContext false
        val bitmap = decodeScaled(uri, MAX_EDGE) ?: return@withContext false
        val target = File(d, UUID.randomUUID().toString().take(12) + ".jpg")
        val tmp = File(d, target.name + ".tmp")
        tmp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        tmp.renameTo(target)
    }

    suspend fun remove(id: CharacterId, name: String) = withContext(Dispatchers.IO) {
        File(dir(id), File(name).name).delete()
    }

    suspend fun deleteAll(id: CharacterId) = withContext(Dispatchers.IO) { dir(id).deleteRecursively() }

    /** Verkleinert laden: [edge] = längste Kante in Pixeln (Vorschaubild oder Vollbild). */
    suspend fun load(image: Image, edge: Int): Bitmap? = withContext(Dispatchers.IO) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(image.file.absolutePath, bounds)
        if (bounds.outWidth <= 0) return@withContext null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= edge) sample *= 2
        BitmapFactory.decodeFile(image.file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private fun decodeScaled(uri: Uri, maxEdge: Int): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxEdge) sample *= 2
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
    }

    companion object {
        const val MAX = 30
        const val MAX_EDGE = 1536
    }
}
