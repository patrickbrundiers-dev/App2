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
        protectedLines = listOf("P"), characterLines = listOf("C"), conversationLines = listOf("G"), styleLines = listOf("Y"),
    )

    @Test fun blocksKeepTheirOrder() {
        val i = TurnPrompt.assemble(frame(), ctx)
        assertEquals(listOf("I"), i.modeInstructions, "Systemprompt: nur Modus")
        assertEquals(listOf("G", "D", "N", "S", "K", "R", "M", "Y"), i.turnLines, "Zugkontext: Gesprächslage, Tagebuch, Initiative, Treffen, Wissen, Beziehung, Stimmung, Stil")
        assertEquals(listOf("F"), i.knownFacts)
        assertEquals(listOf("P"), i.protectedLines)
        assertEquals("Patrick", i.userAddress)
    }

    @Test fun changingLinesDoNotTouchSystemPrompt() {
        val a = PromptBuilder().build(TurnPrompt.assemble(frame(), ctx)).request.systemPrompt
        val b = PromptBuilder().build(TurnPrompt.assemble(frame(), ctx.copy(relationshipLines = listOf("R2"), moodLines = listOf("M2"), styleLines = listOf("Y2"), conversationLines = listOf("G2")))).request.systemPrompt
        assertEquals(a, b, "Beziehung, Stimmung, Stil und Gesprächslage ändern den Systemprompt nicht (ADR-048)")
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
