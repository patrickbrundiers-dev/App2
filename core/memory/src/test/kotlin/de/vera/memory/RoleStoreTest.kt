package de.vera.memory

import de.vera.core.model.CharacterId
import de.vera.relationship.consent.AdultCharacterSettings
import de.vera.relationship.consent.IntimacyMode
import de.vera.relationship.roles.AdultClass
import de.vera.relationship.roles.RelationGraph
import de.vera.relationship.roles.RoleCategory
import de.vera.relationship.roles.RoleClassifier
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Schema v10 und RoleStore (Rollensystem 3.1, Bericht §B3, §B11). */
class RoleStoreTest {
    private val lena = CharacterId("lena")
    private val mara = CharacterId("mara")
    private val vater = CharacterId("vater")

    private fun setup(): Triple<JdbcDb, ChatRepository, RoleStore> {
        val db = JdbcDb()
        Schema.migrate(db)
        val chat = ChatRepository(db)
        listOf(lena, mara, vater).forEachIndexed { i, id -> chat.upsertCharacter(CharacterRecord(id, id.value, "", null, null, 30 + i, i)) }
        return Triple(db, chat, RoleStore(db))
    }

    @Test fun migrationFromV9KeepsDataAndNobodyHasARole() {
        val file = File.createTempFile("vera-v9", ".db").apply { deleteOnExit() }
        JdbcDb("jdbc:sqlite:${file.path}").use { db ->
            Schema.migrateTo(db, 9)
            ChatRepository(db).upsertCharacter(CharacterRecord(lena, "Lena", "Sie ist meine Nachbarin.", null, null, 30, 0))
            // Stand v9 direkt schreiben (AdultStore kennt schon die Spalten späterer Versionen).
            db.execute("INSERT INTO character_adult_settings(character_id, enabled, max_mode, updated_at) VALUES (?, 1, 'EROTIC_ADULT', 1)", lena.value)
        }
        JdbcDb("jdbc:sqlite:${file.path}").use { db ->
            Schema.migrate(db)
            assertEquals(Schema.VERSION, Schema.currentVersion(db))
            assertEquals("Lena", ChatRepository(db).character(lena)!!.name)
            assertNull(RoleStore(db).relationToUser(lena), "kein Freitext wird ungeprüft umgewandelt")
            val g = RoleStore(db).gate(lena, ChatRepository(db).character(lena))
            assertFalse(g.adultAllowed, "ohne Rolle kein 18+")
            assertTrue(g.romanceAllowed, "Romantik bleibt wie bisher")
            assertEquals(true, AdultStore(db).settings(lena)?.enabled, "Einstellungen bleiben, die Prüfung sperrt nur")
        }
    }

    @Test fun neighbourIsEligible() {
        val (_, _, roles) = setup()
        roles.setUserRole(lena, "role.nachbar", "Nachbarin von nebenan")
        assertEquals("Nachbarin von nebenan", roles.relationToUser(lena)!!.label)
        assertTrue(roles.gate(lena).adultAllowed)
    }

    @Test fun roleChangeToFamilySwitchesAdultOffAndKeepsHistory() {
        val (db, _, roles) = setup()
        val adult = AdultStore(db)
        roles.setUserRole(lena, "role.mitbewohner")
        roles.saveEdge(roles.relationToUser(lena)!!.edge.copy(sharedHistory = "Seit zwei Jahren in der WG."))
        adult.saveSettings(lena, AdultCharacterSettings(enabled = true, maxMode = IntimacyMode.EROTIC_ADULT))
        assertTrue(roles.gate(lena).adultAllowed)
        roles.setUserRole(lena, "role.stiefgeschwister")
        val r = roles.relationToUser(lena)!!
        assertTrue(r.isFamily)
        assertEquals("Seit zwei Jahren in der WG.", r.edge.sharedHistory, "Rollenwechsel ändert die Vorgeschichte nicht")
        assertFalse(roles.gate(lena).adultAllowed); assertFalse(roles.gate(lena).romanceAllowed)
        assertEquals(false, adult.settings(lena)?.enabled, "18+ wurde ausgeschaltet")
        // Gegenrichtung ist automatisch Familie
        assertTrue(roles.edgesOf(RelationGraph.USER).any { it.from == lena.value && roles.role(it.roleId).isFamily })
        // Zurück zur Nachbarin: Gegenrichtung bleibt Familie -> weiter gesperrt
        roles.setUserRole(lena, "role.nachbar")
        assertFalse(roles.gate(lena).adultAllowed, "Familien-Gegenrichtung sperrt weiter")
        assertEquals(false, adult.settings(lena)?.enabled, "bleibt aus, bis der Nutzer es selbst einschaltet")
    }

    @Test fun graphMakesStepMotherFamily() {
        val (_, _, roles) = setup()
        roles.setUserRole(vater, "role.mutter", "Vater")
        roles.setUserRole(mara, "role.nachbar")
        assertTrue(roles.gate(mara).adultAllowed)
        roles.saveEdge(RoleEdge("", vater.value, mara.value, "role.ehefrau"))
        assertTrue(roles.gate(mara).isFamily, "Ehefrau des Vaters ist Stiefmutter")
        // Kanten nur zwischen Figuren ohne Familie bleiben frei
        roles.setUserRole(lena, "role.kollegin")
        roles.saveEdge(RoleEdge("", lena.value, mara.value, "role.beste_freundin"))
        assertTrue(roles.gate(lena).adultAllowed)
    }

