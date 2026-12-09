package de.vera.memory

import de.vera.core.model.CharacterId
import de.vera.relationship.consent.AdultCharacterSettings
import de.vera.relationship.consent.AdultItem
import de.vera.relationship.consent.AdultItemKind
import de.vera.relationship.consent.AdultItemSource
import de.vera.relationship.consent.AdultItemStatus
import de.vera.relationship.consent.AdultSceneStyle
import de.vera.relationship.consent.InitiativeKind
import de.vera.relationship.consent.InitiativeLevel
import de.vera.relationship.consent.IntimacyMode
import de.vera.relationship.consent.SceneParticipants
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Schema v9 und AdultStore (Phase B §4, Auftrag §9, §10.7, §14.3, §14.4). Keine intimen Inhalte. */
class AdultStoreTest {
    private val a = CharacterId("a")
    private val b = CharacterId("b")
    private val adults = SceneParticipants(mapOf("A" to 29, "Ich" to 35))

    private fun setup(): Triple<JdbcDb, ChatRepository, AdultStore> {
        val db = JdbcDb()
        Schema.migrate(db)
        val chat = ChatRepository(db)
        chat.upsertCharacter(CharacterRecord(a, "A", "", null, null, 29, 0))
        chat.upsertCharacter(CharacterRecord(b, "B", "", null, null, 31, 1))
        return Triple(db, chat, AdultStore(db))
    }

    @Test fun migrationFromV8KeepsMessagesAndCharactersAndStartsOff() {
        val file = File.createTempFile("vera-v8", ".db").apply { deleteOnExit() }
        JdbcDb("jdbc:sqlite:${file.path}").use { db ->
            Schema.migrateTo(db, 8)
            val chat = ChatRepository(db)
            chat.upsertCharacter(CharacterRecord(a, "A", "", null, null, 29, 0))
            val conv = chat.newConversation(a, "COMPANION").conversationId
            db.execute("INSERT INTO messages(message_id, conversation_id, role, text, created_at, intimacy) VALUES ('m1', ?, 'USER', 'Hallo', 1, 'NORMAL')", conv)
            db.execute("INSERT INTO messages(message_id, conversation_id, role, text, created_at, intimacy) VALUES ('m2', ?, 'ASSISTANT', 'Hi', 2, 'ROMANTIC')", conv)
        }
        JdbcDb("jdbc:sqlite:${file.path}").use { db ->
            Schema.migrate(db)
            assertEquals(Schema.VERSION, Schema.currentVersion(db))
            val msgs = ChatRepository(db).messages(db.query("SELECT conversation_id FROM conversations") { it.string(0)!! }.single())
            assertEquals(listOf("Hallo" to "NORMAL", "Hi" to "ROMANTIC"), msgs.map { it.text to it.intimacy })
            assertTrue(msgs.all { it.adultSceneId == null })
            assertNull(AdultStore(db).settings(a), "bestehende Figur: Bereich aus")
            assertEquals(0L, db.longValue("SELECT count(*) FROM character_adult_items"))
            assertTrue(AdultStore(db).hasAdultData(), "Romantik-Nachricht zählt als 18+-Verlauf")
            // neue Stufe ist speicherbar, unbekannte nicht
            val conv = db.query("SELECT conversation_id FROM conversations") { it.string(0)!! }.single()
            ChatRepository(db).appendMessage(conv, "ASSISTANT", "x", intimacy = "EROTIC_ADULT", adultSceneId = "s1")
            assertFailsWith<Exception> { ChatRepository(db).appendMessage(conv, "USER", "y", intimacy = "WILD") }
        }
    }

