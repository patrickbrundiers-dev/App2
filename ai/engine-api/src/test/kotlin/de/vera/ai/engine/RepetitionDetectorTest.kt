package de.vera.ai.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RepetitionDetectorTest {
    private fun cut(t: String) = RepetitionDetector.loopCut(t)?.let { t.substring(0, it) }

    @Test fun befund_gerade_schleife() {
        val t = "Hallo! 😊 Ich bin gerade gerade gerade so gut, dass ich mich gerade " + "gerade ".repeat(40)
        assertEquals("Hallo! 😊 Ich bin gerade gerade gerade so gut, dass ich mich gerade", cut(t))
    }

    @Test fun satzschleife() {
        val t = "Klar. " + "Ich freue mich, dass du da bist. ".repeat(5)
        assertEquals("Klar. Ich freue mich, dass du da bist.", cut(t))
    }

    @Test fun zeichenschleife() {
        assertEquals("Oh!", cut("Oh" + "!".repeat(60)))
    }

    @Test fun normale_texte_bleiben() {
        assertNull(RepetitionDetector.loopCut("Ja, ja, ja, das kenne ich. Sehr, sehr gut sogar! *lacht* Und du?"))
        assertNull(RepetitionDetector.loopCut("Hallo! Wie geht es dir heute? Ich habe gerade Kaffee gemacht und denke an unser Gespräch von gestern."))
        assertNull(RepetitionDetector.loopCut("Nein nein nein nein, so nicht. Das habe ich wirklich nicht gemeint, ehrlich."))
    }
}
