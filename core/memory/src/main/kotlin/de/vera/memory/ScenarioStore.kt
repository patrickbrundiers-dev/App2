package de.vera.memory

import de.vera.core.model.CharacterId
import de.vera.scenario.Scenario
import de.vera.scenario.ScenarioGuards
import de.vera.scenario.ScenarioPhase
import de.vera.scenario.ScenarioSnapshot
import de.vera.scenario.ScenarioStatus
import de.vera.scenario.ScenarioType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.util.UUID

/**
 * Szenarien (Schema v12, Konzept §2, §4, §8). Je Szenario ein eigenes Gespräch (`kind = ROLEPLAY`), damit Fiktion und
 * Alltag nie im selben Verlauf landen. Ereignisse sind `memory_items` mit `STORY_EVENT`/`SHARED_FICTION`/`ROLEPLAY` und
 * einer `PART_OF_SCENE`-Relation auf das Szenario; sie werden nie `USER_REAL`.
 *
 * Statuswechsel prüft [de.vera.scenario.ScenarioTransitions]; dieser Store schreibt nur und hält die DB-Regeln
 * (ein laufendes Szenario je Figur, Längen) zusätzlich selbst ein.
 */
class ScenarioStore(
    private val db: SqlDb,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val chat = ChatRepository(db, clock)
    private val memory = MemoryRepository(db, clock)

    data class Event(val memoryId: String, val content: String, val confirmed: Boolean, val createdAt: Long)

    // ------------------------------------------------------------------ Anlegen und Lesen

    /** Neues laufendes Szenario mit eigenem Gespräch. Wirft, wenn die Figur schon eines laufen hat. */
    fun create(characterId: CharacterId, type: ScenarioType, title: String, setting: String = "", tone: String = ""): Scenario = db.transaction {
        require(title.isNotBlank() && title.length <= Scenario.MAX_TITLE) { "Titel 1 bis ${Scenario.MAX_TITLE} Zeichen" }
        require(setting.length <= Scenario.MAX_SETTING && tone.length <= Scenario.MAX_TONE) { "Ausgangslage oder Ton zu lang" }
        check(active(characterId) == null) { "Es läuft schon ein Szenario dieser Figur" }
        val now = clock()
        val conv = chat.newConversation(characterId, "ROLEPLAY", setting.ifBlank { type.defaultSetting })
        val id = "scn-" + UUID.randomUUID()
        db.execute(
            """INSERT INTO scenarios(scenario_id, character_id, conversation_id, scenario_type, status, title, setting, tone, phase,
                 created_at, updated_at, started_at) VALUES (?,?,?,?,'ACTIVE',?,?,?,?,?,?,?)""",
            id, characterId.value, conv.conversationId, type.name, title.trim(), setting.trim(), tone.trim(), type.phases.first().name, now, now, now,
        )
        get(id)!!
    }

    fun get(id: String): Scenario? = select("WHERE scenario_id = ?", id).firstOrNull()

    fun byConversation(conversationId: String): Scenario? = select("WHERE conversation_id = ?", conversationId).firstOrNull()

    /** Alle Szenarien einer Figur, laufende zuerst, dann nach letzter Änderung. */
    fun list(characterId: CharacterId): List<Scenario> =
        select("WHERE character_id = ? ORDER BY CASE status WHEN 'ACTIVE' THEN 0 WHEN 'PAUSED' THEN 1 WHEN 'ENDED' THEN 2 ELSE 3 END, updated_at DESC", characterId.value)

    fun active(characterId: CharacterId): Scenario? = select("WHERE character_id = ? AND status = 'ACTIVE'", characterId.value).firstOrNull()

    // ------------------------------------------------------------------ Status

    /** Setzt den Status (vorher mit ScenarioTransitions geprüft). Beginn und Ende werden mitgeschrieben. */
    fun setStatus(id: String, status: ScenarioStatus): Scenario = db.transaction {
        val s = checkNotNull(get(id)) { "Szenario fehlt" }
        if (status == ScenarioStatus.ACTIVE && s.status != ScenarioStatus.ACTIVE) check(active(CharacterId(s.characterId)) == null) { "Es läuft schon ein Szenario dieser Figur" }
        val now = clock()
        val ended = when (status) {
            ScenarioStatus.ENDED -> now
            ScenarioStatus.ARCHIVED -> s.endedAt ?: now
            else -> null
        }
        db.execute(
            "UPDATE scenarios SET status = ?, updated_at = ?, started_at = coalesce(started_at, ?), ended_at = ? WHERE scenario_id = ?",
            status.name, now, if (status == ScenarioStatus.ACTIVE) now else null, ended, id,
        )
        get(id)!!
    }

    /**
     * App-Start oder wiederhergestellte Sicherung (Konzept E3): Laufende Szenarien werden pausiert, damit nichts ungefragt
     * weiterläuft. Gibt die Anzahl zurück.
     */
    fun pauseAllActive(): Int = db.transaction {
        val n = db.longValue("SELECT count(*) FROM scenarios WHERE status = 'ACTIVE'")
        if (n > 0) db.execute("UPDATE scenarios SET status = 'PAUSED', updated_at = ? WHERE status = 'ACTIVE'", clock())
        n.toInt()
    }

    // ------------------------------------------------------------------ Fortsetzungszustand

    /**
     * Eingabe für Stand und Rückblick (Paket 5): nur Nachrichten ohne Nähe-Stufe und ohne Nähe-Szene, also nie Inhalte
     * aus einer 18+-Szene, die im Treffen lief. Leere Texte fallen weg.
     */
    fun snapshotMessages(id: String): List<StoredMessage> {
        val s = get(id) ?: return emptyList()
        return chat.messages(s.conversationId).filter { it.intimacy == "NORMAL" && it.adultSceneId == null && it.text.isNotBlank() }
    }

    /** Neuer Stand aus dem [de.vera.scenario.SnapshotParser]. Wird verworfen, wenn ein Guard anschlägt. */
    fun saveSnapshot(id: String, snapshot: ScenarioSnapshot, lastMessageId: String?): Boolean = db.transaction {
        val s = get(id) ?: return@transaction false
        val texts = listOf(snapshot.location, snapshot.situation) + snapshot.openPoints
        if (ScenarioGuards.blocksNearness(texts)) return@transaction false
        db.execute(
            "UPDATE scenarios SET location = ?, situation = ?, phase = ?, open_points = ?, last_message_id = coalesce(?, last_message_id), updated_at = ? WHERE scenario_id = ?",
            snapshot.location.take(ScenarioSnapshot.MAX_LOCATION), snapshot.situation.take(ScenarioSnapshot.MAX_SITUATION),
            (snapshot.phase ?: s.phase).name, openJson(snapshot.openPoints), lastMessageId, clock(), id,
        )
        true
    }

    /** Fortsetzungspunkt ohne neuen Stand (nach jeder gespeicherten Antwort). */
    fun touch(id: String, lastMessageId: String) =
        db.execute("UPDATE scenarios SET last_message_id = ?, updated_at = ? WHERE scenario_id = ?", lastMessageId, clock(), id)

    /** Rückblick (beim Beenden, Konzept E2): kurz, versioniert. */
    fun setSummary(id: String, summary: String, untilMessageId: String?): Boolean = db.transaction {
        val t = summary.trim().take(Scenario.MAX_SUMMARY)
        if (!ScenarioGuards.acceptable(t)) return@transaction false
        db.execute(
            "UPDATE scenarios SET summary = ?, summary_version = summary_version + 1, summary_until_message = ?, updated_at = ? WHERE scenario_id = ?",
            t, untilMessageId, clock(), id,
        )
        true
    }

    /** Korrektur durch den Nutzer (Titel, Ausgangslage, Ton, Ort, Situation, offene Punkte). */
    fun updateDetails(id: String, title: String, setting: String, tone: String, snapshot: ScenarioSnapshot) = db.transaction {
        require(title.isNotBlank() && title.length <= Scenario.MAX_TITLE)
        require(setting.length <= Scenario.MAX_SETTING && tone.length <= Scenario.MAX_TONE)
        require(snapshot.location.length <= ScenarioSnapshot.MAX_LOCATION && snapshot.situation.length <= ScenarioSnapshot.MAX_SITUATION)
        val s = checkNotNull(get(id))
        db.execute(
            "UPDATE scenarios SET title = ?, setting = ?, tone = ?, location = ?, situation = ?, phase = ?, open_points = ?, updated_at = ? WHERE scenario_id = ?",
            title.trim(), setting.trim(), tone.trim(), snapshot.location.trim(), snapshot.situation.trim(), (snapshot.phase ?: s.phase).name,
            openJson(snapshot.openPoints), clock(), id,
        )
    }

    // ------------------------------------------------------------------ Ereignisse (memory_items, immer Fiktion)

    /**
     * Ereignis innerhalb der Fiktion. [confirmed] = vom Nutzer eingetragen oder bestätigt; sonst ein Vorschlag des Modells
     * (UNCONFIRMED). Gespeichert als SHARED_FICTION, nie als Nutzerfakt.
     */
    fun addEvent(id: String, content: String, confirmed: Boolean, sourceMessageId: String? = null): String? = db.transaction {
        val s = get(id) ?: return@transaction null
        val text = content.trim()
        if (text.isBlank() || text.length > 200 || !ScenarioGuards.acceptable(text)) return@transaction null
        val r = memory.propose(
            MemoryCandidate(
                characterId = CharacterId(s.characterId), type = MemoryType.STORY_EVENT, scope = MemoryScope.SHARED_FICTION,
                content = text, key = "$SCENARIO_KEY_PREFIX${s.id}.${UUID.randomUUID()}",
                sourceType = SourceType.ROLEPLAY, origin = MemoryOrigin.ROLEPLAY_ESTABLISHED,
                confirmation = if (confirmed) Confirmation.CONFIRMED else Confirmation.UNCONFIRMED,
                sourceConversationId = s.conversationId, sourceMessageId = sourceMessageId,
            ),
        )
        val memId = (r as? ProposalResult.Inserted)?.memoryId ?: return@transaction null
        db.execute(
            "INSERT INTO memory_relations(relation_id, from_type, from_id, to_type, to_id, relation_type, created_at) VALUES (?,?,?,?,?,?,?)",
            UUID.randomUUID().toString(), "memory", memId, "scenario", s.id, "PART_OF_SCENE", clock(),
        )
        memId
    }

    fun events(id: String): List<Event> = db.query(
        """SELECT m.memory_id, m.content, m.confirmation_status, m.created_at FROM memory_items m
           JOIN memory_relations r ON r.from_id = m.memory_id AND r.relation_type = 'PART_OF_SCENE' AND r.to_type = 'scenario'
           WHERE r.to_id = ? AND m.status = 'ACTIVE' ORDER BY m.created_at, m.id""",
        id,
    ) { Event(it.string(0)!!, it.string(1)!!, it.string(2) == "CONFIRMED", it.long(3)!!) }

    fun confirmEvent(memoryId: String) =
        db.execute("UPDATE memory_items SET confirmation_status = 'CONFIRMED', updated_at = ? WHERE memory_id = ? AND scope = 'SHARED_FICTION'", clock(), memoryId)

    fun updateEvent(memoryId: String, content: String): Boolean {
        val t = content.trim()
        if (t.isBlank() || t.length > 200 || !ScenarioGuards.acceptable(t)) return false
        db.execute(
            "UPDATE memory_items SET content = ?, search_text = ?, confirmation_status = 'CONFIRMED', updated_at = ? WHERE memory_id = ? AND scope = 'SHARED_FICTION'",
            t, TextNormalizer.searchText(t), clock(), memoryId,
        )
        return true
    }

    /** Drei Figuren Paket 3: Ereignis an eine verbundene Figur weitergeben (siehe [KnowledgeStore.share]). */
    fun shareEvent(memoryId: String, to: CharacterId, witnessed: Boolean): String? = KnowledgeStore(db, clock).share(memoryId, to, witnessed)

    /** Figuren, die dieses Ereignis kennen. */
    fun eventKnownBy(memoryId: String): List<CharacterId> = KnowledgeStore(db, clock).knownBy(memoryId)

    /** Löscht ein Ereignis und alle Kopien, die andere Figuren davon haben (Drei Figuren Paket 3). */
    fun deleteEvent(memoryId: String) = db.transaction {
        KnowledgeStore(db, clock).deleteCopies(memoryId)
        memory.delete(memoryId)
    }

    // ------------------------------------------------------------------ Löschen

    /**
     * Löscht ein Szenario ohne Reste (Konzept §8): Ereignisse und Relationen, 18+-Szenen des Gesprächs (mit ihren
     * Erinnerungen), Tagebucheinträge des Gesprächs, Beziehungsereignisse mit dieser Szenen-ID (danach neu berechnet),
     * Nachrichten, Gespräch und Szenario. Protokolliert nur Anzahlen.
     */
    fun delete(id: String): Boolean = db.transaction {
        val s = get(id) ?: return@transaction false
        val character = CharacterId(s.characterId)
        val eventIds = events(id).map { it.memoryId } +
            db.query("SELECT from_id FROM memory_relations WHERE to_id = ? AND relation_type = 'PART_OF_SCENE'", id) { it.string(0)!! }
        val knowledge = KnowledgeStore(db, clock)
        eventIds.distinct().forEach { knowledge.deleteCopies(it); memory.delete(it) }
        db.execute("DELETE FROM memory_relations WHERE to_id = ? OR from_id = ?", id, id)
        val adult = AdultStore(db, clock)
        db.query("SELECT scene_id FROM adult_scenes WHERE conversation_id = ?", s.conversationId) { it.string(0)!! }.forEach { adult.deleteScene(it) }
        db.execute("DELETE FROM diary_entries WHERE conversation_id = ?", s.conversationId)
        val relEvents = db.longValue("SELECT count(*) FROM relationship_events WHERE scene_id = ? AND validation_status <> 'DELETED'", id)
        if (relEvents > 0) {
            db.execute("UPDATE relationship_events SET validation_status = 'DELETED' WHERE scene_id = ?", id)
            RelationshipStore(db, clock).rebuild(character)
        }
        val msgs = db.longValue("SELECT count(*) FROM messages WHERE conversation_id = ?", s.conversationId)
        db.execute("UPDATE style_feedback SET excerpt = NULL WHERE message_id IN (SELECT message_id FROM messages WHERE conversation_id = ?)", s.conversationId)
        db.execute("DELETE FROM messages WHERE conversation_id = ?", s.conversationId)
        db.execute("DELETE FROM scenarios WHERE scenario_id = ?", id)
        db.execute("DELETE FROM conversations WHERE conversation_id = ?", s.conversationId)
        db.execute("INSERT INTO deletion_log(object_type, object_count, at) VALUES ('scenario', ?, ?)", 1 + msgs + eventIds.size, clock())
        true
    }

    // ------------------------------------------------------------------ intern

    private fun select(where: String, vararg args: Any?): List<Scenario> = db.query(
        """SELECT scenario_id, character_id, conversation_id, scenario_type, status, title, setting, tone, phase, location, situation,
                  open_points, summary, summary_version, summary_until_message, last_message_id, created_at, updated_at, started_at, ended_at
           FROM scenarios $where""",
        *args,
    ) { r ->
        val type = ScenarioType.entries.firstOrNull { it.name == r.string(3) } ?: ScenarioType.FREE
        val phase = ScenarioPhase.entries.firstOrNull { it.name == r.string(8) } ?: type.phases.first()
        Scenario(
            id = r.string(0)!!, characterId = r.string(1)!!, conversationId = r.string(2)!!, type = type,
            // Unbekannter Status (z. B. aus einer fremden Sicherung) gilt als pausiert, nie als laufend.
            status = ScenarioStatus.entries.firstOrNull { it.name == r.string(4) } ?: ScenarioStatus.PAUSED,
            title = r.string(5)!!, setting = r.string(6).orEmpty(), tone = r.string(7).orEmpty(), phase = phase,
            snapshot = ScenarioSnapshot(r.string(9).orEmpty(), r.string(10).orEmpty(), phase, open(r.string(11))),
            summary = r.string(12).orEmpty(), summaryVersion = (r.long(13) ?: 0L).toInt(), summaryUntilMessage = r.string(14),
            lastMessageId = r.string(15), createdAt = r.long(16)!!, updatedAt = r.long(17)!!, startedAt = r.long(18), endedAt = r.long(19),
        )
    }

    private fun openJson(points: List<String>): String =
        JsonArray(points.map { it.trim() }.filter { it.isNotBlank() }.take(ScenarioSnapshot.MAX_OPEN_POINTS).map { JsonPrimitive(it.take(ScenarioSnapshot.MAX_OPEN_POINT)) }).toString()

    private fun open(s: String?): List<String> = runCatching {
        Json.parseToJsonElement(s ?: "[]").jsonArray.map { it.jsonPrimitive.content }
    }.getOrDefault(emptyList())
}