    @Test fun settingsRoundTrip() {
        val (db, _, store) = setup()
        assertNull(store.settings(a))
        val s = AdultCharacterSettings(
            enabled = true, maxMode = IntimacyMode.EROTIC_ADULT, initiative = InitiativeLevel.SOMETIMES,
            initiativeKinds = setOf(InitiativeKind.FLIRT, InitiativeKind.SUGGEST_SCENE), expressionKeys = setOf("zaertlich"),
            expressionText = "eigene Worte", sceneStyle = AdultSceneStyle("ich", -1, "langsam", "kurz", false),
            learningEnabled = true, learningAutoCategories = setOf("atmosphaere"), rememberDefault = "NEVER",
        )
        store.saveSettings(a, s)
        assertEquals(s.copy(version = 1), store.settings(a))
        store.saveSettings(a, s.copy(enabled = false))
        assertEquals(false, store.settings(a)!!.enabled)
        assertNull(store.settings(b), "andere Figur unberührt")
        db.close()
    }

    @Test fun learningCannotWriteBoundariesEvenThroughTheStore() {
        val (db, _, store) = setup()
        val limit = AdultItem("h1", "a", AdultItemKind.HARD_LIMIT, "thema", "Keller", "keller")
        assertFailsWith<IllegalArgumentException> { store.upsertItems(listOf(limit), fromSettingsScreen = false) }
        store.upsertItems(listOf(limit), fromSettingsScreen = true)
        // Lernen versucht, die Grenze in eine Vorliebe umzuschreiben: verboten
        val sneaky = AdultItem("h1", "a", AdultItemKind.LIKE, "thema", "Keller", source = AdultItemSource.LEARNED_AUTO)
        assertFailsWith<IllegalArgumentException> { store.upsertItems(listOf(sneaky), fromSettingsScreen = false) }
        assertEquals(AdultItemKind.HARD_LIMIT, store.items(a).single().kind)
        // Datenbankregel als zweite Sicherung
        assertFailsWith<Exception> {
            db.execute("INSERT INTO character_adult_items(item_id, character_id, kind, category, label, status, source, created_at, updated_at) VALUES ('x','a','HARD_LIMIT','t','l','ACTIVE','LEARNED_AUTO',1,1)")
        }
        db.close()
    }

    @Test fun proposalConfirmAndRevoke() {
        val (db, _, store) = setup()
        val p = AdultItem("p1", "a", AdultItemKind.LIKE, "atmosphaere", "Kerzenlicht", status = AdultItemStatus.PROPOSED, source = AdultItemSource.LEARNED_AUTO, evidenceScenes = setOf("s1"))
        store.upsertItems(listOf(p), fromSettingsScreen = false)
        assertTrue(store.items(a, includeInactive = false).isEmpty(), "Vorschlag ist nicht aktiv")
        store.setItemStatus("p1", AdultItemStatus.ACTIVE)
        assertEquals(AdultItemSource.USER_CONFIRMED, store.items(a, false).single().source)
        store.setItemStatus("p1", AdultItemStatus.REVOKED)
        assertTrue(store.items(a, includeInactive = false).isEmpty())
        assertTrue(store.items(b).isEmpty())
        db.close()
    }

    @Test fun sceneWithoutConsentStoresNoContent() {
        val (db, chat, store) = setup()
        val conv = chat.newConversation(a, "ROLEPLAY").conversationId
        assertFailsWith<IllegalArgumentException> {
            store.startScene(a, "bad", conv, IntimacyMode.ADULT_INTIMATE_TEXT, IntimacyMode.ROMANTIC, SceneParticipants(mapOf("A" to 29, "Ich" to null)), "")
        }
        store.startScene(a, "s1", conv, IntimacyMode.SENSUAL, IntimacyMode.ROMANTIC, adults, "Hütte")
        store.endScene("s1", rememberSummary = null, stateText = "darf nicht gespeichert werden")
        val s = store.scene("s1")!!
        assertEquals("ENDED", s.status); assertEquals("", s.stateText); assertEquals("NONE", s.memoryConsent)
        assertTrue(store.sceneMemories(a).isEmpty())
        // Datenbankregel: ohne Freigabe kein Stand
        assertFailsWith<Exception> { db.execute("UPDATE adult_scenes SET state_text = 'x' WHERE scene_id = 's1'") }
        db.close()
    }

