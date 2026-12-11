package de.vera.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.provider.OpenableColumns
import de.vera.core.storage.ImageImportError
import de.vera.core.storage.ImageImportLog
import de.vera.core.storage.ImageImportRules
import de.vera.core.storage.ImageKind
import de.vera.core.storage.ImageSniffer
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream

/**
 * Bildimport 2.0 (docs/BILDIMPORT_2_PHASE1.md, P1–P3): ein gemeinsamer Weg für Profilbild, Stimmungsbilder und Galerie.
 * Liest mit [ImageDecoder] (HEIF/AVIF je nach Gerät, EXIF-Drehung, Verkleinern beim Lesen), fällt bei Bedarf auf
 * [BitmapFactory] zurück und meldet jeden Fehler mit eigenem Grund. Nur lokal: kein Netz, kein Bildinhalt im Protokoll.
 * Blockierend – nur aus [kotlinx.coroutines.Dispatchers.IO] aufrufen.
 */
class ImageImporter(private val context: Context) {

    /** Woher das Bild kommt: Auswahldialog (Uri) oder eine Datei der App (Galeriebild als Profilbild). */
    sealed interface Input {
        data class FromUri(val uri: Uri) : Input
        data class FromFile(val file: File) : Input
    }

    sealed interface Outcome {
        data class Ok(val bitmap: Bitmap, val kind: ImageKind) : Outcome
        data class Failed(val error: ImageImportError, val detail: String) : Outcome
    }

    private class Stop(val error: ImageImportError, val why: String) : RuntimeException(why)

    private val logFile get() = File(File(context.filesDir, "diagnose"), "bildimport.txt")

    /** Bild lesen und auf [maxEdge] verkleinern. [target] nur fürs Protokoll („profilbild“, „ausdruck“, „galerie“). */
    fun decode(input: Input, maxEdge: Int, target: String): Outcome {
        var mime: String? = null
        var kind = ImageKind.UNKNOWN
        var bytes: Long? = null
        var width: Int? = null
        var height: Int? = null
        val result: Outcome = try {
            mime = reportedMime(input)
            bytes = sizeOf(input)
            if (bytes != null && bytes > ImageImportRules.MAX_BYTES) throw Stop(ImageImportError.FILE_TOO_LARGE, "size")
            kind = ImageSniffer.detect(readHead(input))
            if (kind == ImageKind.EMPTY) throw Stop(ImageImportError.DECODE_FAILED, "empty")
            val bitmap = try {
                decodeWithImageDecoder(input, maxEdge) { w, h -> width = w; height = h }
            } catch (e: Stop) {
                throw e
            } catch (e: ImageDecoder.DecodeException) {
                // Rückfall: manche Hersteller-Dateien liest nur der alte Weg.
                legacyDecode(input, maxEdge)?.also { width = width ?: it.width; height = height ?: it.height }
                    ?: throw Stop(
                        ImageImportRules.classifyDecodeFailure(kind, incomplete = e.error == ImageDecoder.DecodeException.SOURCE_INCOMPLETE),
                        "DecodeException/${e.error}",
                    )
            }
            Outcome.Ok(bitmap, kind)
        } catch (e: Stop) {
            Outcome.Failed(e.error, e.why)
        } catch (e: SecurityException) {
            Outcome.Failed(ImageImportError.PERMISSION_DENIED, "SecurityException")
        } catch (e: FileNotFoundException) {
            Outcome.Failed(ImageImportError.URI_ACCESS_FAILED, "FileNotFoundException")
        } catch (e: IOException) {
            Outcome.Failed(ImageImportError.URI_ACCESS_FAILED, e.javaClass.simpleName)
        } catch (e: OutOfMemoryError) {
            Outcome.Failed(ImageImportError.FILE_TOO_LARGE, "OutOfMemoryError")
        } catch (e: Exception) {
            Outcome.Failed(ImageImportError.UNKNOWN_IMPORT_ERROR, e.javaClass.simpleName)
        }
        log(target, mime, kind, bytes, width, height, result)
        return result
    }

    /** Ergebnis eines späteren Schritts (Speichern, Datenbank) nachtragen. */
    fun logStep(target: String, error: ImageImportError, cause: String?) {
        appendLog(ImageImportLog.Entry(System.currentTimeMillis(), target, null, ImageKind.UNKNOWN, null, null, null, error.name, cause))
    }

