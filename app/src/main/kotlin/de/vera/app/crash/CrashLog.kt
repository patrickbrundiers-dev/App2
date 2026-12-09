package de.vera.app.crash

import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.time.LocalDateTime

/**
 * Merkt sich den letzten Absturz in einer Datei im App-Speicher, damit VERA ihn beim nächsten Start anzeigen kann
 * (ohne Logcat/USB). Enthält nur Fehlerart und Aufrufstelle, keine Chatinhalte.
 */
object CrashLog {
    private const val FILE = "letzter-absturz.txt"

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val sw = StringWriter()
                error.printStackTrace(PrintWriter(sw))
                val info = runCatching { app.packageManager.getPackageInfo(app.packageName, 0).let { "${it.versionName} (${it.longVersionCode})" } }.getOrDefault("?")
                File(app.filesDir, FILE).writeText("VERA $info, ${LocalDateTime.now()}, Thread ${thread.name}\n\n$sw".take(20_000))
            }
            previous?.uncaughtException(thread, error)
        }
    }

    fun read(context: Context): String? = File(context.filesDir, FILE).takeIf { it.exists() }?.readText()

    fun clear(context: Context) { File(context.filesDir, FILE).delete() }
}
