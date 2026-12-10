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
        assertEquals("role.partnerin", d2m?.roleId); assertEquals("Partner", d2m?.label)
        // Lena hat keine Kante zu den beiden.
        assertTrue(roles.edgesOf(lena.value).all { it.from == RelationGraph.USER || it.to == RelationGraph.USER })
        // Die Partnerschaft macht niemanden zur Familie des Nutzers; Mara bleibt für Romantik geeignet.
        assertFalse(roles.graph().isFamilyOfUser(mara.value))
        assertTrue(roles.gate(mara, chat.character(mara)).romanceAllowed)
        // Die Kante zu Daniel steht nur im Prompt, wenn sein Name im Gespräch fällt (sonst trägt es Maras Profiltext).
        assertTrue(roles.promptLines(mara, "Wie geht es Daniel?").any { it.startsWith("Andere Figuren") && it.contains("Daniel ist für dich Partnerin") })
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
}
