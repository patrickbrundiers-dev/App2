package de.vera.core.storage

import de.vera.core.model.ChatMessage
import de.vera.core.model.ChatRole
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Einfache Ablage des Chatverlaufs als JSON, bis die verschlüsselte Datenbank kommt (Gedächtnis Phase B).
 * Unbekannte Rollen und kaputte Einträge werden beim Lesen übersprungen statt die App abstürzen zu lassen.
 */
object ChatHistoryCodec {
    const val VERSION = 1
    private val json = Json

    data class Stored(val kind: String, val scene: String, val messages: List<ChatMessage>)

    fun encode(stored: Stored): String = json.encodeToString(
        JsonObject.serializer(),
        buildJsonObject {
            put("version", VERSION)
            put("kind", stored.kind)
            put("scene", stored.scene)
            put("messages", buildJsonArray {
                stored.messages.forEach { m -> add(buildJsonObject { put("role", m.role.name); put("text", m.text) }) }
            })
        },
    )

    fun decode(text: String): Stored? = runCatching {
        val o = json.parseToJsonElement(text).jsonObject
        val messages = (o["messages"] as? JsonArray).orEmpty().mapNotNull { el ->
            runCatching {
                val m = el.jsonObject
                ChatMessage(ChatRole.valueOf(m["role"]!!.jsonPrimitive.content), m["text"]!!.jsonPrimitive.content)
            }.getOrNull()
        }
        Stored(o["kind"]?.jsonPrimitive?.content.orEmpty(), o["scene"]?.jsonPrimitive?.content.orEmpty(), messages)
    }.getOrNull()
}
