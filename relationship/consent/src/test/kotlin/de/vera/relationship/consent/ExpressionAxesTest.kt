package de.vera.relationship.consent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Intimes Erleben Phase B (L2): drei neue Ausdrucksachsen, je Figur getrennt, ohne Einfluss auf Grenzen. */
class ExpressionAxesTest {
    private val on = AdultCharacterSettings.OFF.copy(enabled = true)

    @Test fun newOptionsPerAxisAndUniqueKeys() {
        val o = AdultExpressionCompiler.EXPRESSION_OPTIONS
        assertEquals(o.size, o.map { it.key }.toSet().size, "Schlüssel eindeutig")
        for (a in listOf(AdultExpressionCompiler.Axis.REASSURANCE, AdultExpressionCompiler.Axis.COMFORT, AdultExpressionCompiler.Axis.OPENNESS)) {
            assertEquals(2, o.count { it.axis == a }, "$a")
        }
    }

    @Test fun derivedFromProfileAndDifferentPerFigure() {
        val shy = mapOf("grundtyp" to listOf("schuechtern", "geheimnisvoll"), "romantik.stil" to listOf("schuechtern"))
        val bold = mapOf("grundtyp" to listOf("direkt", "offen"), "romantik.stil" to listOf("direkt"), "gefuehle.intensitaet" to listOf("ausdrucksstark"))
        val a = AdultExpressionCompiler.scores(shy)
        val b = AdultExpressionCompiler.scores(bold)
        assertTrue(a.getValue(AdultExpressionCompiler.Axis.COMFORT) < 0 && b.getValue(AdultExpressionCompiler.Axis.COMFORT) > 0)
        assertTrue(a.getValue(AdultExpressionCompiler.Axis.OPENNESS) < 0 && b.getValue(AdultExpressionCompiler.Axis.OPENNESS) > 0)
        assertTrue(AdultExpressionCompiler.compile(shy, on) != AdultExpressionCompiler.compile(bold, on))
    }

    @Test fun ownChoiceReplacesDerivedSameAxisAndStaysInBudget() {
        val shy = mapOf("grundtyp" to listOf("schuechtern", "geheimnisvoll"), "romantik.stil" to listOf("schuechtern"))
        val lines = AdultExpressionCompiler.compile(shy, on.copy(expressionKeys = setOf("nah_entspannt", "gefuehle_offen", "rueckversicherung")))
        assertTrue(lines.any { "wohl und entspannt" in it })
        assertFalse(lines.any { "noch etwas nervös" in it }, "abgeleiteter Satz derselben Achse entfällt")
        assertTrue(lines.dropLast(AdultExpressionCompiler.FIXED.size).sumOf { it.length } <= AdultExpressionCompiler.MAX_CHARS)
        assertTrue(lines.containsAll(AdultExpressionCompiler.FIXED), "eigene Grenzen und kein Druck bleiben immer")
    }

    @Test fun axesNeverTouchCeilingOrConsent() {
        val s = on.copy(expressionKeys = AdultExpressionCompiler.EXPRESSION_OPTIONS.map { it.key }.toSet())
        assertEquals(on.maxMode, s.maxMode)
        assertEquals(on.initiative, s.initiative)
        assertFalse(AdultExpressionCompiler.compile(emptyMap(), s).any { "zustimm" in it.lowercase() && "nicht" !in it.lowercase() })
    }
}
