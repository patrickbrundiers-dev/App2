package de.vera.app.data

import android.content.Context
import de.vera.character.CharacterIndex
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Navigation 2.0 (docs/NAVIGATION_2_PHASE_A_B.md §8): Favoriten, angeheftete und archivierte Chats, „zuletzt gesehen“
 * und die gewählte Sortierung. Bewusst keine Datenbanktabelle: liegt in `shared_prefs` und wird von der Sicherung
 * mitgenommen. Schlüssel sind Charakter-IDs.
 */
class NavPrefs(context: Context) {

    data class State(
        val favorites: Set<String> = emptySet(),
        val pinned: Set<String> = emptySet(),
        /** Figur → Zeitpunkt des Archivierens. Neuere Nachrichten holen den Chat automatisch zurück. */
        val archived: Map<String, Long> = emptyMap(),
        /** Figur → Zeit der letzten Nachricht, die du im Chat gesehen hast. */
        val seen: Map<String, Long> = emptyMap(),
        val sort: CharacterIndex.Sort = CharacterIndex.Sort.RECENT,
        /** Charakterübersicht als Liste statt Raster (Navigation 3.0 §4.1). */
        val listMode: Boolean = false,
        /** Nachrichtenvorschau in Chatliste und Home verbergen (Navigation 3.0 §14). */
        val hidePreviews: Boolean = false,
        /** Ausgeblendete Home-Abschnitte (Navigation 3.0 §3.2). */
        val homeHidden: Set<String> = emptySet(),
    )

    private val prefs = context.getSharedPreferences("vera_nav", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<State> = _state.asStateFlow()

    private fun read(): State {
        fun map(prefix: String) = prefs.all.filterKeys { it.startsWith(prefix) }
            .mapNotNull { (k, v) -> (v as? Long)?.let { k.removePrefix(prefix) to it } }.toMap()
        return State(
            favorites = prefs.getStringSet(KEY_FAV, emptySet()).orEmpty().toSet(),
            pinned = prefs.getStringSet(KEY_PIN, emptySet()).orEmpty().toSet(),
            archived = map(PREFIX_ARCHIVED),
            seen = map(PREFIX_SEEN),
            sort = CharacterIndex.Sort.entries.firstOrNull { it.name == prefs.getString(KEY_SORT, null) } ?: CharacterIndex.Sort.RECENT,
            listMode = prefs.getBoolean(KEY_LIST, false),
            hidePreviews = prefs.getBoolean(KEY_HIDE_PREVIEWS, false),
            homeHidden = prefs.getStringSet(KEY_HOME_HIDDEN, emptySet()).orEmpty().toSet(),
        )
    }

    private fun reload() { _state.value = read() }

    fun toggleFavorite(id: String) {
        val now = _state.value.favorites
        prefs.edit().putStringSet(KEY_FAV, if (id in now) now - id else now + id).apply(); reload()
    }

    fun togglePinned(id: String) {
        val now = _state.value.pinned
        prefs.edit().putStringSet(KEY_PIN, if (id in now) now - id else now + id).apply(); reload()
    }

    fun setArchived(id: String, archived: Boolean, at: Long = System.currentTimeMillis()) {
        prefs.edit().apply { if (archived) putLong(PREFIX_ARCHIVED + id, at) else remove(PREFIX_ARCHIVED + id) }.apply(); reload()
    }

    /** Merkt die neueste gesehene Nachrichtenzeit (nie rückwärts). */
    fun markSeen(id: String, lastMessageAt: Long) {
        if ((_state.value.seen[id] ?: Long.MIN_VALUE) >= lastMessageAt) return
        prefs.edit().putLong(PREFIX_SEEN + id, lastMessageAt).apply(); reload()
    }

    fun setSort(sort: CharacterIndex.Sort) { prefs.edit().putString(KEY_SORT, sort.name).apply(); reload() }

    fun setListMode(on: Boolean) { prefs.edit().putBoolean(KEY_LIST, on).apply(); reload() }
    fun setHidePreviews(on: Boolean) { prefs.edit().putBoolean(KEY_HIDE_PREVIEWS, on).apply(); reload() }
    fun setHomeSection(key: String, visible: Boolean) {
        val now = _state.value.homeHidden
        prefs.edit().putStringSet(KEY_HOME_HIDDEN, if (visible) now - key else now + key).apply(); reload()
    }

    /** Einträge gelöschter Figuren entfernen. */
    fun retainOnly(ids: Set<String>) {
        val s = _state.value
        val stale = (s.favorites + s.pinned + s.archived.keys + s.seen.keys) - ids
        if (stale.isEmpty()) return
        prefs.edit().apply {
            putStringSet(KEY_FAV, s.favorites - stale)
            putStringSet(KEY_PIN, s.pinned - stale)
            stale.forEach { remove(PREFIX_ARCHIVED + it); remove(PREFIX_SEEN + it) }
        }.apply()
        reload()
    }

    private companion object {
        const val KEY_FAV = "favorites"
        const val KEY_PIN = "pinned"
        const val KEY_SORT = "character_sort"
        const val KEY_LIST = "character_list_mode"
        const val KEY_HIDE_PREVIEWS = "hide_previews"
        const val KEY_HOME_HIDDEN = "home_hidden"
        const val PREFIX_ARCHIVED = "archived_"
        const val PREFIX_SEEN = "seen_"
    }
}
