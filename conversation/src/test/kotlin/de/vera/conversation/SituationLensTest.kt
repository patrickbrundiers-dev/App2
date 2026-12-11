package de.vera.conversation

import de.vera.conversation.SituationLens.Kind
import de.vera.memory.ChatEventStore
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Natural Chat Phase 2 (N1, N4): Beispielsätze aus dem Auftrag §11 und Gegenbeispiele. */
class SituationLensTest {
    private fun kind(text: String, last: String? = null, serious: Boolean = false) =
        SituationLens.classify(SituationLens.Input(text, last, DialogueStateTracker.intent(text), serious))

    @Test fun akkuschrauberIstAbsprache() {
        val ask = "Hey du, kurze Frage: Hast du zufällig einen Akkuschrauber? Meiner hat den Geist aufgegeben 🙈"
        assertEquals(Kind.REQUEST_OR_OFFER, kind("Ja komm rüber, kannst du dir holen.", ask))
        assertEquals(Kind.REQUEST_OR_OFFER, kind("Klar, hab ich. Komm einfach vorbei."))
        assertEquals(Kind.REQUEST_OR_OFFER, kind("Ja klar", ask))
        val r = SituationLens.read(SituationLens.Input("Ja komm rüber, kannst du dir holen.", ask))
        assertTrue("Nebentätigkeiten" in r.line!!)
    }

    @Test fun bestaetigungUndStatus() {
        assertEquals(Kind.STATUS_UPDATE, kind("Okay, machen wir so."))
        assertEquals(Kind.STATUS_UPDATE, kind("Bin gleich da."))
        assertEquals(Kind.STATUS_UPDATE, kind("Tür ist offen."))
        assertEquals(SituationLens.LINE_CONFIRM, SituationLens.read(SituationLens.Input("Okay, machen wir so.")).line)
    }

    @Test fun emotionalUndAusfuehrlichBekommenRaum() {
        assertEquals(Kind.EMOTIONAL_SUPPORT, kind("Ich hatte heute echt einen miesen Tag. Mein Chef hat mich vor allen runtergemacht."))
        assertEquals(Kind.EMOTIONAL_SUPPORT, kind("ok", serious = true))
        assertEquals(Kind.DETAIL_WANTED, kind("Kannst du mir mal ausführlich erklären, wie man einen Hefeteig macht?"))
        assertEquals(Kind.DETAIL_WANTED, kind("Erklär mir bitte Schritt für Schritt, wie das geht."))
    }

    @Test fun gegenbeispieleBleibenOhneZeile() {
        // Erzählung, Erlebnis-Wunsch und normale Fragen: keine Situationszeile (das machen ChatIntent und DialogueStateTracker).
        assertNull(SituationLens.read(SituationLens.Input("Gestern waren wir spontan am See, das Wasser war noch richtig warm.")).line)
        assertNull(SituationLens.read(SituationLens.Input("Lass uns heute Abend zusammen kochen, ich hab Lust auf Pasta.")).line)
        assertEquals(Kind.DIRECT_QUESTION, kind("Was machst du eigentlich am Wochenende?"))
        // Kontextlogik K2: eine Bitte an die Figur, jetzt mit eigener Zeile.
        assertEquals(Kind.REQUEST, kind("Kannst du mir helfen, einen Namen für meine Katze zu finden, sie ist grau und frech"))
        assertEquals(Kind.FAREWELL, kind("Gute Nacht!"))
    }

    @Test fun styleControllerSetztSituationNachVorn() {
        val ask = "Hast du zufällig einen Akkuschrauber?"
        val lines = StyleController.lines(StyleController.Input(listOf("Hey!", ask), "Ja komm rüber, kannst du dir holen.",
            DialogueStateTracker.intent("Ja komm rüber, kannst du dir holen.")))
        assertEquals(SituationLens.LINE_OFFER, lines.first())
        val story = StyleController.lines(StyleController.Input(listOf(ask), "Ja komm rüber, kannst du dir holen.", story = true))
        assertTrue(SituationLens.LINE_OFFER !in story)
    }

    @Test fun ankuendigungWirdOffenerKurzerFaden() {
        val zone = ZoneId.of("Europe/Berlin")
        val at = LocalDateTime.of(2026, 12, 10, 18, 0).atZone(zone).toInstant().toEpochMilli()
        val f = EventDetector.fromCharacter(
            "Oh, das wäre super, danke dir! 😊 Ich pack hier nur noch schnell fertig. Bin gleich bei dir und hol ihn ab.", at, zone,
            listOf("Hey du, kurze Frage: Hast du zufällig einen Akkuschrauber? Meiner ist kaputt.", "Ja komm rüber, kannst du dir holen."),
        ).single()
        assertEquals(ChatEventStore.Type.PROMISE_CHARACTER, f.type)
        assertTrue(f.errand && "Akkuschrauber" in f.summary && f.terms.any { it.startsWith("akkuschraub") }, f.toString())
        assertEquals(at, f.occursAt)
        // Frage und Konjunktiv sind keine Zusage.
        assertTrue(EventDetector.fromCharacter("Soll ich gleich rüberkommen?", at, zone).isEmpty())
        assertTrue(EventDetector.fromCharacter("Ich würde ja vorbeikommen, aber ich bin krank.", at, zone).isEmpty())
    }

    @Test fun fadenBleibtOffenUndVerfaellt() {
        val zone = ZoneId.of("Europe/Berlin")
        val t0 = LocalDateTime.of(2026, 12, 10, 18, 0).atZone(zone).toInstant().toEpochMilli()
        val store = FlowStore.Memory()
        val id = de.vera.core.model.CharacterId("mara")
        val ask = "Hast du zufällig einen Akkuschrauber?"
        val i = ChatFlow.Input(id, "c", "u1", "Ja komm rüber, kannst du dir holen.", t0, null, true, zone = zone, lastAnswer = ask)
        ChatFlow.before(store, i)
        ChatFlow.after(store, i, "a1", "Perfekt, danke dir! Bin gleich bei dir und hol ihn ab.", t0 + 60_000)
        val open = store.open(id).single()
        assertEquals(ChatEventStore.Status.OPEN, open.status)
        assertEquals(EventDetector.ERRAND, open.participants)
        // Zwei Stunden später, „Hast du den Akkuschrauber noch?“: der Faden wird angeboten.
        val later = ChatFlow.before(store, ChatFlow.Input(id, "c", "u2", "Brauchst du den Akkuschrauber noch lange?", t0 + 2 * 3_600_000L, null, true, zone = zone))
        assertTrue(later.lines.any { "Akkuschrauber" in it }, later.lines.toString())
        // Nach 12 Stunden verfällt er still.
        store.expire(id, t0 + 13 * 3_600_000L)
        assertTrue(store.open(id).isEmpty())
        // Keine Benachrichtigung über kurzfristige Fäden: dafür gibt es notificationPick nur mit Datenbank, hier Regel geprüft.
    }
}
