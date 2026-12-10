package de.vera.conversation

import de.vera.core.model.CharacterId
import de.vera.memory.ChatEventStore
import de.vera.memory.ConversationStateStore

/**
 * Was [ChatFlow] speichert: Gesprächszustand und offene Punkte. Im Chat die Datenbank ([of]), im Messen-Tab
 * [Memory] (nur im Speicher, nach dem Lauf weg). Beide verhalten sich gleich, auch beim Verwerfen alter Punkte.
 */
interface FlowStore {
    fun state(conversationId: String): DialogueStateTracker.State?
    fun putState(conversationId: String, s: DialogueStateTracker.State)
    fun expire(characterId: CharacterId, now: Long)
    fun open(characterId: CharacterId): List<ChatEventStore.Event>
    fun insert(e: ChatEventStore.Event): Boolean
    fun setStatus(id: String, status: ChatEventStore.Status, linkedEventId: String? = null)
    fun markMentioned(id: String, at: Long)

    companion object {
        fun of(states: ConversationStateStore, events: ChatEventStore): FlowStore = object : FlowStore {
            override fun state(conversationId: String) = with(ChatFlow) { states.get(conversationId)?.toState() }
            override fun putState(conversationId: String, s: DialogueStateTracker.State) = with(ChatFlow) { states.put(conversationId, s.toRecord()) }
            override fun expire(characterId: CharacterId, now: Long) = events.expire(characterId, now)
            override fun open(characterId: CharacterId) = events.open(characterId)
            override fun insert(e: ChatEventStore.Event) = events.insert(e)
            override fun setStatus(id: String, status: ChatEventStore.Status, linkedEventId: String?) { events.setStatus(id, status, linkedEventId) }
            override fun markMentioned(id: String, at: Long) { events.markMentioned(id, at) }
        }
    }

    /** Nur im Speicher, gleiche Regeln wie [ChatEventStore] (Reihenfolge, Fiktion ausgeschlossen, Verwerfen). */
    class Memory : FlowStore {
        private val states = mutableMapOf<String, DialogueStateTracker.State>()
        private val events = linkedMapOf<String, ChatEventStore.Event>()

        /** Alle Punkte (auch erledigte), für Bericht und Tests. */
        val all: List<ChatEventStore.Event> get() = events.values.toList()

        override fun state(conversationId: String) = states[conversationId]
        override fun putState(conversationId: String, s: DialogueStateTracker.State) { states[conversationId] = s }

        override fun expire(characterId: CharacterId, now: Long) {
            val day = 86_400_000L
            events.values.filter { it.characterId == characterId.value && it.isOpen }.forEach { e ->
                val at = e.occursAt
                val mentioned = e.lastMentionedAt
                val gone = (e.mentionCount >= 2 && mentioned != null && mentioned < now - 14 * day) ||
                    (at != null && at < now - 21 * day) || (at == null && e.recordedAt < now - 60 * day) ||
                    (e.participants == EventDetector.ERRAND && e.recordedAt < now - EventDetector.ERRAND_HOURS * 3_600_000L)
                if (gone) events[e.id] = e.copy(status = ChatEventStore.Status.DISCARDED)
            }
        }

        override fun open(characterId: CharacterId) = events.values
            .filter { it.characterId == characterId.value && it.isOpen && it.origin != ChatEventStore.Origin.FICTION }
            .sortedWith(compareBy<ChatEventStore.Event>({ it.occursAt == null }, { it.occursAt ?: 0 }, { it.recordedAt }))

        override fun insert(e: ChatEventStore.Event): Boolean {
            if (e.id in events) return false
            events[e.id] = e
            return true
        }

        override fun setStatus(id: String, status: ChatEventStore.Status, linkedEventId: String?) {
            events[id]?.let { events[id] = it.copy(status = status, linkedEventId = linkedEventId ?: it.linkedEventId) }
        }

        override fun markMentioned(id: String, at: Long) {
            events[id]?.let { events[id] = it.copy(lastMentionedAt = at, mentionCount = it.mentionCount + 1) }
        }
    }
}
