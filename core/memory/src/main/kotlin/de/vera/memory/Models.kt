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
    val profile: CharacterProfile = CharacterProfile(),
)

/**
 * Steckbrief eines Charakters (Wunsch Patrick 2026-12-09). Alle Felder freiwillig; Persönlichkeit steht weiter in
 * [CharacterRecord.description]. Fließt als kurzer Block in den Prompt, damit sie sich daran hält.
 */
data class CharacterProfile(
    val appearance: String = "",
    val origin: String = "",
    val job: String = "",
    val hobbies: String = "",
    /** Wie ihr euch kennt bzw. kennengelernt habt. */
    val backstory: String = "",
) {
    fun isEmpty(): Boolean = listOf(appearance, origin, job, hobbies, backstory).all { it.isBlank() }

    /** Prompt-Zeilen in Ich-Form-tauglicher Beschreibung; leere Felder fallen weg. Jedes Feld höchstens [MAX] Zeichen. */
    fun promptLines(age: Int?): List<String> {
        val parts = listOfNotNull(
            age?.let { "Alter: $it" },
            appearance.clip()?.let { "Aussehen: $it" },
            origin.clip()?.let { "Herkunft: $it" },
            job.clip()?.let { "Beruf: $it" },
            hobbies.clip()?.let { "Hobbys: $it" },
        )
        val lines = mutableListOf<String>()
        if (parts.isNotEmpty()) lines += "Dein Steckbrief (halte dich daran, erfinde nichts Widersprüchliches): " + parts.joinToString(". ") + "."
        backstory.clip()?.let { lines += "Wie ihr euch kennt: $it" }
        return lines
    }

    private fun String.clip(): String? = trim().replace(Regex("\\s+"), " ").takeIf { it.isNotEmpty() }?.let { if (it.length > MAX) it.take(MAX).trimEnd() + "…" else it }

    companion object { const val MAX = 300 }
}

data class StoredMessage(val messageId: String, val role: String, val text: String, val createdAt: Long, val intimacy: String = "NORMAL", val adultSceneId: String? = null)

data class ConversationRecord(
    val conversationId: String,
    val characterId: CharacterId,
    val kind: String,
    val scene: String,
    val windowStart: Int,
    val updatedAt: Long,
)

/** Eine Zeile der Chatübersicht (Navigation 2.0). Zeiten sind echte Nachrichtenzeiten, nichts geschätzt. */
data class ChatSummary(
    val characterId: CharacterId,
    val conversationId: String,
    val messageCount: Int,
    val lastText: String?,
    val lastFromUser: Boolean,
    /** Letzte Nachricht entstand in einer Nähe-Stufe über „normal“. */
    val lastIntimate: Boolean,
    val lastAt: Long?,
    /** Erste Nachricht über alle Gespräche der Figur. */
    val firstAt: Long?,
)
