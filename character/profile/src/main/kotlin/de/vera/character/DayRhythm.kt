package de.vera.character

import java.time.DayOfWeek
import java.time.LocalDateTime

/**
 * Tagesablauf nach Uhrzeit (Drei Figuren Paket 3, Entscheidung E5). Nutzt den vorhandenen Schlüssel `gewohnheit.routine`:
 * Steht dort etwas, bekommt die Figur im Zugkontext den aktuellen Wochentag und die Stunde. So kann sie glaubwürdig
 * beschäftigt sein, ohne dass ein Plan im Code nachgebaut wird. Steht im Zugkontext, nicht im Systemprompt (Präfix-Cache).
 */
object DayRhythm {
    private val DAYS = mapOf(
        DayOfWeek.MONDAY to "Montag", DayOfWeek.TUESDAY to "Dienstag", DayOfWeek.WEDNESDAY to "Mittwoch", DayOfWeek.THURSDAY to "Donnerstag",
        DayOfWeek.FRIDAY to "Freitag", DayOfWeek.SATURDAY to "Samstag", DayOfWeek.SUNDAY to "Sonntag",
    )

    /** null, wenn die Figur keinen Tagesablauf hat (bisherige Figuren bleiben unverändert). */
    fun line(s: CharacterSettings, now: LocalDateTime): String? {
        val routine = s.single("gewohnheit.routine")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return "Gerade ist ${DAYS.getValue(now.dayOfWeek)}, etwa ${now.hour} Uhr. Dein Alltag: $routine. " +
            "Was du laut deinem Alltag gerade tust, darf mitschwingen; du bist nicht ständig verfügbar, erwähnst es aber nur, wenn es passt."
    }
}
