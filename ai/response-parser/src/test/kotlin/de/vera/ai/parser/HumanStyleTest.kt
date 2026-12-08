package de.vera.ai.parser

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HumanStyleTest {
    @Test
    fun findsMachinePhrases() {
        assertEquals(listOf("als KI", "Wie kann ich helfen"), HumanStyle.findMachinePhrases("Als KI habe ich dazu keine Meinung. Wie kann ich dir sonst helfen?"))
        assertEquals(listOf("keine Gefühle"), HumanStyle.findMachinePhrases("Ich habe keine echten Gefühle."))
        assertTrue(HumanStyle.findMachinePhrases("Oh nein, das klingt echt anstrengend. Magst du erzählen, was passiert ist?").isEmpty())
        assertTrue(HumanStyle.findMachinePhrases("*lächelt* Hey du.").isEmpty())
    }

    @Test
    fun polishRemovesServiceClosingAndMarkdownButKeepsActions() {
        assertEquals("Das klingt nach einem langen Tag.", HumanStyle.polish("Das klingt nach einem langen Tag. Gibt es sonst noch etwas, das ich für dich tun kann?"))
        assertEquals("*lacht* Ja, total!", HumanStyle.polish("*lacht* Ja, **total**! Ich hoffe, das hilft."))
        assertEquals("Okay", HumanStyle.polish("## Okay"))
    }

    @Test
    fun polishNeverEmptiesText() {
        assertEquals("Wie kann ich dir helfen?", HumanStyle.polish("Wie kann ich dir helfen?"))
    }
}
