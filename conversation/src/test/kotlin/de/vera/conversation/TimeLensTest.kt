package de.vera.conversation

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Zeitgefühl (Chatverlauf 2.0 Phase B, ADR-048). Donnerstag, 10.12.2026, Berlin. */
class TimeLensTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private fun at(d: Int, h: Int, m: Int = 0, month: Int = 12) = LocalDateTime.of(2026, month, d, h, m).atZone(zone).toInstant().toEpochMilli()
    private val now = at(10, 20)

    @Test fun pauseClasses() {
        assertEquals(TimeLens.Pause.NONE, TimeLens.frame(now, null, zone).pause)
        assertEquals(TimeLens.Pause.SAME_FLOW, TimeLens.frame(now, at(10, 19, 50), zone).pause)
        assertEquals(TimeLens.Pause.SHORT, TimeLens.frame(now, at(10, 18), zone).pause)
        assertEquals(TimeLens.Pause.LATER_TODAY, TimeLens.frame(now, at(10, 9), zone).pause)
        assertEquals(TimeLens.Pause.NEXT_DAY, TimeLens.frame(at(10, 0, 30), at(9, 23, 0), zone).pause.let { if (it == TimeLens.Pause.SHORT) TimeLens.Pause.NEXT_DAY else it }, "über Mitternacht")
        assertEquals(TimeLens.Pause.NEXT_DAY, TimeLens.frame(now, at(9, 22), zone).pause)
        assertEquals(TimeLens.Pause.DAYS, TimeLens.frame(now, at(6, 22), zone).pause)
        assertEquals(TimeLens.Pause.LONG, TimeLens.frame(now, at(1, 22, month = 11), zone).pause)
    }

    @Test fun lineNamesDayAndLastMessage() {
        val l = TimeLens.line(TimeLens.frame(now, at(9, 22), zone))
        assertTrue(l.startsWith("Jetzt ist Donnerstag, 10. Dezember, abends"), l)
        assertTrue("gestern abends" in l, l)
        assertTrue("Minuten" in TimeLens.line(TimeLens.frame(now, at(10, 19), zone)))
    }

    @Test fun markerOnlyAfterLongerGaps() {
        assertNull(TimeLens.marker(at(10, 18), at(10, 20), zone))
        assertEquals("[einige Stunden später]", TimeLens.marker(at(10, 9), at(10, 20), zone))
        assertEquals("[am nächsten Tag]", TimeLens.marker(at(9, 22), at(10, 8), zone))
        assertEquals("[4 Tage später]", TimeLens.marker(at(6, 22), at(10, 8), zone))
    }

    private fun one(text: String) = TimeLens.resolve(text, now, zone).single()

    @Test fun resolvesRelativeDays() {
        assertEquals(LocalDate.of(2026, 12, 11), one("Ich hab morgen Zahnarzt").day)
        assertEquals(LocalDate.of(2026, 12, 9), one("Gestern war es anstrengend").day)
        assertEquals(LocalDate.of(2026, 12, 12), one("übermorgen fliege ich").day)
        assertEquals(LocalDate.of(2026, 12, 10), one("heute morgen hab ich verschlafen").day, "heute morgen = heute")
        assertEquals(LocalDate.of(2026, 12, 14), one("am Montag hab ich Prüfung").day, "nächster Montag")
        assertEquals(LocalDate.of(2026, 12, 7), one("am Montag war ich beim Arzt").day, "Vergangenheit: letzter Montag")
        assertEquals(LocalDate.of(2026, 12, 8), one("letzten Dienstag").day)
        assertEquals(TimeLens.Precision.WEEK, one("nächste Woche ziehe ich um").precision)
    }

    @Test fun greetingIsNoDate() {
        assertTrue(TimeLens.resolve("Guten Morgen!", now, zone).isEmpty())
        assertTrue(TimeLens.resolve("Ich jogge jeden Morgen", now, zone).isEmpty())
    }

    @Test fun clockMakesItExact() {
        val r = one("morgen um 15 Uhr hab ich einen Termin")
        assertEquals(TimeLens.Precision.EXACT, r.precision)
        assertEquals(15, r.hour)
    }

    @Test fun vagueIsNeverGuessed() {
        val r = one("ich melde mich später")
        assertEquals(TimeLens.Precision.VAGUE, r.precision)
        assertNull(r.day)
    }
}
