package de.vera.core.storage

import java.io.File
import java.io.OutputStream
import java.util.UUID

/**
 * Dateiablage für Charakterbilder ohne Android (Bildimport 2.0, P4): Galerie je Charakter in einem eigenen Ordner,
 * Schreiben immer über `.tmp` + Umbenennen, Reste werden aufgeräumt, das Limit zählt nur fertige Bilder.
 */
class ImageFileStore(private val galleryRoot: File, private val clock: () -> Long = System::currentTimeMillis) {

    sealed interface WriteResult {
        data class Ok(val file: File) : WriteResult
        data class Failed(val error: ImageImportError, val cause: String? = null) : WriteResult
    }

    /** Ordner eines Charakters; die ID wird bereinigt, damit sie nie aus dem Galerie-Ordner herausführt. */
    fun dirOf(characterId: String): File = File(galleryRoot, safeName(characterId))

    fun images(characterId: String): List<File> =
        dirOf(characterId).listFiles { f -> f.isFile && ImageImportRules.isGalleryImage(f.name) }.orEmpty()
            .sortedWith(compareBy<File> { it.lastModified() }.thenBy { it.name })

    fun count(characterId: String): Int = images(characterId).size

    fun isFull(characterId: String, limit: Int = ImageImportRules.GALLERY_LIMIT): Boolean = count(characterId) >= limit

    /** Neues Galeriebild schreiben. [write] liefert false, wenn das Kodieren scheitert. */
    fun addToGallery(characterId: String, write: (OutputStream) -> Boolean): WriteResult {
        val dir = dirOf(characterId)
        if (!dir.isDirectory && !dir.mkdirs()) return WriteResult.Failed(ImageImportError.STORAGE_FAILED, "mkdirs")
        val target = File(dir, UUID.randomUUID().toString().replace("-", "").take(16) + ".jpg")
        return writeAtomically(target, write)
    }

    /** Ein Bild entfernen – nur im Ordner dieses Charakters, nur ein fertiges Bild. */
    fun remove(characterId: String, fileName: String): Boolean {
        val name = File(fileName).name
        if (!ImageImportRules.isGalleryImage(name)) return false
        return File(dirOf(characterId), name).delete()
    }

    /** Halbfertige Dateien älter als [ImageImportRules.STALE_TMP_MILLIS] in allen Galerie-Ordnern entfernen. */
    fun cleanupStale(): Int {
        val dirs = galleryRoot.listFiles { f -> f.isDirectory }.orEmpty()
        return dirs.sumOf { cleanupStaleIn(it) }
    }

    fun cleanupStaleIn(dir: File): Int {
        val now = clock()
        return dir.listFiles { f -> f.isFile && ImageImportRules.isTemp(f.name) && now - f.lastModified() > ImageImportRules.STALE_TMP_MILLIS }
            .orEmpty().count { it.delete() }
    }

    companion object {
        fun safeName(id: String): String = id.replace(Regex("[^A-Za-z0-9_-]"), "_")

        /**
         * Schreibt erst in `<ziel>.tmp`, dann Umbenennen. Bei jedem Fehler bleibt weder `.tmp` noch eine halbe Zieldatei
         * zurück; eine vorhandene Zieldatei bleibt bis zum erfolgreichen Umbenennen unverändert.
         */
        fun writeAtomically(target: File, write: (OutputStream) -> Boolean): WriteResult {
            val dir = target.parentFile ?: return WriteResult.Failed(ImageImportError.STORAGE_FAILED, "no-parent")
            if (!dir.isDirectory && !dir.mkdirs()) return WriteResult.Failed(ImageImportError.STORAGE_FAILED, "mkdirs")
            if (dir.usableSpace in 1 until ImageImportRules.MIN_FREE_BYTES) {
                return WriteResult.Failed(ImageImportError.STORAGE_FAILED, "low-space")
            }
            val tmp = File(dir, target.name + ".tmp")
            return try {
                val ok = tmp.outputStream().use { out -> write(out).also { out.flush(); out.fd.sync() } }
                when {
                    !ok -> { tmp.delete(); WriteResult.Failed(ImageImportError.STORAGE_FAILED, "encode") }
                    tmp.length() == 0L -> { tmp.delete(); WriteResult.Failed(ImageImportError.STORAGE_FAILED, "empty") }
                    !tmp.renameTo(target) -> { tmp.delete(); WriteResult.Failed(ImageImportError.STORAGE_FAILED, "rename") }
                    else -> WriteResult.Ok(target)
                }
            } catch (e: Exception) {
                tmp.delete()
                WriteResult.Failed(ImageImportError.STORAGE_FAILED, e.javaClass.simpleName)
            }
        }
    }
}
