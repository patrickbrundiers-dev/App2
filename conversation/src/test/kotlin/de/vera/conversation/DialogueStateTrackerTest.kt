package de.vera.conversation

import de.vera.conversation.DialogueStateTracker.Intent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Gesprächszustand (Chatverlauf 2.0 Phase B, ADR-048). */
class DialogueStateTrackerTest {
    private val t0 = 1_800_000_000_000L
    private fun min(n: Int) = t0 + n * 60_000L

    @Test fun intents() {
        assertEquals(Intent.FOLLOW_UP, DialogueStateTracker.intent("Und was ist daraus geworden?"))
        assertEquals(Intent.REFERENCE_PAST, DialogueStateTracker.intent("Das hatte ich dir doch gestern erzählt."))
        assertEquals(Intent.CONTINUE, DialogueStateTracker.intent("Mach ruhig weiter."))
        assertEquals(Intent.CORRECTION, DialogueStateTracker.intent("Nein, ich meinte das andere."))
        assertEquals(Intent.REFERENCE_PAST, DialogueStateTracker.intent("Wie war das noch mal mit dem Termin?"))
        assertEquals(Intent.TOPIC_SWITCH, DialogueStateTracker.intent("Übrigens, ich hab einen neuen Hund."))
        assertEquals(Intent.GREETING, DialogueStateTracker.intent("Hey du"))
        assertEquals(Intent.FAREWELL, DialogueStateTracker.intent("Ich geh jetzt schlafen, gute Nacht"))
        assertEquals(Intent.ASK, DialogueStateTracker.intent("Magst du Pizza?"))
    }

    @Test fun topicSwitchKeepsPreviousTopic() {
        var s = DialogueStateTracker.State()
        s = DialogueStateTracker.onUser(s, "Mein Chef hat mich heute wieder mit Arbeit überhäuft.", min(0)).state
        val first = s.topicLabel
        val turn = DialogueStateTracker.onUser(s, "Ganz andere Sache: Mein Fahrrad wurde gestohlen.", min(1))
        assertTrue(turn.topicChanged)
        assertEquals(first, turn.state.previousLabel)
        assertTrue("fahrrad" in turn.state.topicTerms.joinToString())
    }

    @Test fun followUpStaysOnTopic() {
        var s = DialogueStateTracker.onUser(DialogueStateTracker.State(), "Ich habe heute das Vorstellungsgespräch bei der Bank.", min(0)).state
        val turn = DialogueStateTracker.onUser(s, "Und dann?", min(1))
        assertFalse(turn.topicChanged)
        val lines = DialogueStateTracker.promptLines(turn, s, "Und dann?")
        assertTrue(lines.single().contains("Vorstellungsgespräch"), lines.toString())
    }

    @Test fun unknownReferenceAsksInsteadOfInventing() {
        val s = DialogueStateTracker.State()
        val text = "Weißt du noch, was ich dir über Tante Erna erzählt habe?"
        val turn = DialogueStateTracker.onUser(s, text, min(0))
        val line = DialogueStateTracker.promptLines(turn, s, text).single()
        assertTrue("nicht sicher" in line && "frag" in line, line)
    }

    @Test fun ambiguousCandidatesAreNamed() {
        val s = DialogueStateTracker.State()
        val text = "Wie war das noch mal mit dem Termin?"
        val turn = DialogueStateTracker.onUser(s, text, min(0))
        val line = DialogueStateTracker.promptLines(turn, s, text, listOf("„Zahnarzt morgen“", "„Termin beim Amt“")).single()
        assertTrue("infrage kommen" in line && "frag kurz nach" in line, line)
    }

    @Test fun characterQuestionIsTrackedAndAnswered() {
        var s = DialogueStateTracker.onCharacter(DialogueStateTracker.State(), "*lacht* Klingt gut. Was hast du heute noch vor?", min(0))
        assertEquals("Was hast du heute noch vor?", s.openCharacterQuestion)
        s = DialogueStateTracker.onUser(s, "Nichts Besonderes, Sofa.", min(1)).state
        assertNull(s.openCharacterQuestion)
        assertNull(DialogueStateTracker.onCharacter(s, "Sofa klingt perfekt.", min(2)).openCharacterQuestion)
    }

    @Test fun newSessionAfterPause() {
        val s = DialogueStateTracker.onUser(DialogueStateTracker.State(), "Hallo", min(0)).state
        assertEquals(min(0), s.sessionStartedAt)
        assertEquals(min(0), DialogueStateTracker.onUser(s, "Wie geht's?", min(10)).state.sessionStartedAt)
        assertEquals(min(400), DialogueStateTracker.onUser(s, "Da bin ich wieder", min(400)).state.sessionStartedAt)
    }

    @Test fun impliedSwitchGivesNoPromptLine() {
        // Gerätelauf N12 (build-393): „langer Tag“ → „Drucker ausgefallen“ ist kein Themenwechsel; keine Zeile, keine
        // Behauptung, die Frage der Figur sei offen geblieben.
        val t0 = DialogueStateTracker.onUser(DialogueStateTracker.State(), "Puh, langer Tag heute.", 1_000)
        val s1 = DialogueStateTracker.onCharacter(t0.state, "Oh nein. Was war denn so anstrengend?", 2_000)
        val text = "Im Büro ist der Drucker dreimal ausgefallen."
        val t1 = DialogueStateTracker.onUser(s1, text, 3_000)
        assertTrue(DialogueStateTracker.promptLines(t1, s1, text).isEmpty())
        // Ausdrücklicher Wechsel: Zeile plus Hinweis auf die offene Frage.
        val text2 = "Übrigens, ich habe einen neuen Hund."
        val t2 = DialogueStateTracker.onUser(s1, text2, 3_000)
        val lines = DialogueStateTracker.promptLines(t2, s1, text2)
        assertTrue(lines.any { "Neues Thema" in it } && lines.any { "offen geblieben" in it }, lines.toString())
    }
}
