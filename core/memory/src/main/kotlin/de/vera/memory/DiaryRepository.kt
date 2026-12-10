package de.vera.memory

import de.vera.core.model.CharacterId
import java.time.LocalDate

/**
 * Gesprächstagebuch (Vorschlag 3): kurze Zusammenfassungen vergangener Gespräche, aus der Sicht des Charakters.
 * Damit erinnert sie sich an Erlebnisse („Wie lief dein Vorstellungsgespräch?“), nicht nur an Einzelfakten.
 */
class DiaryRepository(private val db: SqlDb, private val clock: () -> Long = System::currentTimeMillis) {
    data class Entry(val id: Long, val characterId: CharacterId, val conversationId: String?, val day: LocalDate, val summary: String, val coveredUntil: String?, val createdAt: Long)

    fun add(characterId: CharacterId, conversationId: String?, day: LocalDate, summary: String, coveredUntilMessage: String?): Long {
        val text = summary.trim().take(1200)
        require(text.isNotEmpty()) { "Leere Zusammenfassung" }
        db.execute(
            "INSERT INTO diary_entries(character_id, conversation_id, day, summary, search_text, covered_until_message, created_at) VALUES (?,?,?,?,?,?,?)",
            characterId.value, conversationId, day.toString(), text, TextNormalizer.searchText(text), coveredUntilMessage, clock(),
        )
        return db.longValue("SELECT last_insert_rowid()")
    }

    fun list(characterId: CharacterId, limit: Int = 200): List<Entry> =
        db.query("SELECT $COLS FROM diary_entries WHERE character_id = ? ORDER BY created_at DESC, id DESC LIMIT ?", characterId.value, limit.toLong(), row = ::row)

    /** Bis zu welcher Nachricht dieses Gespräch schon im Tagebuch steht (für die nächste Zusammenfassung). */
    fun lastCovered(characterId: CharacterId, conversationId: String): String? =
        db.query(
            "SELECT covered_until_message FROM diary_entries WHERE character_id = ? AND conversation_id = ? ORDER BY created_at DESC, id DESC LIMIT 1",
            characterId.value, conversationId,
        ) { it.string(0) }.firstOrNull()

    /** Für den Prompt: die letzten Einträge plus thematisch passende ältere, ohne Doppelte. */
    fun relevant(characterId: CharacterId, query: String, recent: Int = 2, matching: Int = 2): List<Entry> {
        val latest = list(characterId, recent)
        val fts = TextNormalizer.ftsQuery(TextNormalizer.terms(query))
        val found = if (fts == null) emptyList() else db.query(
            """SELECT ${COLS.split(", ").joinToString(", ") { "d.$it" }} FROM diary_entries_fts f JOIN diary_entries d ON d.id = f.rowid
               WHERE diary_entries_fts MATCH ? AND d.character_id = ? ORDER BY bm25(diary_entries_fts) LIMIT ?""",
            fts, characterId.value, (matching + recent).toLong(), row = ::row,
        )
        return (latest + found.filter { f -> latest.none { it.id == f.id } }.take(matching)).sortedBy { it.createdAt }
    }

    /**
     * WP1 G2: „Vergiss das mit …“ erreicht auch das Tagebuch. Sätze, die alle Suchbegriffe enthalten, werden aus den
     * Einträgen dieser Figur entfernt; bleibt nichts übrig, wird der Eintrag gelöscht. Andere Figuren bleiben unberührt.
     * Das Protokoll zählt nur, ohne Inhalt. Rückgabe: Zahl der entfernten Sätze.
     */
    fun forgetMention(characterId: CharacterId, text: String): Int {
        val terms = TextNormalizer.terms(text).map(TextNormalizer::key)
        if (terms.isEmpty()) return 0
        val match = terms.joinToString(" AND ") { "\"" + it.replace("\"", "") + "\"*" }
        return db.transaction {
            val hits = db.query(
                "SELECT d.id, d.summary FROM diary_entries_fts f JOIN diary_entries d ON d.id = f.rowid WHERE diary_entries_fts MATCH ? AND d.character_id = ?",
                match, characterId.value,
            ) { it.long(0)!! to it.string(1)!! }
            var removed = 0
            var deleted = 0L
            hits.forEach { (id, summary) ->
                val sentences = SENTENCE.split(summary.trim()).filter { it.isNotBlank() }
                val keep = sentences.filterNot { s -> mentions(s, terms) }
                removed += sentences.size - keep.size
                when {
                    keep.size == sentences.size -> Unit
                    keep.isEmpty() -> { db.execute("DELETE FROM diary_entries WHERE id = ?", id); deleted++ }
                    else -> {
                        val t = keep.joinToString(" ")
                        db.execute("UPDATE diary_entries SET summary = ?, search_text = ? WHERE id = ?", t, TextNormalizer.searchText(t), id)
                    }
                }
            }
            if (deleted > 0) db.execute("INSERT INTO deletion_log(object_type, object_count, at) VALUES ('diary_entry', ?, ?)", deleted, clock())
            if (removed > 0) db.execute("INSERT INTO deletion_log(object_type, object_count, at) VALUES ('diary_sentence', ?, ?)", removed.toLong(), clock())
            removed
        }
    }

    private fun mentions(sentence: String, terms: List<String>): Boolean {
        val words = TextNormalizer.key(sentence).split(' ')
        return terms.all { t -> words.any { it.startsWith(t) } }
    }

    fun delete(id: Long) {
        db.execute("DELETE FROM diary_entries WHERE id = ?", id)
        db.execute("INSERT INTO deletion_log(object_type, object_count, at) VALUES ('diary_entry', 1, ?)", clock())
    }

    fun deleteAll(characterId: CharacterId): Int {
        val n = db.longValue("SELECT count(*) FROM diary_entries WHERE character_id = ?", characterId.value).toInt()
        db.execute("DELETE FROM diary_entries WHERE character_id = ?", characterId.value)
        if (n > 0) db.execute("INSERT INTO deletion_log(object_type, object_count, at) VALUES ('diary_entry', ?, ?)", n.toLong(), clock())
        return n
    }

    private fun row(r: SqlDb.Row) = Entry(r.long(0)!!, CharacterId(r.string(1)!!), r.string(2), LocalDate.parse(r.string(3)!!), r.string(4)!!, r.string(5), r.long(6)!!)

    companion object {
        private val SENTENCE = Regex("""(?<=[.!?])\s+""")
        private const val COLS = "id, character_id, conversation_id, day, summary, covered_until_message, created_at"

        /** Prompt-Zeilen: Erlebnisse, an die sie sich erinnert. */
        fun promptLines(entries: List<Entry>): List<String> = entries.map { "${it.day}: ${it.summary}" }

        /** Anweisung zum Zusammenfassen (aus Sicht des Charakters, ohne intime Einzelheiten). */
        fun summaryInstruction(characterName: String): String =
            "Schreib als $characterName einen kurzen Tagebucheintrag (2 bis 4 Sätze, Ich-Form) über das Gespräch oben: " +
                "Was hat dein Gegenüber erzählt, was hat ihn beschäftigt, was habt ihr erlebt oder vereinbart, worauf willst du später zurückkommen? " +
                "Keine intimen Einzelheiten, keine Aufzählung, kein Markdown. Nur der Eintrag."
    }
}
