package de.vera.memory

import de.vera.core.model.CharacterId
import java.time.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** WP1 G1 (Suchwörter je Fakt-Art) und G2 (Vergessen im Tagebuch). */
class SearchTermsTest {
    private lateinit var db: JdbcDb
    private lateinit var mem: MemoryRepository
    private lateinit var diary: DiaryRepository
    private val vera = CharacterId("vera")
    private val nele = CharacterId("nele")

    @BeforeTest
    fun setUp() {
        db = JdbcDb(); Schema.migrate(db)
        val chat = ChatRepository(db)
        chat.upsertCharacter(CharacterRecord(vera, "VERA", "verspielt", null, null, 27, 0))
        chat.upsertCharacter(CharacterRecord(nele, "Nele", "ruhig", null, null, 30, 1))
        mem = MemoryRepository(db); diary = DiaryRepository(db)
    }

    @AfterTest fun tearDown() = db.close()

    private fun fact(content: String, key: String) = MemoryCandidate(
        vera, MemoryType.FACT, MemoryScope.USER_REAL, content, key, SourceType.USER_EXPLICIT, MemoryOrigin.USER_STATED,
        confirmation = Confirmation.CONFIRMED,
    )

    private fun find(q: String) = mem.retrieve(MemoryRepository.RetrievalQuery(vera, q)).filter { it.textMatch }.map { it.item.content }

    @Test fun extraTermsByKeyAndDomain() {
        assertTrue("arbeit" in SearchTerms.extra("user.beruf", "Beruf deines Gegenübers: Elektriker."))
        assertTrue("musik" in SearchTerms.extra("user.mag.jazz", "Dein Gegenüber mag Jazz."))
        assertTrue("esse" in SearchTerms.extra("user.liebling.essen", "Lieblingsessen deines Gegenübers: Käsespätzle."))
        assertEquals("", SearchTerms.extra("scenario.x", "Wir waren im Kino."), "nur reale Angaben über das Gegenüber")
        assertEquals("", SearchTerms.extra("user.notiz.x", "Meine Schwester heißt Anna."), "Notizen bekommen keine erfundenen Wörter")
    }

    @Test fun shownTextStaysUnchanged() {
        mem.propose(fact("Beruf deines Gegenübers: Elektriker.", "user.beruf"))
        assertEquals(listOf("Beruf deines Gegenübers: Elektriker."), find("Was arbeite ich?"))
    }

    @Test fun refreshFillsOlderRowsOnce() {
        mem.propose(fact("Beruf deines Gegenübers: Elektriker.", "user.beruf"))
        db.execute("UPDATE memory_items SET search_text = ?", TextNormalizer.searchText("Beruf deines Gegenübers: Elektriker."))
        assertEquals(emptyList(), find("Was arbeite ich?"), "alter Stand: Wortlücke")
        assertEquals(1, mem.refreshSearchText())
        assertEquals(0, mem.refreshSearchText(), "idempotent")
        assertEquals(listOf("Beruf deines Gegenübers: Elektriker."), find("Was arbeite ich?"))
    }

    @Test fun forgetMentionRemovesOnlyMatchingSentencesOfThisFigure() {
        val d = LocalDate.of(2026, 12, 9)
        diary.add(vera, null, d, "Wir sprachen über Jazz.", null)
        diary.add(vera, null, d, "Er kochte Pasta. Danach lief Jazz im Radio. Es war schön.", null)
        diary.add(vera, null, d, "Heute ging es ums Wetter.", null)
        diary.add(nele, null, d, "Jazz war sein Thema.", null)
        assertEquals(2, diary.forgetMention(vera, "Jazz"))
        assertEquals(setOf("Er kochte Pasta. Es war schön.", "Heute ging es ums Wetter."), diary.list(vera).map { it.summary }.toSet())
        assertEquals(1, diary.list(nele).size)
        assertTrue(diary.relevant(vera, "Jazz").none { "Jazz" in it.summary }, "auch aus dem Suchindex")
        assertEquals(0, diary.forgetMention(vera, "das"), "Füllwörter allein löschen nichts")
    }
}
