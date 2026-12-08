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
class BackupManager(private val context: Context) {

    fun suggestedFileName(): String = "VERA-Sicherung-${LocalDate.now()}.vera"

    suspend fun export(target: Uri, password: String): BackupArchive.Summary = withContext(Dispatchers.IO) {
        val out = context.contentResolver.openOutputStream(target, "wt")
            ?: throw BackupArchive.BackupException("Die Zieldatei konnte nicht geöffnet werden.")
        out.use {
            BackupArchive.export(
                dataDir = context.dataDir,
                out = it,
                appVersion = BuildConfig.VERSION_NAME,
                createdAt = ZonedDateTime.now().toString(),
                password = password.takeIf { p -> p.isNotEmpty() }?.toCharArray(),
            )
        }
    }

    suspend fun restore(source: Uri, password: String): BackupArchive.Summary = withContext(Dispatchers.IO) {
        val input = context.contentResolver.openInputStream(source)
            ?: throw BackupArchive.BackupException("Die Datei konnte nicht geöffnet werden.")
        input.use { BackupArchive.restore(context.dataDir, it, password.takeIf { p -> p.isNotEmpty() }?.toCharArray()) }
    }

    /** Nach dem Einspielen neu starten, damit kein Bildschirm alte Daten im Speicher hält. */
    fun restartApp() {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
        context.startActivity(Intent.makeRestartActivityTask(launch.component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        exitProcess(0)
    }
}
