package de.vera.memory

import de.vera.core.model.CharacterId

/**
 * Gesprächszustand je Gespräch (Schema v13, Chatverlauf 2.0, ADR-048). Speichert nur, was der regelbasierte
 * `DialogueStateTracker` (:conversation) berechnet; die Deutung liegt dort.
 */
class ConversationStateStore(private val db: SqlDb, private val clock: () -> Long = System::currentTimeMillis) {

    data class Record(
        val topicTerms: List<String> = emptyList(),
        val topicLabel: String = "",
        val previousTerms: List<String> = emptyList(),
        val previousLabel: String = "",
        val openUserQuestion: String? = null,
        val openCharacterQuestion: String? = null,
        val lastIntent: String? = null,
        val lastUserAt: Long = 0,
        val lastCharacterAt: Long = 0,
        val sessionStartedAt: Long = 0,
    )

    fun get(conversationId: String): Record? = db.query(
        """SELECT topic_terms, topic_label, previous_terms, previous_label, open_user_question, open_character_question, last_intent,
             last_user_at, last_character_at, session_started_at FROM conversation_state WHERE conversation_id = ?""",
        conversationId,
    ) {
        Record(
            terms(it.string(0)), it.string(1).orEmpty(), terms(it.string(2)), it.string(3).orEmpty(), it.string(4), it.string(5), it.string(6),
            it.long(7) ?: 0, it.long(8) ?: 0, it.long(9) ?: 0,
        )
    }.firstOrNull()

    fun put(conversationId: String, r: Record) {
        db.execute(
            """INSERT INTO conversation_state(conversation_id, topic_terms, topic_label, previous_terms, previous_label, open_user_question,
                 open_character_question, last_intent, last_user_at, last_character_at, session_started_at, updated_at)
               VALUES (?,?,?,?,?,?,?,?,?,?,?,?)
               ON CONFLICT(conversation_id) DO UPDATE SET topic_terms = excluded.topic_terms, topic_label = excluded.topic_label,
                 previous_terms = excluded.previous_terms, previous_label = excluded.previous_label,
                 open_user_question = excluded.open_user_question, open_character_question = excluded.open_character_question,
                 last_intent = excluded.last_intent, last_user_at = excluded.last_user_at, last_character_at = excluded.last_character_at,
                 session_started_at = excluded.session_started_at, updated_at = excluded.updated_at""",
            conversationId, r.topicTerms.joinToString(" "), r.topicLabel.take(120), r.previousTerms.joinToString(" "), r.previousLabel.take(120),
            r.openUserQuestion?.take(120), r.openCharacterQuestion?.take(120), r.lastIntent, r.lastUserAt, r.lastCharacterAt, r.sessionStartedAt, clock(),
        )
    }

    fun clear(conversationId: String) = db.execute("DELETE FROM conversation_state WHERE conversation_id = ?", conversationId)

    private fun terms(s: String?): List<String> = s.orEmpty().split(' ').filter { it.isNotBlank() }
}

/**
 * Offene Punkte und wichtige Mitteilungen (Schema v13, ADR-048). Ein Punkt hat immer eine Herkunftsnachricht.
 * Fiktion ([Origin.FICTION]) wird nie im Alltagschat abgerufen; Vermutungen ([Origin.INFERRED]) bleiben unsicher (CHECK).
 */
class ChatEventStore(private val db: SqlDb, private val clock: () -> Long = System::currentTimeMillis) {

    companion object {
        /** Markierung kurzfristiger Fäden in `participants` (Natural Chat N4); gleicher Wert wie `EventDetector.ERRAND`. */
        const val ERRAND = "kurzfristig"
        const val ERRAND_HOURS = 12
    }

    enum class Type(val label: String) {
        APPOINTMENT("Termin"), PLAN("Vorhaben"), NEWS("Neuigkeit"), PROMISE_CHARACTER("Zusage der Figur"),
        OPEN_QUESTION("Offene Frage"), RECURRING_TOPIC("Wiederkehrendes Thema"),
    }
    enum class Origin { USER_STATED, CHARACTER_STATED, FICTION, INFERRED }
    enum class Status { OPEN, DONE, SUPERSEDED, DISCARDED }
    /** WEEKEND (Kontextlogik K1): occursAt = Samstag, der Tag bleibt offen. Als Text gespeichert, keine Migration. */
    enum class Precision { EXACT, DAY, WEEK, VAGUE, NONE, WEEKEND }

    data class Event(
        val id: String,
        val characterId: String,
        val conversationId: String?,
        val type: Type,
        val summary: String,
        val terms: List<String>,
        val occursAt: Long?,
        val precision: Precision,
        val recordedAt: Long,
        val participants: String,
        val sourceMessageId: String,
        val origin: Origin,
        val confidence: Double,
        val status: Status,
        val linkedEventId: String? = null,
        val lastMentionedAt: Long? = null,
        val mentionCount: Int = 0,
    ) {
        val isOpen: Boolean get() = status == Status.OPEN
    }

