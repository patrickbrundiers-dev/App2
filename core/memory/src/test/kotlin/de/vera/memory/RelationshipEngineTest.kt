package de.vera.memory

import de.vera.core.model.CharacterId
import de.vera.relationship.domain.ConflictStatus
import de.vera.relationship.domain.Dimension
import de.vera.relationship.domain.Phase
import de.vera.relationship.domain.RelationshipKind
import de.vera.relationship.state.Stage
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Phase 4: der Weg einer Chatnachricht durch Erkennung, Prüfung, Speicher, Kontext und Anzeige. */
class RelationshipEngineTest {
    private var now = 1_765_000_000_000L
    private var msg = 0
    private val id = CharacterId("v")

    private fun setup(): Pair<JdbcDb, RelationshipEngine> {
        val db = JdbcDb()
        Schema.migrate(db)
        ChatRepository(db).upsertCharacter(CharacterRecord(id, "VERA", "x", null, null, 27, 0))
        return db to RelationshipEngine(db, RelationshipRepository(db) { now }, { now }, ZoneOffset.UTC)
    }

    private fun RelationshipEngine.say(text: String, day: LocalDate = LocalDate.of(2026, 12, 9), romance: Boolean = true, intimate: Boolean = false): RelationshipEngine.Turn {
        now += 60_000
        return onUserMessage(id, "c1", "m${++msg}", text, romance, intimateScene = intimate, today = day)
    }

    @Test fun flirtRaisesAttractionOnlyWithRomanceAndSurvivesReload() {
        // Erwachsenenmodus 2.0 M5: „Anziehung“ steht in den vorhandenen Dimensionszeilen, ohne Schemaänderung.
        val (db, e) = setup()
        assertEquals(0, e.say("Du bist echt süß", romance = false).model.dims[de.vera.relationship.domain.Dimension.ATTRACTION])
        assertEquals(5, e.say("Du bist echt süß").model.dims[de.vera.relationship.domain.Dimension.ATTRACTION])
        assertEquals(5, e.store.load(id).dims[de.vera.relationship.domain.Dimension.ATTRACTION])
        val start = e.startAt(id, de.vera.relationship.state.Stage.IN_LOVE, romanceAllowed = true)
        assertEquals(50, start.model.dims[de.vera.relationship.domain.Dimension.ATTRACTION])
        assertEquals(65, e.startAt(id, de.vera.relationship.state.Stage.IN_LOVE, romanceAllowed = true, feelings = "offen").model.dims[de.vera.relationship.domain.Dimension.ATTRACTION])
        // Ohne erlaubte Romantik zählt das Gefühl nicht (Freundschaft, 0).
        assertEquals(0, e.startAt(id, de.vera.relationship.state.Stage.IN_LOVE, romanceAllowed = false, feelings = "offen").model.dims[de.vera.relationship.domain.Dimension.ATTRACTION])
        db.close()
    }

    @Test fun conflictFromChatTextHealsInSteps() {
        val (db, e) = setup()
        assertEquals(ConflictStatus.OPEN, e.say("Halt die Fresse").model.conflicts.single().status)
        assertEquals(ConflictStatus.ACKNOWLEDGED, e.say("Sorry").model.conflicts.single().status)
        // Ein weiteres „Sorry“ bewegt nichts.
        e.say("Sorry nochmal, sorry")
        assertEquals(ConflictStatus.ACKNOWLEDGED, e.store.load(id).conflicts.single().status)
        e.say("Ich war einfach gestresst von der Arbeit")
        e.say("Ich verstehe, dass dich das verletzt hat")
        val t = e.say("Lass uns abmachen, dass ich sage, wenn ich gestresst bin")
        assertEquals(ConflictStatus.RESOLVED, t.model.conflicts.single().status)
        assertTrue(t.promptLines.none { "Offen zwischen euch" in it })
        db.close()
    }

    @Test fun niceWordsAloneChangeNothingAndDisplayFollows() {
        val (db, e) = setup()
        val before = e.current(id, true).model.dims
        repeat(20) { e.say("Du bist toll") }
        val t = e.say("gut und dir?")
        assertEquals(before, t.model.dims)
        assertEquals(Stage.STRANGERS, RelationshipRepository(db).get(id).stage)
        assertEquals(1, RelationshipRepository(db).get(id).conversationDays)
        db.close()
    }

