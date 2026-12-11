package de.vera.conversation

import de.vera.core.model.CharacterId
import de.vera.core.model.ConversationKind
import de.vera.memory.CharacterRecord
import de.vera.memory.ChatRepository
import de.vera.memory.RelationshipStore
import de.vera.memory.Schema
import de.vera.relationship.domain.EventSource
import de.vera.relationship.domain.EventType
import de.vera.relationship.domain.RelEvent
import de.vera.relationship.domain.RelationshipModel
import de.vera.relationship.domain.ValidationStatus
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Begleiterin 2.0 (ADR-050): Unterschied Alltag/Begleiterin, Jahrestage, gemeinsame Momente, Menütexte. */
class CompanionModeTest {
    private val zone = ZoneOffset.UTC
    private val start = LocalDate.of(2026, 11, 10)
    private fun at(d: LocalDate) = d.atTime(12, 0).toInstant(zone).toEpochMilli()

    // ---------------------------------------------------------------- B1 / B4

    @Test fun initiativeOnlyInCompanionAndNoNotificationsInEverydayChat() {
        assertTrue(CompanionMode.initiativeAllowed(ConversationKind.COMPANION))
        assertTrue(!CompanionMode.initiativeAllowed(ConversationKind.NORMAL))
        assertTrue(!CompanionMode.initiativeAllowed(ConversationKind.ROLEPLAY))
        assertTrue(CompanionMode.proactiveAllowed(ConversationKind.COMPANION))
        assertTrue(!CompanionMode.proactiveAllowed(ConversationKind.NORMAL))
        assertTrue(CompanionMode.proactiveAllowed(ConversationKind.ROLEPLAY), "Rollenspiel wie bisher (neutrale Vorlage)")
    }

    @Test fun labelsFollowFigureGender() {
        assertEquals("Begleiterin", CompanionMode.label(ConversationKind.COMPANION, male = false))
        assertEquals("Begleiter", CompanionMode.label(ConversationKind.COMPANION, male = true))
        assertEquals("Alltag", CompanionMode.label(ConversationKind.NORMAL, male = true))
        assertEquals("Rollenspiel", CompanionMode.label(ConversationKind.ROLEPLAY, male = false))
        ConversationKind.entries.forEach { assertTrue(CompanionMode.hint(it).isNotBlank()) }
    }

    // ---------------------------------------------------------------- B3 Jahrestage

    @Test fun anniversaryOnTheDay() {
        val line = CompanionMode.anniversaryLine(start, start.plusMonths(1), lastDay = start.plusMonths(1).minusDays(1))
        assertNotNull(line)
        assertTrue(line.startsWith("Heute ist es genau einen Monat her"), line)
        assertTrue("ohne etwas von deinem Gegenüber zu erwarten" in line)
    }

    @Test fun anniversaryOnlyOncePerDayAndOnlyOnMilestones() {
        val day = start.plusWeeks(1)
        assertNull(CompanionMode.anniversaryLine(start, day, lastDay = day), "heute schon geschrieben")
        assertNull(CompanionMode.anniversaryLine(start, start.plusDays(12), lastDay = start.plusDays(11)), "kein Jahrestag")
        assertNull(CompanionMode.anniversaryLine(start, start, lastDay = null), "erster Tag")
    }

    @Test fun missedAnniversaryIsMentionedLateButOnlyOnce() {
        val m = start.plusMonths(1)
        val late = CompanionMode.anniversaryLine(start, m.plusDays(2), lastDay = m.minusDays(3))
        assertNotNull(late)
        assertTrue(late.startsWith("Vor 2 Tagen war es genau einen Monat her"), late)
        assertTrue(CompanionMode.anniversaryLine(start, m.plusDays(1), lastDay = m.minusDays(1))!!.startsWith("Gestern"))
        assertNull(CompanionMode.anniversaryLine(start, m.plusDays(2), lastDay = m), "am Tag selbst schon geschrieben")
        assertNull(CompanionMode.anniversaryLine(start, m.plusDays(5), lastDay = m.minusDays(3)), "zu lange her")
    }

    @Test fun yearsAndHundredDays() {
        assertTrue(CompanionMode.anniversaryLine(start, start.plusDays(100), start.plusDays(99))!!.contains("hundert Tage"))
        assertTrue(CompanionMode.anniversaryLine(start, start.plusYears(1), start.plusYears(1).minusDays(1))!!.contains("ein Jahr her"))
        assertTrue(CompanionMode.anniversaryLine(start, start.plusYears(2), start.plusYears(2).minusDays(1))!!.contains("2 Jahre her"))
    }

    // ---------------------------------------------------------------- B3 gemeinsame Momente

