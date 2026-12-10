package de.vera.conversation

import de.vera.core.model.ChatMessage
import de.vera.ai.prompt.CharacterBrief
import de.vera.ai.prompt.CharacterStyle
import de.vera.ai.prompt.PromptInput
import de.vera.ai.prompt.UserGender
import de.vera.core.model.ConversationKind

/**
 * Die Nebenwege zum Modell neben der normalen Antwort (Audit 2026-12, T02; ADR-047 Schritt 3).
 *
 * Regel: Was du als Nachricht der Figur siehst (Benachrichtigung, Chat-Einstieg, Treffen-Eröffnung), bekommt
 * denselben Identitätsblock wie der Chat: Steckbrief, kompiliertes Profil, Stil, Anrede. Interne Zusammenfassungen
 * (Tagebuch, Szenenstand, „Szene merken“, Treffen-Zusammenfassung) bekommen nur den Steckbrief, nie Profil, Anrede,
 * Szenen- oder 18+-Blöcke.
 */
object SidePrompts {

    enum class Path(val userVisible: Boolean, val kind: ConversationKind) {
        PROACTIVE(true, ConversationKind.COMPANION),
        OPENING(true, ConversationKind.COMPANION),
        MEETUP_OPENING(true, ConversationKind.ROLEPLAY),
        DIARY(false, ConversationKind.NORMAL),
        SCENE_SUMMARY(false, ConversationKind.NORMAL),
        SCENE_STATE(false, ConversationKind.NORMAL),
        BACKGROUND(false, ConversationKind.NORMAL),
    }

    /** Identität der Figur, wie sie im Chat-Prompt steht. */
    data class Frame(
        val character: CharacterBrief,
        val userAddress: String? = null,
        val userGender: UserGender? = null,
        val characterLines: List<String> = emptyList(),
        val characterStyle: CharacterStyle = CharacterStyle(),
    )

    fun input(
        path: Path,
        requestId: String,
        frame: Frame,
        history: List<ChatMessage>,
        instruction: String,
        scenarioLines: List<String> = emptyList(),
    ): PromptInput {
        require(scenarioLines.isEmpty() || path == Path.MEETUP_OPENING) { "Szenenblock nur für die Treffen-Eröffnung" }
        return if (path.userVisible) PromptInput(
            requestId = requestId,
            character = frame.character,
            kind = path.kind,
            userAddress = frame.userAddress,
            userGender = frame.userGender,
            history = history,
            userMessage = instruction,
            characterLines = frame.characterLines,
            characterStyle = frame.characterStyle,
            scenarioLines = scenarioLines,
        ) else PromptInput(
            requestId = requestId,
            character = frame.character,
            kind = path.kind,
            history = history,
            userMessage = instruction,
        )
    }
}
