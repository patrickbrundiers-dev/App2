package de.vera.app.data

import android.app.Activity
import android.content.Context
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 18+-Sperre per Fingerabdruck (Wunsch Patrick 2026-12-08): Nach jedem App-Start ist der 18+-Bereich
 * gesperrt, bis der Gerätebesitzer sich per Biometrie (oder Geräte-PIN) bestätigt. Die Freigabe lebt nur
 * im Arbeitsspeicher und endet mit dem Prozess. Nutzt Androids eigene Abfrage, keine Zusatzbibliothek.
 */
class AdultLock(context: Context) {
    private val prefs = context.getSharedPreferences("vera_naehe", Context.MODE_PRIVATE)

    private val _enabled = MutableStateFlow(prefs.getBoolean("biometric_lock", true))
    /** Sperre aktiv (Standard an, sobald der Intimmodus erlaubt ist). */
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()

    fun setEnabled(on: Boolean) {
        prefs.edit().putBoolean("biometric_lock", on).apply()
        _enabled.value = on
        if (on) _unlocked.value = false
    }

    fun lock() { _unlocked.value = false }

    /** Ist der 18+-Bereich gerade nutzbar? Ohne aktive Sperre immer, sonst nur nach Bestätigung. */
    fun isOpen(): Boolean = !_enabled.value || _unlocked.value

    fun canAuthenticate(context: Context): Boolean {
        val bm = context.getSystemService(android.hardware.biometrics.BiometricManager::class.java) ?: return false
        return bm.canAuthenticate(Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL) == android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS
    }

    /** Zeigt die Abfrage. [onResult] bekommt null bei Erfolg, sonst eine Meldung. */
    fun authenticate(activity: Activity, onResult: (String?) -> Unit) {
        if (!canAuthenticate(activity)) {
            onResult("Auf diesem Gerät ist keine Displaysperre mit Fingerabdruck, Gesicht oder PIN eingerichtet.")
            return
        }
        val prompt = BiometricPrompt.Builder(activity)
            .setTitle("18+-Bereich entsperren")
            .setSubtitle("Gilt bis zum nächsten App-Start")
            .setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL)
            .build()
        prompt.authenticate(CancellationSignal(), activity.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                _unlocked.value = true
                onResult(null)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                onResult(errString.toString())
            }
        })
    }
}
