package de.vera.memory

import de.vera.core.model.CharacterId

enum class MemoryType { FACT, PREFERENCE, EPISODE, STORY_EVENT, REFERENCE, SCENE }
enum class MemoryScope { USER_REAL, CHARACTER, SHARED_FICTION, BRANCH, INTIMATE_FICTION }
enum class SourceType { USER_EXPLICIT, USER_CORRECTION, ROLEPLAY, MODEL_INFERENCE, SYSTEM_EVENT }
enum class Confirmation { CONFIRMED, UNCONFIRMED, DISPUTED }
enum class MemoryStatus { ACTIVE, SUPERSEDED, ARCHIVED }
enum class Sensitivity { NORMAL, PERSONAL, INTIMATE_FICTION }

/** Herkunft wie in Master §16.3.1 (Werte wie `de.vera.core.model.Origin.wire`). */
enum class MemoryOrigin(val wire: String) {
    USER_STATED("user_stated"), ROLEPLAY_ESTABLISHED("roleplay_established"), CHARACTER_ASSUMED("character_assumed"),
    DERIVED("derived"), UNKNOWN_OR_CONFLICTING("unknown_or_conflicting");
    companion object { fun of(wire: String) = entries.first { it.wire == wire } }
}

data class MemoryItem(
    val memoryId: String,
    val characterId: CharacterId,
    val type: MemoryType,
    val scope: MemoryScope,
    val content: String,
    val normalizedKey: String,
    val sourceType: SourceType,
    val origin: MemoryOrigin,
    val sourceConversationId: String?,
    val sourceMessageId: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val confidence: Double,
    val confirmation: Confirmation,
    val sensitivity: Sensitivity,
    val importance: Double,
    val lastRetrievedAt: Long?,
    val retrievalCount: Int,
    val status: MemoryStatus,
) {
    val isIntimate: Boolean get() = scope == MemoryScope.INTIMATE_FICTION
}

/** Vorschlag für eine neue Erinnerung, bevor Regeln und Dublettenprüfung greifen (Detailplan §5). */
data class MemoryCandidate(
    val characterId: CharacterId,
    val type: MemoryType,
    val scope: MemoryScope,
    val content: String,
    /** Fachlicher Schlüssel, z. B. `user.name` oder `user.liebling.essen`. Gleicher Schlüssel = gleiche Aussage. */
    val key: String,
    val sourceType: SourceType,
    val origin: MemoryOrigin,
    val confirmation: Confirmation = Confirmation.UNCONFIRMED,
    val confidence: Double = 0.8,
    val importance: Double = 0.5,
    val sensitivity: Sensitivity = Sensitivity.NORMAL,
    val sourceConversationId: String? = null,
    val sourceMessageId: String? = null,
)

sealed interface ProposalResult {
    data class Inserted(val memoryId: String) : ProposalResult
    /** Gleiche Aussage existiert schon; nur Bestätigung/Zeitstempel aktualisiert. */
    data class Duplicate(val memoryId: String) : ProposalResult
    /** Gleicher Schlüssel, neuer Inhalt: alte Erinnerung ersetzt (Korrektur hat Vorrang, §7). */
    data class Superseded(val oldMemoryId: String, val newMemoryId: String) : ProposalResult
    data class Rejected(val reason: String) : ProposalResult
}

data class CharacterRecord(
    val id: CharacterId,
    val name: String,
    val description: String,
    val userAddress: String?,
    val avatarFile: String?,
    val age: Int?,
    val sortOrder: Int,
)

data class StoredMessage(val messageId: String, val role: String, val text: String, val createdAt: Long, val intimacy: String = "NORMAL")

data class ConversationRecord(
    val conversationId: String,
    val characterId: CharacterId,
    val kind: String,
    val scene: String,
    val windowStart: Int,
    val updatedAt: Long,
)
