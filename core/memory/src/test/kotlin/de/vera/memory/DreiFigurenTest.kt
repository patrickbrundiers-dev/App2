package de.vera.memory

import de.vera.character.BuiltInFigures
import de.vera.character.FigureSwitches
import de.vera.character.ImportResult
import de.vera.character.Opening
import de.vera.character.ProfileCodec
import de.vera.core.model.CharacterId
import de.vera.relationship.roles.RelationGraph
import de.vera.scenario.ScenarioType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Drei Figuren Paket 2 (Testplan Nr. 1–3, 5, 6, 7, 8): Lena, Mara und Daniel. Nur neutrale Testdaten.
 */
class DreiFigurenTest {
    private val db = JdbcDb().also { Schema.migrate(it) }
    private val chat = ChatRepository(db)
    private val settings = CharacterSettingsRepository(db)
    private val roles = RoleStore(db)
    private val memory = MemoryRepository(db)
    private val setup = BuiltInSetup(db, chat, settings, roles)
    private val lena = CharacterId("lena-1")
    private val mara = CharacterId("mara-1")
    private val daniel = CharacterId("daniel-1")

    private fun installAll() {
        setup.install(BuiltInFigures.LENA, lena, 1)
        setup.installPair(BuiltInFigures.MARA, mara, BuiltInFigures.DANIEL, daniel, 2)
    }

    private fun fact(id: CharacterId, text: String, key: String) = memory.propose(
        MemoryCandidate(id, MemoryType.FACT, MemoryScope.USER_REAL, text, key, SourceType.USER_EXPLICIT, MemoryOrigin.USER_STATED, Confirmation.CONFIRMED),
    )

    @Test fun dreiFigurenGetrenntAngelegtUndGeladen() {
        installAll()
        val all = chat.characters().associateBy { it.id }
        assertEquals("Lena", all[lena]?.name); assertEquals(29, all[lena]?.age)
        assertEquals("Mara", all[mara]?.name); assertEquals(34, all[mara]?.age)
        assertEquals("Daniel", all[daniel]?.name); assertEquals(36, all[daniel]?.age)
        assertFalse(FigureSwitches.male(settings.get(lena)))
        assertFalse(FigureSwitches.male(settings.get(mara)))
        assertTrue(FigureSwitches.male(settings.get(daniel)))
        assertFalse(FigureSwitches.voice(settings.get(daniel)), "Daniel liest nicht vor (nur Frauenstimmen)")
        assertTrue(FigureSwitches.voice(settings.get(lena)))
        // Daniel: Romantik aus, meldet sich nicht von selbst, keine eigene erste Nachricht, aber eine Startszene.
        assertFalse(FigureSwitches.romance(settings.get(daniel)))
        assertFalse(FigureSwitches.notify(settings.get(daniel), "abend"))
        val plan = assertNotNull(Opening.plan(settings.get(daniel), "Daniel", null))
        assertNull(plan.message); assertNotNull(plan.scene)
        // Lena und Mara: Romantik möglich, aber kein fester Schutz und keine Freigabe gesetzt.
        assertTrue(FigureSwitches.romance(settings.get(lena)))
        assertTrue(FigureSwitches.romance(settings.get(mara)))
        listOf(lena, mara, daniel).forEach { assertFalse(settings.get(it).friendshipOnly); assertFalse(settings.get(it).adultLocked) }
        // Mara hat drei Einstiege.
        assertEquals(3, Opening.variants(settings.get(mara)).size)
        db.close()
    }

