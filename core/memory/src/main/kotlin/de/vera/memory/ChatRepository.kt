package de.vera.memory

import de.vera.core.model.CharacterId
import java.util.UUID

/**
 * Charaktere, Gespräche und Nachrichten (Wunsch Patrick 2026-12-08: mehrere Charaktere mit je eigenem
 * Bild, Profil, Verlauf und Gedächtnis). Löschen eines Charakters löscht per CASCADE alles, was zu ihm gehört.
 */
class ChatRepository(private val db: SqlDb, private val clock: () -> Long = System::currentTimeMillis) {

    fun characters(): List<CharacterRecord> =
        db.query(
            "SELECT character_id, name, description, user_address, avatar_file, age, sort_order, appearance, origin, job, hobbies, backstory " +
                "FROM characters ORDER BY sort_order, created_at",
        ) {
            CharacterRecord(
                CharacterId(it.string(0)!!), it.string(1)!!, it.string(2)!!, it.string(3), it.string(4), it.long(5)?.toInt(), it.long(6)!!.toInt(),
                CharacterProfile(it.string(7).orEmpty(), it.string(8).orEmpty(), it.string(9).orEmpty(), it.string(10).orEmpty(), it.string(11).orEmpty()),
            )
        }

    fun character(id: CharacterId): CharacterRecord? = characters().firstOrNull { it.id == id }

    /** Legt an oder aktualisiert. Alter unter 18 lehnt schon die Datenbank ab (CHECK). */
    fun upsertCharacter(c: CharacterRecord) {
        require(c.name.isNotBlank()) { "Name darf nicht leer sein" }
        require(c.age == null || c.age >= 18) { "Charaktere sind immer erwachsen (mindestens 18)" }
        val now = clock()
        db.execute(
            """INSERT INTO characters(character_id, name, description, user_address, avatar_file, age, sort_order, created_at, updated_at,
                 appearance, origin, job, hobbies, backstory)
               VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)
               ON CONFLICT(character_id) DO UPDATE SET name = excluded.name, description = excluded.description,
                 user_address = excluded.user_address, avatar_file = excluded.avatar_file, age = excluded.age,
                 sort_order = excluded.sort_order, updated_at = excluded.updated_at,
                 appearance = excluded.appearance, origin = excluded.origin, job = excluded.job,
                 hobbies = excluded.hobbies, backstory = excluded.backstory""",
            c.id.value, c.name.trim(), c.description.trim(), c.userAddress?.trim()?.ifBlank { null }, c.avatarFile, c.age?.toLong(), c.sortOrder.toLong(), now, now,
            c.profile.appearance.trim().ifBlank { null }, c.profile.origin.trim().ifBlank { null }, c.profile.job.trim().ifBlank { null },
            c.profile.hobbies.trim().ifBlank { null }, c.profile.backstory.trim().ifBlank { null },
        )
    }

    /** Löscht den Charakter mit Verlauf und Gedächtnis (auch intimen Erinnerungen). */
    fun deleteCharacter(id: CharacterId) = db.transaction {
        val msgs = db.longValue("SELECT count(*) FROM messages m JOIN conversations c ON c.conversation_id = m.conversation_id WHERE c.character_id = ?", id.value)
        val mem = db.longValue("SELECT count(*) FROM memory_items WHERE character_id = ?", id.value) +
            db.longValue("SELECT count(*) FROM memory_items_intimate WHERE character_id = ?", id.value)
        db.execute("DELETE FROM memory_relations WHERE from_id IN (SELECT memory_id FROM memory_items WHERE character_id = ?) OR to_id IN (SELECT memory_id FROM memory_items WHERE character_id = ?)", id.value, id.value)
        db.execute("DELETE FROM characters WHERE character_id = ?", id.value)
        val now = clock()
        db.execute("INSERT INTO deletion_log(object_type, object_count, at) VALUES ('character', 1, ?)", now)
        if (msgs > 0) db.execute("INSERT INTO deletion_log(object_type, object_count, at) VALUES ('message', ?, ?)", msgs, now)
        if (mem > 0) db.execute("INSERT INTO deletion_log(object_type, object_count, at) VALUES ('memory_item', ?, ?)", mem, now)
    }

