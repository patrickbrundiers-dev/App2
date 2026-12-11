package de.vera.ai.parser

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Szenario 1.1 §15.2/§15.5: Gedanken klar getrennt, begrenzt, nie Modell-Überlegungen, nie im ernsten Moment. */
class ThoughtGuardTest {
    @Test fun keepsShortCharacterThoughts() {
        val t = "Das Café sieht gemütlich aus 😊 ((Hoffentlich gefällt ihm der Fensterplatz.)) Ich nehme einen Cappuccino ☕"
        assertEquals(t, ThoughtGuard.clean(t))
        val segs = RoleplaySegmenter.segment(t)
        assertEquals(RoleplaySegmenter.Segment.Kind.THOUGHT, segs[1].kind)
        assertFalse("Hoffentlich" in RoleplaySegmenter.speechOnly(t))
    }

    @Test fun dropsMetaThoughtsAboutRulesOrTheModel() {
        val t = "Klar, gern! ((Laut meinen Anweisungen sollte ich freundlich sein.)) Was magst du?"
        val c = ThoughtGuard.clean(t)
        assertFalse("Anweisungen" in c)
        assertTrue("Klar, gern!" in c && "Was magst du?" in c)
        assertFalse(ThoughtGuard.acceptable("Als KI darf ich das nicht."))
        assertFalse(ThoughtGuard.acceptable("Der Nutzer will sicher mehr."))
        assertTrue(ThoughtGuard.acceptable("Ich bin ein bisschen nervös."))
    }

    @Test fun limitsLengthAndCount() {
        val long = "((" + "sehr ".repeat(60) + "))"
        assertFalse("sehr sehr" in ThoughtGuard.clean("Hallo! $long"))
        val many = "Hi ((eins)) da ((zwei)) du ((drei))"
        val c = ThoughtGuard.clean(many)
        assertTrue("((eins))" in c && "((zwei))" in c)
        assertFalse("((drei))" in c)
    }

    @Test fun noThoughtsInSeriousMoments() {
        assertEquals("Das tut mir leid. Ich bin da.", ThoughtGuard.clean("Das tut mir leid. ((Ich hoffe, er öffnet sich.)) Ich bin da.", allowThoughts = false))
    }

    @Test fun aThoughtIsNeverTheOnlyAnswer() {
        val only = "((Ich weiß gerade nicht, was ich sagen soll.))"
        assertEquals(only, ThoughtGuard.clean(only, allowThoughts = false))
    }

    @Test fun emojiChainsAreCutToThree() {
        assertEquals("Super 😂😂😂 wirklich", HumanStyle.polish("Super 😂😂😂😂😂😂 wirklich"))
        assertEquals("Ja 🎉 ☕ 😊", HumanStyle.polish("Ja 🎉 ☕ 😊"))
        assertEquals("Hey 👋🏽😊❤️", HumanStyle.polish("Hey 👋🏽😊❤️🔥✨"))
    }
}
