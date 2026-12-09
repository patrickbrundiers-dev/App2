package de.vera.app.data

import android.content.Context
import de.vera.relationship.consent.IntimacySettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Einstellungen für Nähe (Master §19.4/§19.5). Standard: alles aus. Gespeichert werden nur die
 * Einstellungen, nie eine Zustimmung oder ein Modus: Jede Sitzung beginnt im normalen Gespräch.
 * Dauerhafte Speicherung intimer Episoden bleibt aus, bis es eine Zusammenfassung dafür gibt.
 */
class IntimacyPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("vera_naehe", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<IntimacySettings> = _settings.asStateFlow()

    private fun read() = IntimacySettings(
        romanceEnabled = prefs.getBoolean("romance", false),
        adultIntimateEnabled = prefs.getBoolean("adult", false),
        adultOnlyAcknowledged = prefs.getBoolean("adult_only_ack", false),
        blockedTopics = prefs.getString("blocked", "").orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() },
        storeIntimateEpisodes = false,
        userRoleAge = prefs.getInt("user_role_age", 0).takeIf { it >= 18 },
    )

    fun update(transform: (IntimacySettings) -> IntimacySettings) {
        var next = transform(_settings.value).copy(storeIntimateEpisodes = false)
        // Ohne Romantik kein Intimmodus; ohne Intimmodus keine Bestätigung.
        if (!next.romanceEnabled) next = next.copy(adultIntimateEnabled = false)
        if (!next.adultIntimateEnabled) next = next.copy(adultOnlyAcknowledged = false)
        prefs.edit()
            .putBoolean("romance", next.romanceEnabled)
            .putBoolean("adult", next.adultIntimateEnabled)
            .putBoolean("adult_only_ack", next.adultOnlyAcknowledged)
            .putString("blocked", next.blockedTopics.joinToString(","))
            .putInt("user_role_age", next.userRoleAge?.takeIf { it >= 18 } ?: 0)
            .apply()
        _settings.value = next
    }
}