    @Test fun absenceKeepsValuesAndGreetsWithoutReproach() {
        val (db, e) = setup()
        e.say("Meine Schwester zieht nach Berlin", day = LocalDate.of(2026, 11, 1))
        val dims = e.store.load(id).dims
        val t = e.say("Hi, da bin ich wieder", day = LocalDate.of(2026, 12, 9))
        assertEquals(dims, t.model.dims)
        assertTrue(t.promptLines.any { "ohne Vorwurf" in it }, t.promptLines.toString())
        db.close()
    }

    @Test fun intimateScenesLeaveNoContent() {
        val (db, e) = setup()
        e.say("Ehrlich gesagt mag ich das sehr, meine Freundin hat mir das gezeigt", intimate = true)
        assertTrue(e.store.allEvents(id).isEmpty())
        e.say("Du bist so dumm", intimate = true)
        val events = e.store.allEvents(id)
        assertEquals(1, events.size)
        assertEquals("", events.single().description)
        db.close()
    }

    @Test fun startStageAndProposalNeedTheUser() {
        val (db, e) = setup()
        val t = e.startAt(id, Stage.CLOSE_FRIENDS, romanceAllowed = true)
        assertEquals(Phase.EMOTIONAL_CLOSENESS, t.model.phase)
        assertEquals(Stage.CLOSE_FRIENDS, RelationshipRepository(db).get(id).stage)
        // Viel Zuneigung: Die Figur darf Romantik nur vorschlagen.
        db.execute("UPDATE relationship_dimensions SET value = 80 WHERE character_id = 'v' AND dimension_key = 'AFFECTION'")
        val proposed = e.say("Wie war dein Tag?")
        assertEquals(RelationshipKind.FRIENDSHIP, proposed.model.kind)
        assertEquals(RelationshipKind.ROMANCE, proposed.model.proposedKind)
        assertEquals(Stage.IN_LOVE, RelationshipRepository(db).get(id).proposed)
        val accepted = e.acceptProposal(id, true)
        assertEquals(RelationshipKind.ROMANCE, accepted.model.kind)
        assertEquals(Stage.IN_LOVE, RelationshipRepository(db).get(id).stage)
        // Zurücksetzen.
        assertEquals(Phase.GETTING_TO_KNOW, e.startAt(id, null, true).model.phase)
        assertEquals(0, e.store.load(id).dims[Dimension.FAMILIARITY])
        db.close()
    }

    @Test fun sharedExperienceIsRemembered() {
        val (db, e) = setup()
        e.sharedExperience(id, "Gemeinsames Rollenspiel", true)
        val t = e.say("Hey")
        assertTrue(t.promptLines.any { "Gemeinsames Rollenspiel" in it }, t.promptLines.toString())
        db.close()
    }
}

/** Phase 5: Daten für die Übersicht und Korrektur aus der Oberfläche. */
class RelationshipOverviewTest {
    private val id = CharacterId("v")

    @Test fun overviewListsAndCorrects() {
        val db = JdbcDb()
        Schema.migrate(db)
        ChatRepository(db).upsertCharacter(CharacterRecord(id, "VERA", "x", null, null, 27, 0))
        var now = 1_765_000_000_000L
        val e = RelationshipEngine(db, RelationshipRepository(db) { now }, { now }, ZoneOffset.UTC)
        e.sharedExperience(id, "Kino", true)
        now += 60_000
        e.onUserMessage(id, "c", "m1", "Ich verspreche dir, morgen erzähle ich mehr", true, today = LocalDate.of(2026, 12, 9))
        val o = e.overview(id, true)
        assertEquals(listOf("Kino"), o.timeline.filter { it.type.name == "SHARED_EXPERIENCE" }.map { it.description })
        assertEquals(1, o.promises.size)
        val kino = o.timeline.first { it.description == "Kino" }
        e.correct(id, kino.id, delete = false, romanceAllowed = true)
        assertTrue(e.overview(id, true).timeline.none { it.id == kino.id })
        assertEquals(Dimension.SHARED_HISTORY.start, e.overview(id, true).model.dims[Dimension.SHARED_HISTORY])
        db.close()
    }
}