    @Test fun maraUndDanielAlsPaarUndEigeneRolleZumNutzer() {
        installAll()
        assertEquals("role.bekannte", roles.relationToUser(lena)?.role?.roleId)
        assertEquals("role.nachbar_nebenan", roles.relationToUser(mara)?.role?.roleId)
        assertEquals("Nachbar von nebenan", roles.relationToUser(daniel)?.label)
        val m2d = roles.edgesOf(mara.value).firstOrNull { it.from == mara.value && it.to == daniel.value }
        val d2m = roles.edgesOf(daniel.value).firstOrNull { it.from == daniel.value && it.to == mara.value }
        assertEquals("role.partnerin", m2d?.roleId); assertEquals("AKTIV", m2d?.status)
        assertEquals("Partner", m2d?.label)
        assertEquals("role.partnerin", d2m?.roleId); assertEquals("Partnerin", d2m?.label)
        // Lena hat keine Kante zu den beiden.
        assertTrue(roles.edgesOf(lena.value).all { it.from == RelationGraph.USER || it.to == RelationGraph.USER })
        // Die Partnerschaft macht niemanden zur Familie des Nutzers; Mara bleibt für Romantik geeignet.
        assertFalse(roles.graph().isFamilyOfUser(mara.value))
        assertTrue(roles.gate(mara, chat.character(mara)).romanceAllowed)
        // Die Kante zu Daniel steht nur im Prompt, wenn sein Name im Gespräch fällt (sonst trägt es Maras Profiltext).
        assertTrue(roles.promptLines(mara, "Wie geht es Daniel?").any { it.startsWith("Andere Figuren") && it.contains("Daniel ist für dich Partner.") })
        assertTrue(roles.promptLines(mara, "Wie war dein Tag?").none { it.startsWith("Andere Figuren") })
        db.close()
    }

    @Test fun erinnerungenUndSzenarienBleibenJeFigur() {
        installAll()
        fact(lena, "Testfakt A", "test.a")
        fact(mara, "Testfakt B", "test.b")
        assertEquals(listOf("Testfakt A"), memory.list(lena).map { it.content })
        assertEquals(listOf("Testfakt B"), memory.list(mara).map { it.content })
        assertTrue(memory.list(daniel).isEmpty(), "Daniel kennt nichts ohne Quelle")
        // Szenario-Ereignis bei Mara: weder Lena noch Daniel sehen es, auch nicht in der Suche mit Fiktion.
        val store = ScenarioStore(db)
        val s = store.create(mara, ScenarioType.FREE, "Paket abholen")
        assertNotNull(store.addEvent(s.id, "Neutrales Ereignis im Treppenhaus", confirmed = true))
        listOf(lena, daniel).forEach { id ->
            assertTrue(memory.retrieve(MemoryRepository.RetrievalQuery(id, "Treppenhaus", includeFiction = true)).isEmpty(), "$id sieht nichts aus Maras Szene")
        }
        assertEquals(1, store.events(s.id).size)
        db.close()
    }

    @Test fun szenarioUeberstehtNeustart() {
        val file = kotlin.io.path.createTempFile("vera-drei", ".db").toFile()
        try {
            val id: String
            JdbcDb("jdbc:sqlite:" + file.absolutePath).use { d ->
                Schema.migrate(d)
                BuiltInSetup(d, ChatRepository(d), CharacterSettingsRepository(d), RoleStore(d))
                    .installPair(BuiltInFigures.MARA, mara, BuiltInFigures.DANIEL, daniel, 1)
                val st = ScenarioStore(d)
                id = st.create(mara, ScenarioType.FREE, "Abend im Haus").id
                st.addEvent(id, "Neutrales Ereignis", confirmed = true)
                st.pauseAllActive()
            }
            JdbcDb("jdbc:sqlite:" + file.absolutePath).use { d ->
                Schema.migrate(d)
                val st = ScenarioStore(d)
                assertEquals("PAUSED", st.get(id)?.status?.name)
                assertEquals(1, st.events(id).size)
                assertEquals(2, RoleStore(d).edgesOf(mara.value).count { it.to != RelationGraph.USER && it.from != RelationGraph.USER })
            }
        } finally { file.delete() }
        db.close()
    }

    @Test fun exportImportAendertKeineFreigaben() {
        installAll()
        listOf(lena, mara, daniel).forEach { id ->
            val before = settings.get(id)
            val text = ProfileCodec.encode(chat.character(id)!!.toPortable(before))
            assertFalse(text.contains("partnerin") || text.contains("role."), "Export enthält keine Rolle oder Kante")
            val back = (ProfileCodec.decode(text) as ImportResult.Ok).character
            assertEquals(before.friendshipOnly, back.settings.friendshipOnly)
            assertEquals(before.adultLocked, back.settings.adultLocked)
            assertEquals(FigureSwitches.romance(before), FigureSwitches.romance(back.settings))
            assertEquals(FigureSwitches.male(before), FigureSwitches.male(back.settings))
        }
        db.close()
    }

