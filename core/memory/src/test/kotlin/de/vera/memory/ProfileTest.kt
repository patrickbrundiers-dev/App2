package de.vera.memory

import de.vera.core.model.CharacterId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ProfileTest {
    @Test fun profileIsStoredAndSurvivesMigrationFromV4() {
        val db = JdbcDb()
        Schema.migrateTo(db, 4)
        val chat = ChatRepository(db)
        db.execute(
            "INSERT INTO characters(character_id, name, description, sort_order, created_at, updated_at) VALUES ('alt', 'Alt', 'x', 0, 1, 1)",
        )
        Schema.migrate(db)
        assertEquals(CharacterProfile(), chat.character(CharacterId("alt"))!!.profile)
        val p = CharacterProfile(appearance = "schlank, dunkle Haare", origin = "Köln", job = "Brautmodenberaterin", hobbies = "Vintage-Kleider", backstory = "falsche Nummer")
        chat.upsertCharacter(chat.character(CharacterId("alt"))!!.copy(profile = p))
        assertEquals(p, chat.character(CharacterId("alt"))!!.profile)
        db.close()
    }

    @Test fun promptLinesSkipEmptyFieldsAndClip() {
        assertEquals(emptyList(), CharacterProfile().promptLines(null))
        val lines = CharacterProfile(job = "Ärztin", backstory = "Ihr habt euch im Zug kennengelernt.").promptLines(29)
        assertEquals(2, lines.size)
        assertTrue(lines[0].contains("Alter: 29") && lines[0].contains("Beruf: Ärztin") && !lines[0].contains("Aussehen"), lines[0])
        assertEquals("Wie ihr euch kennt: Ihr habt euch im Zug kennengelernt.", lines[1])
        val long = CharacterProfile(hobbies = "a ".repeat(400)).promptLines(null).single()
        assertTrue(long.length < 400 && long.contains("…"), long)
    }
}
