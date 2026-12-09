package de.vera.app.bench

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import de.vera.app.BuildConfig
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Schreibt Berichte in den Cache und öffnet den Teilen-Dialog. Kein automatischer Versand. */
object Exporter {

    fun write(context: Context, prefix: String, json: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC).format(Instant.now())
        return File(dir, "$prefix-$stamp.json").apply { writeText(json) }
    }

    fun share(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.exports", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Bericht teilen").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun deviceInfo(): Map<String, String> = mapOf(
        "manufacturer" to Build.MANUFACTURER,
        "model" to Build.MODEL,
        "device" to Build.DEVICE,
        "soc_manufacturer" to Build.SOC_MANUFACTURER,
        "soc_model" to Build.SOC_MODEL,
        "android" to Build.VERSION.RELEASE,
        "sdk" to Build.VERSION.SDK_INT.toString(),
    )

    fun appInfo(): Map<String, String> = mapOf(
        "version_name" to BuildConfig.VERSION_NAME,
        "version_code" to BuildConfig.VERSION_CODE.toString(),
        "build_type" to BuildConfig.BUILD_TYPE,
    )

    fun nowIso(): String = DateTimeFormatter.ISO_INSTANT.format(Instant.now())
}
