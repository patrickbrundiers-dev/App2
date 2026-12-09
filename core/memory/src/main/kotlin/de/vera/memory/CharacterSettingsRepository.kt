package de.vera.memory

import de.vera.character.BehaviorRule
import de.vera.character.Catalog
import de.vera.character.CharacterSettings
import de.vera.character.Frequency
import de.vera.character.ImportResult
import de.vera.character.PortableCharacter
import de.vera.character.ProfileCodec
import de.vera.character.Source
import de.vera.character.TraitValue
import de.vera.core.model.CharacterId
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.add

/**
 * Charaktereditor 2.0 (Schema v7): Eigenschaften, Wenn-Dann-Regeln und gespeicherte Versionen je Figur.
 * Alles hängt per CASCADE an `characters`, also strikt pro Figur getrennt und mit ihr gelöscht.
 * Der Export enthält nie Gedächtnis, Verlauf oder Bilder (siehe [PortableCharacter]).
 */
class CharacterSettingsRepository(private val db: SqlDb, private val clock: () -> Long = System::currentTimeMillis) {

    data class Version(val id: Long, val createdAt: Long, val label: String)

    fun get(id: CharacterId): CharacterSettings {
        val values = db.query("SELECT trait_key, trait_value, source, enabled FROM character_traits WHERE character_id = ?", id.value) { r ->
            val key = r.string(0)!!
            if (key == FRIENDSHIP_ONLY_KEY || key == ADULT_LOCKED_KEY) return@query null
            val def = Catalog.find(key) ?: return@query null
            val raw = runCatching { Json.parseToJsonElement(r.string(1)!!).jsonArray.mapNotNull { (it as? JsonPrimitive)?.contentOrNull } }.getOrDefault(emptyList())
            val clean = def.sanitize(raw) ?: return@query null
            TraitValue(key, clean, enumOr(r.string(2), Source.USER), r.long(3) != 0L)
        }.filterNotNull().associateBy { it.key }
        val rules = db.query(
            "SELECT rule_id, trigger_text, behavior, frequency, exceptions, priority, source, enabled FROM character_rules WHERE character_id = ? ORDER BY sort_order",
            id.value,
        ) { r ->
            BehaviorRule(
                r.string(0)!!, r.string(1)!!, r.string(2)!!, enumOr(r.string(3), Frequency.USUALLY), r.string(4).orEmpty(),
                r.long(5)!!.toInt(), enumOr(r.string(6), Source.USER), r.long(7) != 0L,
            )
        }
        val preset = db.query("SELECT preset_id FROM characters WHERE character_id = ?", id.value) { it.string(0) }.firstOrNull()
        return CharacterSettings(preset, values, rules, friendshipOnly = isFriendshipOnly(id), adultLocked = isAdultLocked(id))
    }

    /** Fest ohne Erwachsenenbereich (mitgelieferte Figur). */
    fun isAdultLocked(id: CharacterId): Boolean = hasLock(id, ADULT_LOCKED_KEY)

    private fun hasLock(id: CharacterId, key: String): Boolean =
        db.query("SELECT 1 FROM character_traits WHERE character_id = ? AND trait_key = ?", id.value, key) { 1 }.isNotEmpty()

    /** Fest „nur Freundschaft“ (mitgelieferte Figur). Liegt als reservierter Schlüssel in character_traits, ohne Migration. */
    fun isFriendshipOnly(id: CharacterId): Boolean =
        db.query("SELECT 1 FROM character_traits WHERE character_id = ? AND trait_key = ?", id.value, FRIENDSHIP_ONLY_KEY) { 1 }.isNotEmpty()

    /**
     * Speichert die Einstellungen vollständig (ersetzt die alten). Mit [versionLabel] wird zusätzlich der ganze Stand
     * der Figur als Version abgelegt; es bleiben die letzten [MAX_VERSIONS].
     */
    fun save(id: CharacterId, settings: CharacterSettings, versionLabel: String? = null, character: CharacterRecord? = null) = db.transaction {
        require(settings.rules.size <= BehaviorRule.MAX_RULES) { "Höchstens ${BehaviorRule.MAX_RULES} Regeln" }
        val now = clock()
        // Einmal gesetzt, bleibt der Schutz: Speichern ohne Flag (Editor, Wiederherstellen, alte Version) hebt ihn nie auf.
        val friendshipOnly = settings.friendshipOnly || isFriendshipOnly(id)
        val adultLocked = settings.adultLocked || isAdultLocked(id)
        db.execute("DELETE FROM character_traits WHERE character_id = ?", id.value)
        listOfNotNull(FRIENDSHIP_ONLY_KEY.takeIf { friendshipOnly }, ADULT_LOCKED_KEY.takeIf { adultLocked }).forEach { key ->
            db.execute(
                "INSERT INTO character_traits(character_id, trait_key, trait_value, source, enabled, updated_at) VALUES (?,?,?,?,?,?)",
                id.value, key, "[\"an\"]", Source.PRESET.name, 1L, now,
            )
        }
        db.execute("DELETE FROM character_rules WHERE character_id = ?", id.value)
        settings.values.values.forEach { v ->
            val def = Catalog.find(v.key) ?: return@forEach
            val clean = def.sanitize(v.values) ?: return@forEach
            db.execute(
                "INSERT INTO character_traits(character_id, trait_key, trait_value, source, enabled, updated_at) VALUES (?,?,?,?,?,?)",
                id.value, v.key, Json.encodeToString(JsonArray.serializer(), buildJsonArray { clean.forEach { add(it) } }), v.source.name, if (v.enabled) 1L else 0L, now,
            )
        }
        settings.rules.forEachIndexed { i, r ->
            db.execute(
                """INSERT INTO character_rules(character_id, rule_id, trigger_text, behavior, frequency, exceptions, priority, source, enabled, sort_order, updated_at)
                   VALUES (?,?,?,?,?,?,?,?,?,?,?)""",
                id.value, r.id, r.trigger.trim().take(BehaviorRule.MAX_TEXT), r.behavior.trim().take(BehaviorRule.MAX_TEXT), r.frequency.name,
                r.exceptions.trim().take(BehaviorRule.MAX_TEXT), r.priority.coerceIn(1, 5).toLong(), r.source.name, if (r.enabled) 1L else 0L, i.toLong(), now,
            )
        }
        db.execute("UPDATE characters SET preset_id = ? WHERE character_id = ?", settings.presetId, id.value)
        if (versionLabel != null && character != null) {
            db.execute(
                "INSERT INTO character_versions(character_id, created_at, label, snapshot) VALUES (?,?,?,?)",
                id.value, now, versionLabel, ProfileCodec.encode(character.toPortable(get(id))),
            )
            db.execute(
                """DELETE FROM character_versions WHERE character_id = ? AND id NOT IN
                   (SELECT id FROM character_versions WHERE character_id = ? ORDER BY created_at DESC, id DESC LIMIT $MAX_VERSIONS)""",
                id.value, id.value,
            )
        }
    }

