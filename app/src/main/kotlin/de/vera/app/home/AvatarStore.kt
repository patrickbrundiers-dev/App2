package de.vera.app.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Avatarbild (Entscheidung Patrick: vorerst nur ein Bild). Wird über die Dateiauswahl importiert,
 * verkleinert und im privaten App-Speicher abgelegt.
 */
class AvatarStore(private val context: Context) {
    private val file = File(context.filesDir, "avatar/avatar.png")

    private val _avatar = MutableStateFlow<Bitmap?>(null)
    val avatar: StateFlow<Bitmap?> = _avatar.asStateFlow()

    suspend fun load() = withContext(Dispatchers.IO) {
        if (_avatar.value == null && file.exists()) _avatar.value = BitmapFactory.decodeFile(file.absolutePath)
    }

    suspend fun import(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return@withContext false
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext false
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_EDGE) sample *= 2
        val bitmap = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return@withContext false
        file.parentFile?.mkdirs()
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        _avatar.value = bitmap
        true
    }

    suspend fun remove() = withContext(Dispatchers.IO) {
        file.delete()
        _avatar.value = null
    }

    private companion object {
        const val MAX_EDGE = 1536
    }
}