    /** Aktuelles Gespräch des Charakters (das zuletzt benutzte), sonst ein neues. */
    fun currentConversation(characterId: CharacterId, defaultKind: String = "COMPANION"): ConversationRecord =
        db.query(
            "SELECT conversation_id, character_id, kind, scene, window_start, updated_at FROM conversations WHERE character_id = ? ORDER BY updated_at DESC LIMIT 1",
            characterId.value,
        ) { ConversationRecord(it.string(0)!!, CharacterId(it.string(1)!!), it.string(2)!!, it.string(3)!!, it.long(4)!!.toInt(), it.long(5)!!) }
            .firstOrNull() ?: newConversation(characterId, defaultKind)

    fun newConversation(characterId: CharacterId, kind: String, scene: String = ""): ConversationRecord {
        val id = UUID.randomUUID().toString()
        val now = clock()
        db.execute(
            "INSERT INTO conversations(conversation_id, character_id, kind, scene, window_start, created_at, updated_at) VALUES (?,?,?,?,0,?,?)",
            id, characterId.value, kind, scene, now, now,
        )
        return ConversationRecord(id, characterId, kind, scene, 0, now)
    }

    fun updateConversation(conversationId: String, kind: String, scene: String, windowStart: Int) {
        db.execute(
            "UPDATE conversations SET kind = ?, scene = ?, window_start = ?, updated_at = ? WHERE conversation_id = ?",
            kind, scene, windowStart.toLong(), clock(), conversationId,
        )
    }

    fun messages(conversationId: String): List<StoredMessage> =
        db.query("SELECT message_id, role, text, created_at, intimacy, adult_scene_id FROM messages WHERE conversation_id = ? ORDER BY id", conversationId) {
            StoredMessage(it.string(0)!!, it.string(1)!!, it.string(2)!!, it.long(3)!!, it.string(4)!!, it.string(5))
        }

    fun appendMessage(
        conversationId: String,
        role: String,
        text: String,
        messageId: String = UUID.randomUUID().toString(),
        intimacy: String = "NORMAL",
        /** Szenenrahmen des Erwachsenenbereichs (v9), damit Szenen einzeln gelöscht und gefiltert werden können. */
        adultSceneId: String? = null,
    ): String {
        val now = clock()
        db.execute(
            "INSERT INTO messages(message_id, conversation_id, role, text, created_at, intimacy, adult_scene_id) VALUES (?,?,?,?,?,?,?)",
            messageId, conversationId, role, text, now, intimacy, adultSceneId,
        )
        db.execute("UPDATE conversations SET updated_at = ? WHERE conversation_id = ?", now, conversationId)
        return messageId
    }

    /** Ersetzt den Text (z. B. nach Kürzung einer Schleife). */
    fun updateMessageText(messageId: String, text: String) = db.execute("UPDATE messages SET text = ? WHERE message_id = ?", text, messageId)

    fun deleteMessage(messageId: String) = db.transaction {
        db.execute("DELETE FROM messages WHERE message_id = ?", messageId)
        db.execute("INSERT INTO deletion_log(object_type, object_count, at) VALUES ('message', 1, ?)", clock())
    }

    /** Leert den Verlauf eines Gesprächs. Das Gedächtnis bleibt (eigener Löschweg). */
    fun clearConversation(conversationId: String) = db.transaction {
        val n = db.longValue("SELECT count(*) FROM messages WHERE conversation_id = ?", conversationId)
        db.execute("DELETE FROM messages WHERE conversation_id = ?", conversationId)
        db.execute("UPDATE conversations SET window_start = 0, updated_at = ? WHERE conversation_id = ?", clock(), conversationId)
        if (n > 0) db.execute("INSERT INTO deletion_log(object_type, object_count, at) VALUES ('message', ?, ?)", n, clock())
    }

    fun deletionLog(): List<Triple<String, Long, Long>> =
        db.query("SELECT object_type, object_count, at FROM deletion_log ORDER BY id") { Triple(it.string(0)!!, it.long(1)!!, it.long(2)!!) }
}