    fun versions(id: CharacterId): List<Version> =
        db.query("SELECT id, created_at, label FROM character_versions WHERE character_id = ? ORDER BY created_at DESC, id DESC", id.value) {
            Version(it.long(0)!!, it.long(1)!!, it.string(2)!!)
        }

    /** Stellt eine gespeicherte Version wieder her (Profil und Einstellungen). Bild, Verlauf und Gedächtnis bleiben unberührt. */
    fun restore(id: CharacterId, versionId: Long, chat: ChatRepository): Boolean = db.transaction {
        val text = db.query("SELECT snapshot FROM character_versions WHERE character_id = ? AND id = ?", id.value, versionId) { it.string(0) }.firstOrNull()
            ?: return@transaction false
        val portable = (ProfileCodec.decode(text) as? ImportResult.Ok)?.character ?: return@transaction false
        val current = chat.character(id) ?: return@transaction false
        chat.upsertCharacter(current.withPortable(portable))
        save(id, portable.settings)
        true
    }

    /** Legt eine neue Figur aus einer importierten oder duplizierten Vorlage an (ohne Bild, Verlauf und Gedächtnis). */
    fun create(newId: CharacterId, portable: PortableCharacter, sortOrder: Int, chat: ChatRepository) = db.transaction {
        val record = CharacterRecord(newId, portable.name, portable.description, portable.userAddress, null, portable.age, sortOrder)
            .withPortable(portable)
        chat.upsertCharacter(record)
        save(newId, portable.settings, versionLabel = "Angelegt", character = record)
    }

    /**
     * Import als Aktualisierung einer bestehenden Figur (Charakter-System 4.0 §4.3): legt vorher den alten Stand als
     * Version „Vor Import“ ab, übernimmt Profil und Einstellungen in einer Transaktion. Bild, Verlauf, Gedächtnis,
     * Beziehung, Rolle und 18+-Bereich bleiben unberührt; Sperren bleiben (siehe [save]). false = Figur nicht gefunden.
     */
    fun replaceFrom(id: CharacterId, portable: PortableCharacter, chat: ChatRepository): Boolean = db.transaction {
        val current = chat.character(id) ?: return@transaction false
        val now = clock()
        db.execute(
            "INSERT INTO character_versions(character_id, created_at, label, snapshot) VALUES (?,?,?,?)",
            id.value, now, "Vor Import", ProfileCodec.encode(current.toPortable(get(id))),
        )
        val updated = current.withPortable(portable)
        chat.upsertCharacter(updated)
        save(id, portable.settings, versionLabel = "Import", character = updated)
        true
    }

    /** Dupliziert eine Figur: Profil und Einstellungen, nicht Bild, Verlauf, Gedächtnis oder Beziehung. */
    fun duplicate(from: CharacterId, newId: CharacterId, newName: String, sortOrder: Int, chat: ChatRepository): Boolean {
        val source = chat.character(from) ?: return false
        create(newId, source.toPortable(get(from)).copy(name = newName), sortOrder, chat)
        return true
    }

    companion object {
        const val MAX_VERSIONS = 10
        /** Reservierter Schlüssel, nicht im Katalog und nicht im Editor. */
        const val FRIENDSHIP_ONLY_KEY = "_schutz.nur_freundschaft"
        const val ADULT_LOCKED_KEY = "_schutz.kein_erwachsenenbereich"
        private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E = enumValues<E>().firstOrNull { it.name == name } ?: default
    }
}

fun CharacterRecord.toPortable(settings: CharacterSettings): PortableCharacter = PortableCharacter(
    name = name, age = age, description = description, userAddress = userAddress,
    appearance = profile.appearance, origin = profile.origin, job = profile.job, hobbies = profile.hobbies, backstory = profile.backstory,
    settings = settings,
)

/** Übernimmt Name, Alter, Text und Steckbrief; ID, Bild und Reihenfolge bleiben. */
fun CharacterRecord.withPortable(p: PortableCharacter): CharacterRecord = copy(
    name = p.name, age = p.age, description = p.description, userAddress = p.userAddress,
    profile = CharacterProfile(p.appearance, p.origin, p.job, p.hobbies, p.backstory),
)
