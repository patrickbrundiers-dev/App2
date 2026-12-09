package de.vera.scenario

import de.vera.relationship.domain.EventSource
import de.vera.relationship.domain.EventType
import de.vera.relationship.domain.RelEvent
import de.vera.relationship.domain.RelationshipContext
import de.vera.relationship.domain.RelationshipModel
import de.vera.relationship.domain.ValidationStatus
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertTrue

/** Fix R1: Fiktion steht nie unter „Was ihr wirklich gemeinsam hattet“, auch nicht alte Einträge. */
class FictionContextTest {
    private fun ev(type: EventType, description: String) =
        RelEvent("e-$description", "a", type, EventSource.USER, "m", null, null, null, description, type.importance, 0L, ValidationStatus.ACCEPTED)

    private fun lines(vararg events: RelEvent) = RelationshipContext.lines(
        RelationshipContext.Input(RelationshipModel("a"), 0L, LocalDate.of(2026, 12, 9), 0, true, events.toList(), ZoneOffset.UTC),
    )

    @Test fun fictionalSceneIsMarkedAsFiction() {
        val l = lines(ev(EventType.FICTIONAL_SCENE, "Café-Treffen am Fenster"))
        assertTrue(l.none { "wirklich gemeinsam" in it && "Café-Treffen" in it })
        assertTrue(l.any { "erfunden, nicht wirklich passiert" in it && "Café-Treffen" in it })
    }

    @Test fun legacyRoleplayEntryCountsAsFiction() {
        val l = lines(ev(EventType.SHARED_EXPERIENCE, RelEvent.LEGACY_ROLEPLAY_DESCRIPTION), ev(EventType.SHARED_EXPERIENCE, "Konzertbesuch"))
        assertTrue(l.any { "wirklich gemeinsam" in it && "Konzertbesuch" in it && RelEvent.LEGACY_ROLEPLAY_DESCRIPTION !in it })
        assertTrue(l.any { "erfunden" in it && RelEvent.LEGACY_ROLEPLAY_DESCRIPTION in it })
    }
}
