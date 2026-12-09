package de.vera.relationship.domain

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SeriousTurnTest {
    @Test fun detectsSeriousMoments() {
        assertTrue(SeriousTurn.detect("Mein Opa ist gestern gestorben."))
        assertTrue(SeriousTurn.detect("Mir geht es heute echt mies"))
        assertTrue(SeriousTurn.detect("Ich wurde gekündigt"))
        assertTrue(SeriousTurn.detect("Alles gut", openConflict = true))
    }

    @Test fun everydayIsNotSerious() {
        assertFalse(SeriousTurn.detect("Lass uns morgen ins Café gehen!"))
        assertFalse(SeriousTurn.detect("Ich hab heute Pizza gegessen 😄"))
    }
}
