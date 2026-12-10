package de.vera.relationship.consent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RepeatGuardTest {
    @Test fun findsPhraseRepeatedAcrossAnswers() {
        val answers = listOf(
            "Ich freue mich so sehr, dass du da bist. Wie war die Arbeit?",
            "Oh, ich freue mich so sehr, dass du schreibst!",
            "Das klingt schön. Ich freue mich so sehr für dich.",
            "Erzähl mir mehr über deinen Abend.",
        )
        val p = RepeatGuard.repeatedPhrases(answers)
        assertEquals("ich freue mich so sehr", p.first())
        assertTrue(RepeatGuard.line(answers)!!.contains("„ich freue mich so sehr“"))
    }

    @Test fun nothingWhenVaried() {
        assertNull(RepeatGuard.line(listOf("Hallo du.", "Wie geht es dir heute so?", "Erzähl mal von deinem Tag.")))
    }

    @Test fun onlyRecentWindowCounts() {
        val old = List(3) { "Das ist wirklich eine schöne Idee von dir" }
        val recent = List(RepeatGuard.WINDOW) { "Antwort Nummer $it ganz anders" }
        assertNull(RepeatGuard.line(old + recent))
    }

    @Test fun overlappingPhrasesAreMerged() {
        val a = List(3) { "Du bist wirklich etwas ganz Besonderes für mich" }
        assertEquals(listOf("du bist wirklich etwas ganz besonderes für mich"), RepeatGuard.repeatedPhrases(a))
    }
}
