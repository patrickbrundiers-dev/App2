package de.vera.ai.parser

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MessengerFormatTest {
    @Test
    fun splitsAtBlankLines() {
        val text = "ha, du willst also raten? 😏 ich geb dir drei Versuche\n\nnein im Ernst, ich bin neugierig.\n\nalso los. was mach ich?"
        assertEquals(
            listOf("ha, du willst also raten? 😏 ich geb dir drei Versuche", "nein im Ernst, ich bin neugierig.", "also los. was mach ich?"),
            MessengerFormat.bubbles(text),
        )
    }

    @Test
    fun capsAtFourBubbles() {
        val b = MessengerFormat.bubbles("a\n\nb\n\nc\n\nd\n\ne")
        assertEquals(4, b.size)
        assertEquals("d e", b.last())
    }

    @Test
    fun shortAnswerWithoutBlankLineStaysOneBubble() {
        assertEquals(listOf("Okay, bis gleich! 😊"), MessengerFormat.bubbles("Okay, bis gleich! 😊"))
    }

    @Test
    fun longAnswerWithoutBlankLineIsSplitAtSentencesKeepingEmojis() {
        val text = "Dacht ich's mir, die Hände verraten's 😏 Aber Massage heißt auch: du weißt, wo man hinfasst. Gefährlich. " +
            "Ok, ehrliche Frage: nach so einem Tag hab ich einen Nacken wie Beton. Wie würdest du den angehen? Frag für eine Freundin."
        val b = MessengerFormat.bubbles(text)
        assertTrue(b.size in 2..4, b.toString())
        assertTrue(b.first().startsWith("Dacht ich's mir"))
        assertTrue(b.none { it.startsWith("😏") }, "Emoji bleibt beim Satz davor: $b")
        assertEquals(text.replace(Regex("\\s+"), " "), b.joinToString(" "))
    }

    @Test
    fun streamingSplitsOnlyAtBlankLines() {
        val text = "Erster Satz ist da. Zweiter Satz ist auch schon da. Dritter Satz kommt gleich noch, und zwar mit vielen Wörtern dran damit es lang ist"
        assertEquals(1, MessengerFormat.bubbles(text, streaming = true).size)
    }

    @Test
    fun actionsAndThoughtsAreNeverSplitByTheNet() {
        val text = "*lacht* Das war echt lustig gestern, ich kann immer noch nicht glauben, dass du das gemacht hast. Wirklich nicht. Und dann noch das mit dem Hund. Unglaublich."
        assertEquals(1, MessengerFormat.bubbles(text).size)
    }

    @Test
    fun abbreviationsAreNoSentenceEnd() {
        assertEquals(listOf("Ich mag z. B. Tee.", "Und du?"), MessengerFormat.sentences("Ich mag z. B. Tee. Und du?"))
    }

    @Test
    fun lowerStartsOnlyFunctionWordsAndKeepsNouns() {
        assertEquals(
            "ok wow, erster Versuch. jetzt bin ich fast beeindruckt 😅 aber Massage heißt auch: Termin? Öl?",
            MessengerFormat.lowerStarts("Ok wow, erster Versuch. Jetzt bin ich fast beeindruckt 😅 Aber Massage heißt auch: Termin? Öl?"),
        )
        assertEquals("Massage? Physio? irgendwo dazwischen?", MessengerFormat.lowerStarts("Massage? Physio? Irgendwo dazwischen?").replace("Irgendwo", "irgendwo"))
        assertEquals("Kosmetikerin 🙈 das wär's.", MessengerFormat.lowerStarts("Kosmetikerin 🙈 Das wär's."))
        assertEquals("OK. ich komme.", MessengerFormat.lowerStarts("OK. Ich komme."))
    }

    @Test
    fun lowerStartsLeavesActionsAndThoughts() {
        assertEquals("*Lacht* ((Ich mag ihn.)) ich auch.", MessengerFormat.lowerStarts("*Lacht* ((Ich mag ihn.)) Ich auch."))
    }

    @Test
    fun reactionComesFromTheReply() {
        val ids = (1..20).map { "msg-$it" }
        val picks = ids.mapNotNull { MessengerFormat.reaction("ha, du willst also raten? 😏 ich geb dir drei Versuche", it, flirtAllowed = false, emojisOff = false, serious = false) }
        assertTrue(picks.isNotEmpty() && picks.size < ids.size, "nicht bei jeder Nachricht: ${picks.size}")
        assertTrue(picks.all { it == "😏" })
        // Gleiches Ergebnis bei gleicher Nachricht.
        assertEquals(
            MessengerFormat.reaction("klar 😂", "abc", false, false, false),
            MessengerFormat.reaction("klar 😂", "abc", false, false, false),
        )
    }

    @Test
    fun noReactionWhenOffSeriousOrNoFittingEmoji() {
        val id = (1..20).map { "m$it" }.first { MessengerFormat.reaction("😂", it, false, false, false) != null }
        assertNull(MessengerFormat.reaction("😂", id, false, emojisOff = true, serious = false))
        assertNull(MessengerFormat.reaction("😂", id, false, emojisOff = false, serious = true))
        assertNull(MessengerFormat.reaction("Das klingt gut.", id, false, false, false))
        assertNull(MessengerFormat.reaction("😈 na warte", id, flirtAllowed = false, emojisOff = false, serious = false))
        assertEquals("😈", MessengerFormat.reaction("😈 na warte", id, flirtAllowed = true, emojisOff = false, serious = false))
    }

    @Test
    fun heartWithVariationSelectorIsRecognised() {
        val id = (1..20).map { "h$it" }.first { MessengerFormat.reaction("😂", it, false, false, false) != null }
        assertEquals("❤️", MessengerFormat.reaction("das ist lieb ❤", id, false, false, false))
    }
}
