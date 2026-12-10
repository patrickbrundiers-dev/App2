package de.vera.conversation

import de.vera.ai.prompt.CharacterBrief
import de.vera.ai.prompt.CharacterStyle
import de.vera.ai.prompt.PromptBuilder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** T02: sichtbare Nebenwege sprechen mit derselben Identität wie der Chat, interne bekommen nur den Steckbrief. */
class SidePromptsTest {
    private val frame = SidePrompts.Frame(
        CharacterBrief("Lena", "29, Grafikerin"), userAddress = "Patrick",
        characterLines = listOf("Du bist ruhig und neugierig."), characterStyle = CharacterStyle(),
    )

    @Test fun userVisiblePathsCarryIdentity() {
        SidePrompts.Path.entries.filter { it.userVisible }.forEach { p ->
            val i = SidePrompts.input(p, "r", frame, emptyList(), "x")
            assertEquals(frame.characterLines, i.characterLines, p.name)
            assertEquals("Patrick", i.userAddress, p.name)
            val system = PromptBuilder().build(i).request.systemPrompt
            assertTrue("Du bist ruhig und neugierig." in system, "${p.name}: Profil im Systemprompt")
        }
    }

    @Test fun internalPathsCarryOnlyBrief() {
        SidePrompts.Path.entries.filterNot { it.userVisible }.forEach { p ->
            val i = SidePrompts.input(p, "r", frame, emptyList(), "x")
            assertTrue(i.characterLines.isEmpty() && i.userAddress == null && i.protectedLines.isEmpty() && i.scenarioLines.isEmpty(), p.name)
        }
    }

    @Test fun scenarioBlockOnlyForMeetupOpening() {
        assertEquals(listOf("Treffen"), SidePrompts.input(SidePrompts.Path.MEETUP_OPENING, "r", frame, emptyList(), "x", listOf("Treffen")).scenarioLines)
        assertFailsWith<IllegalArgumentException> { SidePrompts.input(SidePrompts.Path.PROACTIVE, "r", frame, emptyList(), "x", listOf("Treffen")) }
    }
}
