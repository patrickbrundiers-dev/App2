package de.vera.app.data

import android.content.Context
import de.vera.ai.prompt.UserGender
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * „Über dich“ (global, gilt für alle Figuren): wie Figuren dich nennen, wenn die Figur selbst keine Anrede hat, und dein
 * Geschlecht, damit keine Figur es rät (Gerätebefund 2026-12-09: Mitsy schlug Patrick Rock und Bluse vor). In
 * `shared_prefs`, ohne Datenbank; wird beim ersten Chat einmal abgefragt.
 */
class UserSelf(context: Context) {
    data class State(val name: String? = null, val gender: UserGender? = null, val asked: Boolean = false)

    private val prefs = context.getSharedPreferences("vera_ich", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<State> = _state.asStateFlow()

    private fun read() = State(
        name = prefs.getString("name", null)?.takeIf { it.isNotBlank() },
        gender = prefs.getString("gender", null)?.let { g -> UserGender.entries.firstOrNull { it.name == g } },
        asked = prefs.getBoolean("asked", false),
    )

    fun save(name: String?, gender: UserGender?) {
        prefs.edit()
            .putString("name", name?.trim()?.take(40)?.ifBlank { null })
            .putString("gender", gender?.name)
            .putBoolean("asked", true)
            .apply()
        _state.value = read()
    }

    /** „Später“ im Abfrage-Dialog: nicht erneut fragen; Figuren bleiben dann neutral. */
    fun dismiss() {
        prefs.edit().putBoolean("asked", true).apply()
        _state.value = read()
    }

    companion object {
        val LABELS = listOf(UserGender.MALE to "Mann", UserGender.FEMALE to "Frau", UserGender.DIVERSE to "divers", null to "keine Angabe")
    }
}
