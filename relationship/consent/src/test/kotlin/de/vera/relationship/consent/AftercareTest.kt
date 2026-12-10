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

/** Intimes Erleben Phase E (L1): Nachklang je Figur und Szene verschieden, Regeln immer gleich. */
class AftercareToneTest {
    private val on = AdultCharacterSettings.OFF.copy(enabled = true, aftercareEnabled = true)

    @Test
    fun toneFollowsFigure() {
        val shy = mapOf("grundtyp" to listOf("schuechtern"), "romantik.stil" to listOf("schuechtern"))
        val playful = mapOf("grundtyp" to listOf("verspielt"), "humor.art" to listOf("trocken"))
        assertEquals(Aftercare.Tone.SHY, Aftercare.tone(AdultExpressionCompiler.scores(shy)))
        assertEquals(Aftercare.Tone.PLAYFUL, Aftercare.tone(AdultExpressionCompiler.scores(playful)))
        assertEquals(Aftercare.Tone.WARM, Aftercare.tone(AdultExpressionCompiler.scores(emptyMap())))
        val a = Aftercare.lines(on, emptyList(), shy, 0).first()
        val b = Aftercare.lines(on, emptyList(), playful, 0).first()
        assertTrue(a != b)
    }

    @Test
    fun ownChoiceWinsAndVariantsRotate() {
        val tender = on.copy(expressionKeys = setOf("zaertlich"))
        val v0 = Aftercare.lines(tender, emptyList(), emptyMap(), 0).first()
        val v1 = Aftercare.lines(tender, emptyList(), emptyMap(), 1).first()
        assertTrue("zärtlich" in v0 || "Zuneigung" in v0)
        assertTrue(v0 != v1, "Abwechslung je Szene")
    }

    @Test
    fun rulesAlwaysPresentAndOffStaysOff() {
        for (v in 0..5) assertTrue(Aftercare.RULE in Aftercare.lines(on, emptyList(), emptyMap(), v).first())
        assertTrue(Aftercare.lines(on.copy(aftercareEnabled = false), emptyList(), emptyMap(), 0).isEmpty())
        assertTrue(Aftercare.lines(on, emptyList(), emptyMap(), 0, faded = true).first().contains(Aftercare.FADE_HINT))
    }
}