    private val today = LocalDate.of(2026, 12, 10)
    private val moments = listOf(
        CompanionMode.Moment("Gemeinsam über die renovierte Küche gefreut", at(today.minusDays(20))),
        CompanionMode.Moment("Ehrlich über den Streit mit dem Bruder geredet", at(today.minusDays(3))),
    )

    @Test fun matchingMomentComesWhenTheTopicFits() {
        val line = CompanionMode.momentLine(moments, "Die Küchenlampe ist schon wieder kaputt", today, lastDay = today, zone)
        assertNotNull(line, "passt zum Stichwort, auch später am Tag")
        assertTrue("renovierte Küche" in line && "vor 2 Wochen" in line, line)
        assertTrue("nichts dazuerfinden" in line)
    }

    @Test fun unpromptedMomentOnlyOnFirstTalkOfDayAndOnlyOlderOnes() {
        assertNull(CompanionMode.momentLine(moments, "Na du", today, lastDay = today, zone), "nicht bei jeder Nachricht")
        val line = CompanionMode.momentLine(moments, "Na du", today, lastDay = today.minusDays(1), zone)
        assertNotNull(line)
        assertTrue("renovierte Küche" in line, "nur der ältere Moment (ab 7 Tagen)")
        assertNull(CompanionMode.momentLine(moments.drop(1), "Na du", today, lastDay = today.minusDays(1), zone), "zu frisch")
    }

    @Test fun fictionAndUnconfirmedEventsAreNeverMoments() {
        fun ev(type: EventType, desc: String, status: ValidationStatus = ValidationStatus.ACCEPTED) =
            RelEvent("e-$desc", "lena", type, EventSource.RULE, "m", null, null, null, desc, type.importance, at(today.minusDays(10)), status)
        val list = CompanionMode.moments(
            listOf(
                ev(EventType.FICTIONAL_SCENE, "Treffen im Café"),
                ev(EventType.SHARED_EXPERIENCE, "Konzert", ValidationStatus.PENDING_CONFIRMATION),
                ev(EventType.RUDE, "Gemeine Bemerkung"),
                ev(EventType.INSIDE_JOKE, "Der Witz mit dem Toaster"),
            ),
        )
        assertEquals(listOf("Der Witz mit dem Toaster"), list.map { it.text })
    }

    @Test fun onlyCompanionGetsLinesAndSeriousMomentsStayQuiet() {
        val base = CompanionMode.Input(
            ConversationKind.COMPANION, "Na du", start.plusMonths(1), start.plusMonths(1).minusDays(1), at(start), moments, zone = zone,
        )
        assertEquals(1, CompanionMode.turnLines(base).size, "Jahrestag ersetzt die Erinnerung von sich aus")
        assertTrue(CompanionMode.turnLines(base.copy(kind = ConversationKind.NORMAL)).isEmpty())
        assertTrue(CompanionMode.turnLines(base.copy(kind = ConversationKind.ROLEPLAY)).isEmpty())
        assertTrue(CompanionMode.turnLines(base.copy(serious = true)).isEmpty())
    }

    // ---------------------------------------------------------------- Datenbank

    @Test fun loadUsesEarliestStartAndAcceptedMoments() {
        val db = JdbcDb(); Schema.migrate(db)
        val lena = CharacterId("lena")
        var now = at(start)
        val chat = ChatRepository(db) { now }
        chat.upsertCharacter(CharacterRecord(lena, "Lena", "ruhig", null, null, 29, 0))
        val store = RelationshipStore(db, { now }, zone)
        store.initialize(RelationshipModel(characterId = "lena"))
        now = at(start.plusDays(2))
        val conv = chat.currentConversation(lena)
        chat.appendMessage(conv.conversationId, "USER", "Hallo", "m1", "NORMAL", null)
        val model = store.load(lena)
        store.saveTurn(
            model,
            listOf(RelEvent("e1", "lena", EventType.HONEST_TALK, EventSource.RULE, "m1", conv.conversationId, null, null, "Ehrlich über die Arbeit geredet", 2, now, ValidationStatus.ACCEPTED)),
        )
        val day = start.plusMonths(1)
        val lines = CompanionMode.load(store, chat, lena, ConversationKind.COMPANION, "Wie läuft die Arbeit bei dir?", day, day.minusDays(1), false, zone)
        assertTrue(lines.any { it.startsWith("Heute ist es genau einen Monat her") }, "Beginn = Anlage der Beziehung (früher als erste Nachricht)")
        assertTrue(lines.any { "Ehrlich über die Arbeit geredet" in it }, lines.toString())
        assertTrue(CompanionMode.load(store, chat, lena, ConversationKind.NORMAL, "Arbeit", day, day.minusDays(1), false, zone).isEmpty())
    }
}
