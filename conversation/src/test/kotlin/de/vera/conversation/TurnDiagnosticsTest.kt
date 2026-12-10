package de.vera.conversation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Conversation Integrity P6: Protokoll ohne Texte, begrenzt, als JSON exportierbar. */
class TurnDiagnosticsTest {
    private fun entry(i: Int, system: String = "Du bist Lena. Geheimer Systemtext") = TurnDiagnostics.Entry(
        at = i.toLong(), requestId = "r$i", conversation = TurnDiagnostics.hash("conv-echt")!!, characterId = "lena",
        userMessageId = "u$i", answerId = "a$i", previousMessageId = "a${i - 1}", historyCount = i, historyDropped = 0,
        systemHash = TurnDiagnostics.hash(system)!!, turnHash = null, seed = 42,
    )

    @Test fun keepsOnlyTheLastEntries() {
        val d = TurnDiagnostics(capacity = 3)
        (1..5).forEach { d.add(entry(it)) }
        assertEquals(listOf("r3", "r4", "r5"), d.list().map { it.requestId })
    }

    @Test fun updatesTheMatchingTurn() {
        val d = TurnDiagnostics()
        d.add(entry(1)); d.add(entry(2))
        d.update("r1") { it.attempts = 2; it.savedAnswerId = "a1"; it.similarity = 0.93 }
        val e = d.list().first()
        assertEquals(2, e.attempts); assertEquals("a1", e.savedAnswerId)
        assertEquals(1, d.list()[1].attempts)
    }

    @Test fun jsonHasNoTextsAndNoRealConversationId() {
        val d = TurnDiagnostics()
        d.add(entry(1))
        val json = d.toJson()
        assertFalse(json.contains("Geheimer") || json.contains("conv-echt"), json)
        assertTrue(json.contains("\"answer_id\": \"a1\"") && json.contains("\"prompt_version\": \"ci-1\""), json)
        assertEquals(8, TurnDiagnostics.hash("x")!!.length)
    }
}
