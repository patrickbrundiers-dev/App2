package de.vera.ai.voice

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.contentOrNull

/**
 * Bereitet eine Piper-Stimme (.onnx + .onnx.json) für sherpa-onnx vor, ganz ohne Netz und ohne ONNX-Bibliothek:
 * sherpa-onnx erwartet Metadaten im Modell (sample_rate, n_speakers, language, comment=piper). Ein ONNX-Modell ist eine
 * Protobuf-Nachricht; wiederholte Felder dürfen am Ende angehängt werden. Deshalb hängen wir die Einträge
 * `metadata_props` (Feld 14) einfach an die kopierte Datei an. Dazu kommt `tokens.txt` aus der `phoneme_id_map`.
 */
object PiperVoice {
    data class Info(
        val name: String,
        val language: String,
        val espeakVoice: String,
        val sampleRate: Int,
        val speakers: Int,
        val quality: String?,
        val tokens: String,
    ) {
        val metadata: Map<String, String> get() = linkedMapOf(
            "model_type" to "vits",
            "comment" to "piper",
            "language" to language,
            "voice" to espeakVoice,
            "has_espeak" to "1",
            "n_speakers" to speakers.toString(),
            "sample_rate" to sampleRate.toString(),
        )
    }

    class InvalidVoice(message: String) : Exception(message)

    private val json = Json { ignoreUnknownKeys = true }

    fun parseConfig(configJson: String, fallbackName: String): Info {
        val root = runCatching { json.parseToJsonElement(configJson).jsonObject }.getOrElse { throw InvalidVoice("Die .json-Datei ist keine Piper-Stimmbeschreibung.") }
        val idMap = root["phoneme_id_map"]?.let { it as? JsonObject } ?: throw InvalidVoice("In der .json fehlt die Lautliste (phoneme_id_map).")
        val sampleRate = root["audio"]?.jsonObject?.get("sample_rate")?.jsonPrimitive?.intOrNull ?: throw InvalidVoice("In der .json fehlt die Abtastrate.")
        val espeak = root["espeak"]?.jsonObject?.get("voice")?.jsonPrimitive?.contentOrNull ?: throw InvalidVoice("In der .json fehlt die Sprache (espeak.voice).")
        val lang = root["language"]?.jsonObject
        val language = lang?.get("name_english")?.jsonPrimitive?.contentOrNull ?: "German"
        val speakers = root["num_speakers"]?.jsonPrimitive?.intOrNull ?: 1
        val dataset = root["dataset"]?.jsonPrimitive?.contentOrNull
        val quality = root["audio"]?.jsonObject?.get("quality")?.jsonPrimitive?.contentOrNull
        val tokens = buildString {
            for ((symbol, ids) in idMap) {
                val id = ids.jsonArray.firstOrNull()?.jsonPrimitive?.int ?: continue
                append(symbol).append(' ').append(id).append('\n')
            }
        }
        if (!espeak.startsWith("de")) throw InvalidVoice("Das ist keine deutsche Stimme (Sprache „$espeak“).")
        return Info(dataset ?: fallbackName, language, espeak, sampleRate, speakers, quality, tokens)
    }

    /** Protobuf-Bytes für die Metadaten-Einträge, die an die .onnx-Datei angehängt werden. */
    fun metadataTail(metadata: Map<String, String>): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        for ((k, v) in metadata) {
            val entry = field(1, k.toByteArray()) + field(2, v.toByteArray())
            out.write(field(14, entry))
        }
        return out.toByteArray()
    }

    private fun field(number: Int, payload: ByteArray): ByteArray = varint((number shl 3) or 2) + varint(payload.size) + payload

    private fun varint(value: Int): ByteArray {
        var n = value
        val out = java.io.ByteArrayOutputStream()
        while (true) {
            val b = n and 0x7f
            n = n ushr 7
            if (n != 0) out.write(b or 0x80) else { out.write(b); break }
        }
        return out.toByteArray()
    }
}
