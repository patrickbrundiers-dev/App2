package de.vera.conversation

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Contextual Conversation Logic K1, K3, K5: Testfälle A–J des Auftrags auf Regelebene. */
class KnownFactsTest {

    private val zone = ZoneId.of("Europe/Berlin")
    /** Do 10.12.2026 18:00. */
    private val now = ZonedDateTime.of(2026, 12, 10, 18, 0, 0, 0, zone).toInstant().toEpochMilli()
    private val kuchen = "Ach was ich noch fragen wollte, könntest du mir am Wochenende einmal helfen bei einem Kuchen?"

    private fun facts(vararg t: String) = KnownFacts.facts(t.toList(), now, zone)

    @Test fun wochenendeWirdErkannt() {
        val r = TimeLens.resolve(kuchen, now, zone).single()
        assertEquals(TimeLens.Precision.WEEKEND, r.precision)
        assertEquals(LocalDate.of(2026, 12, 12), r.day)
        // Nächstes Wochenende an einem Freitag = das übernächste; letztes Wochenende = das vorige.
        val fri = ZonedDateTime.of(2026, 12, 11, 12, 0, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(LocalDate.of(2026, 12, 19), TimeLens.resolve("Nächstes Wochenende fahre ich weg.", fri, zone).single().day)
        assertEquals(LocalDate.of(2026, 12, 5), TimeLens.resolve("Letztes Wochenende war schön.", now, zone).single().day)
        // Am Samstag selbst ist „am Wochenende“ das laufende.
        val sat = ZonedDateTime.of(2026, 12, 12, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(DayOfWeek.SATURDAY, TimeLens.resolve("am Wochenende", sat, zone).single().day!!.dayOfWeek)
        assertEquals(LocalDate.of(2026, 12, 12), TimeLens.resolve("am Wochenende", sat, zone).single().day)
    }

    @Test fun abUhrzeit() {
        assertEquals("ab 15 Uhr", TimeLens.clockPhrase("Ich bin Samstag ab 15 Uhr zu Hause."))
        val r = TimeLens.resolve("Ich bin Samstag ab 15 Uhr zu Hause.", now, zone).single()
        assertEquals(15, r.hour)
        assertEquals(TimeLens.Precision.EXACT, r.precision)
        // „ab 3 Leuten“ ist keine Uhrzeit.
        assertNull(TimeLens.clockPhrase("Ab 3 Leuten wird es eng."))
    }

    @Test fun testA_wochenendeBekannt_tagOffen() {
        val f = facts(kuchen)
        val day = f.single { it.slot == KnownFacts.Slot.DAY }
        assertEquals(KnownFacts.Status.KNOWN, day.status)
        assertEquals("welcher Tag genau", day.open)
        val line = KnownFacts.line(listOf(kuchen), now, zone)!!
        assertTrue("Schon gesagt: am Wochenende" in line && "Frag nicht noch einmal danach" in line, line)
        // Die Fehlfrage aus dem Screenshot wird erkannt, „Eher Samstag oder Sonntag?“ nicht.
        assertNotNull(KnownFacts.reasked("Kuchen? Was für ein tolles Angebot! Wann genau hättest du denn Lust? Vielleicht am Wochenende? 😊", f))
        assertNull(KnownFacts.reasked("Klar, gern! Eher Samstag oder Sonntag?", f))
        assertNull(KnownFacts.reasked("Klar, gern. Ich muss nur schauen, wie es am Wochenende bei mir aussieht.", f))
    }

    @Test fun testB_C_D_E() {
        assertEquals(KnownFacts.Slot.DAY, facts("Am Wochenende hätte ich Zeit.").single().slot)
        val c = facts("Ich bin Samstag ab 15 Uhr zu Hause.")
        assertEquals(setOf(KnownFacts.Slot.DAY, KnownFacts.Slot.TIME), c.map { it.slot }.toSet())
        assertNotNull(KnownFacts.reasked("Super! Und wann genau soll ich kommen?", c))
        assertNotNull(KnownFacts.reasked("Okay. Am Samstag dann?", c))
        val d = facts("Wir können uns bei mir treffen.")
        assertEquals("bei deinem Gegenüber", d.single().value)
        assertNotNull(KnownFacts.reasked("Gern. Wo wollen wir uns treffen?", d))
        assertNull(KnownFacts.reasked("Okay, ich komme zu dir.", d))
        val e = facts("Ich kann dir das Rezept schicken.")
        assertEquals(KnownFacts.Slot.OFFER, e.single().slot)
        assertNotNull(KnownFacts.reasked("Das wäre super. Kannst du mir das Rezept schicken?", e))
        assertNull(KnownFacts.reasked("Danke, ich warte drauf.", e))
    }

    @Test fun testG_unverbindlich() {
        val g = facts("Vielleicht am Wochenende.")
        assertEquals(KnownFacts.Status.INFERRED, g.single().status)
        val line = KnownFacts.line(g)!!
        assertTrue("nur vielleicht" in line && "nicht als feste Verabredung" in line, line)
        // Unverbindliches zählt nicht als Rückfrage-Fehler.
        assertNull(KnownFacts.reasked("Am Wochenende?", g))
    }

    @Test fun testH_korrekturUndWiderspruch() {
        val corrected = facts("Ich bin Samstag ab 15 Uhr zu Hause.", "Lieber Sonntag statt Samstag.")
        assertEquals("Sonntag", corrected.first { it.slot == KnownFacts.Slot.DAY }.value)
        val unclear = facts("Samstag hätte ich Zeit.", "Sonntag ginge.")
        val day = unclear.single { it.slot == KnownFacts.Slot.DAY }
        assertEquals(KnownFacts.Status.CONFLICTING, day.status)
        assertTrue("frag kurz, was jetzt gilt" in KnownFacts.line(unclear)!!)
        // Erst Wochenende, dann Samstag: genauer, kein Widerspruch.
        assertEquals("Samstag", facts(kuchen, "Samstag passt mir.").single { it.slot == KnownFacts.Slot.DAY }.value)
        // „Samstag oder Sonntag“ ist eine offene Wahl.
        assertEquals(KnownFacts.Status.INFERRED, facts("Samstag oder Sonntag, ist mir egal.").single().status)
    }

    @Test fun nichtsVergangenesNichtsFremdes() {
        assertTrue(facts("Am Wochenende war ich klettern.").isEmpty())
        assertTrue(facts("Gestern war schön.").isEmpty())
        assertTrue(facts("Ich hab heute keine Zeit.").none { it.slot == KnownFacts.Slot.DAY })
        assertNull(KnownFacts.line(emptyList(), now, zone))
        // Alte Angabe ohne neue in den letzten zwei Nachrichten: keine Zeile (kein Dauerhinweis).
        assertNull(KnownFacts.line(listOf("Am Wochenende hätte ich Zeit.", "Wie geht's dir?", "Was machst du so?"), now, zone))
    }

    @Test fun abschnittEndetNachPause() {
        val h = 3_600_000L
        val msgs = listOf("Am Wochenende hätte ich Zeit." to now - 10 * h, "Hey, wieder da." to now - h, "Was gibt's Neues?" to now)
        assertEquals(listOf("Hey, wieder da.", "Was gibt's Neues?"), KnownFacts.session(msgs))
        assertEquals(3, KnownFacts.session(msgs.map { it.first to 0L }).size)
    }

    @Test fun styleControllerHinweisNachDoppelterRueckfrage() {
        val lines = StyleController.lines(
            StyleController.Input(
                answers = listOf("Kuchen? Wann genau hättest du denn Lust? Vielleicht am Wochenende? 😊"),
                userText = "Ja, am Wochenende.",
                userTexts = listOf(kuchen, "Ja, am Wochenende."), now = now, zone = zone,
            ),
        )
        assertTrue(lines.any { it.startsWith("Du hast eben nach etwas gefragt") }, lines.toString())
        assertTrue(lines.any { it.startsWith("Schon gesagt") }, lines.toString())
        // Im Rollenspiel oder Treffen nichts davon.
        val story = StyleController.lines(StyleController.Input(answers = emptyList(), userText = kuchen, story = true, userTexts = listOf(kuchen), now = now, zone = zone))
        assertTrue(story.none { "Schon gesagt" in it || "bittet dich" in it }, story.toString())
    }

    @Test fun k7_uhrzeitFalschWiedergegeben() {
        // Patricks Gerät, 2026-12-10: „Samstag ab 14 Uhr“ → Mara: „Genau, Samstag um vier Uhr!“
        val f = facts("super dann haben wir Samstag ab 14 Uhr ein backtag 😂😊")
        val t = f.single { it.slot == KnownFacts.Slot.TIME }
        assertEquals("ab 14 Uhr (zwei Uhr nachmittags)", t.value)
        assertEquals("um vier Uhr", KnownFacts.misstatedTime("Genau, Samstag um vier Uhr! Ich bin schon gespannt.", f))
        assertNull(KnownFacts.misstatedTime("Genau, Samstag um zwei! Ich freu mich.", f))
        assertNull(KnownFacts.misstatedTime("Super, Samstag ab 14 Uhr also.", f))
        assertNull(KnownFacts.misstatedTime("Super, ich bring Mehl mit.", f))
        assertNull(KnownFacts.misstatedTime("Klar, so gegen halb drei bin ich da.", f))
        // Nächster Zug: Hinweis zum Richtigstellen statt Rückfrage-Hinweis.
        val lines = StyleController.lines(StyleController.Input(
            answers = listOf("Genau, Samstag um vier Uhr! Ich bin schon gespannt."), userText = "das verrate ich dir noch nicht",
            userTexts = listOf("super dann haben wir Samstag ab 14 Uhr ein backtag 😂😊", "das verrate ich dir noch nicht"), now = now, zone = zone,
        ))
        assertEquals(SituationLens.LINE_SECRET, lines[0])
        assertTrue(lines[1].startsWith("Du hast eben „um vier Uhr“ geschrieben, ausgemacht ist aber ab 14 Uhr (zwei Uhr nachmittags)"), lines.toString())
        assertEquals("ein Uhr nachts", KnownFacts.spoken(1))
        assertEquals("zwölf Uhr mittags", KnownFacts.spoken(12))
    }

    @Test fun geheimnisErkannt() {
        listOf("das verrate ich dir noch nicht", "Lass dich überraschen!", "Das ist ein Geheimnis.", "Wirst du schon sehen 😏").forEach {
            assertEquals(SituationLens.Kind.SECRET, SituationLens.classify(SituationLens.Input(it)), it)
        }
        assertEquals(SituationLens.Kind.DIRECT_QUESTION, SituationLens.classify(SituationLens.Input("Verrätst du mir dein Geheimrezept?")))
    }
}
