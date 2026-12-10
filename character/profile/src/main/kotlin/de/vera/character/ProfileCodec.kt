package de.vera.character

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

/**
 * Eine Figur zum Exportieren, Importieren, Duplizieren und als gespeicherte Version.
 * Enthält bewusst **kein** Gedächtnis, keinen Verlauf, keine Bilder und nichts aus dem geschützten 18+-Bereich.
 */
data class PortableCharacter(
    val name: String,
    val age: Int?,
    val description: String,
    val userAddress: String? = null,
    val appearance: String = "",
    val origin: String = "",
    val job: String = "",
    val hobbies: String = "",
    val backstory: String = "",
    val settings: CharacterSettings = CharacterSettings(),
)

sealed interface ImportResult {
    /** [notes]: was beim Import angepasst wurde (unbekannte Felder verworfen, Texte gekürzt …). */
    data class Ok(val character: PortableCharacter, val notes: List<String>) : ImportResult
    data class Failed(val reason: String) : ImportResult
}

/** Dateiformat „vera-figur“ (JSON). Endung in der App: `.vera-figur`. */
object ProfileCodec {
    const val FORMAT = "vera-figur"
    const val VERSION = 1
    private const val MAX_FIELD = 300
    /** Größte Importdatei (Zeichen); größere werden abgewiesen statt abgeschnitten. */
    const val MAX_FILE_CHARS = 256 * 1024
    private const val MAX_DESCRIPTION = 2000
    private val json = Json { prettyPrint = true }

    fun encode(c: PortableCharacter): String = json.encodeToString(JsonObject.serializer(), toJson(c))

    fun encodeSettings(s: CharacterSettings): String = Json.encodeToString(JsonObject.serializer(), settingsJson(s))

    fun decodeSettings(text: String): CharacterSettings =
        runCatching { readSettings(Json.parseToJsonElement(text).jsonObject, mutableListOf()) }.getOrDefault(CharacterSettings())

    fun toJson(c: PortableCharacter): JsonObject = buildJsonObject {
        put("format", FORMAT)
        put("version", VERSION)
        put("name", c.name)
        if (c.age != null) put("age", c.age) else put("age", JsonNull)
        put("description", c.description)
        c.userAddress?.let { put("userAddress", it) }
        put("appearance", c.appearance)
        put("origin", c.origin)
        put("job", c.job)
        put("hobbies", c.hobbies)
        put("backstory", c.backstory)
        put("settings", settingsJson(c.settings))
    }

    private fun settingsJson(s: CharacterSettings): JsonObject = buildJsonObject {
        put("schema", CharacterSettings.SCHEMA_VERSION)
        s.presetId?.let { put("preset", it) }
        if (s.friendshipOnly) put("friendshipOnly", true)
        if (s.adultLocked) put("adultLocked", true)
        put("values", buildJsonArray {
            s.values.values.sortedBy { it.key }.forEach { v ->
                add(buildJsonObject {
                    put("key", v.key)
                    put("values", buildJsonArray { v.values.forEach { add(it) } })
                    put("source", v.source.name)
                    put("enabled", v.enabled)
                })
            }
        })
        put("rules", buildJsonArray {
            s.rules.forEach { r ->
                add(buildJsonObject {
                    put("id", r.id); put("trigger", r.trigger); put("behavior", r.behavior)
                    put("frequency", r.frequency.name); put("exceptions", r.exceptions); put("priority", r.priority)
                    put("source", r.source.name); put("enabled", r.enabled)
                })
            }
        })
    }