    @Test fun figurenwechselVermischtNichts() {
        installAll()
        fact(lena, "Testfakt Lena", "test.l")
        // Abwechselnd abrufen: jede Figur bekommt nur ihre eigenen Einträge.
        repeat(3) {
            assertTrue(memory.retrieve(MemoryRepository.RetrievalQuery(mara, "Testfakt", includeFiction = true)).isEmpty())
            assertEquals(1, memory.retrieve(MemoryRepository.RetrievalQuery(lena, "Testfakt")).size)
            assertTrue(memory.retrieve(MemoryRepository.RetrievalQuery(daniel, "Testfakt", includeFiction = true)).isEmpty())
        }
        // Einstellungen ändern bei einer Figur lässt die anderen unverändert.
        val maraBefore = settings.get(mara)
        settings.save(lena, settings.get(lena).with("sprache.emojis", "selten"))
        assertEquals(maraBefore.values, settings.get(mara).values)
        db.close()
    }

    // ---------------------------------------------------------------- Paket 3: Wissen (Testplan Nr. 4)

    @Test fun danielErfaehrtNurPerTippUndNurMitQuelle() {
        installAll()
        val store = ScenarioStore(db)
        val k = KnowledgeStore(db)
        val s = store.create(mara, ScenarioType.FREE, "Abend im Haus")
        val ev = assertNotNull(store.addEvent(s.id, "Ihr habt im Hof über den Samstagsmarkt geredet.", confirmed = true))
        val proposal = assertNotNull(store.addEvent(s.id, "Ein unbestätigter Vorschlag", confirmed = false))
        // Ohne Tipp weiß Daniel nichts, weder im Gedächtnis noch im Prompt.
        assertTrue(k.knowledge(daniel).isEmpty()); assertTrue(k.promptLines(daniel).isEmpty())
        assertEquals(listOf("Daniel"), k.partners(mara).map { it.name })
        assertTrue(k.partners(lena).isEmpty(), "Lena hat keine Verbindung")
        // Lena kann nichts bekommen, unbestätigte Vorschläge auch nicht.
        assertNull(store.shareEvent(ev, lena, witnessed = false))
        assertNull(store.shareEvent(proposal, daniel, witnessed = false))
        // Weitergabe an Daniel: Kopie mit Quelle, als Fiktion.
        val copy = assertNotNull(store.shareEvent(ev, daniel, witnessed = false))
        assertNull(store.shareEvent(ev, daniel, witnessed = true), "nicht doppelt")
        val item = assertNotNull(memory.byId(copy))
        assertEquals(daniel, item.characterId); assertEquals(MemoryScope.SHARED_FICTION, item.scope)
        assertTrue(item.content.contains("Mara") && item.content.contains("Samstagsmarkt"))
        assertEquals(listOf(daniel), store.eventKnownBy(ev))
        assertTrue(k.promptLines(daniel).any { it.startsWith("- [FIKTION]") && it.contains("Samstagsmarkt") })
        // Nie Nutzerfakt, nie bei Lena.
        assertTrue(memory.list(daniel).none { it.scope == MemoryScope.USER_REAL })
        assertTrue(k.knowledge(lena).isEmpty())
        // Quelle löschen löscht die Kopie.
        store.deleteEvent(ev)
        assertNull(memory.byId(copy)); assertTrue(k.knowledge(daniel).isEmpty())
        // Ganzes Szenario löschen löscht ebenfalls alle Kopien.
        val ev2 = assertNotNull(store.addEvent(s.id, "Ihr habt zusammen das Regal aufgebaut.", confirmed = true))
        assertNotNull(store.shareEvent(ev2, daniel, witnessed = true))
        assertTrue(k.knowledge(daniel).single().startsWith("Du warst dabei"))
        store.delete(s.id)
        assertTrue(k.knowledge(daniel).isEmpty())
        db.close()
    }

    @Test fun nebenfigurBlockKnappUndOhnePrivates() {
        val lines = de.vera.scenario.ScenarioPrompt.sideCharacterLines("Daniel", "Partner", "Nachbar von nebenan, ruhig und verlässlich", listOf("Wissen eins", "Wissen zwei"))
        assertTrue(lines.first().startsWith("Daniel (Partner, Nachbar von nebenan"))
        assertTrue(lines.any { it.contains("kennt eure privaten Nachrichten nicht") })
        assertTrue(lines.sumOf { it.length + 1 } <= de.vera.scenario.ScenarioPrompt.MAX_SIDE_CHARS)
        assertTrue(de.vera.scenario.ScenarioPrompt.sideCharacterLines("", "x", "y", emptyList()).isEmpty())
        db.close()
    }

