package de.vera.conversation

import de.vera.core.model.CharacterId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Ergänzung Anschlussfragen/Re-Read, Phase 1 (docs/ANSCHLUSSFRAGEN_PHASE1.md): hält den HEUTIGEN Stand fest, ohne
 * Produktivcode zu ändern. Synthetische Texte nach dem Muster des Mara-Falls („guten Morgen“ → „ja und du“).
 * Tests mit „heute“ im Namen beschreiben einen Befund; nach der Korrektur (Phase 2) werden sie umgedreht.
 */
class AnschlussfragenAuditTest {
    private val zone = java.time.ZoneId.of("Europe/Berlin")
    private val night = java.time.ZonedDateTime.of(2026, 12, 10, 23, 0, 0, 0, zone).toInstant().toEpochMilli()
    private val morning = java.time.ZonedDateTime.of(2026, 12, 11, 7, 0, 0, 0, zone).toInstant().toEpochMilli()
    private val greeting = "Morgen. Ich hoffe, du konntest gut schlafen und bist fit in den Tag gestartet."

    /** Befund A1: Rückfragen an die Figur haben keine eigene Erkennung; „ja und du“ gilt als Smalltalk, „Und du?“ als neue Frage. */
    @Test fun heute_rueckfrageWirdNichtErkannt() {
        assertEquals(DialogueStateTracker.Intent.SMALLTALK, DialogueStateTracker.intent("ja und du"))
        listOf("Und du?", "und bei dir?", "Wie war es bei dir?", "Warum denn?", "Wann genau?", "Wie meinst du das?", "Und was steht an?")
            .forEach { assertEquals(DialogueStateTracker.Intent.ASK, DialogueStateTracker.intent(it), it) }
    }

    /** Befund A1: Im Zug nach „ja und du“ steht kein Hinweis, worauf sich die Frage bezieht (nur die Uhrzeit). */
    @Test fun heute_keinBezugshinweisImZugNachRueckfrage() {
        val store = FlowStore.Memory()
        val c = CharacterId("mara")
        ChatFlow.before(store, ChatFlow.Input(c, "conv", "u1", "guten Morgen", morning, night, true, zone = zone))
        ChatFlow.after(store, ChatFlow.Input(c, "conv", "u1", "guten Morgen", morning, night, true, zone = zone), "a1", greeting, morning + 5_000)
        val t2 = ChatFlow.before(store, ChatFlow.Input(c, "conv", "u2", "ja und du", morning + 60_000, morning + 5_000, true, zone = zone, lastAnswer = greeting))
        assertEquals(1, t2.lines.size, t2.lines.toString())
        assertTrue(t2.lines.single().startsWith("Jetzt ist"), t2.lines.toString())
    }

    /** Befund A2: Die Doppelt-Prüfung (PR #66) sieht nur ganze Wiederholungen; vorangestellte alte Antwort + neuer Text fällt durch. */
    @Test fun heute_vorangestellteWiederholungFaelltDurch() {
        val answer = greeting + " Bei mir ist es noch etwas früh, aber ich muss gleich noch ein paar Sachen für die Arbeit vorbereiten."
        val sim = RepeatCheck.similarity(answer, listOf(greeting))
        assertTrue(sim < RepeatCheck.THRESHOLD, "heute nicht erkannt: $sim")
        assertTrue(sim > 0.3, "aber deutlich messbar: $sim")
    }

    /** Befund A3: Nach einer Pause steht vor der Nachricht im Verlauf später eine Zeitmarke, beim Senden nicht. */
    @Test fun heute_zeitmarkeErscheintErstImNaechstenZug() {
        assertEquals("[am nächsten Tag]", TimeLens.marker(night, morning))
    }
}
