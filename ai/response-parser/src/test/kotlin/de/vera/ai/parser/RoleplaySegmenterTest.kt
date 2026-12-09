package de.vera.ai.parser

import de.vera.ai.parser.RoleplaySegmenter.Segment
import de.vera.ai.parser.RoleplaySegmenter.Segment.Kind.ACTION
import de.vera.ai.parser.RoleplaySegmenter.Segment.Kind.SPEECH
import de.vera.ai.parser.RoleplaySegmenter.Segment.Kind.THOUGHT
import kotlin.test.Test
import kotlin.test.assertEquals

class RoleplaySegmenterTest {

    @Test
    fun plainFactualAnswerIsSingleSpeechSegment() {
        assertEquals(listOf(Segment(SPEECH, "Berlin hat etwa 3,7 Millionen Einwohner.")),
            RoleplaySegmenter.segment("Berlin hat etwa 3,7 Millionen Einwohner."))
    }

    @Test
    fun splitsActionThoughtAndSpeech() {
        val s = RoleplaySegmenter.segment("*lächelt leicht* Schön, dich zu sehen. ((Er wirkt müde.)) Alles gut?")
        assertEquals(
            listOf(
                Segment(ACTION, "lächelt leicht"),
                Segment(SPEECH, "Schön, dich zu sehen."),
                Segment(THOUGHT, "Er wirkt müde."),
                Segment(SPEECH, "Alles gut?"),
            ), s,
        )
    }

    @Test
    fun speechOnlyDropsActionAndThought() {
        assertEquals("Hallo. Wie war dein Tag?",
            RoleplaySegmenter.speechOnly("*winkt* Hallo. ((endlich)) *setzt sich* Wie war dein Tag?"))
    }

    @Test
    fun unclosedMarkersStaySpeechSoNothingIsLost() {
        assertEquals(listOf(Segment(SPEECH, "*schaut aus dem Fenster und")),
            RoleplaySegmenter.segment("*schaut aus dem Fenster und"))
        assertEquals(listOf(Segment(SPEECH, "Na gut ((vielleicht")),
            RoleplaySegmenter.segment("Na gut ((vielleicht"))
    }

    @Test
    fun boldMarkdownIsNotTreatedAsAction() {
        assertEquals(listOf(Segment(SPEECH, "Das ist **wichtig**.")),
            RoleplaySegmenter.segment("Das ist **wichtig**."))
    }
}