    @Test fun paarStatusImPromptUndAlteBeschriftungRepariert() {
        installAll()
        // Alte, vertauschte Beschriftung (build-305) simulieren und reparieren.
        db.execute("UPDATE relationship_edges SET label = 'Partnerin' WHERE from_node = ? AND to_node = ?", mara.value, daniel.value)
        db.execute("UPDATE relationship_edges SET label = 'Partner' WHERE from_node = ? AND to_node = ?", daniel.value, mara.value)
        assertEquals(2, BuiltInSetup.repairPairLabels(db))
        assertEquals(0, BuiltInSetup.repairPairLabels(db), "idempotent")
        assertTrue(roles.promptLines(mara, "Daniel").any { it.contains("Daniel ist für dich Partner.") })
        val e = roles.edgesOf(mara.value).first { it.from == mara.value && it.to == daniel.value }
        roles.saveEdge(e.copy(status = "GETRENNT"))
        assertTrue(roles.promptLines(mara, "Daniel").any { it.contains("Partner (ihr habt euch getrennt)") })
        db.close()
    }

    @Test fun tagesablaufNurBeiFigurenMitAlltag() {
        installAll()
        val t = java.time.LocalDateTime.of(2026, 12, 8, 19, 5)
        assertTrue(de.vera.character.DayRhythm.line(settings.get(lena), t)!!.startsWith("Gerade ist Dienstag, etwa 19 Uhr."))
        assertNull(de.vera.character.DayRhythm.line(de.vera.character.CharacterSettings(), t))
        val sat = java.time.LocalDateTime.of(2026, 12, 12, 8, 0)
        val n = assertNotNull(de.vera.character.DayRhythm.notificationLine(settings.get(mara), sat))
        assertTrue(n.startsWith("Deine Nachricht erscheint am Samstag gegen 8 Uhr.") && n.contains("Markt"))
        assertNull(de.vera.character.DayRhythm.notificationLine(de.vera.character.CharacterSettings(), sat))
        // Wunsch Patrick: Lena heimlich verliebt, Mara und Daniel nicht.
        assertEquals("heimlich", settings.get(lena).single("romantik.gefuehle"))
        assertNull(settings.get(mara).single("romantik.gefuehle")); assertNull(settings.get(daniel).single("romantik.gefuehle"))
        db.close()
    }

    @Test fun maraLoeschenNimmtDanielsWeitergegebenesWissenMit() {
        installAll()
        val store = ScenarioStore(db)
        val k = KnowledgeStore(db)
        val s = store.create(mara, ScenarioType.FREE, "Abend im Haus")
        val ev = assertNotNull(store.addEvent(s.id, "Ihr habt im Hof über den Samstagsmarkt geredet.", confirmed = true))
        val copy = assertNotNull(store.shareEvent(ev, daniel, witnessed = false))
        fact(daniel, "Du magst Fußball am Mittwoch.", "user.hobby")
        chat.deleteCharacter(mara)
        assertNull(memory.byId(copy), "Kopie verschwindet mit der Quelle")
        assertTrue(k.knowledge(daniel).isEmpty()); assertTrue(k.promptLines(daniel).isEmpty())
        assertEquals(1, memory.list(daniel).size, "Daniels eigenes Gedächtnis bleibt")
        assertTrue(chat.characters().any { it.id == daniel })
        assertEquals(0, k.deleteOrphans(), "idempotent")
        db.close()
    }

    @Test fun verwaistesWissenAusAlterVersionWirdAufgeraeumt() {
        installAll()
        val store = ScenarioStore(db)
        val k = KnowledgeStore(db)
        val s = store.create(mara, ScenarioType.FREE, "Haustür")
        val ev = assertNotNull(store.addEvent(s.id, "Ihr habt zusammen das Regal aufgebaut.", confirmed = true))
        assertNotNull(store.shareEvent(ev, daniel, witnessed = true))
        // So sah es nach dem Löschen einer Figur bis build-320 aus: Quelle und Relation weg, Kopie noch da.
        db.execute("DELETE FROM memory_relations WHERE to_id = ?", ev)
        db.execute("DELETE FROM memory_items WHERE memory_id = ?", ev)
        assertEquals(1, k.knowledge(daniel).size)
        assertEquals(1, k.deleteOrphans())
        assertTrue(k.knowledge(daniel).isEmpty())
        db.close()
    }
}
