package de.vera.relationship.consent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AftercareTest {
    private val on = AdultCharacterSettings.OFF.copy(enabled = true, aftercareEnabled = true)
    private fun pref(key: String, r: PrefRating) = AdultPref("c1", key, r).toItem()

    @Test
    fun offWhenDisabledOrNoneWanted() {
        assertTrue(Aftercare.lines(null, emptyList()).isEmpty())
        assertTrue(Aftercare.lines(on.copy(aftercareEnabled = false), emptyList()).isEmpty())
        assertTrue(Aftercare.lines(on, listOf(pref("nachklang.keiner", PrefRating.LIKE))).isEmpty())
    }

    @Test
    fun usesAftercareLikesAndAvoidsLimits() {
        val l = Aftercare.lines(on, listOf(pref("nachklang.kuscheln", PrefRating.LIKE), pref("nachklang.humor", PrefRating.DISLIKE), pref("kuessen", PrefRating.LIKE)))
        assertEquals(4, l.size)
        assertTrue("Danach kuscheln" in l[1] && "Küssen" !in l[1])
        assertTrue("Humorvoller Ausklang" in l[2])
    }

    @Test
    fun wantsOutEndsAftercareOnStopOrTopicChange() {
        assertTrue(ConsentMachine.wantsOut("Stopp bitte"))
        assertTrue(ConsentMachine.wantsOut("lass uns über was anderes reden"))
        assertTrue(!ConsentMachine.wantsOut("Das war schön"))
    }
}
