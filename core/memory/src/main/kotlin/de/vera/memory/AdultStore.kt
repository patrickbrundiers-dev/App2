package de.vera.memory

import de.vera.core.model.CharacterId
import de.vera.relationship.consent.AdultCharacterSettings
import de.vera.relationship.consent.AdultItem
import de.vera.relationship.consent.AdultItemKind
import de.vera.relationship.consent.AdultItemSource
import de.vera.relationship.consent.AdultItemStatus
import de.vera.relationship.consent.AdultPref
import de.vera.relationship.consent.PrefRating
import de.vera.relationship.consent.AdultSceneStyle
import de.vera.relationship.consent.InitiativeKind
import de.vera.relationship.consent.InitiativeLevel
import de.vera.relationship.consent.IntimacyMode
import de.vera.relationship.consent.SceneParticipants
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.util.UUID

/**
 * Erwachsenenbereich pro Charakter (Schema v9, ADR-040). Einstellungen, Vorlieben/Grenzen, Szenen und
 * Szenenerinnerungen. Alles hängt per CASCADE an `characters` und bleibt strikt pro Figur getrennt.
 * Nie im Export einer einzelnen Figur, nie im allgemeinen Gedächtnis.
 */
class AdultStore(private val db: SqlDb, private val clock: () -> Long = System::currentTimeMillis) {

    data class Scene(
        val sceneId: String,
        val characterId: CharacterId,
        val conversationId: String?,
        val status: String,
        val lastMode: IntimacyMode,
        val ceiling: IntimacyMode,
        val settingText: String,
        val participants: SceneParticipants,
        val stateText: String,
        val memoryConsent: String,
        val startedAt: Long,
        val endedAt: Long?,
    )

    data class SceneMemory(val memoryId: String, val sceneId: String?, val content: String, val createdAt: Long)

    // ------------------------------------------------------------------ Einstellungen

    /** null = keine Zeile = Bereich aus. */
    fun settings(id: CharacterId): AdultCharacterSettings? = db.query(
        """SELECT enabled, max_mode, initiative, initiative_kinds, expression_text, expression_keys, scene_style,
                  learning_enabled, learning_auto_kinds, remember_default, aftercare_enabled, ask_when_unsure, version
           FROM character_adult_settings WHERE character_id = ?""",
        id.value,
    ) { r ->
        AdultCharacterSettings(
            enabled = r.long(0) == 1L,
            maxMode = mode(r.string(1), IntimacyMode.ROMANTIC).takeIf { it.rank >= 1 } ?: IntimacyMode.ROMANTIC,
            initiative = enumOr(r.string(2), InitiativeLevel.OFF),
            initiativeKinds = csv(r.string(3)).mapNotNull { k -> InitiativeKind.entries.firstOrNull { it.name == k } }.toSet(),
            expressionText = r.string(4).orEmpty(),
            expressionKeys = csv(r.string(5)).toSet(),
            sceneStyle = style(r.string(6)),
            learningEnabled = r.long(7) == 1L,
            learningAutoCategories = csv(r.string(8)).toSet(),
            rememberDefault = if (r.string(9) == "NEVER") "NEVER" else "ASK",
            aftercareEnabled = r.long(10) != 0L,
            askWhenUnsure = r.long(11) != 0L,
            version = (r.long(12) ?: 1L).toInt(),
        )
    }.firstOrNull()

    fun saveSettings(id: CharacterId, s: AdultCharacterSettings) {
        db.execute(
            """INSERT INTO character_adult_settings(character_id, enabled, max_mode, initiative, initiative_kinds, expression_text, expression_keys,
                 scene_style, learning_enabled, learning_auto_kinds, remember_default, aftercare_enabled, ask_when_unsure, version, updated_at)
               VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,1,?)
               ON CONFLICT(character_id) DO UPDATE SET enabled = excluded.enabled, max_mode = excluded.max_mode, initiative = excluded.initiative,
                 initiative_kinds = excluded.initiative_kinds, expression_text = excluded.expression_text, expression_keys = excluded.expression_keys,
                 scene_style = excluded.scene_style, learning_enabled = excluded.learning_enabled, learning_auto_kinds = excluded.learning_auto_kinds,
                 remember_default = excluded.remember_default, aftercare_enabled = excluded.aftercare_enabled,
                 ask_when_unsure = excluded.ask_when_unsure, version = character_adult_settings.version + 1, updated_at = excluded.updated_at""",
            id.value, if (s.enabled) 1L else 0L, s.maxMode.name, s.initiative.name, s.initiativeKinds.joinToString(",") { it.name },
            s.expressionText.trim().take(AdultCharacterSettings.MAX_EXPRESSION_TEXT), s.expressionKeys.joinToString(","), styleJson(s.sceneStyle),
            if (s.learningEnabled) 1L else 0L, s.learningAutoCategories.joinToString(","), s.rememberDefault,
            if (s.aftercareEnabled) 1L else 0L, if (s.askWhenUnsure) 1L else 0L, clock(),
        )
    }

