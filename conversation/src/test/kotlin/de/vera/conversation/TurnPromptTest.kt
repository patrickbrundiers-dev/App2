package de.vera.conversation

import de.vera.ai.engine.SamplingParams
import de.vera.ai.prompt.CharacterBrief
import de.vera.ai.prompt.PromptBuilder
import de.vera.core.model.ConversationKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** ADR-047 Schritt 2: jeder Block landet an seinem festen Platz. */
class TurnPromptTest {
    private fun frame(kind: ConversationKind = ConversationKind.COMPANION) = TurnPrompt.Frame(
        "r", SidePrompts.Frame(CharacterBrief("Lena", "29"), "Patrick"), kind, "Café am Hafen", emptyList(), "Hallo", SamplingParams.CHAT_DEFAULT,
    )
    private val ctx = TurnContext(
        knownFacts = listOf("F"), relationshipLines = listOf("R"), moodLines = listOf("M"), modeInstructions = listOf("I"),
        diaryLines = listOf("D"), initiativeLines = listOf("N"), scenarioTurnLines = listOf("S"), knowledgeLines = listOf("K"),
        protectedLines = listOf("P"), characterLines = listOf("C"),
    )

    @Test fun blocksKeepTheirOrder() {
        val i = TurnPrompt.assemble(frame(), ctx)
        assertEquals(listOf("R", "M", "I"), i.modeInstructions, "Systemprompt: Beziehung, Stimmung, Modus")
        assertEquals(listOf("D", "N", "S", "K"), i.turnLines, "Zugkontext: Tagebuch, Initiative, Treffen, Wissen")
        assertEquals(listOf("F"), i.knownFacts)
        assertEquals(listOf("P"), i.protectedLines)
        assertEquals("Patrick", i.userAddress)
    }

    @Test fun sceneTextOnlyInRoleplay() {
        assertNull(TurnPrompt.assemble(frame(), ctx).scene)
        assertEquals("Café am Hafen", TurnPrompt.assemble(frame(ConversationKind.ROLEPLAY), ctx).scene)
    }

    @Test fun turnLinesStayOutOfSystemPrompt() {
        val req = PromptBuilder().build(TurnPrompt.assemble(frame(), ctx.copy(diaryLines = listOf("Tagebuchzeile XYZ")))).request
        assertTrue("Tagebuchzeile XYZ" !in req.systemPrompt, "Zugkontext bleibt außerhalb des Systemprompts (Präfix-Cache)")
    }
}