    @Test fun reopenAfterRestartStartsRomanticAndNeverRaisesCeiling() {
        val (db, chat, store) = setup()
        val conv = chat.newConversation(a, "ROLEPLAY").conversationId
        store.startScene(a, "s1", conv, IntimacyMode.SENSUAL, IntimacyMode.ROMANTIC, adults, "Hütte")
        store.updateScene("s1", "ACTIVE", IntimacyMode.SENSUAL)
        store.endScene("s1", null)
        store.reopenScene("s1", IntimacyMode.ROMANTIC)
        val s = store.scene("s1")!!
        assertEquals("ACTIVE", s.status); assertEquals(IntimacyMode.ROMANTIC, s.lastMode); assertEquals(IntimacyMode.ROMANTIC, s.ceiling)
        assertEquals(null, s.endedAt)
        // Nur beendete Szenen lassen sich wieder öffnen; eine laufende bleibt unverändert.
        store.reopenScene("s1", IntimacyMode.ADULT_INTIMATE_TEXT)
        assertEquals(IntimacyMode.ROMANTIC, store.scene("s1")!!.ceiling)
        db.close()
    }

    @Test fun rememberedSceneIsSearchableOnlyForThatCharacterAndNotInGeneralMemory() {
        val (db, chat, store) = setup()
        store.startScene(a, "s1", chat.newConversation(a, "ROLEPLAY").conversationId, IntimacyMode.SENSUAL, IntimacyMode.ROMANTIC, adults, "")
        store.endScene("s1", rememberSummary = "Abend in der Hütte am See", stateText = "Stand")
        assertEquals(listOf("Abend in der Hütte am See"), store.relevantSceneMemories(a, "Hütte"))
        assertTrue(store.relevantSceneMemories(b, "Hütte").isEmpty())
        val general = MemoryRepository(db).retrieve(MemoryRepository.RetrievalQuery(a, "Hütte", includeFiction = true))
        assertTrue(general.isEmpty(), "allgemeine Suche sieht keine intimen Erinnerungen")
        db.close()
    }

    @Test fun deleteSceneRemovesMessagesMemoriesIndexAndEvidence() {
        val (db, chat, store) = setup()
        val conv = chat.newConversation(a, "ROLEPLAY").conversationId
        chat.appendMessage(conv, "USER", "normal davor")
        store.startScene(a, "s1", conv, IntimacyMode.EROTIC_ADULT, IntimacyMode.ROMANTIC, adults, "")
        chat.appendMessage(conv, "USER", "in der Szene", intimacy = "SENSUAL", adultSceneId = "s1")
        chat.appendMessage(conv, "ASSISTANT", "Antwort", intimacy = "EROTIC_ADULT", adultSceneId = "s1")
        store.upsertItems(listOf(AdultItem("p1", "a", AdultItemKind.LIKE, "atmosphaere", "Kerzenlicht", status = AdultItemStatus.PROPOSED,
            source = AdultItemSource.LEARNED_AUTO, evidenceScenes = setOf("s1", "s0"))), false)
        store.endScene("s1", rememberSummary = "Mondscheinszene am Steg")
        assertEquals(1, store.relevantSceneMemories(a, "Mondscheinszene").size)

        store.deleteScene("s1")
        assertEquals(listOf("normal davor"), chat.messages(conv).map { it.text })
        assertTrue(store.relevantSceneMemories(a, "Mondscheinszene").isEmpty())
        assertEquals(0L, db.longValue("SELECT count(*) FROM memory_items_intimate_fts WHERE memory_items_intimate_fts MATCH 'mondscheinszene'"))
        assertNull(store.scene("s1"))
        assertEquals(setOf("s0"), store.items(a).single().evidenceScenes)
        db.close()
    }

