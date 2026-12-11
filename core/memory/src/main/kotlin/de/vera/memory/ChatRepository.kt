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
        // Beziehungsnetz (v10): Kanten haben keinen Fremdschlüssel, weil ein Knoten auch die Nutzerfigur sein kann.
        db.execute("DELETE FROM relationship_events WHERE edge_id IN (SELECT edge_id FROM relationship_edges WHERE from_node = ? OR to_node = ?)", id.value, id.value)
        db.execute("DELETE FROM relationship_edges WHERE from_node = ? OR to_node = ?", id.value, id.value)
        db.execute("DELETE FROM characters WHERE character_id = ?", id.value)
        // Drei Figuren: Was andere Figuren aus Szenen dieser Figur wissen, verschwindet mit ihr (Kopien „wissen.<quelle>“).
        KnowledgeStore(db, clock).deleteOrphans()
        val now = clock()
        db.execute("INSERT INTO deletion_log(object_type, object_count, at) VALUES ('character', 1, ?)", now)
        if (msgs > 0) db.execute("INSERT INTO deletion_log(object_type, object_count, at) VALUES ('message', ?, ?)", msgs, now)
        if (mem > 0) db.execute("INSERT INTO deletion_log(object_type, object_count, at) VALUES ('memory_item', ?, ?)", mem, now)
    }

    /** Aktuelles Gespräch des Charakters (das zuletzt benutzte), sonst ein neues. */
    fun currentConversation(characterId: CharacterId, defaultKind: String = "COMPANION"): ConversationRecord =
        db.query(
            // Szenario 1.0: Gespräche von Treffen sind nie das Hauptgespräch (sie werden nur bewusst über das Szenario geöffnet).
            "SELECT conversation_id, character_id, kind, scene, window_start, updated_at FROM conversations WHERE character_id = ? " +
                "AND conversation_id NOT IN (SELECT conversation_id FROM scenarios) ORDER BY updated_at DESC LIMIT 1",
            characterId.value,
        ) { ConversationRecord(it.string(0)!!, CharacterId(it.string(1)!!), it.string(2)!!, it.string(3)!!, it.long(4)!!.toInt(), it.long(5)!!) }
            .firstOrNull() ?: newConversation(characterId, defaultKind)

    /** Ein bestimmtes Gespräch (Szenario 1.0 Paket 4: das Gespräch eines Treffens). */
    fun conversation(conversationId: String): ConversationRecord? =
        db.query(
            "SELECT conversation_id, character_id, kind, scene, window_start, updated_at FROM conversations WHERE conversation_id = ?",
            conversationId,
        ) { ConversationRecord(it.string(0)!!, CharacterId(it.string(1)!!), it.string(2)!!, it.string(3)!!, it.long(4)!!.toInt(), it.long(5)!!) }
            .firstOrNull()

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

    /**
     * Chat-Einstieg (Opening Message System 1.0): fügt Startszene und/oder erste Nachricht ein, aber nur, wenn das
     * Gespräch noch leer ist. In einer Transaktion, daher auch bei Neustart, Doppeltippen oder zwei Aufrufen nie doppelt.
     * [parts]: (Nachrichten-ID, Text) in Anzeigereihenfolge, IDs beginnen mit „opening-“. Rückgabe: eingefügt ja/nein.
     */
    fun insertOpening(conversationId: String, parts: List<Pair<String, String>>): Boolean {
        if (parts.isEmpty()) return false
        var inserted = false
        db.transaction {
            if (db.longValue("SELECT count(*) FROM messages WHERE conversation_id = ?", conversationId) == 0L) {
                parts.forEach { (id, text) -> appendMessage(conversationId, "ASSISTANT", text, id) }
                inserted = true
            }
        }
        return inserted
    }

    /**
     * Die vom Modell formulierte erste Nachricht nachreichen (nach der Startszene). Nur wenn noch keine erste Nachricht
     * und noch nichts vom Nutzer im Gespräch steht; sonst wäre sie zu spät und störte den Verlauf.
     */
    fun appendOpeningMessage(conversationId: String, messageId: String, text: String): Boolean {
        var inserted = false
        db.transaction {
            val blocked = db.longValue(
                "SELECT count(*) FROM messages WHERE conversation_id = ? AND (role = 'USER' OR message_id LIKE 'opening-msg-%')", conversationId,
            ) > 0
            if (!blocked) { appendMessage(conversationId, "ASSISTANT", text, messageId); inserted = true }
        }
        return inserted
    }

    /** Ersetzt den Text (z. B. nach Kürzung einer Schleife). */
    fun updateMessageText(messageId: String, text: String) = db.execute("UPDATE messages SET text = ? WHERE message_id = ?", text, messageId)

    fun deleteMessage(messageId: String) = db.transaction {
        // Conversation Integrity P1: Ein Stilbeispiel verfällt mit seiner Antwort (Bewertung bleibt, Text nicht).
        db.execute("UPDATE style_feedback SET excerpt = NULL WHERE message_id = ?", messageId)
        db.execute("DELETE FROM messages WHERE message_id = ?", messageId)
        db.execute("INSERT INTO deletion_log(object_type, object_count, at) VALUES ('message', 1, ?)", clock())
    }

    /** Leert den Verlauf eines Gesprächs. Das Gedächtnis bleibt (eigener Löschweg). */
    fun clearConversation(conversationId: String) = db.transaction {
        val n = db.longValue("SELECT count(*) FROM messages WHERE conversation_id = ?", conversationId)
        // Conversation Integrity P1: „Neues Gespräch“ nimmt auch die Stilbeispiele aus diesem Verlauf mit.
        db.execute("UPDATE style_feedback SET excerpt = NULL WHERE message_id IN (SELECT message_id FROM messages WHERE conversation_id = ?)", conversationId)
        db.execute("DELETE FROM messages WHERE conversation_id = ?", conversationId)
        db.execute("UPDATE conversations SET window_start = 0, updated_at = ? WHERE conversation_id = ?", clock(), conversationId)
        // v13: Gesprächszustand gehört zum Verlauf (offene Punkte bleiben wie das Gedächtnis).
        db.execute("DELETE FROM conversation_state WHERE conversation_id = ?", conversationId)
        if (n > 0) db.execute("INSERT INTO deletion_log(object_type, object_count, at) VALUES ('message', ?, ?)", n, clock())
    }

    /**
     * Navigation 2.0 (docs/NAVIGATION_2_PHASE_A_B.md §8): je Figur das aktuelle Gespräch mit letzter Nachricht und
     * Nachrichtenzahl, in einer Abfrage. Figuren ohne Gespräch fehlen; leere Gespräche kommen mit [ChatSummary.messageCount] 0.
     * Der automatische Einstieg (Nachrichten-ID mit Präfix „opening-“) zählt nicht: Ein Gespräch nur aus dem Einstieg gilt als neu.
     */
    fun chatSummaries(): List<ChatSummary> =
        db.query(
            """SELECT c.character_id, c.conversation_id,
                 (SELECT count(*) FROM messages x WHERE x.conversation_id = c.conversation_id AND x.message_id NOT LIKE 'opening-%'),
                 m.text, m.role, m.intimacy, m.created_at,
                 (SELECT min(y.created_at) FROM messages y JOIN conversations z ON z.conversation_id = y.conversation_id
                    WHERE z.character_id = c.character_id AND y.message_id NOT LIKE 'opening-%')
               FROM conversations c
               LEFT JOIN messages m ON m.id = (SELECT max(id) FROM messages WHERE conversation_id = c.conversation_id AND message_id NOT LIKE 'opening-%')
               WHERE c.conversation_id = (SELECT c2.conversation_id FROM conversations c2 WHERE c2.character_id = c.character_id
                   AND c2.conversation_id NOT IN (SELECT conversation_id FROM scenarios) ORDER BY c2.updated_at DESC LIMIT 1)
               ORDER BY coalesce(m.created_at, 0) DESC""",
        ) {
            ChatSummary(
                characterId = CharacterId(it.string(0)!!),
                conversationId = it.string(1)!!,
                messageCount = it.long(2)!!.toInt(),
                lastText = it.string(3),
                lastFromUser = it.string(4) == "USER",
                lastIntimate = it.string(5).let { m -> m != null && m != "NORMAL" },
                lastAt = it.long(6),
                firstAt = it.long(7),
            )
        }

    /**
     * Begleiterin 2.0 (ADR-050, B3): früheste gespeicherte Nachricht dieser Figur über alle Gespräche, ohne Chat-Einstieg.
     * Nach „Neues Gespräch“ fehlen alte Nachrichten; deshalb nimmt der Aufrufer zusätzlich den Beginn der Beziehung.
     */
    fun firstMessageAt(characterId: CharacterId): Long? =
        db.query(
            """SELECT min(y.created_at) FROM messages y JOIN conversations z ON z.conversation_id = y.conversation_id
               WHERE z.character_id = ? AND y.message_id NOT LIKE 'opening-%'""",
            characterId.value,
        ) { it.long(0) }.firstOrNull()

    /** Anlegezeit je Figur (für „Neu hinzugefügt“). */
    fun characterCreatedAt(): Map<CharacterId, Long> =
        db.query("SELECT character_id, created_at FROM characters") { CharacterId(it.string(0)!!) to it.long(1)!! }.toMap()

    fun deletionLog(): List<Triple<String, Long, Long>> =
        db.query("SELECT object_type, object_count, at FROM deletion_log ORDER BY id") { Triple(it.string(0)!!, it.long(1)!!, it.long(2)!!) }
}
