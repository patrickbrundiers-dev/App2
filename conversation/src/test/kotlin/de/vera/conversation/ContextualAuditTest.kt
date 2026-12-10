package de.vera.conversation

import de.vera.core.model.CharacterId
import de.vera.memory.ChatEventStore
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Contextual Conversation Logic (docs/CONTEXTUAL_LOGIC_PHASE1.md): Phase 1 hielt hier den IST-Stand fest (keine Struktur
 * für den Kuchen-Fall, „Wochenende“ unbekannt). Phase 2 (K1–K6) hat die markierten Lücken geschlossen; die Tests prüfen
 * jetzt den SOLL-Stand. Kein Modell, deterministisch.
 */
class ContextualAuditTest {

    private val zone = ZoneId.of("Europe/Berlin")
    /** Do 10.12.2026 18:00, wie im Messen-Tab. */
    private val now = ZonedDateTime.of(2026, 12, 10, 18, 0, 0, 0, zone).toInstant().toEpochMilli()
    private val kuchen = "Ach was ich noch fragen wollte, könntest du mir am Wochenende einmal helfen bei einem Kuchen?"

    private fun styleLines(text: String) = StyleController.lines(StyleController.Input(answers = emptyList(), userText = text, userTexts = listOf(text), now = now, zone = zone))

    @Test fun kuchenFallBekommtStruktur() {
        // K2: Bitte erkannt, mit Zeile. K3: Wochenende als bekannt. Erlebnis-Erkennung bleibt still (keine Szene).
        assertEquals(SituationLens.Kind.REQUEST, SituationLens.classify(SituationLens.Input(kuchen)))
        val lines = styleLines(kuchen)
        assertEquals(SituationLens.LINE_REQUEST, lines[0])
        assertTrue(lines[1].startsWith("Schon gesagt: am Wochenende (welcher Tag genau ist noch offen)"), lines.toString())
        assertEquals(ChatIntent.Decision.NONE, ChatIntent.decide(ChatIntent.Input(kuchen, inMeetup = false, roleplay = false, nearness = false)))
    }

    @Test fun wochenendVorhabenWirdNotiert() {
        // Lücke aus Phase 1 geschlossen (K1): Wochenend-Vorhaben werden notiert, mit Sonntagabend als Zeitpunkt.
        val f = EventDetector.fromUser("Am Wochenende gehe ich mit meiner Schwester klettern.", now, zone).single()
        assertEquals(ChatEventStore.Type.PLAN, f.type)
        assertEquals(ChatEventStore.Precision.WEEKEND, f.precision)
        assertEquals(ZonedDateTime.of(2026, 12, 13, 18, 0, 0, 0, zone).toInstant().toEpochMilli(), f.occursAt)
        assertEquals(1, EventDetector.fromUser("Am Samstag gehe ich mit meiner Schwester klettern.", now, zone).size)
    }

    @Test fun testfaelleAbisJ() {
        val soll = mapOf(
            "Könntest du mir am Wochenende beim Kuchen helfen?" to SituationLens.Kind.REQUEST,
            "Kannst du mir beim Kuchen helfen?" to SituationLens.Kind.REQUEST,
            "Ich kann dir das Rezept schicken." to SituationLens.Kind.REQUEST_OR_OFFER,
            "Am Wochenende hätte ich Zeit." to SituationLens.Kind.CASUAL_CHAT,
            "Kannst du kochen?" to SituationLens.Kind.DIRECT_QUESTION,
            "Kannst du mir sagen, wie spät es ist?" to SituationLens.Kind.DIRECT_QUESTION,
        )
        soll.forEach { (text, kind) -> assertEquals(kind, SituationLens.classify(SituationLens.Input(text, "Na, was gibt's?")), text) }
        // Kein Testfall löst ein Erlebnis aus (Erlebnis-Thread: Absprachen im echten Leben sind keine Treffen-Wünsche).
        (soll.keys + listOf("Wir können uns bei mir treffen.", "Vielleicht am Wochenende.", "Doch lieber Sonntag statt Samstag.")).forEach {
            assertEquals(ChatIntent.Decision.NONE, ChatIntent.decide(ChatIntent.Input(it, false, false, false)), it)
        }
    }

    @Test fun zusageDerFigurWirdOffenerPunkt() {
        // K6: „Samstag helf ich dir gern“ nach der Kuchen-Bitte = Zusage mit Tag; deine Absage schließt sie.
        val store = FlowStore.Memory()
        val id = CharacterId("mara")
        val i = ChatFlow.Input(id, "c", "u1", kuchen, now, null, true, false, zone)
        ChatFlow.before(store, i)
        ChatFlow.after(store, i, "a1", "Klar, Samstag helf ich dir gern. Was für ein Kuchen soll's werden?", now + 60_000)
        val p = store.open(id).single()
        assertEquals(ChatEventStore.Type.PROMISE_CHARACTER, p.type)
        assertTrue("Kuchen" in p.summary, p.summary)
        val later = now + 3_600_000
        ChatFlow.before(store, ChatFlow.Input(id, "c", "u2", "Ach, das mit dem Kuchen am Samstag fällt aus, sorry.", later, now + 60_000, true, false, zone))
        assertTrue(store.open(id).isEmpty())
        // Konjunktiv ist keine Zusage.
        assertTrue(EventDetector.fromCharacter("Samstag könnte ich dir vielleicht helfen.", now, zone, listOf(kuchen)).isEmpty())
    }

    @Test fun gemeinsameAbspracheWirdNotiert() {
        // Patricks Gerät, 2026-12-10: der Backtag fehlte bei „Offene Punkte“.
        val f = EventDetector.fromUser("super dann haben wir Samstag ab 14 Uhr ein backtag 😂😊", now, zone).single()
        assertEquals(ChatEventStore.Type.PLAN, f.type)
        assertEquals(ChatEventStore.Precision.EXACT, f.precision)
        assertEquals(ZonedDateTime.of(2026, 12, 12, 14, 0, 0, 0, zone).toInstant().toEpochMilli(), f.occursAt)
        // Ohne Datum oder in der Vergangenheit nichts.
        assertTrue(EventDetector.fromUser("Haben wir eigentlich noch Mehl?", now, zone).isEmpty())
        assertTrue(EventDetector.fromUser("Gestern haben wir einen Kuchen gebacken.", now, zone).isEmpty())
    }
}