    @Test fun powerRoleNeedsAcknowledgement() {
        val (_, _, roles) = setup()
        roles.setUserRole(lena, "role.chefin")
        assertFalse(roles.gate(lena).adultAllowed)
        roles.saveEdge(roles.relationToUser(lena)!!.edge.copy(powerAck = true))
        assertTrue(roles.gate(lena).adultAllowed)
        // Wechsel auf eine andere Rolle setzt die Bestätigung zurück
        roles.setUserRole(lena, "role.aerztin")
        assertFalse(roles.gate(lena).adultAllowed)
        // Bestätigung bei Nicht-Machtrolle wird nicht gespeichert
        roles.setUserRole(lena, "role.nachbar")
        roles.saveEdge(roles.relationToUser(lena)!!.edge.copy(powerAck = true))
        assertFalse(roles.relationToUser(lena)!!.edge.powerAck)
    }

    @Test fun customRolesAreClassifiedAndFamilyFlagIsEnforced() {
        val (db, _, roles) = setup()
        val id = roles.saveCustomRole(RoleClassifier.CustomRoleInput("Stiefschwesterchen", RoleCategory.FREUNDSCHAFT))
        val c = roles.customRoles().single { it.roleId == id }
        assertEquals(AdultClass.FAMILY, c.adultClass)
        assertEquals(1L, db.longValue("SELECT is_family FROM custom_relationship_roles WHERE role_id = ?", id))
        // Die Datenbank lehnt eine Familienrolle ohne Familienklasse ab
        assertFailsWith<Exception> {
            db.execute("UPDATE custom_relationship_roles SET adult_class = 'ELIGIBLE' WHERE role_id = ?", id)
        }
        // Manipulierter Speicher (Klasse ELIGIBLE, Haken weg) wird beim Lesen neu eingestuft
        db.execute("UPDATE custom_relationship_roles SET is_family = 0, adult_class = 'ELIGIBLE' WHERE role_id = ?", id)
        assertEquals(AdultClass.FAMILY, roles.role(id).adultClass)
        roles.setUserRole(lena, id)
        assertFalse(roles.gate(lena).adultAllowed)

        val gym = roles.saveCustomRole(RoleClassifier.CustomRoleInput("Freundin aus dem Fitnessstudio", RoleCategory.FREUNDSCHAFT))
        assertEquals(AdultClass.ELIGIBLE, roles.role(gym).adultClass)
        val odd = roles.saveCustomRole(RoleClassifier.CustomRoleInput("Wesen aus dem Nebel", RoleCategory.FANTASIE))
        assertEquals(AdultClass.UNCLEAR, roles.role(odd).adultClass)
        roles.setUserRole(mara, odd)
        assertFalse(roles.gate(mara).adultAllowed); assertFalse(roles.gate(mara).romanceAllowed)
    }

    @Test fun usedCustomRoleIsOnlyHiddenAndUnknownRoleIsUnclear() {
        val (_, _, roles) = setup()
        val id = roles.saveCustomRole(RoleClassifier.CustomRoleInput("Freundin aus dem Chor", RoleCategory.FREUNDSCHAFT))
        roles.setUserRole(lena, id)
        roles.deleteCustomRole(id)
        assertTrue(roles.customRoles().none { it.roleId == id })
        assertEquals(AdultClass.ELIGIBLE, roles.role(id).adultClass)
        assertEquals(AdultClass.UNCLEAR, roles.role("custom.gibtsnicht").adultClass)
    }

    @Test fun deletingCharacterRemovesEdges() {
        val (db, chat, roles) = setup()
        roles.setUserRole(lena, "role.nachbar")
        roles.saveEdge(RoleEdge("", lena.value, mara.value, "role.kollegin"))
        chat.deleteCharacter(lena)
        assertEquals(0L, db.longValue("SELECT count(*) FROM relationship_edges WHERE from_node = 'lena' OR to_node = 'lena'"))
    }

    @Test fun relationsAreAsymmetricAndIndependent() {
        val (_, _, roles) = setup()
        roles.saveEdge(RoleEdge("", lena.value, mara.value, "role.beste_freundin"))
        roles.saveEdge(RoleEdge("", mara.value, lena.value, "role.kollegin"))
        roles.setUserRole(lena, "role.nachbar")
        val e = roles.edgesOf(lena.value)
        assertEquals(3, e.size)
        assertEquals("role.beste_freundin", e.single { it.from == lena.value && it.to == mara.value }.roleId)
        assertEquals("role.kollegin", e.single { it.from == mara.value }.roleId)
        assertFailsWith<IllegalArgumentException> { roles.saveEdge(RoleEdge("", lena.value, lena.value, "role.nachbar")) }
    }

    @Test fun promptLinesUseRoleOnlyKnownFieldsAndMentionedFigures() {
        val (_, chat, roles) = setup()
        assertTrue(roles.promptLines(lena).isEmpty(), "ohne Rolle kein Rahmen")
        roles.setUserRole(lena, "role.nachbar", "Nachbarin von nebenan")
        val l = roles.promptLines(lena).single()
        assertTrue("Nachbarin von nebenan" in l && "Persönlichkeit bleibt" in l)
        assertFalse("Vorgeschichte" in l, "unbekannte Felder fallen weg")
        roles.saveEdge(RoleEdge("", lena.value, mara.value, "role.beste_freundin"))
        assertEquals(1, roles.promptLines(lena, "Wie geht es dir?").size, "Mara kommt nicht vor")
        assertTrue(roles.promptLines(lena, "Hast du mara gesehen?").last().contains("mara ist für dich beste Freundin"))
        roles.setUserRole(lena, "role.stiefgeschwister")
        assertTrue(roles.promptLines(lena).first().contains("nichts Sexuelles"))
        roles.setUserRole(mara, "role.chefin")
        assertTrue(roles.promptLines(mara).first().contains("Stellung nie aus"))
        chat.toString()
    }
}
