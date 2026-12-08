package de.vera.ai.parser

import de.vera.core.model.DialogueMode
import de.vera.core.model.Emotion
import de.vera.core.model.Expression
import de.vera.core.model.Gesture
import de.vera.core.model.SpeakingStyle
import de.vera.core.model.ValidationIssue
import de.vera.core.model.ValidationIssue.Kind
import de.vera.core.model.VeraResponse
import de.vera.core.model.VeraState
import de.vera.core.model.wireValueOf

/** Ereignisse des Parsers, in dieser Reihenfolge: genau ein [StateResolved], beliebig viele [TextDelta]. */
sealed interface ParserEvent {
    /** Zustandsfelder sind bekannt (spätestens wenn der Text beginnt) – der Avatar kann reagieren. */
    data class StateResolved(val state: VeraState) : ParserEvent

    data class TextDelta(val text: String) : ParserEvent
}

/**
 * Inkrementeller Parser für das Antwortformat `vera_response` v1.
 *
 * - Erwartet ein flaches JSON-Objekt; Zustandsfelder sollten vor `text` stehen, damit der Text streamen kann.
 * - Unbekannte oder ungültige Werte werden verworfen und durch Standardwerte ersetzt ([ValidationIssue]).
 * - Antwortet das Modell nicht mit JSON, wird die Ausgabe als reiner Text mit Standardzustand behandelt.
 * - Kaputtes JSON bricht nie die Unterhaltung ab.
 *
 * Nicht thread-sicher; eine Instanz pro Antwort.
 */
class StreamingResponseParser {

    private enum class Mode { DETECT, JSON, PLAIN, DONE }

    private enum class Js {
        EXPECT_OBJECT_START, EXPECT_KEY_OR_END, IN_KEY, EXPECT_COLON, EXPECT_VALUE,
        IN_STRING_VALUE, IN_LITERAL, IN_NESTED, EXPECT_COMMA_OR_END, AFTER_END,
    }

    private var mode = Mode.DETECT
    private val detectBuffer = StringBuilder()
    private val rawInput = StringBuilder()

    private var js = Js.EXPECT_OBJECT_START
    private val key = StringBuilder()
    private var currentKey = ""
    private val stringValue = StringBuilder()
    private val literal = StringBuilder()
    private var escape = false
    private var unicodeDigits: StringBuilder? = null
    private var nestedDepth = 0
    private var nestedInString = false
    private var nestedEscape = false

    private var state = VeraState()
    private var stateEmitted = false
    private val text = StringBuilder()
    private var textTruncated = false
    private var objectClosed = false
    private val issues = mutableListOf<ValidationIssue>()

    private val pending = mutableListOf<ParserEvent>()
    private val pendingText = StringBuilder()

    fun feed(chunk: String): List<ParserEvent> {
        rawInput.append(chunk)
        for (c in chunk) {
            if (skipRestOfChunk) break
            consume(c)
        }
        skipRestOfChunk = false
        return drain()
    }

    /** Muss nach dem letzten Chunk aufgerufen werden. Liefert restliche Ereignisse und die validierte Antwort. */
    fun finish(): Pair<List<ParserEvent>, VeraResponse> {
        when (mode) {
            Mode.DETECT -> {
                // Nur Leerraum oder abgebrochener Codezaun: als reinen Text behandeln.
                switchToPlain(detectBuffer.toString().trim().removePrefix("```").trim())
            }
            Mode.JSON -> if (!objectClosed) addIssue("$", Kind.MALFORMED_JSON)
            else -> Unit
        }
        ensureStateEmitted()
        flushText()
        mode = Mode.DONE
        val finalText = text.toString().trim().removeSuffix("```").trimEnd()
        return drain() to VeraResponse(text = finalText, state = state, issues = issues.toList())
    }

    private fun drain(): List<ParserEvent> {
        flushText()
        val out = pending.toList()
        pending.clear()
        return out
    }

    private fun consume(c: Char) {
        when (mode) {
            Mode.DETECT -> detect(c)
            Mode.JSON -> json(c)
            Mode.PLAIN -> appendText(c)
            Mode.DONE -> Unit
        }
    }

    // ---- Erkennung: JSON oder reiner Text --------------------------------------------------