    /**
     * Liest eine Datei. Unbekannte Felder und Schlüssel werden verworfen, Werte auf erlaubte Optionen geklemmt,
     * Texte gekürzt. Ein Alter unter 18 wird abgelehnt (Master §19.2), nie still geändert.
     */
    fun decode(text: String): ImportResult {
        if (text.isBlank()) return ImportResult.Failed("Die Datei ist leer.")
        if (text.length > MAX_FILE_CHARS) return ImportResult.Failed("Die Datei ist zu groß für eine Figur (höchstens 256 KB).")
        val root = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrElse {
            return ImportResult.Failed(
                if (text.contains(FORMAT)) "Die Datei ist beschädigt oder unvollständig. Bitte neu exportieren." else "Dateiformat nicht unterstützt: Das ist keine VERA-Figur.",
            )
        }
        if (root.str("format") != FORMAT) return ImportResult.Failed("Dateiformat nicht unterstützt: Das ist keine VERA-Figur.")
        val version = (root["version"] as? JsonPrimitive)?.intOrNull ?: return ImportResult.Failed("Die Datei hat keine gültige Versionsangabe.")
        if (version > VERSION) return ImportResult.Failed("Die Datei stammt aus einer neueren VERA-Version. Bitte die App aktualisieren.")
        if (version < 1) return ImportResult.Failed("Die Datei hat keine gültige Versionsangabe.")
        val notes = mutableListOf<String>()
        val nameEl = root["name"]
        if (nameEl != null && (nameEl as? JsonPrimitive)?.isString != true) return ImportResult.Failed("Der Name ist kein Text.")
        val name = root.str("name")?.trim()?.take(60).orEmpty()
        if (name.isBlank()) return ImportResult.Failed("Die Figur hat keinen Namen.")
        val ageEl = root["age"]
        val age = if (ageEl == null || ageEl is JsonNull) null else (ageEl as? JsonPrimitive)?.intOrNull
            ?: return ImportResult.Failed("Das Alter ist keine Zahl.")
        if (age != null && age < 18) return ImportResult.Failed("Figuren müssen erwachsen sein (mindestens 18).")
        fun field(key: String, max: Int = MAX_FIELD): String {
            val el = root[key]
            if (el != null && el !is JsonNull && (el as? JsonPrimitive)?.isString != true) { notes += "„$key“ ist kein Text und wurde ignoriert."; return "" }
            val v = root.str(key)?.trim().orEmpty()
            if (v.length > max) notes += "„$key“ wurde gekürzt."
            return v.take(max)
        }
        val settingsEl = root["settings"]
        if (settingsEl != null && settingsEl !is JsonNull && settingsEl !is JsonObject) notes += "Einstellungen waren unlesbar und wurden ignoriert."
        val settingsObj = settingsEl as? JsonObject
        val schema = settingsObj?.get("schema")?.let { (it as? JsonPrimitive)?.intOrNull }
        if (schema != null && schema > CharacterSettings.SCHEMA_VERSION) {
            return ImportResult.Failed("Die Einstellungen stammen aus einer neueren VERA-Version. Bitte die App aktualisieren.")
        }
        val settings = settingsObj?.let { readSettings(it, notes) } ?: CharacterSettings()
        return ImportResult.Ok(
            PortableCharacter(
                name = name, age = age, description = field("description", MAX_DESCRIPTION),
                userAddress = root.str("userAddress")?.trim()?.take(40)?.ifBlank { null },
                appearance = field("appearance"), origin = field("origin"), job = field("job"), hobbies = field("hobbies"), backstory = field("backstory"),
                settings = settings,
            ),
            notes,
        )
    }

    private fun readSettings(o: JsonObject, notes: MutableList<String>): CharacterSettings {
        val values = mutableMapOf<String, TraitValue>()
        if (o["values"] != null && o["values"] !is JsonArray) notes += "Eigenschaften waren unlesbar und wurden ignoriert."
        if (o["rules"] != null && o["rules"] !is JsonArray) notes += "Regeln waren unlesbar und wurden ignoriert."
        (o["values"] as? JsonArray).orEmpty().forEach { el ->
            val v = el as? JsonObject ?: run { notes += "Ein unlesbarer Eintrag wurde übersprungen."; return@forEach }
            val key = v.str("key") ?: run { notes += "Ein Eintrag ohne Schlüssel wurde übersprungen."; return@forEach }
            val def = Catalog.find(key)
            if (def == null) { notes += "Einstellung „${key.take(40)}“ unbekannt – wird ignoriert."; return@forEach }
            if (key in values) notes += "„${def.label}“ stand doppelt in der Datei; der letzte Wert gilt."
            val raw = (v["values"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            val clean = def.sanitize(raw)
            if (clean == null) { notes += "Ungültiger Wert für „${def.label}“ verworfen."; return@forEach }
            if (clean != raw) notes += "Wert für „${def.label}“ angepasst."
            values[key] = TraitValue(key, clean, enumOr(v.str("source"), Source.USER), v.bool("enabled") ?: true)
        }
        val rules = (o["rules"] as? JsonArray).orEmpty().mapNotNull { el ->
            val r = el as? JsonObject ?: return@mapNotNull null
            val trigger = r.str("trigger")?.trim()?.take(BehaviorRule.MAX_TEXT).orEmpty()
            val behavior = r.str("behavior")?.trim()?.take(BehaviorRule.MAX_TEXT).orEmpty()
            if (trigger.isEmpty() || behavior.isEmpty()) return@mapNotNull null
            BehaviorRule(
                id = r.str("id")?.take(64)?.ifBlank { null } ?: java.util.UUID.randomUUID().toString(),
                trigger = trigger, behavior = behavior,
                frequency = enumOr(r.str("frequency"), Frequency.USUALLY),
                exceptions = r.str("exceptions")?.trim()?.take(BehaviorRule.MAX_TEXT).orEmpty(),
                priority = ((r["priority"] as? JsonPrimitive)?.intOrNull ?: 3).coerceIn(1, 5),
                source = enumOr(r.str("source"), Source.USER),
                enabled = r.bool("enabled") ?: true,
            )
        }
        if (rules.size > BehaviorRule.MAX_RULES) notes += "Nur die ersten ${BehaviorRule.MAX_RULES} Regeln übernommen."
        val preset = o.str("preset")?.takeIf { Presets.find(it) != null }
        return CharacterSettings(preset, values, rules.take(BehaviorRule.MAX_RULES), friendshipOnly = o.bool("friendshipOnly") == true, adultLocked = o.bool("adultLocked") == true)
    }

    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
    private fun JsonObject.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.contentOrNull?.toBooleanStrictOrNull()
    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E = enumValues<E>().firstOrNull { it.name == name } ?: default
}
