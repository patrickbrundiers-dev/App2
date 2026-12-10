package de.vera.relationship.domain

import de.vera.relationship.consent.IntimacyMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Erwachsenenmodus 2.0 M5: „Anziehung“ wächst durch Flirt, hebt aber nie eine Grenze und ist kein Phasenkriterium. */
class AttractionTest {
    @Test fun flirtIsDetectedWithoutQuote() {
        val p = RuleDetector.detect("Du bist echt süß, weißt du das?").single { it.type == EventType.FLIRT }
        assertEquals(EventType.FLIRT.label, p.description)
        assertTrue(RuleDetector.detect("Wie war dein Tag?").none { it.type == EventType.FLIRT })
    }

    @Test fun flirtRaisesOnlyAttraction() {
        assertEquals(mapOf(Dimension.ATTRACTION to 1), StateUpdater.effects(EventType.FLIRT))
    }

    @Test fun attractionNeverChangesCeilingOrPhase() {
        val base = RelationshipModel(characterId = "a", kind = RelationshipKind.FRIENDSHIP, phase = Phase.GETTING_TO_KNOW)
        val hot = base.copy(dims = base.dims.copy(values = base.dims.values + (Dimension.ATTRACTION to DimensionValue(100))))
        assertEquals(NearnessPolicy.maxOffer(base, true), NearnessPolicy.maxOffer(hot, true))
        assertEquals(IntimacyMode.NORMAL, NearnessPolicy.maxOffer(hot, true))
        assertEquals(PhaseRules.advance(base).phase, PhaseRules.advance(hot).phase)
        assertTrue(Phase.entries.none { Dimension.ATTRACTION in PhaseRules.requirements(it).dimensions })
    }

    @Test fun startValueByKind() {
        assertEquals(0, Dimension.attractionStart(RelationshipKind.FRIENDSHIP))
        assertTrue(Dimension.attractionStart(RelationshipKind.COUPLE) > Dimension.attractionStart(RelationshipKind.ROMANCE))
        // Verliebt (offen oder heimlich) startet höher, „unklar“ nicht.
        assertEquals(65, Dimension.attractionStart(RelationshipKind.ROMANCE, "heimlich"))
        assertEquals(35, Dimension.attractionStart(RelationshipKind.FRIENDSHIP, "offen"))
        assertEquals(50, Dimension.attractionStart(RelationshipKind.ROMANCE, "unklar"))
    }
}
