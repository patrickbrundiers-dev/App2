package de.vera.app.models

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/** Ein importiertes Modell im App-Speicher. */
data class ModelEntry(
    val id: String,
    val displayName: String,
    val fileName: String,
    val sizeBytes: Long,
    val sha256: String,
    /** Vom Nutzer angegebene Prüfsumme; `null` = nicht angegeben. */
    val expectedSha256: String?,
    val format: Format,
    val importedAtMillis: Long,
) {
    enum class Format { LITERTLM, GGUF }

    val verified: Boolean? get() = expectedSha256?.equals(sha256, ignoreCase = true)

    fun toJson() = JSONObject()
        .put("id", id).put("displayName", displayName).put("fileName", fileName)
        .put("sizeBytes", sizeBytes).put("sha256", sha256).put("expectedSha256", expectedSha256 ?: JSONObject.NULL)
        .put("format", format.name).put("importedAtMillis", importedAtMillis)

    companion object {
        fun fromJson(o: JSONObject) = ModelEntry(
            id = o.getString("id"),
            displayName = o.getString("displayName"),
            fileName = o.getString("fileName"),
            sizeBytes = o.getLong("sizeBytes"),
            sha256 = o.getString("sha256"),
            expectedSha256 = if (o.isNull("expectedSha256")) null else o.getString("expectedSha256"),
            format = Format.valueOf(o.getString("format")),
            importedAtMillis = o.getLong("importedAtMillis"),
        )
    }
}

/**
 * Modellverwaltung: Import über die Dateiauswahl (SAF), Kopie in den privaten App-Speicher,
 * SHA-256 beim Kopieren, Verzeichnis als JSON. Keine Downloads (die App hat keine Netzwerkberechtigung).
 */
class ModelRegistry(private val context: Context) {
    private val dir = File(context.filesDir, "models").apply { mkdirs() }
    private val registryFile = File(dir, "models.json")

    private val _models = MutableStateFlow(readRegistry())
    val models: StateFlow<List<ModelEntry>> = _models.asStateFlow()

    fun fileOf(entry: ModelEntry) = File(dir, entry.fileName)

    sealed interface ImportResult {
        data class Success(val entry: ModelEntry) : ImportResult
        data class Failure(val message: String) : ImportResult
    }

    suspend fun import(uri: Uri, expectedSha256: String?, onProgress: (Float) -> Unit): ImportResult =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            var name = "modell"
            var size = -1L
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    name = c.getString(0) ?: name
                    if (!c.isNull(1)) size = c.getLong(1)
                }
            }
            val format = when {
                name.endsWith(".litertlm", ignoreCase = true) -> ModelEntry.Format.LITERTLM
                name.endsWith(".gguf", ignoreCase = true) -> ModelEntry.Format.GGUF
                else -> return@withContext ImportResult.Failure("Unbekanntes Format: $name (erwartet .litertlm oder .gguf)")
            }
            val expected = expectedSha256?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
            if (expected != null && !Regex("[0-9a-f]{64}").matches(expected)) {
                return@withContext ImportResult.Failure("Die angegebene Prüfsumme ist kein SHA-256-Wert (64 Hex-Zeichen).")
            }
            val reserve = 512L * 1024 * 1024
            if (size > 0 && dir.usableSpace < size + reserve) {
                return@withContext ImportResult.Failure("Zu wenig freier Speicher: benötigt ${size / MB} MB plus Reserve.")
            }

            val id = UUID.randomUUID().toString()
            val fileName = "$id.${format.name.lowercase()}"
            val part = File(dir, "$fileName.part")
            val digest = MessageDigest.getInstance("SHA-256")
            try {
                val input = resolver.openInputStream(uri)
                    ?: return@withContext ImportResult.Failure("Datei konnte nicht geöffnet werden.")
                input.use { inp ->
                    part.outputStream().buffered(1 shl 20).use { out ->
                        val buf = ByteArray(1 shl 20)
                        var copied = 0L
                        while (true) {
                            ensureActive()
                            val n = inp.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            digest.update(buf, 0, n)
                            copied += n
                            if (size > 0) onProgress((copied.toDouble() / size).toFloat().coerceIn(0f, 1f))
                        }
                        if (size < 0) size = copied
                    }
                }
                val sha = digest.digest().joinToString("") { "%02x".format(it) }
                if (expected != null && expected != sha) {
                    part.delete()
                    return@withContext ImportResult.Failure("Prüfsumme stimmt nicht überein. Erwartet $expected, erhalten $sha. Datei wurde verworfen.")
                }
                val target = File(dir, fileName)
                if (!part.renameTo(target)) {
                    part.delete()
                    return@withContext ImportResult.Failure("Datei konnte nicht gespeichert werden.")
                }
                val entry = ModelEntry(id, name, fileName, size, sha, expected, format, System.currentTimeMillis())
                update { it + entry }
                ImportResult.Success(entry)
            } catch (t: Throwable) {
                part.delete()
                if (t is kotlinx.coroutines.CancellationException) throw t
                ImportResult.Failure("Import fehlgeschlagen: ${t.message ?: t.javaClass.simpleName}")
            }
        }

    suspend fun delete(entry: ModelEntry) = withContext(Dispatchers.IO) {
        fileOf(entry).delete()
        update { list -> list.filterNot { it.id == entry.id } }
    }

    @Synchronized
    private fun update(transform: (List<ModelEntry>) -> List<ModelEntry>) {
        val next = transform(_models.value)
        val json = JSONArray().apply { next.forEach { put(it.toJson()) } }
        val tmp = File(dir, "models.json.tmp")
        tmp.writeText(json.toString(2))
        tmp.renameTo(registryFile)
        _models.value = next
    }

    private fun readRegistry(): List<ModelEntry> = runCatching {
        if (!registryFile.exists()) return emptyList()
        val arr = JSONArray(registryFile.readText())
        (0 until arr.length()).map { ModelEntry.fromJson(arr.getJSONObject(it)) }
            .filter { File(dir, it.fileName).exists() }
    }.getOrDefault(emptyList())

    // Reste abgebrochener Importe entfernen.
    init {
        dir.listFiles { f -> f.name.endsWith(".part") }?.forEach { it.delete() }
    }

    private companion object {
        const val MB = 1024L * 1024
    }
}