    @Test fun deletingCharacterCascadesAndOthersStay() {
        val (db, chat, store) = setup()
        store.saveSettings(a, AdultCharacterSettings(enabled = true))
        store.saveSettings(b, AdultCharacterSettings(enabled = true))
        store.upsertItems(listOf(AdultItem("x", "a", AdultItemKind.UNWANTED, "thema", "Eile")), true)
        store.startScene(a, "s1", null, IntimacyMode.SENSUAL, IntimacyMode.ROMANTIC, adults, "")
        store.addSceneMemory(a, "s1", "Erinnerung")
        assertTrue(store.hasAdultData())
        chat.deleteCharacter(a)
        assertEquals(0L, db.longValue("SELECT count(*) FROM character_adult_items"))
        assertEquals(0L, db.longValue("SELECT count(*) FROM adult_scenes"))
        assertEquals(0L, db.longValue("SELECT count(*) FROM memory_items_intimate"))
        assertTrue(store.settings(b)!!.enabled)
        db.close()
    }

    @Test fun clearCharacterRemovesAll18PlusButKeepsChat() {
        val (db, chat, store) = setup()
        val conv = chat.newConversation(a, "COMPANION").conversationId
        chat.appendMessage(conv, "USER", "Hallo")
        store.saveSettings(a, AdultCharacterSettings(enabled = true))
        store.startScene(a, "s1", conv, IntimacyMode.SENSUAL, IntimacyMode.ROMANTIC, adults, "")
        chat.appendMessage(conv, "USER", "x", intimacy = "SENSUAL", adultSceneId = "s1")
        store.addSceneMemory(a, null, "lose Erinnerung")
        store.clearCharacter(a, keepSettings = true)
        assertEquals(listOf("Hallo"), chat.messages(conv).map { it.text })
        assertTrue(store.sceneMemories(a).isEmpty())
        assertTrue(store.settings(a)!!.enabled)
        db.close()
    }

    @Test fun v11CatalogRatingsPerCharacterNeutralDeletesAndHardLimitOnlyManual() {
        val (db, _, store) = setup()
        val like = de.vera.relationship.consent.AdultPref("a", "kuessen", de.vera.relationship.consent.PrefRating.LIKE, weight = 3, note = "eher langsam")
        store.setPref(a, "kuessen", like)
        store.setPref(a, "massage", de.vera.relationship.consent.AdultPref("a", "massage", de.vera.relationship.consent.PrefRating.HARD_LIMIT))
        assertEquals(listOf("kuessen", "massage"), store.prefs(a).map { it.key })
        assertTrue(store.prefs(b).isEmpty(), "keine Vererbung zwischen Figuren")
        assertTrue(store.allItems(a).any { it.itemId == "pref:massage" && it.kind == AdultItemKind.HARD_LIMIT })
        // Ändern statt doppelt anlegen
        store.setPref(a, "kuessen", like.copy(rating = de.vera.relationship.consent.PrefRating.MAYBE))
        assertEquals(de.vera.relationship.consent.PrefRating.MAYBE, store.prefs(a).single { it.key == "kuessen" }.rating)
        // Neutral = Zeile weg
        store.setPref(a, "kuessen", null)
        assertEquals(listOf("massage"), store.prefs(a).map { it.key })
        // Datenbank verweigert harte Grenze aus Vorschlag
        assertFailsWith<Exception> {
            db.execute("INSERT INTO character_adult_prefs(character_id, pref_key, rating, source, updated_at) VALUES ('a','anal','HARD_LIMIT','USER_CONFIRMED',1)")
        }
        assertTrue(store.hasAdultData())
        store.clearCharacter(a)
        assertTrue(store.prefs(a).isEmpty())
    }

    @Test fun v11SettingsDefaultsAndVersionCounts() {
        val (_, _, store) = setup()
        assertEquals("NEVER", AdultCharacterSettings().rememberDefault, "Merken ist Opt-in")
        store.saveSettings(a, AdultCharacterSettings(enabled = true, aftercareEnabled = false, askWhenUnsure = false))
        val first = store.settings(a)!!
        assertFalse(first.aftercareEnabled); assertFalse(first.askWhenUnsure); assertEquals(1, first.version)
        store.saveSettings(a, first.copy(aftercareEnabled = true))
        assertEquals(2, store.settings(a)!!.version)
    }
}
