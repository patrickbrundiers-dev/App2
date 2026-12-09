package de.vera.core.model

/**
 * Kotlin-Abbild von `schemas/vera_response.v1.schema.json`.
 *
 * Jeder Enum-Wert trägt seinen Wire-Namen aus dem Schema. Ein Test
 * (`SchemaConsistencyTest`) stellt sicher, dass Schema und Enums übereinstimmen.
 */
interface WireEnum {
    val wire: String
}

/** Liefert den Enum-Wert zum Wire-Namen oder `null`, wenn der Wert nicht erlaubt ist. */
inline fun <reified E> wireValueOf(value: String?): E? where E : Enum<E>, E : WireEnum =
    if (value == null) null else enumValues<E>().firstOrNull { it.wire == value }

enum class DialogueMode(override val wire: String) : WireEnum {
    NEUTRAL("neutral"),
    FRIENDLY("friendly"),
    PLAYFUL_FLIRT("playful_flirt"),
    ROMANTIC("romantic"),
    SENSUAL_NON_EXPLICIT("sensual_non_explicit"),
    PAUSED("paused"),
}

enum class Emotion(override val wire: String) : WireEnum {
    NEUTRAL("neutral"),
    HAPPY("happy"),
    PLAYFUL("playful"),
    CURIOUS("curious"),
    THINKING("thinking"),
    LISTENING("listening"),
    SAD("sad"),
    AFFECTIONATE("affectionate"),
    SHY("shy"),
}

enum class Expression(override val wire: String) : WireEnum {
    NEUTRAL("neutral"),
    SMILE("smile"),
    LAUGH("laugh"),
    WINK("wink"),
    SHY_SMILE("shy_smile"),
    THOUGHTFUL("thoughtful"),
    SAD("sad"),
    SURPRISED("surprised"),
    ATTENTIVE("attentive"),
}

enum class Gesture(override val wire: String) : WireEnum {
    NONE("none"),
    WAVE("wave"),
    NOD("nod"),
    HEAD_TILT("head_tilt"),
    SHAKE_HEAD("shake_head"),
    HAND_ON_HEART("hand_on_heart"),
    SHRUG("shrug"),
}

enum class SpeakingStyle(override val wire: String) : WireEnum {
    CALM("calm"),
    PLAYFUL("playful"),
    WARM("warm"),
    TEASING("teasing"),
    CURIOUS("curious"),
    THOUGHTFUL("thoughtful"),
    EMPATHETIC("empathetic"),
}

/**
 * Validierter Zustand einer Antwort. Alle Felder haben sichere Standardwerte.
 *
 * [dialogueModeProposal] ist nur ein Vorschlag des Modells. Ob er gilt, entscheidet
 * ausschließlich der ConsentManager (Phase 3); er darf nie hochstufen.
 */
data class VeraState(
    val dialogueModeProposal: DialogueMode? = null,
    val emotion: Emotion = Emotion.NEUTRAL,
    val expression: Expression = Expression.NEUTRAL,
    val gesture: Gesture = Gesture.NONE,
    val speakingStyle: SpeakingStyle = SpeakingStyle.CALM,
    val intensity: Float = DEFAULT_INTENSITY,
) {
    companion object {
        const val DEFAULT_INTENSITY = 0.5f
        val DEFAULT = VeraState()
    }
}

/** Hinweis, warum ein Wert verworfen oder ersetzt wurde. Enthält bewusst keinen Gesprächstext. */
data class ValidationIssue(val field: String, val kind: Kind) {
    enum class Kind { UNKNOWN_VALUE, WRONG_TYPE, OUT_OF_RANGE, UNKNOWN_FIELD, UNSUPPORTED_VERSION, MALFORMED_JSON, NOT_JSON }
}

data class VeraResponse(
    val text: String,
    val state: VeraState = VeraState.DEFAULT,
    val issues: List<ValidationIssue> = emptyList(),
) {
    companion object {
        const val SCHEMA_VERSION = 1
        const val MAX_TEXT_LENGTH = 4000
    }
}

enum class ChatRole { USER, VERA }

data class ChatMessage(val role: ChatRole, val text: String)
