package de.vera.memory

import de.vera.core.model.CharacterId
import java.security.MessageDigest
import java.util.UUID
import kotlin.math.exp

/**
 * Gedächtnis Stufe 1 (ADR-026): SQLite + FTS5 + Metadaten, keine Embeddings.
 *
 * Harte Regeln, die hier und nicht im Prompt gelten:
 * - Erinnerungen gehören immer genau einem Charakter; keine Abfrage liest über Charaktere hinweg.
 * - Ersetzte (SUPERSEDED) Erinnerungen werden nie als Tatsache abgerufen (§7).
 * - Intime fiktionale Erinnerungen liegen in einer eigenen Tabelle mit eigenem Index (E3). Normale
 *   Abfragen können sie technisch nicht treffen. Schreiben nur mit ausdrücklicher Speicherfreigabe.
 * - Löschen ist echt (E2): Zeile, Suchindex, Relationen; das Protokoll enthält keine Inhalte.
 */
class MemoryRepository(
    private val db: SqlDb,
    private val clock: () -> Long = System::currentTimeMillis,
    private val weights: RankingWeights = RankingWeights(),
) {
    /** Gewichte des Rankings (Detailplan §6), am Testset kalibrierbar. */
    data class RankingWeights(
        val text: Double = 0.45,
        val importance: Double = 0.2,
        val recency: Double = 0.15,
        val confirmation: Double = 0.2,
        /** Halbwertszeit der Aktualität in Tagen. */
        val recencyHalfLifeDays: Double = 30.0,
    )

    data class RetrievalQuery(
        val characterId: CharacterId,
        val text: String,
        /** Rollenspiel darf gemeinsame Fiktion sehen, Alltag/Begleitung nicht (Detailplan §6). */
        val includeFiction: Boolean = false,
        val limit: Int = 8,
        /** Erinnerungen mit hoher Wichtigkeit (Name, Anrede) kommen immer mit, auch ohne Suchtreffer. */
        val alwaysIncludeImportance: Double = 0.85,
    )

    data class Retrieved(val item: MemoryItem, val score: Double, val textMatch: Boolean)

    // ---------------------------------------------------------------- Schreiben

    fun propose(c: MemoryCandidate): ProposalResult {
        validate(c)?.let { return ProposalResult.Rejected(it) }
        val table = tableOf(c.scope)
        val key = c.key.trim().lowercase()
        return db.transaction {
            val existing = activeByKey(table, c.characterId, key)
            val now = clock()
            when {
                existing == null -> ProposalResult.Inserted(insert(table, c, key, now))
                TextNormalizer.key(existing.content) == TextNormalizer.key(c.content) -> {
                    val strongerConfirmation = if (c.confirmation == Confirmation.CONFIRMED) Confirmation.CONFIRMED else existing.confirmation
                    db.execute(
                        "UPDATE $table SET updated_at = ?, confirmation_status = ?, confidence = max(confidence, ?), importance = max(importance, ?) WHERE memory_id = ?",
                        now, strongerConfirmation.name, c.confidence, c.importance, existing.memoryId,
                    )
                    ProposalResult.Duplicate(existing.memoryId)
                }
                // Eine Vermutung ersetzt nie eine Aussage des Gegenübers.
                c.sourceType == SourceType.MODEL_INFERENCE && existing.sourceType != SourceType.MODEL_INFERENCE ->
                    ProposalResult.Rejected("Vermutung widerspricht einer Aussage des Gegenübers")
                else -> {
                    val newId = insert(table, c, key, now)
                    supersede(table, existing.memoryId, newId, c.sourceMessageId, reason = if (c.sourceType == SourceType.USER_CORRECTION) "Korrektur" else "neuere Aussage", oldContent = existing.content)
                    ProposalResult.Superseded(existing.memoryId, newId)
                }
            }
        }
    }

    /**
     * Korrektur durch das Gegenüber (§7): Die neue Fassung ist bestätigt, die alte wird nie mehr als
     * Tatsache verwendet. [oldMemoryId] darf fehlen, wenn die falsche Angabe nie gespeichert war.
     */
    fun correct(oldMemoryId: String?, replacement: MemoryCandidate, wrongContent: String? = null): String = db.transaction {
        val c = replacement.copy(sourceType = SourceType.USER_CORRECTION, confirmation = Confirmation.CONFIRMED, origin = MemoryOrigin.USER_STATED)
        validate(c)?.let { throw IllegalArgumentException(it) }
        val table = tableOf(c.scope)
        val key = c.key.trim().lowercase()
        val old = oldMemoryId?.let { byId(it) } ?: activeByKey(table, c.characterId, key)
        val newId = insert(table, c, key, clock())
        if (old != null) supersede(table, old.memoryId, newId, c.sourceMessageId, "Korrektur", old.content)
        else db.execute(
            "INSERT INTO memory_corrections(correction_id, old_memory_id, new_memory_id, old_content_hash, source_message_id, reason, created_at) VALUES (?,?,?,?,?,?,?)",
            UUID.randomUUID().toString(), null, newId, wrongContent?.let(::hash), c.sourceMessageId, "Korrektur", clock(),
        )
        newId
    }

    fun confirm(memoryId: String) = updateBoth("UPDATE %s SET confirmation_status = 'CONFIRMED', confidence = max(confidence, 0.9), updated_at = ? WHERE memory_id = ?", clock(), memoryId)

    /** „Stimmt nicht“: Erinnerung gilt als umstritten und wird nicht mehr abgerufen, bis sie bestätigt oder gelöscht wird. */
    fun markDisputed(memoryId: String) = updateBoth("UPDATE %s SET confirmation_status = 'DISPUTED', updated_at = ? WHERE memory_id = ?", clock(), memoryId)

    fun setImportant(memoryId: String, important: Boolean) =
        updateBoth("UPDATE %s SET importance = ?, updated_at = ? WHERE memory_id = ?", if (important) 0.9 else 0.5, clock(), memoryId)

    fun archive(memoryId: String) = updateBoth("UPDATE %s SET status = 'ARCHIVED', updated_at = ? WHERE memory_id = ?", clock(), memoryId)

    /** Echtes Löschen (E2). Gibt true zurück, wenn etwas gelöscht wurde. */
    fun delete(memoryId: String): Boolean = db.transaction {
        val item = byId(memoryId) ?: return@transaction false
        val table = tableOf(item.scope)
        db.execute("DELETE FROM memory_relations WHERE from_id = ? OR to_id = ?", memoryId, memoryId)
        db.execute("UPDATE memory_corrections SET old_memory_id = NULL WHERE old_memory_id = ?", memoryId)
        db.execute("DELETE FROM $table WHERE memory_id = ?", memoryId)
        log(if (item.isIntimate) "memory_item_intimate" else "memory_item", 1)
        true
    }

    /** Alles vergessen, was zu diesem Charakter gespeichert ist (normal und intim). */
    fun deleteAll(characterId: CharacterId): Int = db.transaction {
        val ids = db.query("SELECT memory_id FROM memory_items WHERE character_id = ?", characterId.value) { it.string(0)!! }
        ids.forEach { db.execute("DELETE FROM memory_relations WHERE from_id = ? OR to_id = ?", it, it) }
        db.execute("DELETE FROM memory_items WHERE character_id = ?", characterId.value)
        val intimate = clearIntimateInTx(characterId)
        if (ids.isNotEmpty()) log("memory_item", ids.size.toLong())
        ids.size + intimate
    }

    /** Widerruf der Speicherfreigabe für intime Erinnerungen: ein einziges Leeren (E3). */
    fun clearIntimate(characterId: CharacterId): Int = db.transaction { clearIntimateInTx(characterId) }

    private fun clearIntimateInTx(characterId: CharacterId): Int {
        val n = db.longValue("SELECT count(*) FROM memory_items_intimate WHERE character_id = ?", characterId.value)
        db.execute("DELETE FROM memory_items_intimate WHERE character_id = ?", characterId.value)
        if (n > 0) log("memory_item_intimate", n)
        return n.toInt()
    }

    /**
     * „Vergiss das mit …“: löscht aktive reale Erinnerungen, die alle Suchbegriffe enthalten.
     * Gibt die gelöschten Inhalte zurück, damit die App bestätigen kann, was vergessen wurde.
     */
    fun forgetMatching(characterId: CharacterId, text: String): List<String> {
        val terms = TextNormalizer.terms(text)
        if (terms.isEmpty()) return emptyList()
        val match = terms.joinToString(" AND ") { "\"$it\"*" }
        val hits = db.query(
            """SELECT m.memory_id, m.content FROM memory_items_fts f JOIN memory_items m ON m.id = f.rowid
               WHERE memory_items_fts MATCH ? AND m.character_id = ? AND m.scope = 'USER_REAL'""",
            match, characterId.value,
        ) { it.string(0)!! to it.string(1)!! }
        hits.forEach { delete(it.first) }
        return hits.map { it.second }
    }

    /**
     * WP1 G1: Suchwörter je Fakt-Art auch für ältere Einträge nachtragen (nur `search_text`, der Suchindex folgt per
     * Trigger). Idempotent, ändert nur Zeilen, deren Suchtext abweicht. Gibt die Zahl geänderter Zeilen zurück.
     */
    fun refreshSearchText(): Int = db.transaction {
        val rows = db.query(
            "SELECT id, normalized_key, content, search_text FROM memory_items WHERE normalized_key LIKE 'user.%'",
        ) { Triple(it.long(0)!!, it.string(1)!! to it.string(2)!!, it.string(3)) }
        var n = 0
        rows.forEach { (id, kc, old) ->
            val want = SearchTerms.searchText(kc.first, kc.second)
            if (want != old) { db.execute("UPDATE memory_items SET search_text = ? WHERE id = ?", want, id); n++ }
        }
        n
    }

    // ---------------------------------------------------------------- Lesen

    /** Abruf für den Prompt (Detailplan §6): harte Filter zuerst, dann Ranking. Nie intime Inhalte. */
    fun retrieve(q: RetrievalQuery): List<Retrieved> {
        val scopes = if (q.includeFiction) listOf("USER_REAL", "CHARACTER", "SHARED_FICTION") else listOf("USER_REAL", "CHARACTER")
        val scopeSql = scopes.joinToString(",") { "'$it'" }
        // Szenario 1.0: Ereignisse eines Treffens kommen nur über ihr Szenario in den Prompt, nie über den allgemeinen Abruf.
        val base = "m.character_id = ? AND m.status = 'ACTIVE' AND m.confirmation_status <> 'DISPUTED' AND m.scope IN ($scopeSql) " +
            "AND m.normalized_key NOT LIKE '$SCENARIO_KEY_PREFIX%'"
        val fts = TextNormalizer.ftsQuery(TextNormalizer.terms(q.text))
        val textHits: Map<String, Double> = if (fts == null) emptyMap() else db.query(
            "SELECT m.memory_id, bm25(memory_items_fts) FROM memory_items_fts f JOIN memory_items m ON m.id = f.rowid " +
                "WHERE memory_items_fts MATCH ? AND $base ORDER BY bm25(memory_items_fts) LIMIT 40",
            fts, q.characterId.value,
        ) { it.string(0)!! to (it.double(1) ?: 0.0) }.toMap()
        val ids = textHits.keys + db.query(
            "SELECT m.memory_id FROM memory_items m WHERE $base AND m.importance >= ? ORDER BY m.importance DESC, m.updated_at DESC LIMIT 6",
            q.characterId.value, q.alwaysIncludeImportance,
        ) { it.string(0)!! }
        if (ids.isEmpty()) return emptyList()
        val items = ids.distinct().mapNotNull { byId(it) }
        // bm25: kleiner = besser (negativ). Auf 0..1 abbilden, bester Treffer = 1.
        val best = textHits.values.minOrNull() ?: 0.0
        val now = clock()
        val ranked = items.map { item ->
            val t = textHits[item.memoryId]?.let { if (best < 0) it / best else 1.0 } ?: 0.0
            val ageDays = (now - item.updatedAt).coerceAtLeast(0) / 86_400_000.0
            val recency = exp(-ageDays * kotlin.math.ln(2.0) / weights.recencyHalfLifeDays)
            val conf = when (item.confirmation) { Confirmation.CONFIRMED -> 1.0; Confirmation.UNCONFIRMED -> 0.4; Confirmation.DISPUTED -> 0.0 }
            val score = weights.text * t + weights.importance * item.importance + weights.recency * recency + weights.confirmation * conf
            Retrieved(item, score, item.memoryId in textHits)
        }.sortedByDescending { it.score }.take(q.limit)
        db.transaction {
            ranked.forEach {
                db.execute("UPDATE memory_items SET last_retrieved_at = ?, retrieval_count = retrieval_count + 1 WHERE memory_id = ?", now, it.item.memoryId)
            }
        }
        return ranked
    }

    /** Abruf intimer Erinnerungen. Nur aufrufen, wenn die Zustimmungslogik den Intimmodus erlaubt. */
    fun retrieveIntimate(characterId: CharacterId, text: String, limit: Int = 5): List<MemoryItem> {
        val fts = TextNormalizer.ftsQuery(TextNormalizer.terms(text)) ?: return emptyList()
        return db.query(
            "SELECT m.memory_id FROM memory_items_intimate_fts f JOIN memory_items_intimate m ON m.id = f.rowid " +
                "WHERE memory_items_intimate_fts MATCH ? AND m.character_id = ? AND m.status = 'ACTIVE' ORDER BY bm25(memory_items_intimate_fts) LIMIT ?",
            fts, characterId.value, limit.toLong(),
        ) { it.string(0)!! }.mapNotNull { byId(it) }
    }

    /** Für die Gedächtnis-Ansicht: alle normalen Erinnerungen eines Charakters, neueste zuerst. */
    fun list(characterId: CharacterId, includeSuperseded: Boolean = false): List<MemoryItem> =
        db.query(
            "SELECT ${COLUMNS} FROM memory_items WHERE character_id = ? ${if (includeSuperseded) "" else "AND status <> 'SUPERSEDED'"} ORDER BY updated_at DESC",
            characterId.value,
        ) { read(it) }

    fun countIntimate(characterId: CharacterId): Int =
        db.longValue("SELECT count(*) FROM memory_items_intimate WHERE character_id = ?", characterId.value).toInt()

    fun byId(memoryId: String): MemoryItem? =
        db.query("SELECT $COLUMNS FROM memory_items WHERE memory_id = ?", memoryId) { read(it) }.firstOrNull()
            ?: db.query("SELECT $COLUMNS FROM memory_items_intimate WHERE memory_id = ?", memoryId) { read(it) }.firstOrNull()

    /** Woher stammt die Erinnerung, und was hat sie ersetzt (Quellenanzeige, Detailplan §12)? */
    fun history(memoryId: String): List<MemoryItem> {
        val out = mutableListOf<MemoryItem>()
        var current: String? = memoryId
        val seen = mutableSetOf<String>()
        while (current != null && seen.add(current)) {
            val prev = db.query(
                "SELECT from_id FROM memory_relations WHERE to_id = ? AND relation_type = 'CORRECTED_BY' LIMIT 1", current,
            ) { it.string(0)!! }.firstOrNull()
            prev?.let { byId(it) }?.let(out::add)
            current = prev
        }
        return out
    }

    // ---------------------------------------------------------------- intern

    /** Spiegelt die CHECK-Regeln mit verständlicher Begründung, bevor die DB sie ablehnt. */
    internal fun validate(c: MemoryCandidate): String? = when {
        c.content.isBlank() -> "leerer Inhalt"
        c.content.length > 500 -> "zu lang (eine Erinnerung ist eine einzelne Aussage)"
        c.key.isBlank() -> "fehlender Schlüssel"
        c.confidence !in 0.0..1.0 || c.importance !in 0.0..1.0 -> "Wert außerhalb 0..1"
        c.scope == MemoryScope.USER_REAL && c.sourceType !in setOf(SourceType.USER_EXPLICIT, SourceType.USER_CORRECTION) ->
            "Fiktion oder Vermutung wird nie als reale Angabe über das Gegenüber gespeichert"
        c.type == MemoryType.STORY_EVENT && c.scope !in setOf(MemoryScope.SHARED_FICTION, MemoryScope.BRANCH, MemoryScope.INTIMATE_FICTION) ->
            "Story-Ereignisse gehören zur Fiktion"
        c.sourceType == SourceType.MODEL_INFERENCE && c.confirmation == Confirmation.CONFIRMED ->
            "Vermutungen sind nie bestätigt"
        c.scope == MemoryScope.INTIMATE_FICTION && c.sensitivity != Sensitivity.INTIMATE_FICTION ->
            "intime Erinnerungen brauchen die Kennzeichnung INTIMATE_FICTION"
        c.scope != MemoryScope.INTIMATE_FICTION && c.sensitivity == Sensitivity.INTIMATE_FICTION ->
            "intime Inhalte nur in der getrennten Tabelle"
        c.scope == MemoryScope.BRANCH -> "Branches kommen mit Rollenspiel-Verzweigungen (noch nicht umgesetzt)"
        else -> null
    }

    private fun tableOf(scope: MemoryScope) = if (scope == MemoryScope.INTIMATE_FICTION) "memory_items_intimate" else "memory_items"

    private fun insert(table: String, c: MemoryCandidate, key: String, now: Long): String {
        val id = UUID.randomUUID().toString()
        db.execute(
            """INSERT INTO $table(memory_id, character_id, memory_type, scope, content, search_text, normalized_key, source_type, origin,
                 source_conversation_id, source_message_id, created_at, updated_at, confidence, confirmation_status, sensitivity, importance, status)
               VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,'ACTIVE')""",
            id, c.characterId.value, c.type.name, c.scope.name, c.content.trim(), SearchTerms.searchText(key, c.content), key,
            c.sourceType.name, c.origin.wire, c.sourceConversationId, c.sourceMessageId, now, now, c.confidence,
            c.confirmation.name, c.sensitivity.name, c.importance,
        )
        return id
    }

    private fun supersede(table: String, oldId: String, newId: String, sourceMessageId: String?, reason: String, oldContent: String) {
        val now = clock()
        db.execute("UPDATE $table SET status = 'SUPERSEDED', updated_at = ? WHERE memory_id = ?", now, oldId)
        db.execute(
            "INSERT INTO memory_relations(relation_id, from_type, from_id, to_type, to_id, relation_type, created_at) VALUES (?,?,?,?,?,?,?)",
            UUID.randomUUID().toString(), "memory", oldId, "memory", newId, "CORRECTED_BY", now,
        )
        if (table == "memory_items") db.execute(
            "INSERT INTO memory_corrections(correction_id, old_memory_id, new_memory_id, old_content_hash, source_message_id, reason, created_at) VALUES (?,?,?,?,?,?,?)",
            UUID.randomUUID().toString(), oldId, newId, hash(oldContent), sourceMessageId, reason, now,
        )
    }

    private fun activeByKey(table: String, characterId: CharacterId, key: String): MemoryItem? =
        db.query("SELECT $COLUMNS FROM $table WHERE character_id = ? AND normalized_key = ? AND status = 'ACTIVE' ORDER BY updated_at DESC LIMIT 1", characterId.value, key) { read(it) }
            .firstOrNull()

    private fun updateBoth(sqlTemplate: String, vararg args: Any?) = db.transaction {
        db.execute(sqlTemplate.format("memory_items"), *args)
        db.execute(sqlTemplate.format("memory_items_intimate"), *args)
    }

    private fun log(type: String, count: Long) =
        db.execute("INSERT INTO deletion_log(object_type, object_count, at) VALUES (?,?,?)", type, count, clock())

    private fun hash(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(TextNormalizer.key(text).toByteArray()).joinToString("") { "%02x".format(it) }

    private fun read(r: SqlDb.Row) = MemoryItem(
        memoryId = r.string(0)!!, characterId = CharacterId(r.string(1)!!), type = MemoryType.valueOf(r.string(2)!!),
        scope = MemoryScope.valueOf(r.string(3)!!), content = r.string(4)!!, normalizedKey = r.string(5)!!,
        sourceType = SourceType.valueOf(r.string(6)!!), origin = MemoryOrigin.of(r.string(7)!!),
        sourceConversationId = r.string(8), sourceMessageId = r.string(9), createdAt = r.long(10)!!, updatedAt = r.long(11)!!,
        confidence = r.double(12)!!, confirmation = Confirmation.valueOf(r.string(13)!!), sensitivity = Sensitivity.valueOf(r.string(14)!!),
        importance = r.double(15)!!, lastRetrievedAt = r.long(16), retrievalCount = r.long(17)!!.toInt(), status = MemoryStatus.valueOf(r.string(18)!!),
    )

    private companion object {
        const val COLUMNS = "memory_id, character_id, memory_type, scope, content, normalized_key, source_type, origin, " +
            "source_conversation_id, source_message_id, created_at, updated_at, confidence, confirmation_status, sensitivity, " +
            "importance, last_retrieved_at, retrieval_count, status"
    }
}

/** Schlüssel-Präfix der Szenarioereignisse ([ScenarioStore.addEvent]). */
internal const val SCENARIO_KEY_PREFIX = "szenario."