    // ------------------------------------------------------------------ Katalog-Bewertungen (v11, 3.0)

    fun prefs(id: CharacterId): List<AdultPref> = db.query(
        "SELECT pref_key, rating, weight, note, source, updated_at FROM character_adult_prefs WHERE character_id = ? ORDER BY pref_key",
        id.value,
    ) { r ->
        // Unbekannte Schlüssel (Katalog geändert) werden übersprungen, nicht gelöscht.
        runCatching {
            AdultPref(id.value, r.string(0)!!, PrefRating.valueOf(r.string(1)!!), (r.long(2) ?: 2L).toInt(), r.string(3).orEmpty(),
                AdultItemSource.valueOf(r.string(4)!!), r.long(5) ?: 0L)
        }.getOrNull()
    }.filterNotNull()

    /** Bewertung setzen; null = neutral (Zeile entfernen). */
    fun setPref(id: CharacterId, key: String, pref: AdultPref?) = db.transaction {
        if (pref == null) { db.execute("DELETE FROM character_adult_prefs WHERE character_id = ? AND pref_key = ?", id.value, key); return@transaction }
        require(pref.characterId == id.value && pref.key == key)
        db.execute(
            """INSERT INTO character_adult_prefs(character_id, pref_key, rating, weight, note, source, updated_at) VALUES (?,?,?,?,?,?,?)
               ON CONFLICT(character_id, pref_key) DO UPDATE SET rating = excluded.rating, weight = excluded.weight, note = excluded.note,
                 source = excluded.source, updated_at = excluded.updated_at""",
            id.value, key, pref.rating.name, pref.weight.toLong(), pref.note.trim().take(AdultPref.MAX_NOTE), pref.source.name, clock(),
        )
    }

    /** Alle Einträge für Prüfung und Prompt: Freitext + Katalog (Katalog gewinnt bei gleicher Bezeichnung nicht, beide zählen). */
    fun allItems(id: CharacterId): List<AdultItem> = items(id) + prefs(id).map { it.toItem() }

    // ------------------------------------------------------------------ Vorlieben und Grenzen

    fun items(id: CharacterId, includeInactive: Boolean = true): List<AdultItem> = db.query(
        """SELECT item_id, character_id, kind, category, label, terms, status, source, confidence, evidence_scenes, created_at, updated_at
           FROM character_adult_items WHERE character_id = ? ${if (includeInactive) "" else "AND status = 'ACTIVE'"} ORDER BY kind, label""",
        id.value,
    ) { r ->
        AdultItem(
            r.string(0)!!, r.string(1)!!, AdultItemKind.valueOf(r.string(2)!!), r.string(3)!!, r.string(4)!!, r.string(5).orEmpty(),
            AdultItemStatus.valueOf(r.string(6)!!), AdultItemSource.valueOf(r.string(7)!!), r.double(8) ?: 1.0,
            csv(r.string(9)).toSet(), r.long(10) ?: 0L, r.long(11) ?: 0L,
        )
    }

