package de.vera.ai.voice

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.test.assertContentEquals

class VoiceTest {
    @Test fun onlySpeechIsSpoken() {
        val s = SpeechText.spoken("*lächelt dich an* ((Er sieht müde aus.)) Hey, schön dich zu sehen! 😊 **Wirklich**.")
        assertEquals("Hey, schön dich zu sehen! Wirklich.", s)
    }

    @Test fun sentencesSplitAndLongOnesBreakAtCommas() {
        assertEquals(listOf("Hallo.", "Wie geht es dir?", "Gut!"), SpeechText.sentences("Hallo. Wie geht es dir? Gut!"))
        val long = (1..30).joinToString(", ") { "Teil $it" } + "."
        val parts = SpeechText.sentences(long, maxChars = 50)
        assertTrue(parts.size > 1 && parts.all { it.length <= 50 }, parts.toString())
    }

    @Test fun moodFromActionCues() {
        assertEquals(VoiceMood.WHISPER, MoodDetector.detect("*flüstert dir ins Ohr* Ich bin da."))
        assertEquals(VoiceMood.SAD, MoodDetector.detect("*seufzt leise* Das tut mir so leid für dich."))
        assertEquals(VoiceMood.HAPPY, MoodDetector.detect("*lacht* Das ist ja witzig."))
        assertEquals(VoiceMood.NEUTRAL, MoodDetector.detect("Morgen ist Dienstag."))
        assertEquals(VoiceMood.TENDER, MoodDetector.detect("Ich bin bei dir.", "SENSUAL"))
        assertEquals(VoiceMood.EXCITED, MoodDetector.detect("Echt jetzt! Das ist der Hammer! Los!"))
    }

    @Test fun stylesAreGentleAndBounded() {
        for (m in VoiceMood.values()) {
            val s = VoiceStyle.of(m)
            assertTrue(s.speed in 0.8f..1.2f && s.pitch in 0.9f..1.1f && s.volume in 0.5f..1f, "$m $s")
        }
    }

    private val config = """
        {"dataset":"lila","audio":{"sample_rate":22050,"quality":"high"},"espeak":{"voice":"de"},
         "language":{"code":"de_DE","name_english":"German"},"num_speakers":1,
         "phoneme_id_map":{"_":[0],"^":[1],"$":[2]," ":[3],"a":[14]}}
    """.trimIndent()

    @Test fun parsesPiperConfigAndBuildsTokens() {
        val info = PiperVoice.parseConfig(config, "x")
        assertEquals("lila", info.name)
        assertEquals(22050, info.sampleRate)
        assertEquals("de", info.espeakVoice)
        assertEquals("_ 0\n^ 1\n$ 2\n  3\na 14\n", info.tokens)
        assertEquals("piper", info.metadata["comment"])
    }

    @Test fun rejectsForeignOrBrokenConfig() {
        assertFailsWith<PiperVoice.InvalidVoice> { PiperVoice.parseConfig("{}", "x") }
        assertFailsWith<PiperVoice.InvalidVoice> { PiperVoice.parseConfig(config.replace("\"voice\":\"de\"", "\"voice\":\"en-us\""), "x") }
        assertFailsWith<PiperVoice.InvalidVoice> { PiperVoice.parseConfig("kein json", "x") }
    }

    @Test fun metadataTailIsValidProtobuf() {
        // Feld 14, Länge-begrenzt: Tag 0x72; Eintrag {1:"a", 2:"b"} = 0A 01 61 12 01 62
        assertContentEquals(byteArrayOf(0x72, 6, 0x0A, 1, 0x61, 0x12, 1, 0x62), PiperVoice.metadataTail(mapOf("a" to "b")))
        // Längen über 127 brauchen ein mehrbytiges varint.
        val long = PiperVoice.metadataTail(mapOf("k" to "v".repeat(200)))
        assertEquals(0x72, long[0].toInt())
        assertTrue(long[1].toInt() and 0x80 != 0)
    }
}
