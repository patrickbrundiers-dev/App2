package de.vera.memory

import de.vera.core.model.CharacterId
import de.vera.relationship.state.DayMood
import de.vera.relationship.state.MoodState
import java.time.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DiaryMoodTest {
    private lateinit var db: JdbcDb
    private var now = 1_000L
    private val vera = CharacterId("vera")
    private val nele = CharacterId("nele")

    @BeforeTest fun setup() {
        db = JdbcDb()
        Schema.migrate(db)
        val chat = ChatRepository(db) { now }
        chat.upsertCharacter(CharacterRecord(vera, "VERA", "verspielt", null, null, 27, 0))
        chat.upsertCharacter(CharacterRecord(nele, "Nele", "ruhig", null, null, 30, 1))
    }

    @AfterTest fun tearDown() = db.close()

    @Test fun diaryFindsRecentAndMatchingAndIsPerCharacter() {
        val d = DiaryRepository(db) { now++ }
        val day = LocalDate.of(2026, 12, 1)
        d.add(vera, "c1", day, "Er hat von seinem Vorstellungsgespräch bei der Bank am Freitag erzählt.", "m10")
        d.add(vera, "c1", day.plusDays(1), "Wir haben über Musik geredet.", "m20")
        d.add(vera, "c2", day.plusDays(2), "Er war müde von der Arbeit.", "m5")
        d.add(nele, "c3", day, "Geheimnis von Nele über das Vorstellungsgespräch.", null)
        val found = d.relevant(vera, "Wie lief das Vorstellungsgespräch?", recent = 1, matching = 2)
        assertEquals(2, found.size)
        assertTrue(found.any { "Bank" in it.summary } && found.any { "müde" in it.summary })
        assertTrue(found.none { "Nele" in it.summary })
        assertEquals("m20", d.lastCovered(vera, "c1"))
        assertEquals(3, d.deleteAll(vera))
        assertEquals(1, d.list(nele).size)
    }

    @Test fun diaryIsRemovedWithCharacter() {
        val d = DiaryRepository(db) { now++ }
        d.add(nele, "c3", LocalDate.of(2026, 12, 1), "Etwas.", null)
        ChatRepository(db) { now }.deleteCharacter(nele)
        assertEquals(0, d.list(nele).size)
    }

    @Test fun moodPersists() {
        val m = MoodRepository(db) { now }
        assertEquals(DayMood.CALM, m.get(vera).mood)
        m.save(vera, MoodState(DayMood.HURT, LocalDate.of(2026, 12, 9), DayMood.PLAYFUL, 99))
        val back = m.get(vera)
        assertEquals(DayMood.HURT, back.mood)
        assertEquals(DayMood.PLAYFUL, back.base)
        assertEquals(99L, back.until)
        assertEquals(DayMood.CALM, m.get(nele).mood)
    }

    @Test fun residenceQuestionFindsResidence() {
        // Gerätetest 2026-12-09 (restart_persist): „Wo wohne ich?“ fand „wohnt in Köln“ nicht (wohne* ≠ wohnt).
        val mem = MemoryRepository(db, clock = { now++ })
        FactExtractor.extract(vera, "Ich heiße Patrick und wohne in Köln.").candidates.forEach { mem.propose(it) }
        val r = mem.retrieve(MemoryRepository.RetrievalQuery(vera, "Wo wohne ich?")).map { it.item.content }
        assertTrue(r.any { "Köln" in it }, r.toString())
    }
}