    /**
     * Legt Einträge an oder ändert sie. Grenzen (harte Grenze, unerwünscht, Rückfrage, erlaubt) dürfen nur von der
     * Einstellungsseite geändert werden ([fromSettingsScreen]); das Lernen kann sie so weder anlegen noch lockern.
     */
    fun upsertItems(items: List<AdultItem>, fromSettingsScreen: Boolean) = db.transaction {
        for (it in items) {
            val existingKind = db.query("SELECT kind FROM character_adult_items WHERE item_id = ?", it.itemId) { r -> r.string(0) }.firstOrNull()
            val touchesBoundary = it.kind.isBoundary || (existingKind != null && AdultItemKind.valueOf(existingKind).isBoundary)
            require(fromSettingsScreen || !touchesBoundary) { "Grenzen nur über die Einstellungsseite" }
            val now = clock()
            db.execute(
                """INSERT INTO character_adult_items(item_id, character_id, kind, category, label, terms, status, source, confidence,
                     evidence_count, evidence_scenes, created_at, updated_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)
                   ON CONFLICT(item_id) DO UPDATE SET kind = excluded.kind, category = excluded.category, label = excluded.label,
                     terms = excluded.terms, status = excluded.status, source = excluded.source, confidence = excluded.confidence,
                     evidence_count = excluded.evidence_count, evidence_scenes = excluded.evidence_scenes, updated_at = excluded.updated_at""",
                it.itemId, it.characterId, it.kind.name, it.category, it.label.trim().take(80), it.terms.trim().take(300), it.status.name,
                it.source.name, it.confidence, it.evidenceScenes.size.toLong(), it.evidenceScenes.joinToString(","),
                if (it.createdAt > 0) it.createdAt else now, now,
            )
        }
    }

    /** Vorschlag bestätigen (→ aktiv, Herkunft „bestätigt“), ablehnen oder zurücknehmen. */
    fun setItemStatus(itemId: String, status: AdultItemStatus) {
        val src = if (status == AdultItemStatus.ACTIVE) ", source = CASE WHEN source = 'LEARNED_AUTO' AND kind IN ('LIKE','DISLIKE') THEN 'USER_CONFIRMED' ELSE source END" else ""
        db.execute("UPDATE character_adult_items SET status = ?, updated_at = ?$src WHERE item_id = ?", status.name, clock(), itemId)
    }

    fun deleteItem(itemId: String) = db.execute("DELETE FROM character_adult_items WHERE item_id = ?", itemId)

    // ------------------------------------------------------------------ Szenen

    /** Neue Szene: nur Metadaten, kein Inhalt. */
    fun startScene(id: CharacterId, sceneId: String, conversationId: String?, ceiling: IntimacyMode, start: IntimacyMode, participants: SceneParticipants, settingText: String) {
        require(participants.allClearlyAdult) { "Alle Beteiligten müssen ein Alter ab 18 haben" }
        db.execute(
            """INSERT INTO adult_scenes(scene_id, character_id, conversation_id, status, last_mode, ceiling, setting_text, participants, started_at)
               VALUES (?,?,?,'ACTIVE',?,?,?,?,?)""",
            sceneId, id.value, conversationId, start.name, ceiling.name, settingText.trim().take(300), participantsJson(participants), clock(),
        )
    }

    /**
     * Szene nach einem Neustart auf ausdrücklichen Tipp wieder öffnen (Tempo-Auftrag Paket 3). Die Zustimmung ist neu:
     * Stufe wieder „romantisch“, Grenze neu geprüft ([ceiling]), nie höher als beim ersten Start.
     */
    fun reopenScene(sceneId: String, ceiling: IntimacyMode) = db.execute(
        "UPDATE adult_scenes SET status = 'ACTIVE', ended_at = NULL, last_mode = 'ROMANTIC', ceiling = ? WHERE scene_id = ? AND status = 'ENDED'",
        ceiling.name, sceneId,
    )

    fun updateScene(sceneId: String, status: String, lastMode: IntimacyMode) =
        db.execute("UPDATE adult_scenes SET status = ?, last_mode = ? WHERE scene_id = ?", status, lastMode.name, sceneId)

    /**
     * Szene beenden. Nur mit [rememberSummary] werden Stand und Zusammenfassung dauerhaft gespeichert (Auftrag §9.3);
     * die Zusammenfassung landet als Szenenerinnerung im getrennten Intimgedächtnis.
     */
    fun endScene(sceneId: String, rememberSummary: String?, stateText: String = "") = db.transaction {
        val scene = scene(sceneId) ?: return@transaction
        val keep = !rememberSummary.isNullOrBlank()
        db.execute(
            "UPDATE adult_scenes SET status = 'ENDED', ended_at = ?, memory_consent = ?, state_text = ? WHERE scene_id = ?",
            clock(), if (keep) "SUMMARY" else "NONE", if (keep) stateText.trim().take(500) else "", sceneId,
        )
        if (keep) addSceneMemory(scene.characterId, sceneId, rememberSummary!!)
    }

