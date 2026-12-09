package de.vera.memory

import de.vera.core.model.CharacterId
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class MemoryTest {
    private lateinit var db: JdbcDb
    private var now = 1_700_000_000_000L
    private lateinit var chat: ChatRepository
    private lateinit var mem: MemoryRepository
    private val vera = CharacterId("vera")
    private val nele = CharacterId("nele")

    @BeforeTest
    fun setUp() {
        db = JdbcDb()
        Schema.migrate(db)
        chat = ChatRepository(db) { now }
        mem = MemoryRepository(db, { now })
        chat.upsertCharacter(CharacterRecord(vera, "VERA", "verspielt", null, null, 27, 0))
        chat.upsertCharacter(CharacterRecord(nele, "Nele", "ruhig", null, null, 30, 1))
    }

    @AfterTest
    fun tearDown() = db.close()

    private fun fact(c: CharacterId, content: String, key: String, scope: MemoryScope = MemoryScope.USER_REAL, source: SourceType = SourceType.USER_EXPLICIT, importance: Double = 0.6) =
        MemoryCandidate(c, MemoryType.FACT, scope, content, key, source, if (source == SourceType.ROLEPLAY) MemoryOrigin.ROLEPLAY_ESTABLISHED else MemoryOrigin.USER_STATED,
            confirmation = if (source == SourceType.MODEL_INFERENCE) Confirmation.UNCONFIRMED else Confirmation.CONFIRMED, importance = importance,
            sensitivity = if (scope == MemoryScope.INTIMATE_FICTION) Sensitivity.INTIMATE_FICTION else Sensitivity.NORMAL)

    private fun retrieve(c: CharacterId, text: String, fiction: Boolean = false) =
        mem.retrieve(MemoryRepository.RetrievalQuery(c, text, includeFiction = fiction)).map { it.item.content }

    @Test
    fun migrationIsIdempotentAndVersioned() {
        assertEquals(Schema.VERSION, Schema.currentVersion(db))
        Schema.migrate(db)
        assertEquals(Schema.VERSION, Schema.currentVersion(db))
    }

    @Test
    fun migrationFromV1KeepsDataAndAddsIntimacy() {
        val old = JdbcDb()
        Schema.migrateTo(old, 1)
        old.execute("INSERT INTO characters VALUES ('vera','VERA','',NULL,NULL,27,0,1,1)")
        old.execute("INSERT INTO conversations VALUES ('c','vera','COMPANION','',0,1,1)")
        old.execute("INSERT INTO messages(message_id, conversation_id, role, text, created_at) VALUES ('m','c','USER','Hallo',1)")
        Schema.migrate(old)
        assertEquals(Schema.VERSION, Schema.currentVersion(old))
        val msgs = ChatRepository(old).messages("c")
        assertEquals("Hallo" to "NORMAL", msgs.single().text to msgs.single().intimacy)
        ChatRepository(old).appendMessage("c", "ASSISTANT", "x", intimacy = "ROMANTIC")
        assertFailsWith<Exception> { ChatRepository(old).appendMessage("c", "USER", "y", intimacy = "WILD") }
        old.close()
    }

    @Test
    fun newerDatabaseIsRejectedNotOverwritten() {
        db.execute("PRAGMA user_version = 99")
        assertFailsWith<IllegalStateException> { Schema.migrate(db) }
    }

    @Test
    fun charactersAreIsolated() {
        mem.propose(fact(vera, "Lieblingsessen deines Gegenübers: Käsespätzle.", "user.liebling.essen"))
        mem.propose(fact(nele, "Lieblingsessen deines Gegenübers: Sushi.", "user.liebling.essen"))
        assertEquals(listOf("Lieblingsessen deines Gegenübers: Käsespätzle."), retrieve(vera, "Was ist mein Lieblingsessen?"))
        assertEquals(listOf("Lieblingsessen deines Gegenübers: Sushi."), retrieve(nele, "Was ist mein Lieblingsessen?"))
    }

    @Test
    fun germanSearchFoldsUmlautsAndEszett() {
        mem.propose(fact(vera, "Dein Gegenüber wohnt in der Hauptstraße in München.", "user.wohnort"))
        assertEquals(1, retrieve(vera, "munchen").size)
        assertEquals(1, retrieve(vera, "Hauptstrasse").size)
        assertEquals(1, retrieve(vera, "MÜNCHEN?").size)
    }

    @Test
    fun ftsSyntaxInUserTextIsHarmless() {
        mem.propose(fact(vera, "Dein Gegenüber mag Jazz.", "user.mag.jazz"))
        retrieve(vera, "NOT AND OR \" * ( ) NEAR jazz^")
        assertEquals(1, retrieve(vera, "jazz\"").size)
    }

    @Test
    fun correctionSupersedesAndOldIsNeverRetrieved() {
        val first = assertIs<ProposalResult.Inserted>(mem.propose(fact(vera, "Dein Gegenüber heißt Patrik.", "user.name")))
        val r = mem.propose(fact(vera, "Dein Gegenüber heißt Patrick.", "user.name", source = SourceType.USER_CORRECTION))
        val sup = assertIs<ProposalResult.Superseded>(r)
        assertEquals(first.memoryId, sup.oldMemoryId)
        assertEquals(listOf("Dein Gegenüber heißt Patrick."), retrieve(vera, "Wie heiße ich?"))
        assertEquals(MemoryStatus.SUPERSEDED, mem.byId(first.memoryId)!!.status)
        assertEquals(listOf(first.memoryId), mem.history(sup.newMemoryId).map { it.memoryId })
        assertEquals(1L, db.longValue("SELECT count(*) FROM memory_corrections"))
    }

    @Test
    fun duplicateDoesNotCreateSecondRow() {
        mem.propose(fact(vera, "Dein Gegenüber mag Jazz.", "user.mag.jazz"))
        assertIs<ProposalResult.Duplicate>(mem.propose(fact(vera, "dein gegenüber mag jazz", "user.mag.jazz")))
        assertEquals(1, mem.list(vera).size)
    }

    @Test
    fun inferenceNeverOverridesUserStatement() {
        mem.propose(fact(vera, "Ruhetag ist Sonntag.", "user.ruhetag", scope = MemoryScope.CHARACTER))
        val r = mem.propose(fact(vera, "Ruhetag ist Montag.", "user.ruhetag", scope = MemoryScope.CHARACTER, source = SourceType.MODEL_INFERENCE))
        assertIs<ProposalResult.Rejected>(r)
    }

    @Test
    fun fictionNeverBecomesRealUserFact() {
        assertIs<ProposalResult.Rejected>(mem.propose(fact(vera, "Du bist Kapitän.", "user.beruf", source = SourceType.ROLEPLAY)))
        // Auch an der Regelprüfung vorbei lehnt die Datenbank ab (CHECK).
        assertFailsWith<Exception> {
            db.execute(
                "INSERT INTO memory_items(memory_id, character_id, memory_type, scope, content, search_text, normalized_key, source_type, origin, created_at, updated_at, confidence, confirmation_status, sensitivity, status) " +
                    "VALUES ('x','vera','FACT','USER_REAL','a','a','k','ROLEPLAY','roleplay_established',1,1,0.5,'UNCONFIRMED','NORMAL','ACTIVE')",
            )
        }
    }

    @Test
    fun fictionOnlyInRoleplay() {
        mem.propose(fact(vera, "Im Spiel ist das Schiff gesunken.", "story.schiff", scope = MemoryScope.SHARED_FICTION, source = SourceType.ROLEPLAY))
        assertTrue(retrieve(vera, "Schiff").isEmpty())
        assertEquals(1, retrieve(vera, "Schiff", fiction = true).size)
    }

    @Test
    fun deleteIsRealIncludingIndexAndLogWithoutContent() {
        val id = (mem.propose(fact(vera, "Geheimnis Blaubeerkuchen", "user.notiz.x")) as ProposalResult.Inserted).memoryId
        assertTrue(mem.delete(id))
        assertTrue(retrieve(vera, "Blaubeerkuchen").isEmpty())
        assertEquals(0L, db.longValue("SELECT count(*) FROM memory_items_fts WHERE memory_items_fts MATCH 'blaubeerkuchen'"))
        db.execute("INSERT INTO memory_items_fts(memory_items_fts) VALUES ('integrity-check')")
        val log = chat.deletionLog()
        assertEquals("memory_item" to 1L, log.last().first to log.last().second)
        assertFalse(db.query("SELECT * FROM deletion_log") { r -> (1..4).map { r.string(it - 1) } }.flatten().any { it?.contains("Blaubeer") == true })
    }

    @Test
    fun intimateMemoriesAreIsolatedAndClearedAtOnce() {
        val c = fact(vera, "Intimtestsatz Mondschein", "intim.1", scope = MemoryScope.INTIMATE_FICTION, source = SourceType.ROLEPLAY)
            .copy(type = MemoryType.EPISODE, confirmation = Confirmation.UNCONFIRMED)
        assertIs<ProposalResult.Inserted>(mem.propose(c))
        assertTrue(retrieve(vera, "Mondschein", fiction = true).isEmpty())
        assertTrue(mem.list(vera).isEmpty())
        assertEquals(1, mem.retrieveIntimate(vera, "Mondschein").size)
        assertEquals(1, mem.clearIntimate(vera))
        assertTrue(mem.retrieveIntimate(vera, "Mondschein").isEmpty())
        // Intime Inhalte nie in der normalen Tabelle.
        assertIs<ProposalResult.Rejected>(mem.propose(c.copy(scope = MemoryScope.SHARED_FICTION)))
    }

    @Test
    fun deletingCharacterDeletesEverything() {
        val conv = chat.currentConversation(nele)
        chat.appendMessage(conv.conversationId, "USER", "Hallo")
        mem.propose(fact(nele, "Dein Gegenüber mag Tee.", "user.mag.tee"))
        chat.deleteCharacter(nele)
        assertEquals(0L, db.longValue("SELECT count(*) FROM messages"))
        assertEquals(0L, db.longValue("SELECT count(*) FROM memory_items WHERE character_id = 'nele'"))
        assertEquals(0L, db.longValue("SELECT count(*) FROM memory_items_fts WHERE memory_items_fts MATCH 'tee'"))
    }

    @Test
    fun underageCharacterRejected() {
        assertFailsWith<IllegalArgumentException> { chat.upsertCharacter(CharacterRecord(CharacterId("x"), "X", "", null, null, 17, 2)) }
        assertFailsWith<Exception> { db.execute("INSERT INTO characters VALUES ('y','Y','',NULL,NULL,16,0,1,1)") }
    }

    @Test
    fun importantFactsComeAlongWithoutTextMatch() {
        mem.propose(fact(vera, "Dein Gegenüber heißt Patrick.", "user.name", importance = 0.95))
        mem.propose(fact(vera, "Dein Gegenüber mag Jazz.", "user.mag.jazz"))
        val r = retrieve(vera, "Hi, da bin ich wieder!")
        assertEquals(listOf("Dein Gegenüber heißt Patrick."), r)
    }

    @Test
    fun disputedIsNotRetrieved() {
        val id = (mem.propose(fact(vera, "Dein Gegenüber mag Jazz.", "user.mag.jazz")) as ProposalResult.Inserted).memoryId
        mem.markDisputed(id)
        assertTrue(retrieve(vera, "Jazz").isEmpty())
        mem.confirm(id)
        assertEquals(1, retrieve(vera, "Jazz").size)
    }

    @Test
    fun forgetMatchingDeletesOnlyMatches() {
        mem.propose(fact(vera, "Dein Gegenüber mag Jazz.", "user.mag.jazz"))
        mem.propose(fact(vera, "Dein Gegenüber mag Tee.", "user.mag.tee"))
        assertEquals(listOf("Dein Gegenüber mag Jazz."), mem.forgetMatching(vera, "Jazz"))
        assertEquals(listOf("Dein Gegenüber mag Tee."), mem.list(vera).map { it.content })
    }

    @Test
    fun conversationsAndMessagesPersist() {
        val conv = chat.currentConversation(vera)
        chat.appendMessage(conv.conversationId, "USER", "Hallo")
        chat.appendMessage(conv.conversationId, "ASSISTANT", "Hi!")
        chat.updateConversation(conv.conversationId, "ROLEPLAY", "Strand", 1)
        val again = chat.currentConversation(vera)
        assertEquals(conv.conversationId, again.conversationId)
        assertEquals("Strand", again.scene)
        assertEquals(listOf("Hallo", "Hi!"), chat.messages(conv.conversationId).map { it.text })
        chat.clearConversation(conv.conversationId)
        assertTrue(chat.messages(conv.conversationId).isEmpty())
    }

    @Test
    fun retrievalStaysFastWithTwentyThousandItems() {
        db.transaction {
            repeat(20_000) { i ->
                mem.propose(fact(vera, "Erinnerung $i über Thema ${i % 97} und Ort ${i % 13}", "k.$i"))
            }
        }
        mem.propose(fact(vera, "Lieblingsessen deines Gegenübers: Käsespätzle.", "user.liebling.essen"))
        val times = (1..30).map {
            val t0 = System.nanoTime()
            retrieve(vera, "Was ist mein Lieblingsessen?")
            (System.nanoTime() - t0) / 1e6
        }.sorted()
        assertEquals("Lieblingsessen deines Gegenübers: Käsespätzle.", retrieve(vera, "Lieblingsessen").first())
        // Ziel Detailplan §15: < 200 ms. Auf dem Testrechner großzügig, gemessen wird auf dem Gerät.
        assertTrue(times[times.size * 95 / 100] < 200.0, "p95 ${times[times.size * 95 / 100]} ms")
    }
}