    private fun detect(c: Char) {
        detectBuffer.append(c)
        val s = detectBuffer.toString().trimStart()
        if (s.isEmpty()) return
        if (s.startsWith("```")) {
            // Codezaun (```json ...) überspringen, sobald die erste Zeile vollständig ist.
            val nl = s.indexOf('\n')
            if (nl < 0) return
            detectBuffer.setLength(0)
            val rest = s.substring(nl + 1)
            for (ch in rest) consume(ch)
            return
        }
        if ("```".startsWith(s)) return // könnte noch ein Codezaun werden
        if (s[0] == '{') {
            mode = Mode.JSON
            detectBuffer.setLength(0)
            for (ch in s) json(ch)
        } else {
            switchToPlain(s)
        }
    }

    private fun switchToPlain(initial: String) {
        mode = Mode.PLAIN
        detectBuffer.setLength(0)
        addIssue("$", Kind.NOT_JSON)
        ensureStateEmitted()
        for (ch in initial) appendText(ch)
    }

    // ---- JSON-Zustandsautomat ---------------------------------------------------------------

    private fun json(c: Char) {
        when (js) {
            Js.EXPECT_OBJECT_START -> when {
                c.isWhitespace() -> Unit
                c == '{' -> js = Js.EXPECT_KEY_OR_END
                else -> malformed()
            }
            Js.EXPECT_KEY_OR_END -> when {
                c.isWhitespace() || c == ',' -> Unit
                c == '"' -> { key.setLength(0); js = Js.IN_KEY }
                c == '}' -> closeObject()
                else -> malformed()
            }
            Js.IN_KEY -> readStringChar(c, key) { currentKey = key.toString(); js = Js.EXPECT_COLON }
            Js.EXPECT_COLON -> when {
                c.isWhitespace() -> Unit
                c == ':' -> js = Js.EXPECT_VALUE
                else -> malformed()
            }
            Js.EXPECT_VALUE -> when {
                c.isWhitespace() -> Unit
                c == '"' -> {
                    stringValue.setLength(0)
                    if (currentKey == "text") ensureStateEmitted()
                    js = Js.IN_STRING_VALUE
                }
                c == '{' || c == '[' -> { nestedDepth = 1; nestedInString = false; nestedEscape = false; js = Js.IN_NESTED }
                else -> { literal.setLength(0); literal.append(c); js = Js.IN_LITERAL }
            }
            Js.IN_STRING_VALUE -> readStringChar(c, if (currentKey == "text") null else stringValue) {
                onStringValue(currentKey, stringValue.toString())
                js = Js.EXPECT_COMMA_OR_END
            }
            Js.IN_LITERAL -> when {
                c == ',' -> { onLiteralValue(currentKey, literal.toString().trim()); js = Js.EXPECT_KEY_OR_END }
                c == '}' -> { onLiteralValue(currentKey, literal.toString().trim()); closeObject() }
                else -> literal.append(c)
            }
            Js.IN_NESTED -> skipNested(c)
            Js.EXPECT_COMMA_OR_END -> when {
                c.isWhitespace() -> Unit
                c == ',' -> js = Js.EXPECT_KEY_OR_END
                c == '}' -> closeObject()
                else -> malformed()
            }
            Js.AFTER_END -> Unit // Nachlauf (z. B. schließender Codezaun) wird ignoriert.
        }
    }

    /**
     * Liest ein Zeichen eines JSON-Strings inkl. Escapes (auch über Chunk-Grenzen).
     * Ist [target] `null`, wird das Zeichen als Antworttext gestreamt.
     */
    private inline fun readStringChar(c: Char, target: StringBuilder?, onEnd: () -> Unit) {
        val digits = unicodeDigits
        when {
            digits != null -> {
                digits.append(c)
                if (digits.length == 4) {
                    unicodeDigits = null
                    val code = digits.toString().toIntOrNull(16)
                    if (code == null) malformed() else emit(code.toChar(), target)
                }
            }
            escape -> {
                escape = false
                when (c) {
                    'n' -> emit('\n', target)
                    't' -> emit('\t', target)
                    'r' -> Unit
                    'b', 'f' -> Unit
                    'u' -> unicodeDigits = StringBuilder(4)
                    else -> emit(c, target) // \" \\ \/
                }
            }
            c == '\\' -> escape = true
            c == '"' -> onEnd()
            else -> emit(c, target)
        }
    }

    private fun emit(c: Char, target: StringBuilder?) {
        if (target != null) target.append(c) else appendText(c)
    }

