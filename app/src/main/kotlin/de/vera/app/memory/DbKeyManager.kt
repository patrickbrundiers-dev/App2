package de.vera.app.memory

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Schlüssel für die verschlüsselte Datenbank (ADR-028).
 *
 * Der eigentliche DB-Schlüssel ist eine Zufallsfolge von 32 Byte. Er liegt nur verpackt (AES-256-GCM)
 * auf dem Gerät, in `noBackupFilesDir`. Der Verpackungsschlüssel lebt im Android Keystore, ist nicht
 * exportierbar und wird nach Möglichkeit in StrongBox erzeugt.
 */
class DbKeyManager(
    private val context: Context,
    private val alias: String = "vera_db_wrap_v1",
    private val fileName: String = "db_key_v1.bin",
) {
    data class Unwrapped(val key: ByteArray, val created: Boolean, val strongBox: Boolean?)

    private val keyFile: File get() = File(File(context.noBackupFilesDir, "keys").apply { mkdirs() }, fileName)

    /** Liefert den DB-Schlüssel; legt ihn beim ersten Aufruf an. */
    fun getOrCreate(): Unwrapped {
        val existing = keyFile.takeIf { it.exists() }?.readBytes()
        val wrapKey = wrappingKey()
        if (existing != null) return Unwrapped(unwrap(wrapKey.first, existing), created = false, strongBox = wrapKey.second)
        val raw = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val tmp = File(keyFile.parentFile, "$fileName.tmp")
        tmp.writeBytes(wrap(wrapKey.first, raw))
        if (!tmp.renameTo(keyFile)) throw IllegalStateException("Schlüsseldatei konnte nicht gespeichert werden")
        return Unwrapped(raw, created = true, strongBox = wrapKey.second)
    }

    /** Übernimmt einen Schlüssel aus einer Sicherung und verpackt ihn mit dem Keystore dieses Geräts. */
    fun import(raw: ByteArray) {
        require(raw.size == 32) { "DB-Schlüssel muss 32 Byte haben" }
        val wrapKey = wrappingKey()
        val tmp = File(keyFile.parentFile, "$fileName.tmp")
        tmp.writeBytes(wrap(wrapKey.first, raw))
        if (!tmp.renameTo(keyFile)) { tmp.copyTo(keyFile, overwrite = true); tmp.delete() }
    }

    /** Entfernt Verpackungsschlüssel und Schlüsseldatei (nur für den Spike bzw. „alles löschen“). */
    fun destroy() {
        keyFile.delete()
        runCatching { keyStore().deleteEntry(alias) }
    }

    private fun keyStore() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    /** Paar aus Schlüssel und „in StrongBox erzeugt“ (null = vorhandener Schlüssel, unbekannt). */
    private fun wrappingKey(): Pair<SecretKey, Boolean?> {
        (keyStore().getKey(alias, null) as? SecretKey)?.let { return it to null }
        fun generate(strongBox: Boolean): SecretKey {
            val spec = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .setIsStrongBoxBacked(strongBox)
                .build()
            return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run { init(spec); generateKey() }
        }
        return try {
            generate(strongBox = true) to true
        } catch (_: StrongBoxUnavailableException) {
            generate(strongBox = false) to false
        }
    }

    private fun wrap(key: SecretKey, raw: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key) }
        val iv = c.iv
        val ct = c.doFinal(raw)
        return byteArrayOf(FORMAT, iv.size.toByte()) + iv + ct
    }

    private fun unwrap(key: SecretKey, blob: ByteArray): ByteArray {
        require(blob.size > 2 && blob[0] == FORMAT) { "Unbekanntes Schlüsselformat" }
        val ivLen = blob[1].toInt()
        val iv = blob.copyOfRange(2, 2 + ivLen)
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv)) }
        return c.doFinal(blob, 2 + ivLen, blob.size - 2 - ivLen)
    }

    private companion object {
        const val FORMAT: Byte = 1
    }
}
