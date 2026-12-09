package de.vera.character

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/** Eine eigene Vorlage (Charakter-Zentrale 3.0, Bereich „Profil und Daten“): nur Einstellungen, keine Person. */
data class OwnTemplate(val id: String, val name: String, val createdAt: Long, val settings: CharacterSettings)

/**
 * Speicherformat der eigenen Vorlagen. Liegt app-privat auf dem Gerät (keine Datenbank-Migration nötig).
 * Enthält nur Katalogwerte und Regeln, nie Name, Alter, Bilder, Verlauf oder Gedächtnis.
 */
object OwnTemplates {
    const val MAX = 30
    const val MAX_NAME = 40

    fun encode(list: List<OwnTemplate>): String = Json.encodeToString(JsonArray.serializer(), buildJsonArray {
        list.take(MAX).forEach { t ->
            add(buildJsonObject {
                put("id", t.id)
                put("name", t.name.take(MAX_NAME))
                put("createdAt", t.createdAt)
                put("settings", Json.parseToJsonElement(ProfileCodec.encodeSettings(t.settings.copy(presetId = null))))
            })
        }
    })

    /** Liest die Liste; kaputte Einträge werden übersprungen, nie die ganze Liste verworfen. */
    fun decode(text: String): List<OwnTemplate> = runCatching { Json.parseToJsonElement(text).jsonArray }.getOrNull().orEmpty().mapNotNull { e ->
        runCatching {
            val o = e.jsonObject
            OwnTemplate(
                id = o["id"]!!.jsonPrimitive.content,
                name = o["name"]!!.jsonPrimitive.content.trim().take(MAX_NAME).ifBlank { return@runCatching null },
                createdAt = o["createdAt"]?.jsonPrimitive?.longOrNull ?: 0L,
                settings = ProfileCodec.decodeSettings((o["settings"] as JsonObject).toString()),
            )
        }.getOrNull()
    }.take(MAX)
}
