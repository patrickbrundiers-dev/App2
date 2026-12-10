package de.vera.app.data

import de.vera.character.CharacterIndex
import de.vera.character.CharacterSettings
import de.vera.core.model.CharacterId
import de.vera.memory.CharacterRecord
import de.vera.memory.ChatSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Navigation 2.0 (docs/NAVIGATION_2_PHASE_A_B.md §8): Daten für Charakter- und Chatübersicht und Profilseite.
 * Name und Bild kommen immer aus [Characters]; hier liegen nur Chat-Zusammenfassungen, Einstellungen (lesend)
 * und Anlegezeiten. Wird beim Öffnen einer Übersicht und nach Änderungen an den Figuren neu gelesen.
 */
class Directory(
    private val characters: Characters,
    private val database: VeraDatabase,
    private val navPrefs: NavPrefs,
    private val scope: CoroutineScope,
) {
    data class Data(
        val loaded: Boolean = false,
        val error: String? = null,
        val summaries: Map<CharacterId, ChatSummary> = emptyMap(),
        val settings: Map<CharacterId, CharacterSettings> = emptyMap(),
        val createdAt: Map<CharacterId, Long> = emptyMap(),
    )

    /** Eine Zeile der Chatübersicht. */
    data class ChatRow(
        val character: CharacterRecord,
        val summary: ChatSummary,
        val pinned: Boolean,
        val archived: Boolean,
        val unread: Boolean,
    )

    private val _data = MutableStateFlow(Data())
    val data: StateFlow<Data> = _data.asStateFlow()

    init {
        scope.launch {
            characters.list.collect { list ->
                refresh()
                if (list.isNotEmpty()) navPrefs.retainOnly(list.map { it.id.value }.toSet())
            }
        }
    }

    fun refreshAsync() { scope.launch { refresh() } }

    suspend fun refresh() {
        val ids = characters.list.value.map { it.id }
        _data.value = runCatching {
            database.use { h ->
                Data(
                    loaded = true,
                    summaries = h.chat.chatSummaries().associateBy { it.characterId },
                    settings = ids.associateWith { id -> runCatching { h.characterSettings.get(id) }.getOrDefault(CharacterSettings()) },
                    createdAt = h.chat.characterCreatedAt(),
                )
            }
        }.getOrElse { e -> _data.value.copy(loaded = true, error = e.message ?: e.javaClass.simpleName) }
    }

    companion object {
        /** Vorschauzeile; mit „Nachrichtenvorschau verbergen“ nur ein neutraler Hinweis (Navigation 3.0 §14). */
        fun preview(r: ChatRow, unlocked: Boolean, hide: Boolean): String = when {
            hide -> if (r.summary.lastFromUser) "Du hast zuletzt geschrieben" else "Nachricht von ${r.character.name}"
            else -> de.vera.ai.parser.ChatPreview.of(r.summary.lastText, r.summary.lastFromUser, r.summary.lastIntimate, unlocked)
        }

        fun cards(list: List<CharacterRecord>, d: Data, nav: NavPrefs.State): List<CharacterIndex.Card> = list.map { c ->
            CharacterIndex.card(
                CharacterIndex.Entry(
                    id = c.id.value,
                    name = c.name,
                    age = c.age,
                    job = c.profile.job,
                    origin = c.profile.origin,
                    hobbies = c.profile.hobbies,
                    settings = d.settings[c.id] ?: CharacterSettings(),
                    isDefault = c.id == CharacterId.VERA_DEFAULT,
                    favorite = c.id.value in nav.favorites,
                    createdAt = d.createdAt[c.id] ?: 0,
                    lastUsedAt = d.summaries[c.id]?.takeIf { it.messageCount > 0 }?.lastAt,
                ),
            )
        }

        /** Nur Gespräche mit Nachrichten; angeheftet oben, dann neueste zuerst. Archivierte kommen zurück, sobald es Neues gibt. */
        fun chatRows(list: List<CharacterRecord>, d: Data, nav: NavPrefs.State): List<ChatRow> =
            list.mapNotNull { c ->
                val s = d.summaries[c.id]?.takeIf { it.messageCount > 0 } ?: return@mapNotNull null
                val last = s.lastAt ?: 0
                val archivedAt = nav.archived[c.id.value]
                val seen = nav.seen[c.id.value]
                ChatRow(
                    character = c,
                    summary = s,
                    pinned = c.id.value in nav.pinned,
                    archived = archivedAt != null && last <= archivedAt,
                    unread = !s.lastFromUser && seen != null && last > seen,
                )
            }.sortedWith(compareByDescending<ChatRow> { it.pinned }.thenByDescending { it.summary.lastAt ?: 0 })
    }
}