    private fun skipNested(c: Char) {
        if (nestedInString) {
            when {
                nestedEscape -> nestedEscape = false
                c == '\\' -> nestedEscape = true
                c == '"' -> nestedInString = false
            }
            return
        }
        when (c) {
            '"' -> nestedInString = true
            '{', '[' -> nestedDepth++
            '}', ']' -> {
                nestedDepth--
                if (nestedDepth == 0) {
                    addIssue(currentKey, if (currentKey in KNOWN_FIELDS) Kind.WRONG_TYPE else Kind.UNKNOWN_FIELD)
                    js = Js.EXPECT_COMMA_OR_END
                }
            }
        }
    }

    private fun closeObject() {
        objectClosed = true
        js = Js.AFTER_END
        ensureStateEmitted()
    }

    private fun malformed() {
        addIssue("$", Kind.MALFORMED_JSON)
        if (text.isEmpty() && !stateEmitted) {
            // Noch kein Text erkannt: Rohausgabe als Text zeigen, statt die Antwort zu verlieren.
            val raw = rawInput.toString().trim()
            mode = Mode.PLAIN
            ensureStateEmitted()
            for (ch in raw) appendText(ch)
            skipRestOfChunk = true // Rest dieses Chunks ist in rawInput bereits enthalten
        } else {
            mode = Mode.DONE // Bisher gelesener Text bleibt erhalten, Rest wird verworfen.
        }
    }

    private var skipRestOfChunk = false

    // ---- Werte ------------------------------------------------------------------------------

    private fun onStringValue(field: String, value: String) {
        when (field) {
            "text" -> Unit // bereits gestreamt
            "dialogue_mode" -> state = state.copy(dialogueModeProposal = enumOrIssue<DialogueMode>(field, value))
            "emotion" -> enumOrIssue<Emotion>(field, value)?.let { state = state.copy(emotion = it) }
            "expression" -> enumOrIssue<Expression>(field, value)?.let { state = state.copy(expression = it) }
            "gesture" -> enumOrIssue<Gesture>(field, value)?.let { state = state.copy(gesture = it) }
            "speaking_style" -> enumOrIssue<SpeakingStyle>(field, value)?.let { state = state.copy(speakingStyle = it) }
            "schema_version", "intensity" -> addIssue(field, Kind.WRONG_TYPE)
            else -> addIssue(field, Kind.UNKNOWN_FIELD)
        }
    }

    private fun onLiteralValue(field: String, value: String) {
        when (field) {
            "schema_version" -> if (value.toIntOrNull() != VeraResponse.SCHEMA_VERSION) addIssue(field, Kind.UNSUPPORTED_VERSION)
            "intensity" -> {
                val f = value.toFloatOrNull()
                when {
                    f == null -> addIssue(field, Kind.WRONG_TYPE)
                    f !in 0f..1f || f.isNaN() -> addIssue(field, Kind.OUT_OF_RANGE)
                    else -> state = state.copy(intensity = f)
                }
            }
            in KNOWN_FIELDS -> if (value != "null") addIssue(field, Kind.WRONG_TYPE)
            else -> addIssue(field, Kind.UNKNOWN_FIELD)
        }
    }

    private inline fun <reified E> enumOrIssue(field: String, value: String): E?
        where E : Enum<E>, E : de.vera.core.model.WireEnum {
        val v = wireValueOf<E>(value)
        if (v == null) addIssue(field, Kind.UNKNOWN_VALUE)
        return v
    }

    // ---- Text & Ereignisse ------------------------------------------------------------------

    private fun appendText(c: Char) {
        ensureStateEmitted()
        if (text.length >= VeraResponse.MAX_TEXT_LENGTH) {
            if (!textTruncated) {
                textTruncated = true
                addIssue("text", Kind.OUT_OF_RANGE)
            }
            return
        }
        text.append(c)
        pendingText.append(c)
    }

    private fun flushText() {
        if (pendingText.isNotEmpty()) {
            pending += ParserEvent.TextDelta(pendingText.toString())
            pendingText.setLength(0)
        }
    }

    private fun ensureStateEmitted() {
        if (!stateEmitted) {
            stateEmitted = true
            pending += ParserEvent.StateResolved(state)
        }
    }

    private fun addIssue(field: String, kind: Kind) {
        issues += ValidationIssue(field, kind)
    }

    private companion object {
        val KNOWN_FIELDS = setOf(
            "schema_version", "dialogue_mode", "emotion", "expression", "gesture", "speaking_style", "intensity", "text",
        )
    }
}