    private val columns = "event_id, character_id, conversation_id, event_type, summary, terms, occurs_at, occurs_precision, recorded_at, " +
        "participants, source_message_id, origin, confidence, status, linked_event_id, last_mentioned_at, mention_count"

    private fun read(r: SqlDb.Row) = Event(
        r.string(0)!!, r.string(1)!!, r.string(2), Type.valueOf(r.string(3)!!), r.string(4)!!, r.string(5).orEmpty().split(' ').filter { it.isNotBlank() },
        r.long(6), Precision.valueOf(r.string(7)!!), r.long(8)!!, r.string(9).orEmpty(), r.string(10)!!, Origin.valueOf(r.string(11)!!),
        r.double(12) ?: 0.0, Status.valueOf(r.string(13)!!), r.string(14), r.long(15), (r.long(16) ?: 0).toInt(),
    )

    /** Legt an. Gibt es dieselbe ID schon (gleiche Nachricht, gleicher Typ), passiert nichts. Rückgabe: neu angelegt. */
    fun insert(e: Event): Boolean {
        val before = db.longValue("SELECT count(*) FROM chat_events WHERE event_id = ?", e.id)
        if (before > 0) return false
        db.execute(
            "INSERT INTO chat_events($columns, updated_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
            e.id, e.characterId, e.conversationId, e.type.name, e.summary.take(200), e.terms.joinToString(" "), e.occursAt, e.precision.name, e.recordedAt,
            e.participants.take(120), e.sourceMessageId, e.origin.name, e.confidence, e.status.name, e.linkedEventId, e.lastMentionedAt,
            e.mentionCount.toLong(), clock(),
        )
        return true
    }

    fun get(id: String): Event? = db.query("SELECT $columns FROM chat_events WHERE event_id = ?", id) { read(it) }.firstOrNull()

    /** Offene Punkte einer Figur, nächste Fälligkeit zuerst, ohne Datum zuletzt. Fiktion nur, wenn ausdrücklich gewünscht. */
    fun open(characterId: CharacterId, includeFiction: Boolean = false): List<Event> = db.query(
        "SELECT $columns FROM chat_events WHERE character_id = ? AND status = 'OPEN' " +
            (if (includeFiction) "" else "AND origin <> 'FICTION' ") +
            "ORDER BY occurs_at IS NULL, occurs_at, recorded_at",
        characterId.value,
    ) { read(it) }

    /** Alle Punkte einer Figur für die Anzeige (neueste zuerst), ohne verworfene. */
    fun list(characterId: CharacterId, limit: Int = 100): List<Event> = db.query(
        "SELECT $columns FROM chat_events WHERE character_id = ? AND status <> 'DISCARDED' ORDER BY recorded_at DESC LIMIT ?",
        characterId.value, limit.toLong(),
    ) { read(it) }

    fun setStatus(id: String, status: Status, linkedEventId: String? = null) = db.execute(
        "UPDATE chat_events SET status = ?, linked_event_id = coalesce(?, linked_event_id), updated_at = ? WHERE event_id = ?",
        status.name, linkedEventId, clock(), id,
    )

    /** Figur hat den Punkt angesprochen (Bremse gegen wiederholtes Nachfragen). */
    fun markMentioned(id: String, at: Long = clock()) = db.execute(
        "UPDATE chat_events SET last_mentioned_at = ?, mention_count = mention_count + 1, updated_at = ? WHERE event_id = ?", at, at, id,
    )

    /** Löschen auf Wunsch (Liste „Offene Punkte“). */
    fun delete(id: String) = db.transaction {
        db.execute("DELETE FROM chat_events WHERE event_id = ?", id)
        db.execute("INSERT INTO deletion_log(object_type, object_count, at) VALUES ('chat_event', 1, ?)", clock())
    }

    /** Offene Punkte, die zweimal ohne Reaktion angesprochen wurden oder lange vorbei sind, still verwerfen. */
    fun expire(characterId: CharacterId, now: Long = clock()) {
        val day = 86_400_000L
        db.execute(
            "UPDATE chat_events SET status = 'DISCARDED', updated_at = ? WHERE character_id = ? AND status = 'OPEN' AND (" +
                "(mention_count >= 2 AND last_mentioned_at < ?) OR (occurs_at IS NOT NULL AND occurs_at < ?) OR (occurs_at IS NULL AND recorded_at < ?) OR " +
                // Natural Chat N4: kurzfristige Ankündigungen der Figur („bin gleich da“) verfallen nach 12 Stunden.
                "(participants = '$ERRAND' AND recorded_at < ?))",
            now, characterId.value, now - 14 * day, now - 21 * day, now - 60 * day, now - ERRAND_HOURS * 3_600_000L,
        )
    }
}
