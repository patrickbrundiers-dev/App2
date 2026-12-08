package de.vera.core.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** Stellt sicher, dass das JSON-Schema und die Kotlin-Enums nicht auseinanderlaufen. */
class SchemaConsistencyTest {

    private val properties: JsonObject by lazy {
        val dir = System.getProperty("vera.schemaDir") ?: error("vera.schemaDir nicht gesetzt")
        val schema = Json.parseToJsonElement(File(dir, "vera_response.v1.schema.json").readText()).jsonObject
        schema.getValue("properties").jsonObject
    }

    private fun schemaEnum(field: String): List<String> =
        properties.getValue(field).jsonObject.getValue("enum").jsonArray.map { it.jsonPrimitive.content }

    private fun schemaDefault(field: String): String =
        properties.getValue(field).jsonObject.getValue("default").jsonPrimitive.content

    @Test fun dialogueModeMatchesSchema() = assertEquals(schemaEnum("dialogue_mode"), DialogueMode.entries.map { it.wire })
    @Test fun emotionMatchesSchema() = assertEquals(schemaEnum("emotion"), Emotion.entries.map { it.wire })
    @Test fun expressionMatchesSchema() = assertEquals(schemaEnum("expression"), Expression.entries.map { it.wire })
    @Test fun gestureMatchesSchema() = assertEquals(schemaEnum("gesture"), Gesture.entries.map { it.wire })
    @Test fun speakingStyleMatchesSchema() = assertEquals(schemaEnum("speaking_style"), SpeakingStyle.entries.map { it.wire })

    @Test
    fun defaultsMatchSchema() {
        val d = VeraState.DEFAULT
        assertEquals(schemaDefault("emotion"), d.emotion.wire)
        assertEquals(schemaDefault("expression"), d.expression.wire)
        assertEquals(schemaDefault("gesture"), d.gesture.wire)
        assertEquals(schemaDefault("speaking_style"), d.speakingStyle.wire)
        assertEquals(schemaDefault("intensity").toFloat(), d.intensity)
    }

    @Test
    fun wireValueOfRejectsUnknownValues() {
        assertEquals(Emotion.HAPPY, wireValueOf<Emotion>("happy"))
        assertEquals(null, wireValueOf<Emotion>("furious"))
        assertEquals(null, wireValueOf<Emotion>("HAPPY"))
        assertEquals(null, wireValueOf<Emotion>(null))
    }
}