    /** Letzter Protokolleintrag in Kurzform, z. B. „HEIF/HEIC · 4032×3024 · 3,1 MB · DECODE_FAILED“. */
    var lastShort: String? = null
        private set

    private fun log(target: String, mime: String?, kind: ImageKind, bytes: Long?, w: Int?, h: Int?, result: Outcome) {
        val (code, cause) = when (result) {
            is Outcome.Ok -> "OK" to null
            is Outcome.Failed -> result.error.name to result.detail
        }
        val entry = ImageImportLog.Entry(System.currentTimeMillis(), target, mime, kind, bytes, w, h, code, cause)
        lastShort = entry.short()
        appendLog(entry)
    }

    private fun appendLog(entry: ImageImportLog.Entry) {
        runCatching {
            val f = logFile.apply { parentFile?.mkdirs() }
            val old = if (f.exists()) f.readLines() else emptyList()
            f.writeText(ImageImportLog.append(old, entry).joinToString("\n", postfix = "\n"))
        }
    }

    private fun decodeWithImageDecoder(input: Input, maxEdge: Int, onSize: (Int, Int) -> Unit): Bitmap {
        val source = when (input) {
            is Input.FromUri -> ImageDecoder.createSource(context.contentResolver, input.uri)
            is Input.FromFile -> ImageDecoder.createSource(input.file)
        }
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val w = info.size.width
            val h = info.size.height
            onSize(w, h)
            if (!ImageImportRules.dimensionsOk(w, h)) throw Stop(ImageImportError.INVALID_DIMENSIONS, "${w}x$h")
            val (tw, th) = ImageImportRules.targetSize(w, h, maxEdge)
            decoder.setTargetSize(tw, th)
            // Software-Bitmap: wird danach als Datei kodiert und mehrfach angezeigt.
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            // Unvollständige Datei = Fehler, kein halb graues Bild in der Galerie.
            decoder.setOnPartialImageListener { false }
        }
    }

    private fun legacyDecode(input: Input, maxEdge: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open(input).use { BitmapFactory.decodeStream(it, null, bounds) }
        if (!ImageImportRules.dimensionsOk(bounds.outWidth, bounds.outHeight)) return@runCatching null
        val sample = ImageImportRules.sampleSize(bounds.outWidth, bounds.outHeight, maxEdge)
        val raw = open(input).use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
            ?: return@runCatching null
        val (tw, th) = ImageImportRules.targetSize(raw.width, raw.height, maxEdge)
        if (tw == raw.width && th == raw.height) raw else Bitmap.createScaledBitmap(raw, tw, th, true).also { if (it !== raw) raw.recycle() }
    }.getOrNull()

    private fun open(input: Input): InputStream = when (input) {
        is Input.FromUri -> context.contentResolver.openInputStream(input.uri) ?: throw FileNotFoundException("null stream")
        is Input.FromFile -> input.file.inputStream()
    }

    private fun readHead(input: Input): ByteArray = open(input).use { s ->
        val buf = ByteArray(ImageSniffer.HEAD_BYTES)
        var n = 0
        while (n < buf.size) {
            val r = s.read(buf, n, buf.size - n)
            if (r < 0) break
            n += r
        }
        buf.copyOf(n)
    }

    private fun reportedMime(input: Input): String? = when (input) {
        is Input.FromUri -> runCatching { context.contentResolver.getType(input.uri) }.getOrNull()
        is Input.FromFile -> null
    }

    private fun sizeOf(input: Input): Long? = when (input) {
        is Input.FromFile -> input.file.length()
        is Input.FromUri -> runCatching {
            context.contentResolver.query(input.uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
            }
        }.getOrNull()?.takeIf { it > 0 }
    }
}

/** Ergebnis eines Bildimports für die Oberfläche: [error] = null heißt übernommen; [diagnosis] = technische Kurzform. */
data class ImageResult(val error: ImageImportError?, val diagnosis: String? = null) {
    val ok: Boolean get() = error == null

    /** Meldung für die Oberfläche, oder null bei Erfolg. */
    fun message(): String? = error?.message()

    companion object {
        val OK = ImageResult(null)
    }
}
