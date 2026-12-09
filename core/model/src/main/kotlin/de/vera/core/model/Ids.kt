package de.vera.core.model

import java.util.UUID

/** Stabile IDs ab Schema v1 (ADR-014). Als Value-Klassen, damit sie nicht verwechselt werden können. */
@JvmInline
value class CharacterId(val value: String) {
    init { require(value.isNotBlank()) { "CharacterId darf nicht leer sein" } }
    companion object {
        /** ID des mitgelieferten Standardprofils VERA. */
        val VERA_DEFAULT = CharacterId("vera-default")
    }
}

@JvmInline
value class ConversationId(val value: String) {
    init { require(value.isNotBlank()) }
    companion object { fun new() = ConversationId(UUID.randomUUID().toString()) }
}

@JvmInline
value class BranchId(val value: String) {
    init { require(value.isNotBlank()) }
    companion object { fun new() = BranchId(UUID.randomUUID().toString()) }
}

@JvmInline
value class MessageId(val value: String) {
    init { require(value.isNotBlank()) }
    companion object { fun new() = MessageId(UUID.randomUUID().toString()) }
}

/**
 * Gesprächsart (Achse 1 aus `docs/PRODUCT_REQUIREMENTS.md` §2, ADR-013).
 * Unabhängig von Intimitätsstufe, Stimmung, Kanal und Proaktivität.
 */
enum class ConversationKind { NORMAL, COMPANION, ROLEPLAY }

/** Kanal (Achse 5). */
enum class Channel { TEXT, VOICE_NOTE, LIVE_VOICE }

/** Herkunft einer Information (§16.3.1, ADR-020). */
enum class Origin(override val wire: String) : WireEnum {
    USER_STATED("user_stated"),
    ROLEPLAY_ESTABLISHED("roleplay_established"),
    CHARACTER_ASSUMED("character_assumed"),
    DERIVED("derived"),
    UNKNOWN_OR_CONFLICTING("unknown_or_conflicting"),
}
