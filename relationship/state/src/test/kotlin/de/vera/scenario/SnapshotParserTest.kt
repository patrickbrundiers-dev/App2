package de.vera.scenario

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Szenario 1.0, Konzept §4.2: strenges Format, Grenzen, Guards, Gedanken sind nie Fakten (1.1). */
class SnapshotParserTest {
    @Test fun parsesAllFields() {
        val p = SnapshotParser.parse(
            """
            Ort: Café am Markt, Fensterplatz
            Situation: Ihr habt gerade bestellt und redet über Musik.
            Phase: Bestellung
            Offen: Welches Konzert als Nächstes; Kuchen probieren
            Ereignis: Draußen fängt es an zu regnen.
            Ereignis: Ihr entdeckt dieselbe Lieblingsband.
            Ereignis: Dritte Zeile wird ignoriert.
            """.trimIndent(),
            ScenarioPhase.CAFE,
        )!!
        assertEquals("Café am Markt, Fensterplatz", p.snapshot.location)
        assertEquals(ScenarioPhase.BESTELLUNG, p.snapshot.phase)
        assertEquals(listOf("Welches Konzert als Nächstes", "Kuchen probieren"), p.snapshot.openPoints)
        assertEquals(2, p.events.size)
    }

    @Test fun withoutLocationAndSituationThereIsNoSnapshot() {
        assertNull(SnapshotParser.parse("Das war schön!"))
        assertNull(SnapshotParser.parse("Ort: -\nSituation: leer"))
    }

    @Test fun unknownOrForeignPhaseIsDropped() {
        assertNull(SnapshotParser.parse("Ort: Park\nPhase: Bestellung", ScenarioPhase.GENERIC)!!.snapshot.phase)
        assertEquals(ScenarioPhase.MITTE, SnapshotParser.parse("Ort: Park\nPhase: Mittendrin", ScenarioPhase.GENERIC)!!.snapshot.phase)
    }

    @Test fun limitsAreKept() {
        val p = SnapshotParser.parse("Ort: ${"lang ".repeat(60)}\nSituation: ${"Wort ".repeat(100)}\nOffen: " + (1..9).joinToString("; ") { "Punkt $it" })!!
        assertTrue(p.snapshot.location.length <= ScenarioSnapshot.MAX_LOCATION)
        assertTrue(p.snapshot.situation.length <= ScenarioSnapshot.MAX_SITUATION)
        assertEquals(ScenarioSnapshot.MAX_OPEN_POINTS, p.snapshot.openPoints.size)
    }

    @Test fun thoughtsAndMarkersNeverBecomeFacts() {
        val p = SnapshotParser.parse("Ort: Park ((ich hoffe, er bleibt noch)) [[stufe:romantisch]]\nSituation: Ihr sitzt auf einer Bank.")!!
        assertEquals("Park", p.snapshot.location)
        assertTrue(p.events.isEmpty())
    }

    @Test fun guardHitDiscardsEverything() {
        assertNull(SnapshotParser.parse("Ort: Café\nSituation: Ihr trefft Mama dort."))
        assertNull(SnapshotParser.parse("Ort: Café\nSituation: Ruhig.\nEreignis: Der Gast ist 12 Jahre alt."))
    }
}
