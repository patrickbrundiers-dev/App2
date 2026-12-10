package de.vera.conversation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Stilsteuerung (Chatverlauf 2.0 Phase C, ADR-048). */
class StyleControllerTest {
    private fun lines(answers: List<String>, user: String = "Heute war echt viel los bei der Arbeit und ich bin platt.", q: StyleController.Questions = StyleController.Questions.NORMAL) =
        StyleController.lines(StyleController.Input(answers, user, DialogueStateTracker.intent(user), q))

    @Test fun questionEndingStreakTriggersHint() {
        val asks = listOf("Oh je. Was war denn los?", "Verstehe. Und wie geht's dir jetzt?", "Hm. Hast du schon gegessen? 😊")
        assertTrue(lines(asks).any { "ohne Frage" in it })
        assertTrue(lines(listOf("Na gut.", "Schön.")).none { "ohne Frage" in it })
        assertTrue(lines(listOf("Klingt gut.", "Was machst du heute?"), q = StyleController.Questions.FEW).any { "ohne Frage" in it }, "zurückhaltende Figur früher")
        assertTrue(lines(asks.take(2), q = StyleController.Questions.MANY).none { "ohne Frage" in it }, "neugierige Figur später")
    }

    @Test fun repeatedOpener() {
        val a = listOf("Oh je, das ist hart.", "Na ja, kommt vor.", "Oh je, schon wieder?")
        assertTrue(lines(a).any { "„Oh je“" in it }, lines(a).toString())
    }

    @Test fun stockPhrase() {
        val a = listOf("Das klingt anstrengend. Ruh dich aus.", "Das klingt echt schön!", "Ok.")
        assertTrue(lines(a).any { "das klingt" in it })
    }

    @Test fun shortMessageGetsShortAnswerHint() {
        assertTrue(lines(emptyList(), user = "ok cool").any { "kurz" in it })
        assertTrue(lines(emptyList(), user = "Kannst du mir erklären, wie das geht?").none { "kurz" in it })
        assertTrue(StyleController.lines(StyleController.Input(emptyList(), "ok", fixedLength = true)).none { "kurz" in it })
    }

    @Test fun neverMoreThanThreeOwnHintsAndRepeatGuardStays() {
        val a = List(6) { "Oh je, das klingt wirklich anstrengend für dich heute. Was ist passiert?" }
        val l = lines(a, user = "jo")
        assertEquals(StyleController.MAX_LINES + 1, l.size, l.toString())
        assertTrue(l.last().startsWith("Diese Formulierungen"))
    }

    @Test fun emojiAfterQuestionCounts() {
        assertTrue(StyleController.endsWithQuestion("Und du? 😊"))
        assertTrue(!StyleController.endsWithQuestion("*fragt* Und du? ((hoffentlich gut)) Na dann."))
    }

    // Intimes Erleben L6: in Szenen nur Längenmischung.
    private fun w(n: Int) = List(n) { "wort" }.joinToString(" ")

    @Test fun sceneLengthNothingAtStart() {
        assertEquals(null, StyleController.sceneLengthLine(emptyList(), null))
        assertEquals(null, StyleController.sceneLengthLine(listOf(w(80)), "mittel"))
    }

    @Test fun sceneLengthTooLongIsShortened() {
        val line = StyleController.sceneLengthLine(listOf(w(200)), "kurz")
        assertTrue(line!!.contains("kürzer") && line.contains("40"))
    }

    @Test fun sceneLengthSameLengthGetsMixed() {
        assertTrue(StyleController.sceneLengthLine(listOf(w(100), w(95), w(110)), "mittel")!!.contains("kürzer"))
        assertTrue(StyleController.sceneLengthLine(listOf(w(40), w(42), w(38)), "lang")!!.contains("ausführlicher"))
        assertEquals(null, StyleController.sceneLengthLine(listOf(w(30), w(31), w(29)), "kurz"))
        assertEquals(null, StyleController.sceneLengthLine(listOf(w(30), w(90), w(60)), "mittel"))
    }
}
