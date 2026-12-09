package de.vera.memory

import de.vera.character.BehaviorRule
import de.vera.character.CharacterSettings
import de.vera.character.Presets
import de.vera.character.Source
import de.vera.core.model.CharacterId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CharacterSettingsTest {
    private var now = 1_000L
    private fun setup(): Triple<JdbcDb, ChatRepository, CharacterSettingsRepository> {
        val db = JdbcDb()
        Schema.migrate(db)
        return Triple(db, ChatRepository(db) { now }, CharacterSettingsRepository(db) { now })
    }

    @Test fun v6DatabaseMigratesAndOldCharactersHaveEmptySettings() {
        val db = JdbcDb()
        Schema.migrateTo(db, 6)
        ChatRepository(db).upsertCharacter(CharacterRecord(CharacterId("v"), "VERA", "x", null, null, 27, 0))
        Schema.migrate(db)
        assertEquals(Schema.VERSION, Schema.currentVersion(db))
        val s = CharacterSettingsRepository(db).get(CharacterId("v"))
        assertTrue(s.isEmpty)
        db.close()
    }

    @Test fun saveAndLoadKeepsEverything() {
        val (db, chat, repo) = setup()
        val id = CharacterId("a")
        chat.upsertCharacter(CharacterRecord(id, "Lina", "", null, null, 25, 0))
        val s = Presets.find("realistin")!!.settings.with("vorliebe.essen", "Ramen")
            .copy(rules = Presets.find("realistin")!!.settings.rules + BehaviorRule("u1", "wenn es spät wird", "wünscht sie eine gute Nacht"))
        repo.save(id, s)
        assertEquals(s, repo.get(id))
        db.close()
    }

    @Test fun charactersAreStrictlySeparatedAndDeletedTogether() {
        val (db, chat, repo) = setup()
        val a = CharacterId("a"); val b = CharacterId("b")
        chat.upsertCharacter(CharacterRecord(a, "A", "", null, null, 25, 0))
        chat.upsertCharacter(CharacterRecord(b, "B", "", null, null, 30, 1))
        repo.save(a, Presets.find("vera")!!.settings)
        repo.save(b, Presets.find("vera")!!.settings) // gleiche Regel-IDs aus der Vorlage bei zwei Figuren
        repo.save(b, CharacterSettings().with("sprache.emojis", "keine"))
        assertEquals("selten", repo.get(a).single("sprache.emojis"))
        assertEquals("keine", repo.get(b).single("sprache.emojis"))
        chat.deleteCharacter(a)
        assertEquals(0L, db.longValue("SELECT count(*) FROM character_traits WHERE character_id = 'a'"))
        assertEquals(1L, db.longValue("SELECT count(*) FROM character_traits WHERE character_id = 'b'"))
        db.close()
    }

    @Test fun versionsAreKeptAndRestorable() {
        val (db, chat, repo) = setup()
        val id = CharacterId("a")
        val first = CharacterRecord(id, "Lina", "ruhig", null, null, 25, 0)
        chat.upsertCharacter(first)
        repo.save(id, CharacterSettings().with("sprache.emojis", "keine"), "Gespeichert", first)
        now += 1000
        val second = first.copy(description = "laut")
        chat.upsertCharacter(second)
        repo.save(id, CharacterSettings().with("sprache.emojis", "gern"), "Gespeichert", second)
        val versions = repo.versions(id)
        assertEquals(2, versions.size)
        assertTrue(repo.restore(id, versions.last().id, chat))
        assertEquals("keine", repo.get(id).single("sprache.emojis"))
        assertEquals("ruhig", chat.character(id)!!.description)
        repeat(15) { now += 1000; repo.save(id, CharacterSettings(), "x", first) }
        assertEquals(CharacterSettingsRepository.MAX_VERSIONS, repo.versions(id).size)
        db.close()
    }

    @Test fun duplicateCopiesProfileButNotMemoryOrRelationship() {
        val (db, chat, repo) = setup()
        val a = CharacterId("a")
        chat.upsertCharacter(CharacterRecord(a, "Lina", "ruhig", "Schatz", null, 25, 0, CharacterProfile(job = "Fotografin")))
        repo.save(a, Presets.find("traeumerin")!!.settings)
        db.execute("INSERT INTO relationship_state(character_id, stage, familiarity, trust, affection, updated_at) VALUES ('a','FRIENDS',40,30,20,1)")
        val b = CharacterId("b")
        assertTrue(repo.duplicate(a, b, "Lina (Kopie)", 1, chat))
        val copy = assertNotNull(chat.character(b))
        assertEquals("Fotografin", copy.profile.job)
        assertEquals("Lina (Kopie)", copy.name)
        assertEquals(repo.get(a).values, repo.get(b).values)
        assertEquals("traeumerin", repo.get(b).presetId)
        assertEquals(0L, db.longValue("SELECT count(*) FROM relationship_state WHERE character_id = 'b'"))
        assertEquals(1, repo.versions(b).size)
        db.close()
    }

    @Test fun unknownKeysInDatabaseAreIgnored() {
        val (db, chat, repo) = setup()
        val id = CharacterId("a")
        chat.upsertCharacter(CharacterRecord(id, "A", "", null, null, 25, 0))
        db.execute("INSERT INTO character_traits(character_id, trait_key, trait_value, source, updated_at) VALUES ('a','gibt.es.nicht','[\"x\"]','USER',1)")
        db.execute("INSERT INTO character_traits(character_id, trait_key, trait_value, source, updated_at) VALUES ('a','sprache.emojis','[\"quatsch\"]','USER',1)")
        assertTrue(repo.get(id).isEmpty)
        db.close()
    }
}
