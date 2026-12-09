package de.vera.app.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import de.vera.app.BuildConfig
import de.vera.core.storage.BackupArchive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlin.system.exitProcess

/**
 * Sicherung und Wiederherstellung über die Android-Dateiauswahl (keine Berechtigung nötig).
 * Die Datei landet nur dort, wo du sie selbst speicherst.
 */
class BackupManager(private val context: Context, private val database: de.vera.app.data.VeraDatabase) {

    fun suggestedFileName(): String = "VERA-Sicherung-${LocalDate.now()}.vera"

    suspend fun export(target: Uri, password: String): BackupArchive.Summary = withContext(Dispatchers.IO) {
        // Datenbank vollständig in die Hauptdatei schreiben und ihren Schlüssel mitnehmen (ADR-028):
        // Der Keystore-Schlüssel des Geräts überlebt keine Neuinstallation.
        // Entscheidung E6 (ADR-040): Gibt es 18+-Daten, geht eine Sicherung nur mit Passwort.
        if (password.isEmpty() && hasAdultData()) {
            throw BackupArchive.BackupException("Es gibt Daten aus dem geschützten 18+-Bereich. Eine Sicherung geht dann nur mit Passwort.")
        }
        val dbKey = if (database.file.exists()) { database.checkpoint(); database.keys.getOrCreate().key } else null
        val out = context.contentResolver.openOutputStream(target, "wt")
            ?: throw BackupArchive.BackupException("Die Zieldatei konnte nicht geöffnet werden.")
        out.use {
            BackupArchive.export(
                dataDir = context.dataDir,
                out = it,
                appVersion = BuildConfig.VERSION_NAME,
                createdAt = ZonedDateTime.now().toString(),
                password = password.takeIf { p -> p.isNotEmpty() }?.toCharArray(),
                extras = dbKey?.let { mapOf(DB_KEY to it) }.orEmpty(),
            )
        }.also { dbKey?.fill(0) }
    }

    /** Gibt es 18+-Daten in der Datenbank? */
    suspend fun hasAdultData(): Boolean =
        database.file.exists() && runCatching { database.use { it.adult.hasAdultData() } }.getOrDefault(true)

    suspend fun restore(source: Uri, password: String): BackupArchive.Summary = withContext(Dispatchers.IO) {
        val input = context.contentResolver.openInputStream(source)
            ?: throw BackupArchive.BackupException("Die Datei konnte nicht geöffnet werden.")
        // Erst lesen und prüfen (Passwort), dann die offene Datenbank schließen und ersetzen.
        val bytes = input.use { it.readBytes() }
        val pw = password.takeIf { p -> p.isNotEmpty() }?.toCharArray()
        database.close()
        val summary = BackupArchive.restore(context.dataDir, bytes.inputStream(), pw)
        val key = summary.extras[DB_KEY]
        if (key != null) {
            if (key.size != 32) throw BackupArchive.BackupException("Die Sicherung ist beschädigt (Datenbankschlüssel).")
            database.keys.import(key)
            key.fill(0)
        }
        summary
    }

    private companion object {
        const val DB_KEY = "db_key"
    }

    /** Nach dem Einspielen neu starten, damit kein Bildschirm alte Daten im Speicher hält. */
    fun restartApp() {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
        context.startActivity(Intent.makeRestartActivityTask(launch.component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        exitProcess(0)
    }
}
