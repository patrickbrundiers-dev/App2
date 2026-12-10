package de.vera.conversation

import de.vera.ai.engine.SamplingParams
import de.vera.ai.prompt.CharacterStyle
import de.vera.ai.prompt.PromptInput
import de.vera.core.model.ChatMessage
import de.vera.core.model.ConversationKind

/**
 * Alle Zeilen eines Chat-Zugs, nach Block getrennt (Audit 2026-12, ADR-047 Schritt 2).
 * Gefüllt im ChatViewModel aus Gedächtnis, Beziehung, Stimmung usw.; [TurnPrompt.assemble] legt fest, wo jeder Block
 * im Prompt landet. Neue Quellen (z. B. Gesprächszustand, Ereignisse) bekommen hier ein eigenes Feld.
 */
data class TurnContext(
    /** Bestätigte Fakten aus dem Gedächtnis. */
    val knownFacts: List<String> = emptyList(),
    /** Rolle und Beziehungsstand. */
    val relationshipLines: List<String> = emptyList(),
    /** Tagesstimmung. */
    val moodLines: List<String> = emptyList(),
    /** Modus, Nachklang, „langsamer“, Initiative des Erwachsenenbereichs. */
    val modeInstructions: List<String> = emptyList(),
    val diaryLines: List<String> = emptyList(),
    /** Ausgewogene Eigeninitiative (Szenario 1.0 Paket 3). */
    val initiativeLines: List<String> = emptyList(),
    /** Ereignisse des laufenden Treffens. */
    val scenarioTurnLines: List<String> = emptyList(),
    /** Weitergegebenes Wissen und Tagesablauf. */
    val knowledgeLines: List<String> = emptyList(),
    /** Block des laufenden Treffens (Systemprompt). */
    val scenarioLines: List<String> = emptyList(),
    val styleHints: List<String> = emptyList(),
    val characterLines: List<String> = emptyList(),
    val characterStyle: CharacterStyle = CharacterStyle(),
    /** Geschützter 18+-Block, nur in aktiver Szene. */
    val protectedLines: List<String> = emptyList(),
    val serious: Boolean = false,
    /** Chatverlauf 2.0 (ADR-048): Zeitlage, Wiederaufnahme, Bezug, höchstens ein offener Punkt ([ChatFlow]). */
    val conversationLines: List<String> = emptyList(),
    /** Chatverlauf 2.0 (ADR-048): Stilhinweise für diese Antwort ([StyleController]). */
    val styleLines: List<String> = emptyList(),
    /** Begleiterin 2.0 (ADR-050, B3): Jahrestag und gemeinsamer Moment, nur in der Begleiterin ([CompanionMode]). */
    val companionLines: List<String> = emptyList(),
)

object TurnPrompt {

    /** Wer ist im Gespräch, und worauf antwortet die Figur. */
    data class Frame(
        val requestId: String,
        val identity: SidePrompts.Frame,
        val kind: ConversationKind,
        val scene: String,
        val history: List<ChatMessage>,
        val userMessage: String,
        val sampling: SamplingParams,
    )

    /**
     * Baut den Prompt-Eingang einer normalen Antwort.
     * - Systemprompt-Zusätze: nur der Modus (ändert sich selten).
     * - Zugkontext (ändert sich je Nachricht): Gesprächslage (Zeit, Pause, Bezug, offener Punkt), Tagebuch, Initiative,
     *   Treffen-Ereignisse, Wissen, Beziehung, Stimmung, zuletzt Stilhinweise.
     * Chatverlauf 2.0 (ADR-048, Befund P1): Beziehung und Stimmung standen bis dahin im Systemprompt und änderten ihn fast
     * bei jeder Nachricht; im Zugkontext kann llama.cpp den Anfang des Prompts wiederverwenden.
     */
    fun assemble(frame: Frame, ctx: TurnContext): PromptInput = PromptInput(
        requestId = frame.requestId,
        character = frame.identity.character,
        kind = frame.kind,
        scene = frame.scene.takeIf { frame.kind == ConversationKind.ROLEPLAY },
        userAddress = frame.identity.userAddress,
        userGender = frame.identity.userGender,
        history = frame.history,
        userMessage = frame.userMessage,
        knownFacts = ctx.knownFacts,
        modeInstructions = ctx.modeInstructions,
        turnLines = ctx.conversationLines + ctx.diaryLines + ctx.companionLines + ctx.initiativeLines + ctx.scenarioTurnLines + ctx.knowledgeLines +
            ctx.relationshipLines + ctx.moodLines + ctx.styleLines,
        scenarioLines = ctx.scenarioLines,
        styleHints = ctx.styleHints,
        characterLines = ctx.characterLines,
        characterStyle = ctx.characterStyle,
        protectedLines = ctx.protectedLines,
        serious = ctx.serious,
        sampling = frame.sampling,
    )
}
