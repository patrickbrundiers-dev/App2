package de.vera.core.storage

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Sicherungsdatei für eine Neuinstallation (Wunsch Patrick 2026-12-08, solange kein fester
 * Signaturschlüssel hinterlegt ist).
 *
 * Inhalt: die Ordner unter dem App-Datenverzeichnis aus [SECTIONS] (Dateien, später Datenbank und
 * Einstellungen). Modelldateien (mehrere GB) und Zwischendateien werden nie gesichert, sie werden nach der
 * Neuinstallation wieder importiert.
 *
 * Format: ZIP mit `manifest.json`. Mit Passwort: `VERAENC1` + Salz + IV + AES-256-GCM(ZIP),
 * Schlüssel per PBKDF2-HMAC-SHA256. Ohne Passwort ist die Datei unverschlüsselt.
 *
 * Wiederherstellung ist zweistufig: [restore] entpackt und prüft zuerst alles in einen Zwischenordner
 * und ersetzt erst danach die vorhandenen Daten. Eine beschädigte Datei lässt die bestehenden Daten unberührt.
 */
object BackupArchive {
    const val FORMAT = "vera-sicherung"
    const val FORMAT_VERSION = 1
    val SECTIONS = listOf("files", "databases", "shared_prefs")

    /** Große, jederzeit neu importierbare Dateien: Modelle, Stimmen, Spracherkennung, Aussprachedaten (ADR-032). */
    private val LARGE_DIRS = listOf("files/models", "files/voices", "files/stt", "files/espeak-ng-data")

    /** Nicht gesicherte Pfade (relativ zum Datenverzeichnis). */
    fun isExcluded(relativePath: String): Boolean =
        LARGE_DIRS.any { relativePath == it || relativePath.startsWith("$it/") } ||
            relativePath.endsWith(".part") || relativePath.endsWith(".tmp") ||
            relativePath.startsWith("files/restore-tmp")

    private const val MAGIC = "VERAENC1"
    private const val ITERATIONS = 210_000
    private const val MAX_ENTRIES = 20_000
    private const val MAX_TOTAL_BYTES = 2L * 1024 * 1024 * 1024
    private val json = Json { prettyPrint = true }

    /**
     * [extras]: Zusatzdaten außerhalb des Datenverzeichnisses, z. B. der Datenbankschlüssel (ADR-028), der auf
     * dem Gerät nur vom Keystore verpackt liegt und eine Neuinstallation sonst nicht überlebt.
     */
    data class Summary(val files: Int, val bytes: Long, val encrypted: Boolean, val extras: Map<String, ByteArray> = emptyMap())

    private val EXTRA_NAME = Regex("[a-z0-9_]{1,40}")
    private const val MAX_EXTRA_BYTES = 64 * 1024

    class BackupException(message: String) : IOException(message)

