package de.vera.app.resources

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Debug
import android.os.PowerManager
import android.provider.Settings
import de.vera.bench.ResourceProbe
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

/** Momentaufnahme der Geräteressourcen. Nur lokale Systemabfragen, keine Berechtigungen nötig. */
data class ResourceSnapshot(
    val availMemMb: Long,
    val totalMemMb: Long,
    val lowMemory: Boolean,
    val appPssMb: Long,
    val nativeHeapMb: Long,
    val batteryPercent: Int?,
    val batteryTempC: Float?,
    val charging: Boolean?,
    val thermalStatus: Int,
    val thermalHeadroom: Float?,
    val freeStorageMb: Long,
    val powerSaveMode: Boolean,
    val airplaneMode: Boolean,
    /** Bildschirm an; false während einer Messung heißt: Werte sind durch Ruhezustand verfälscht. */
    val screenOn: Boolean = true,
) {
    val thermalLabel: String
        get() = when (thermalStatus) {
            PowerManager.THERMAL_STATUS_NONE -> "normal"
            PowerManager.THERMAL_STATUS_LIGHT -> "leicht"
            PowerManager.THERMAL_STATUS_MODERATE -> "mäßig"
            PowerManager.THERMAL_STATUS_SEVERE -> "stark"
            PowerManager.THERMAL_STATUS_CRITICAL -> "kritisch"
            PowerManager.THERMAL_STATUS_EMERGENCY -> "Notfall"
            PowerManager.THERMAL_STATUS_SHUTDOWN -> "Abschaltung"
            else -> "unbekannt"
        }

    fun toJson(): Map<String, JsonElement> = mapOf(
        "avail_mem_mb" to JsonPrimitive(availMemMb),
        "total_mem_mb" to JsonPrimitive(totalMemMb),
        "low_memory" to JsonPrimitive(lowMemory),
        "app_pss_mb" to JsonPrimitive(appPssMb),
        "native_heap_mb" to JsonPrimitive(nativeHeapMb),
        "battery_percent" to JsonPrimitive(batteryPercent),
        "battery_temp_c" to JsonPrimitive(batteryTempC),
        "charging" to JsonPrimitive(charging),
        "thermal_status" to JsonPrimitive(thermalLabel),
        "thermal_headroom" to JsonPrimitive(thermalHeadroom),
        "free_storage_mb" to JsonPrimitive(freeStorageMb),
        "power_save_mode" to JsonPrimitive(powerSaveMode),
        "airplane_mode" to JsonPrimitive(airplaneMode),
        "screen_on" to JsonPrimitive(screenOn),
    )
}

class ResourceMonitor(private val context: Context) {
    private val activityManager = context.getSystemService(ActivityManager::class.java)
    private val powerManager = context.getSystemService(PowerManager::class.java)

    fun snapshot(): ResourceSnapshot {
        val mem = ActivityManager.MemoryInfo().also { activityManager.getMemoryInfo(it) }
        val dbg = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val temp = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val plugged = battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) ?: -1
        val headroom = powerManager.getThermalHeadroom(10).takeUnless { it.isNaN() }
        return ResourceSnapshot(
            availMemMb = mem.availMem / MB,
            totalMemMb = mem.totalMem / MB,
            lowMemory = mem.lowMemory,
            appPssMb = dbg.totalPss / 1024L,
            nativeHeapMb = Debug.getNativeHeapAllocatedSize() / MB,
            batteryPercent = if (level >= 0 && scale > 0) level * 100 / scale else null,
            batteryTempC = if (temp != Int.MIN_VALUE) temp / 10f else null,
            charging = if (plugged >= 0) plugged != 0 else null,
            thermalStatus = powerManager.currentThermalStatus,
            thermalHeadroom = headroom,
            freeStorageMb = context.filesDir.usableSpace / MB,
            powerSaveMode = powerManager.isPowerSaveMode,
            airplaneMode = Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1,
            screenOn = powerManager.isInteractive,
        )
    }

    val probe = ResourceProbe { snapshot().toJson() }

    private companion object {
        const val MB = 1024L * 1024
    }
}
