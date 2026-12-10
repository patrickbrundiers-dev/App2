package de.vera.conversation

import de.vera.core.model.CharacterId
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Contextual Conversation Logic, Phase 1 (docs/CONTEXTUAL_LOGIC_PHASE1.md): hält fest, was die Regeln der App heute aus dem
 * Kuchen-Fall und den Testfällen A–J des Auftrags machen, bevor irgendetwas geändert wird. Kein Modell, deterministisch.
 *
 * Diese Tests beschreiben den IST-Stand (Lücken eingeschlossen). Phase 2 dreht die mit „Lücke“ markierten Erwartungen um.
 */
class ContextualAuditTest {

    private val zone = ZoneId.of("Europe/Berlin")
    /** Do 10.12.2026 18:00, wie im Messen-Tab. */
    private val now = ZonedDateTime.of(2026, 12, 10, 18, 0, 0, 0, zone).toInstant().toEpochMilli()
    private val kuchen = "Ach was ich noch fragen wollte, könntest du mir am Wochenende einmal helfen bei einem Kuchen?"

    private fun flowLines(text: String): List<String> =
        ChatFlow.before(FlowStore.Memory(), ChatFlow.Input(CharacterId("mara"), "c", "m", text, now, null, true, false, zone)).lines

    @Test fun kuchenFallBekommtHeuteKeineStruktur() {
        // Die Bitte wird nur als „Frage“ erkannt, ohne Zugzeile; das Modell bekommt außer der Uhrzeit nichts dazu.
        assertEquals(SituationLens.Kind.DIRECT_QUESTION, SituationLens.classify(SituationLens.Input(kuchen)))
        assertNull(SituationLens.read(SituationLens.Input(kuchen)).line)
        assertEquals(DialogueStateTracker.Intent.ASK, DialogueStateTracker.intent(kuchen))
        assertEquals(ChatIntent.Decision.NONE, ChatIntent.decide(ChatIntent.Input(kuchen, inMeetup = false, roleplay = false, nearness = false)))
        assertEquals(listOf("Jetzt ist Donnerstag, 10. Dezember, abends (etwa 18 Uhr)."), flowLines(kuchen))
    }

    @Test fun lueckeWochenendeUndAbUhrzeitUnbekannt() {
        // Lücke: TimeLens kennt „Wochenende“ nicht, und „ab 15 Uhr“ nur als Tag (Uhrzeit nur mit „um“).
        assertTrue(TimeLens.resolve(kuchen, now, zone).isEmpty())
        assertTrue(TimeLens.resolve("Nächstes Wochenende fahre ich zu meinen Eltern.", now, zone).isEmpty())
        val samstag = TimeLens.resolve("Ich bin Samstag ab 15 Uhr zu Hause.", now, zone)
        assertEquals(1, samstag.size)
        assertEquals(TimeLens.Precision.DAY, samstag.single().precision)
    }

    @Test fun lueckeWochenendVorhabenWirdNichtNotiert() {
        // Lücke im Ereignissystem: ohne erkannte Zeit wird ein Wochenend-Vorhaben gar nicht notiert.
        assertTrue(EventDetector.fromUser("Am Wochenende gehe ich mit meiner Schwester klettern.", now, zone).isEmpty())
        // Zum Vergleich: mit Wochentag klappt es.
        assertEquals(1, EventDetector.fromUser("Am Samstag gehe ich mit meiner Schwester klettern.", now, zone).size)
    }

    @Test fun testfaelleAbisJHeute() {
        // Bitten (A, F) = Frage ohne Zeile; Mitteilungen (B, C, D, E) = Alltag ohne Zeile; Unverbindliches (G) = nur „kurz“.
        val ist = mapOf(
            "Könntest du mir am Wochenende beim Kuchen helfen?" to SituationLens.Kind.DIRECT_QUESTION,
            "Am Wochenende hätte ich Zeit." to SituationLens.Kind.CASUAL_CHAT,
            "Ich bin Samstag ab 15 Uhr zu Hause." to SituationLens.Kind.CASUAL_CHAT,
            "Wir können uns bei mir treffen." to SituationLens.Kind.CASUAL_CHAT,
            "Ich kann dir das Rezept schicken." to SituationLens.Kind.CASUAL_CHAT,
            "Kannst du mir beim Kuchen helfen?" to SituationLens.Kind.DIRECT_QUESTION,
            "Vielleicht am Wochenende." to SituationLens.Kind.SHORT,
            "Doch lieber Sonntag statt Samstag." to SituationLens.Kind.CASUAL_CHAT,
        )
        ist.forEach { (text, kind) -> assertEquals(kind, SituationLens.classify(SituationLens.Input(text, "Na, was gibt's?")), text) }
        // H: Korrektur Samstag → Sonntag wird nicht als Korrektur erkannt.
        assertEquals(DialogueStateTracker.Intent.SHARE, DialogueStateTracker.intent("Doch lieber Sonntag statt Samstag."))
        // Kein Testfall löst ein Erlebnis aus (Erlebnis-Thread: Absprachen im echten Leben sind keine Treffen-Wünsche).
        ist.keys.forEach { assertEquals(ChatIntent.Decision.NONE, ChatIntent.decide(ChatIntent.Input(it, false, false, false)), it) }
    }
}
