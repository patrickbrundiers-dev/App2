package de.vera.ai.parser

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChatPreviewTest {
    @Test fun stripsRoleplayMarkupAndLineBreaks() {
        assertEquals("Hallo du! Wie war dein Tag?", ChatPreview.of("*lächelt* Hallo du!\n((Endlich))\nWie war dein Tag?", fromUser = false, intimate = false, unlocked = false))
    }

    @Test fun userMessageGetsPrefixAndKeepsStars() {
        assertEquals("Du: Gute Nacht *gähnt*", ChatPreview.of("Gute Nacht *gähnt*", fromUser = true, intimate = false, unlocked = false))
    }

    @Test fun actionOnlyAnswerStillShowsSomething() {
        assertEquals("nickt langsam", ChatPreview.of("*nickt langsam*", fromUser = false, intimate = false, unlocked = false))
    }

    @Test fun longTextIsClipped() {
        val p = ChatPreview.of("a".repeat(500), fromUser = false, intimate = false, unlocked = false)
        assertEquals(ChatPreview.MAX_LENGTH, p.length)
        assertTrue(p.endsWith("…"))
    }

    @Test fun intimateHiddenUnlessUnlocked() {
        assertEquals(ChatPreview.PRIVATE, ChatPreview.of("geheim", fromUser = false, intimate = true, unlocked = false))
        assertEquals(ChatPreview.PRIVATE, ChatPreview.of("geheim", fromUser = true, intimate = true, unlocked = false))
        assertEquals("geheim", ChatPreview.of("geheim", fromUser = false, intimate = true, unlocked = true))
    }

    @Test fun emptyCases() {
        assertEquals(ChatPreview.EMPTY, ChatPreview.of(null, fromUser = false, intimate = false, unlocked = false))
        assertEquals(ChatPreview.EMPTY, ChatPreview.of("  \n ", fromUser = false, intimate = false, unlocked = false))
    }
}
