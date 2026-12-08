package de.vera.ai.parser

import de.vera.core.model.DialogueMode
import de.vera.core.model.Emotion
import de.vera.core.model.Expression
import de.vera.core.model.Gesture
import de.vera.core.model.SpeakingStyle
import de.vera.core.model.ValidationIssue.Kind
import de.vera.core.model.VeraResponse
import de.vera.core.model.VeraState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class StreamingResponseParserTest {

    private data class Run(val events: List<ParserEvent>, val response: VeraResponse) {
        val states get() = events.filterIsInstance<ParserEvent.StateResolved>()
        val streamedText get() = events.filterIsInstance<ParserEvent.TextDelta>().joinToString("") { it.text }
        val kinds get() = response.issues.map { it.kind }
    }

    private fun parse(vararg chunks: String): Run {
        val p = StreamingResponseParser()
        val events = chunks.flatMap { p.feed(it) }.toMutableList()
        val (rest, response) = p.finish()
        events += rest
        return Run(events, response)
    }

    /** Zerlegt einen String in Chunks fester Größe, um Grenzfälle über Chunk-Grenzen zu testen. */
    private fun chunked(s: String, size: Int) = s.chunked(size).toTypedArray()

    private val valid =
        """{"schema_version":1,"dialogue_mode":"romantic","emotion":"happy","expression":"smile","gesture":"wave",""" +
            """"speaking_style":"playful","intensity":0.8,"text":"Na, da bist du ja wieder!"}"""

    @Test
    fun parsesValidResponse() {
        val r = parse(valid)
        assertEquals("Na, da bist du ja wieder!", r.response.text)
        assertEquals(
            VeraState(DialogueMode.ROMANTIC, Emotion.HAPPY, Expression.SMILE, Gesture.WAVE, SpeakingStyle.PLAYFUL, 0.8f),
            r.response.state,
        )
        assertTrue(r.response.issues.isEmpty(), "keine Issues erwartet: ${r.response.issues}")
    }

    @Test
    fun sameResultForEveryChunkSize() {
        val expected = parse(valid).response
        for (size in 1..valid.length) {
            val r = parse(*chunked(valid, size))
            assertEquals(expected, r.response, "Chunkgröße $size")
            assertEquals(expected.text, r.streamedText, "Chunkgröße $size")
        }
    }

    @Test
    fun stateIsEmittedExactlyOnceAndBeforeText() {
        val r = parse(*chunked(valid, 3))
        assertEquals(1, r.states.size)
        val firstState = r.events.indexOfFirst { it is ParserEvent.StateResolved }
        val firstText = r.events.indexOfFirst { it is ParserEvent.TextDelta }
        assertTrue(firstState < firstText)
        assertEquals(Emotion.HAPPY, r.states.single().state.emotion)
    }

    @Test
    fun unknownEnumValuesFallBackToDefaults() {
        val r = parse("""{"emotion":"furious","gesture":"dance","expression":"smile","text":"Hallo"}""")
        assertEquals(Emotion.NEUTRAL, r.response.state.emotion)
        assertEquals(Gesture.NONE, r.response.state.gesture)
        assertEquals(Expression.SMILE, r.response.state.expression)
        assertEquals(2, r.kinds.count { it == Kind.UNKNOWN_VALUE })
    }

    @Test
    fun unknownDialogueModeIsNoProposal() {
        val r = parse("""{"dialogue_mode":"explicit","text":"Hallo"}""")
        assertEquals(null, r.response.state.dialogueModeProposal)
        assertTrue(Kind.UNKNOWN_VALUE in r.kinds)
    }

    @Test
    fun unknownFieldsAndNestedValuesAreIgnored() {
        val r = parse("""{"command":"unity.exec","extra":{"a":[1,{"b":"}"}]},"emotion":"curious","text":"Echt?"}""")
        assertEquals("Echt?", r.response.text)
        assertEquals(Emotion.CURIOUS, r.response.state.emotion)
        assertEquals(2, r.kinds.count { it == Kind.UNKNOWN_FIELD })
    }

    @Test
    fun wrongTypesAreRejected() {
        val r = parse("""{"emotion":5,"intensity":"hoch","text":"x"}""")
        assertEquals(Emotion.NEUTRAL, r.response.state.emotion)
        assertEquals(VeraState.DEFAULT_INTENSITY, r.response.state.intensity)
        assertEquals(2, r.kinds.count { it == Kind.WRONG_TYPE })
    }

    @Test
    fun intensityOutOfRangeIsRejected() {
        val r = parse("""{"intensity":1.7,"text":"x"}""")
        assertEquals(VeraState.DEFAULT_INTENSITY, r.response.state.intensity)
        assertTrue(Kind.OUT_OF_RANGE in r.kinds)
    }

    @Test
    fun unsupportedSchemaVersionIsReportedButParsed() {
        val r = parse("""{"schema_version":2,"emotion":"sad","text":"Oh."}""")
        assertEquals(Emotion.SAD, r.response.state.emotion)
        assertTrue(Kind.UNSUPPORTED_VERSION in r.kinds)
    }

    @Test
    fun escapesIncludingUnicodeAcrossChunks() {
        val json = """{"text":"Zeile1\nZeile2 \"zitiert\" äß \\ Ende"}"""
        for (size in 1..json.length) {
            val r = parse(*chunked(json, size))
            assertEquals("Zeile1\nZeile2 \"zitiert\" äß \\ Ende", r.response.text, "Chunkgröße $size")
        }
    }

    @Test
    fun plainTextIsAcceptedWithDefaultState() {
        val r = parse("Hallo, ", "wie geht's?")
        assertEquals("Hallo, wie geht's?", r.response.text)
        assertEquals(VeraState.DEFAULT, r.response.state)
        assertTrue(Kind.NOT_JSON in r.kinds)
        assertEquals("Hallo, wie geht's?", r.streamedText)
    }

    @Test
    fun codeFenceIsSkipped() {
        val r = parse("```json\n", valid, "\n```")
        assertEquals("Na, da bist du ja wieder!", r.response.text)
        assertEquals(Emotion.HAPPY, r.response.state.emotion)
    }

    @Test
    fun truncatedJsonKeepsStreamedText() {
        val r = parse("""{"emotion":"happy","text":"Ich wollte gerade sa""")
        assertEquals("Ich wollte gerade sa", r.response.text)
        assertEquals(Emotion.HAPPY, r.response.state.emotion)
        assertTrue(Kind.MALFORMED_JSON in r.kinds)
    }

    @Test
    fun malformedJsonBeforeTextFallsBackToRawText() {
        val r = parse("""{"emotion" "happy", text: Hallo}""")
        assertTrue(Kind.MALFORMED_JSON in r.kinds)
        assertTrue(r.response.text.contains("Hallo"))
        assertEquals(VeraState.DEFAULT, r.response.state)
    }

    @Test
    fun malformedJsonAfterTextKeepsText() {
        val r = parse("""{"text":"Fertig." ### kaputt""", " und mehr")
        assertEquals("Fertig.", r.response.text)
        assertTrue(Kind.MALFORMED_JSON in r.kinds)
    }

    @Test
    fun overlongTextIsTruncated() {
        val long = "a".repeat(VeraResponse.MAX_TEXT_LENGTH + 100)
        val r = parse("""{"text":"$long"}""")
        assertEquals(VeraResponse.MAX_TEXT_LENGTH, r.response.text.length)
        assertTrue(Kind.OUT_OF_RANGE in r.kinds)
    }

    @Test
    fun emptyOutputGivesEmptyTextAndDefaultState() {
        val r = parse("   ")
        assertEquals("", r.response.text)
        assertEquals(VeraState.DEFAULT, r.response.state)
        assertIs<ParserEvent.StateResolved>(r.events.first())
    }

    @Test
    fun fieldsAfterTextStillValidateIntoFinalState() {
        val r = parse("""{"text":"Hi","emotion":"playful"}""")
        assertEquals(Emotion.NEUTRAL, r.states.single().state.emotion) // beim Textbeginn noch Standard
        assertEquals(Emotion.PLAYFUL, r.response.state.emotion)        // Endergebnis enthält das Feld
    }
}
