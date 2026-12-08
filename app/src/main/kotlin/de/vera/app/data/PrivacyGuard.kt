package de.vera.app.data

import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.view.WindowManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Mehr Schutz (Vorschlag 6, freigegeben 2026-12-08), alles ohne Berechtigung:
 * - In „Letzte Apps“ erscheint kein Vorschaubild des Chats (Android 13+, sonst über FLAG_SECURE).
 * - Bildschirmfotos und Bildschirmaufnahmen sind gesperrt, solange der 18+-Bereich entsperrt ist (oder immer, wenn gewünscht).
 * - Nach [relockAfterMs] im Hintergrund wird der 18+-Bereich wieder gesperrt; beim Zurückkehren fragt die App erneut.
 */
class PrivacyGuard(context: Context) {
    data class Settings(val hideInRecents: Boolean = true, val secureAlways: Boolean = false, val relockMinutes: Int = 5)

    private val prefs = context.getSharedPreferences("vera_schutz", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(
        Settings(prefs.getBoolean("hide_recents", true), prefs.getBoolean("secure_always", false), prefs.getInt("relock_minutes", 5)),
    )
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    private var backgroundSince: Long? = null

    fun update(transform: (Settings) -> Settings) {
        _settings.update(transform)
        val s = _settings.value
        prefs.edit().putBoolean("hide_recents", s.hideInRecents).putBoolean("secure_always", s.secureAlways).putInt("relock_minutes", s.relockMinutes).apply()
    }

    /** Fenster-Schutz anwenden; aufrufen bei Start und wenn sich Sperre oder Einstellungen ändern. */
    fun apply(activity: Activity, adultUnlocked: Boolean) {
        val s = _settings.value
        val secure = s.secureAlways || adultUnlocked || (s.hideInRecents && Build.VERSION.SDK_INT < 33)
        if (secure) activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if (Build.VERSION.SDK_INT >= 33) activity.setRecentsScreenshotEnabled(!s.hideInRecents)
    }

    fun onBackground() { backgroundSince = SystemClock.elapsedRealtime() }

    /** true, wenn die App lange genug im Hintergrund war und neu gesperrt werden soll. */
    fun shouldRelock(): Boolean {
        val since = backgroundSince ?: return false
        backgroundSince = null
        val minutes = _settings.value.relockMinutes
        return minutes >= 0 && SystemClock.elapsedRealtime() - since >= minutes * 60_000L
    }
}
