package de.vera.relationship.domain

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RomanticNotificationsTest {
    @Test fun templatesAreTameAndWithoutPressure() {
        (RomanticNotifications.MORNING + RomanticNotifications.EVENING).forEach { t ->
            assertEquals(t, NotificationGuard.safe(t), t)
            assertEquals(t, RomanticNotifications.tame(t), t)
        }
        assertEquals(RomanticNotifications.MORNING[LocalDate.of(2026, 12, 10).dayOfYear % 3], RomanticNotifications.fallback("morgen", LocalDate.of(2026, 12, 10)))
    }

    @Test fun intimateModelTextFallsBack() {
        assertNull(RomanticNotifications.tame("Ich liege noch im Bett und denke an dich"))
        assertEquals("Ich denke an dich", RomanticNotifications.tame("Ich denke an dich"))
    }
}
