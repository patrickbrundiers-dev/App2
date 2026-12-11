package de.vera.memory

import de.vera.core.model.CharacterId
import de.vera.relationship.roles.RelationGraph
import java.util.UUID

/**
 * Wissen zwischen Figuren (Drei Figuren Paket 3, Konzept §4). Jede Figur weiß nur, was in ihrem eigenen Gedächtnis steht.
 * Ein Szenario-Ereignis kommt nur per ausdrücklichem Tipp („… erfährt davon“ / „… war dabei“) zu einer anderen Figur, und
 * nur zu Figuren, die im Rollennetz mit der Quelle verbunden sind. Dabei entsteht eine **Kopie** im Gedächtnis der
 * Zielfigur (STORY_EVENT, SHARED_FICTION, nie Nutzerfakt) mit einer BASED_ON-Relation auf die Quelle. Wird die Quelle
 * gelöscht, löscht [deleteCopies] die Kopien mit. Keine Migration: alles in memory_items und memory_relations.
 */
class KnowledgeStore(
    private val db: SqlDb,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val memory = MemoryRepository(db, clock)

    data class Partner(val id: CharacterId, val name: String)

    /** Andere Figuren, die im Rollennetz mit [characterId] verbunden sind (in einer der beiden Richtungen). */
    fun partners(characterId: CharacterId): List<Partner> = db.query(
        """SELECT DISTINCT c.character_id, c.name FROM relationship_edges e
           JOIN characters c ON c.character_id = CASE WHEN e.from_node = ? THEN e.to_node ELSE e.from_node END
           WHERE e.branch_id = '' AND (e.from_node = ? OR e.to_node = ?) AND e.from_node <> ? AND e.to_node <> ?
           ORDER BY c.name""",
        characterId.value, characterId.value, characterId.value, RelationGraph.USER, RelationGraph.USER,
    ) { Partner(CharacterId(it.string(0)!!), it.string(1)!!) }

    /**
     * Gibt ein bestätigtes Szenario-Ereignis an [to] weiter. [witnessed] = die Zielfigur war in der Szene dabei.
     * null, wenn die Quelle fehlt, unbestätigt oder keine Fiktion ist, wenn keine Verbindung besteht oder schon geteilt.
     */
    fun share(sourceMemoryId: String, to: CharacterId, witnessed: Boolean): String? = db.transaction {
        val src = memory.byId(sourceMemoryId) ?: return@transaction null
        if (src.scope != MemoryScope.SHARED_FICTION || src.type != MemoryType.STORY_EVENT) return@transaction null
        if (src.confirmation != Confirmation.CONFIRMED) return@transaction null
        if (src.characterId == to) return@transaction null
        if (partners(src.characterId).none { it.id == to }) return@transaction null
        if (knownBy(sourceMemoryId).contains(to)) return@transaction null
        val sourceName = db.query("SELECT name FROM characters WHERE character_id = ?", src.characterId.value) { it.string(0)!! }.firstOrNull() ?: return@transaction null
        val head = if (witnessed) "Du warst dabei, in einer Szene mit $sourceName und deinem Gegenüber" else "Du hast erfahren, aus einer Szene von $sourceName mit deinem Gegenüber"
        val content = "$head: ${src.content.trim()}".take(MAX_CONTENT)
        val r = memory.propose(
            MemoryCandidate(
                characterId = to, type = MemoryType.STORY_EVENT, scope = MemoryScope.SHARED_FICTION, content = content,
                key = "$KEY_PREFIX$sourceMemoryId", sourceType = SourceType.ROLEPLAY, origin = MemoryOrigin.ROLEPLAY_ESTABLISHED,
                confirmation = Confirmation.CONFIRMED,
            ),
        )
        val id = (r as? ProposalResult.Inserted)?.memoryId ?: return@transaction null
        db.execute(
            "INSERT INTO memory_relations(relation_id, from_type, from_id, to_type, to_id, relation_type, created_at) VALUES (?,?,?,?,?,?,?)",
            UUID.randomUUID().toString(), "memory", id, "memory", sourceMemoryId, "BASED_ON", clock(),
        )
        id
    }

    /** Figuren, die eine Kopie dieses Ereignisses haben. */
    fun knownBy(sourceMemoryId: String): List<CharacterId> = db.query(
        """SELECT m.character_id FROM memory_relations r JOIN memory_items m ON m.memory_id = r.from_id
           WHERE r.to_id = ? AND r.relation_type = 'BASED_ON' AND m.status = 'ACTIVE' AND m.normalized_key LIKE '$KEY_PREFIX%'""",
        sourceMemoryId,
    ) { CharacterId(it.string(0)!!) }

    /** Weitergegebenes Wissen einer Figur, neuestes zuerst. */
    fun knowledge(characterId: CharacterId, limit: Int = MAX_LINES): List<String> = db.query(
        """SELECT content FROM memory_items WHERE character_id = ? AND status = 'ACTIVE' AND scope = 'SHARED_FICTION'
           AND normalized_key LIKE '$KEY_PREFIX%' ORDER BY created_at DESC, id DESC LIMIT ?""",
        characterId.value, limit,
    ) { it.string(0)!! }

    /** Löscht alle Kopien eines Ereignisses (beim Löschen der Quelle). Gibt die Anzahl zurück. */
    fun deleteCopies(sourceMemoryId: String): Int = db.transaction {
        val ids = db.query(
            "SELECT from_id FROM memory_relations WHERE to_id = ? AND relation_type = 'BASED_ON' AND from_type = 'memory'", sourceMemoryId,
        ) { it.string(0)!! }.filter { id -> memory.byId(id)?.let { it.scope == MemoryScope.SHARED_FICTION } == true }
        ids.forEach { memory.delete(it) }
        db.execute("DELETE FROM memory_relations WHERE to_id = ? AND relation_type = 'BASED_ON'", sourceMemoryId)
        ids.size
    }

    /**
     * Löscht weitergegebenes Wissen, dessen Quelle nicht mehr existiert (z. B. weil die Figur Mara gelöscht wurde).
     * Erkennt Kopien am Schlüssel `wissen.<quelle>`, weil die BASED_ON-Relation beim Löschen der Figur schon weg ist.
     * Läuft beim Löschen einer Figur und beim Öffnen der Datenbank (räumt Altfälle auf). Gibt die Anzahl zurück.
     */
    fun deleteOrphans(): Int = db.transaction {
        val ids = db.query(
            """SELECT k.memory_id FROM memory_items k WHERE k.scope = 'SHARED_FICTION' AND k.normalized_key LIKE '$KEY_PREFIX%'
               AND NOT EXISTS (SELECT 1 FROM memory_items s WHERE s.memory_id = substr(k.normalized_key, ${KEY_PREFIX.length + 1}))""",
        ) { it.string(0)!! }
        ids.forEach { memory.delete(it) }
        ids.size
    }

    /** Zugkontext für den eigenen Chat der Figur: was sie aus Szenen anderer weiß (höchstens [MAX_LINES]). */
    fun promptLines(characterId: CharacterId): List<String> {
        val k = knowledge(characterId)
        if (k.isEmpty()) return emptyList()
        return listOf("Was du aus erfundenen Szenen weißt (nur das, nichts dazuerfinden):") + k.map { "- [FIKTION] $it" }
    }

    companion object {
        const val KEY_PREFIX = "wissen."
        const val MAX_CONTENT = 300
        const val MAX_LINES = 3
    }
}