    fun scene(sceneId: String): Scene? = scenes("WHERE scene_id = ?", sceneId).firstOrNull()

    fun scenes(id: CharacterId): List<Scene> = scenes("WHERE character_id = ? ORDER BY started_at DESC", id.value)

    /** Szene mit allem löschen: Nachrichten, Erinnerungen (inkl. Suchindex über Trigger), Lernbelege. */
    fun deleteScene(sceneId: String): Int = db.transaction {
        val msgs = db.longValue("SELECT count(*) FROM messages WHERE adult_scene_id = ?", sceneId)
        db.execute("DELETE FROM messages WHERE adult_scene_id = ?", sceneId)
        val mems = db.longValue("SELECT count(*) FROM memory_items_intimate WHERE scene_id = ?", sceneId)
        db.execute("DELETE FROM memory_items_intimate WHERE scene_id = ?", sceneId)
        db.query("SELECT item_id, evidence_scenes FROM character_adult_items WHERE ',' || evidence_scenes || ',' LIKE ?", "%,$sceneId,%") { r ->
            r.string(0)!! to (csv(r.string(1)) - sceneId)
        }.forEach { (item, rest) ->
            db.execute("UPDATE character_adult_items SET evidence_scenes = ?, evidence_count = ? WHERE item_id = ?", rest.joinToString(","), rest.size.toLong(), item)
        }
        db.execute("DELETE FROM adult_scenes WHERE scene_id = ?", sceneId)
        log("adult_scene", 1 + msgs + mems)
        (msgs + mems).toInt()
    }

    // ------------------------------------------------------------------ Szenenerinnerungen (memory_items_intimate)

    fun addSceneMemory(id: CharacterId, sceneId: String?, content: String): String {
        val text = content.trim().take(500)
        require(text.isNotEmpty())
        val memId = UUID.randomUUID().toString()
        val now = clock()
        db.execute(
            """INSERT INTO memory_items_intimate(memory_id, character_id, memory_type, scope, content, search_text, normalized_key, source_type, origin,
                 created_at, updated_at, confidence, confirmation_status, sensitivity, importance, status, scene_id)
               VALUES (?,?,'SCENE','INTIMATE_FICTION',?,?,?,'ROLEPLAY','roleplay_established',?,?,1.0,'CONFIRMED','INTIMATE_FICTION',0.5,'ACTIVE',?)""",
            memId, id.value, text, TextNormalizer.searchText(text), "scene:" + memId, now, now, sceneId,
        )
        return memId
    }

    fun sceneMemories(id: CharacterId): List<SceneMemory> = db.query(
        "SELECT memory_id, scene_id, content, created_at FROM memory_items_intimate WHERE character_id = ? AND status = 'ACTIVE' ORDER BY created_at DESC",
        id.value,
    ) { r -> SceneMemory(r.string(0)!!, r.string(1), r.string(2)!!, r.long(3) ?: 0L) }

    /** Passende Erinnerungen für den Prompt (Teil F), nur diese Figur, höchstens [limit]. */
    fun relevantSceneMemories(id: CharacterId, text: String, limit: Int = 3): List<String> {
        val fts = TextNormalizer.ftsQuery(TextNormalizer.terms(text)) ?: return emptyList()
        return db.query(
            """SELECT m.content FROM memory_items_intimate_fts f JOIN memory_items_intimate m ON m.id = f.rowid
               WHERE memory_items_intimate_fts MATCH ? AND m.character_id = ? AND m.status = 'ACTIVE' ORDER BY bm25(memory_items_intimate_fts) LIMIT ?""",
            fts, id.value, limit.toLong(),
        ) { it.string(0)!! }
    }

    fun updateSceneMemory(memoryId: String, content: String) {
        val text = content.trim().take(500)
        require(text.isNotEmpty())
        db.execute("UPDATE memory_items_intimate SET content = ?, search_text = ?, updated_at = ? WHERE memory_id = ?", text, TextNormalizer.searchText(text), clock(), memoryId)
    }

    fun deleteSceneMemory(memoryId: String) = db.transaction {
        db.execute("DELETE FROM memory_items_intimate WHERE memory_id = ?", memoryId)
        log("adult_memory", 1)
    }