    fun export(
        dataDir: File,
        out: OutputStream,
        appVersion: String,
        createdAt: String,
        password: CharArray? = null,
        extras: Map<String, ByteArray> = emptyMap(),
    ): Summary {
        extras.forEach { (name, bytes) -> require(EXTRA_NAME.matches(name) && bytes.size <= MAX_EXTRA_BYTES) { "ungültiger Zusatzeintrag $name" } }
        val zipBytes = ByteArrayOutputStream()
        var count = 0
        var total = 0L
        ZipOutputStream(zipBytes).use { zip ->
            val manifest = buildJsonObject {
                put("format", FORMAT)
                put("formatVersion", FORMAT_VERSION)
                put("appVersion", appVersion)
                put("createdAt", createdAt)
            }
            zip.putNextEntry(ZipEntry("manifest.json"))
            zip.write(json.encodeToString(JsonObject.serializer(), manifest).toByteArray())
            zip.closeEntry()
            extras.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry("extra/$name"))
                zip.write(bytes)
                zip.closeEntry()
            }
            for (section in SECTIONS) {
                val root = File(dataDir, section)
                if (!root.isDirectory) continue
                root.walkTopDown().filter { it.isFile }.forEach { f ->
                    val rel = section + "/" + f.relativeTo(root).invariantSeparatorsPath
                    if (isExcluded(rel)) return@forEach
                    zip.putNextEntry(ZipEntry("data/$rel"))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                    count++
                    total += f.length()
                }
            }
        }
        if (password != null && password.isNotEmpty()) out.write(encrypt(zipBytes.toByteArray(), password))
        else zipBytes.writeTo(out)
        out.flush()
        return Summary(count, total, password != null && password.isNotEmpty(), extras)
    }

    fun isEncrypted(head: ByteArray): Boolean = head.size >= MAGIC.length && String(head, 0, MAGIC.length, Charsets.US_ASCII) == MAGIC

    /**
     * Stellt die Sicherung in [dataDir] wieder her. Ersetzt die Abschnitte vollständig (außer ausgeschlossene
     * Pfade wie Modelle, die bleiben erhalten). Wirft [BackupException] mit deutscher Meldung bei Fehlern.
     */
    fun restore(dataDir: File, input: InputStream, password: CharArray? = null): Summary {
        val raw = input.readBytes()
        val encrypted = isEncrypted(raw)
        val zipBytes = if (encrypted) {
            if (password == null || password.isEmpty()) throw BackupException("Die Sicherung ist verschlüsselt. Bitte Passwort eingeben.")
            decrypt(raw, password)
        } else raw

        val staging = File(dataDir, "files/restore-tmp").apply { deleteRecursively(); mkdirs() }
        try {
            var manifest: JsonObject? = null
            val extras = mutableMapOf<String, ByteArray>()
            var count = 0
            var total = 0L
            ZipInputStream(ByteArrayInputStream(zipBytes)).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    if (++count > MAX_ENTRIES + 1) throw BackupException("Die Sicherung enthält zu viele Dateien.")
                    val name = e.name
                    if (name == "manifest.json") {
                        manifest = runCatching { json.parseToJsonElement(zip.readBytes().decodeToString()) as JsonObject }
                            .getOrElse { throw BackupException("Die Sicherung ist beschädigt (Manifest).") }
                        continue
                    }
                    if (e.isDirectory) continue
                    if (name.startsWith("extra/")) {
                        val extraName = name.removePrefix("extra/")
                        if (!EXTRA_NAME.matches(extraName)) throw BackupException("Die Sicherung enthält einen ungültigen Pfad.")
                        val bytes = zip.readNBytes(MAX_EXTRA_BYTES + 1)
                        if (bytes.size > MAX_EXTRA_BYTES) throw BackupException("Die Sicherung ist beschädigt (Zusatzdaten).")
                        extras[extraName] = bytes
                        continue
                    }
                    val rel = name.removePrefix("data/")
                    if (!name.startsWith("data/") || !isSafe(rel) || SECTIONS.none { rel.startsWith("$it/") } || isExcluded(rel)) {
                        throw BackupException("Die Sicherung enthält einen ungültigen Pfad.")
                    }
                    val target = File(staging, rel)
                    target.parentFile?.mkdirs()
                    target.outputStream().use { o ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = zip.read(buf)
                            if (n < 0) break
                            total += n
                            if (total > MAX_TOTAL_BYTES) throw BackupException("Die Sicherung ist zu groß.")
                            o.write(buf, 0, n)
                        }
                    }
                }
            }
            val m = manifest ?: throw BackupException("Das ist keine VERA-Sicherung (Manifest fehlt).")
            if (m["format"]?.jsonPrimitive?.content != FORMAT) throw BackupException("Das ist keine VERA-Sicherung.")
            val version = runCatching { m["formatVersion"]!!.jsonPrimitive.int }.getOrDefault(-1)
            if (version !in 1..FORMAT_VERSION) throw BackupException("Diese Sicherung stammt aus einer neueren VERA-Version.")

            // Ab hier ist alles geprüft: bestehende Daten ersetzen (ausgeschlossene Pfade bleiben).
            for (section in SECTIONS) {
                val root = File(dataDir, section)
                if (root.isDirectory) {
                    root.walkBottomUp().filter { it != root }.forEach { f ->
                        val rel = section + "/" + f.relativeTo(root).invariantSeparatorsPath
                        if (isExcluded(rel) || isExcluded("$rel/")) return@forEach
                        if (f.isFile || (f.isDirectory && f.list().isNullOrEmpty())) f.delete()
                    }
                }
                val src = File(staging, section)
                if (src.isDirectory) src.walkTopDown().filter { it.isFile }.forEach { f ->
                    val dest = File(root, f.relativeTo(src).path)
                    dest.parentFile?.mkdirs()
                    if (!f.renameTo(dest)) { f.copyTo(dest, overwrite = true); f.delete() }
                }
            }
            return Summary(count - 1 - extras.size, total, encrypted, extras)
        } finally {
            staging.deleteRecursively()
        }
    }

    private fun isSafe(rel: String): Boolean =
        rel.isNotEmpty() && !rel.startsWith("/") && !rel.contains('\\') && rel.split('/').none { it == ".." || it == "." || it.isEmpty() }

    private fun key(password: CharArray, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, ITERATIONS, 256)
        try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            return SecretKeySpec(bytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private fun encrypt(plain: ByteArray, password: CharArray): ByteArray {
        val rnd = SecureRandom()
        val salt = ByteArray(16).also(rnd::nextBytes)
        val iv = ByteArray(12).also(rnd::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
        val header = MAGIC.toByteArray(Charsets.US_ASCII) + salt + iv
        cipher.updateAAD(header)
        return header + cipher.doFinal(plain)
    }

    private fun decrypt(data: ByteArray, password: CharArray): ByteArray {
        val headerLen = MAGIC.length + 16 + 12
        if (data.size < headerLen + 16) throw BackupException("Die Sicherung ist beschädigt.")
        val salt = data.copyOfRange(MAGIC.length, MAGIC.length + 16)
        val iv = data.copyOfRange(MAGIC.length + 16, headerLen)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
        cipher.updateAAD(data.copyOfRange(0, headerLen))
        return try {
            cipher.doFinal(data, headerLen, data.size - headerLen)
        } catch (_: AEADBadTagException) {
            throw BackupException("Falsches Passwort oder beschädigte Sicherung.")
        }
    }
}
