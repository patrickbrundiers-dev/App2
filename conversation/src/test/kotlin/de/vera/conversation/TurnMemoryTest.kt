package de.vera.conversation

import de.vera.core.model.CharacterId
import de.vera.core.model.ConversationKind
import de.vera.memory.CharacterRecord
import de.vera.memory.ChatRepository
import de.vera.memory.DiaryRepository
import de.vera.memory.MemoryRepository
import de.vera.memory.Schema
import de.vera.memory.StyleRepository
import java.time.LocalDate
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Gedächtnis im Chat-Zug (ADR-047 Schritt 2b), mit echtem SQLite/FTS5. Grundlage für WP1-Abnahmetests. */
class TurnMemoryTest {
    private val lena = CharacterId("lena")
    private val mara = CharacterId("mara")
    private val all = TurnMemory.Switches(remember = true, diary = true, learning = true)
    private lateinit var mem: MemoryRepository
    private lateinit var diary: DiaryRepository
    private lateinit var style: StyleRepository

    @BeforeTest fun setUp() {
        val db = JdbcDb(); Schema.migrate(db)
        val chat = ChatRepository(db)
        chat.upsertCharacter(CharacterRecord(lena, "Lena", "ruhig", null, null, 29, 0))
        chat.upsertCharacter(CharacterRecord(mara, "Mara", "offen", null, null, 34, 1))
        mem = MemoryRepository(db); diary = DiaryRepository(db); style = StyleRepository(db)
    }

    private fun learn(id: CharacterId, text: String, kind: ConversationKind = ConversationKind.COMPANION, escalated: Boolean = false, sw: TurnMemory.Switches = all) =
        TurnMemory.learn(mem, id, text, "c-${id.value}", "m-${text.hashCode()}", kind, escalated, sw)
    private fun recall(id: CharacterId, text: String, kind: ConversationKind = ConversationKind.COMPANION, sw: TurnMemory.Switches = all) =
        TurnMemory.recall(mem, diary, style, id, text, kind, sw)

    @Test fun factIsLearnedAndRecalledForSameCharacterOnly() {
        assertEquals(listOf("Gemerkt: Dein Gegenüber wohnt in Köln."), learn(lena, "Ich wohne in Köln."))
        assertTrue(recall(lena, "Wo wohne ich eigentlich?").knownFacts.joinToString().contains("Köln"))
        assertTrue(recall(mara, "Wo wohne ich eigentlich?").knownFacts.none { "Köln" in it }, "keine Erinnerung einer anderen Figur")
    }

    @Test fun correctionReplacesOldFact() {
        learn(lena, "Ich wohne in Köln.")
        assertEquals(listOf("Korrigiert: Dein Gegenüber wohnt in Bonn."), learn(lena, "Ich wohne in Bonn."))
        val facts = recall(lena, "Wo wohne ich?").knownFacts.joinToString()
        assertTrue("Bonn" in facts && "Köln" !in facts, facts)
    }

    @Test fun nothingLearnedInRoleplayEscalatedSceneOrWhenSwitchedOff() {
        assertTrue(learn(lena, "Ich wohne in Köln.", kind = ConversationKind.ROLEPLAY).isEmpty())
        assertTrue(learn(lena, "Ich wohne in Köln.", escalated = true).isEmpty())
        assertTrue(learn(lena, "Ich wohne in Köln.", sw = all.copy(remember = false)).isEmpty())
        assertTrue(recall(lena, "Köln").knownFacts.isEmpty())
    }

    @Test fun switchedOffMemoryIsNotRecalled() {
        learn(lena, "Ich wohne in Köln.")
        assertTrue(recall(lena, "Köln", sw = all.copy(remember = false)).knownFacts.isEmpty())
    }

    @Test fun diaryComesWithHeaderAndOnlyWhenOn() {
        diary.add(lena, "c-lena", LocalDate.of(2026, 12, 9), "Wir haben über Köln und den Dom gesprochen.", null)
        val r = recall(lena, "Erinnerst du dich an den Dom?")
        assertEquals(TurnMemory.DIARY_HEADER, r.diaryLines.first())
        assertTrue(r.diaryLines.any { "Dom" in it })
        assertTrue(recall(lena, "Dom", sw = all.copy(diary = false)).diaryLines.isEmpty())
        assertTrue(recall(mara, "Dom").diaryLines.isEmpty(), "Tagebuch einer anderen Figur bleibt getrennt")
    }
}