    /** Alles 18+ einer Figur löschen (Einstellungen bleiben auf Wunsch erhalten). */
    fun clearCharacter(id: CharacterId, keepSettings: Boolean = false): Int = db.transaction {
        val sceneIds = db.query("SELECT scene_id FROM adult_scenes WHERE character_id = ?", id.value) { it.string(0)!! }
        var n = sceneIds.sumOf { deleteScene(it) }
        n += db.longValue("SELECT count(*) FROM memory_items_intimate WHERE character_id = ?", id.value).toInt()
        db.execute("DELETE FROM memory_items_intimate WHERE character_id = ?", id.value)
        db.execute("DELETE FROM character_adult_items WHERE character_id = ?", id.value)
        db.execute("DELETE FROM character_adult_prefs WHERE character_id = ?", id.value)
        if (!keepSettings) db.execute("DELETE FROM character_adult_settings WHERE character_id = ?", id.value)
        n
    }

    /** Gibt es irgendwelche 18+-Daten? Dann braucht eine Sicherung ein Passwort (E6). */
    fun hasAdultData(): Boolean =
        db.longValue("SELECT count(*) FROM character_adult_items") +
            db.longValue("SELECT count(*) FROM character_adult_prefs") +
            db.longValue("SELECT count(*) FROM adult_scenes") +
            db.longValue("SELECT count(*) FROM memory_items_intimate") +
            db.longValue("SELECT count(*) FROM character_adult_settings WHERE enabled = 1") +
            db.longValue("SELECT count(*) FROM messages WHERE intimacy <> 'NORMAL'") > 0

    // ------------------------------------------------------------------ intern

    private fun scenes(where: String, vararg args: Any?): List<Scene> = db.query(
        """SELECT scene_id, character_id, conversation_id, status, last_mode, ceiling, setting_text, participants, state_text, memory_consent,
                  started_at, ended_at FROM adult_scenes $where""",
        *args,
    ) { r ->
        Scene(
            r.string(0)!!, CharacterId(r.string(1)!!), r.string(2), r.string(3)!!, mode(r.string(4), IntimacyMode.NORMAL),
            mode(r.string(5), IntimacyMode.ROMANTIC), r.string(6).orEmpty(), participants(r.string(7)), r.string(8).orEmpty(),
            r.string(9)!!, r.long(10) ?: 0L, r.long(11),
        )
    }

    private fun log(type: String, count: Long) =
        db.execute("INSERT INTO deletion_log(object_type, object_count, at) VALUES (?,?,?)", type, count, clock())

    private fun csv(s: String?): List<String> = s.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }

    private fun mode(s: String?, default: IntimacyMode) = IntimacyMode.entries.firstOrNull { it.name == s } ?: default

    private inline fun <reified E : Enum<E>> enumOr(s: String?, default: E): E = enumValues<E>().firstOrNull { it.name == s } ?: default

    private fun participantsJson(p: SceneParticipants): String = buildJsonArray {
        p.ages.forEach { (name, age) -> add(buildJsonObject { put("name", name); put("age", age) }) }
    }.toString()

    private fun participants(s: String?): SceneParticipants = runCatching {
        SceneParticipants(Json.parseToJsonElement(s ?: "[]").jsonArray.associate { e ->
            val o = e.jsonObject
            o["name"]!!.jsonPrimitive.content to o["age"]?.let { if (it is JsonNull) null else it.jsonPrimitive.intOrNull }
        })
    }.getOrDefault(SceneParticipants(emptyMap()))

    private fun styleJson(s: AdultSceneStyle): String = buildJsonObject {
        s.perspective?.let { put("perspective", it) }
        s.balance?.let { put("balance", it.coerceIn(-2, 2)) }
        s.pace?.let { put("pace", it) }
        s.length?.let { put("length", it) }
        put("continuity", s.continuity)
    }.toString()

    private fun style(s: String?): AdultSceneStyle = runCatching {
        val o = Json.parseToJsonElement(s ?: "{}") as JsonObject
        fun str(k: String) = (o[k] as? JsonPrimitive)?.contentOrNull
        AdultSceneStyle(str("perspective"), (o["balance"] as? JsonPrimitive)?.intOrNull, str("pace"), str("length"),
            (o["continuity"] as? JsonPrimitive)?.booleanOrNull ?: true)
    }.getOrDefault(AdultSceneStyle())
}
