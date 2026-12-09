package de.vera.memory

import de.vera.character.BuiltInFigures
import de.vera.character.Catalog
import de.vera.character.CharacterSettings
import de.vera.character.FigureSwitches
import de.vera.character.Opening
import de.vera.character.ProfileCodec
import de.vera.core.model.CharacterId
import de.vera.relationship.roles.RoleClassifier
import de.vera.relationship.roles.RoleGate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Mitgelieferte Figuren Nika und Mitsy; Mitsy fest „nur Freundschaft“. */
class BuiltInFiguresTest {
    private val db = JdbcDb().also { Schema.migrate(it) }
    private val chat = ChatRepository(db)
    private val repo = CharacterSettingsRepository(db)
    private val roles = RoleStore(db)
    private val mitsy = CharacterId("mitsy-1")
    private val nika = CharacterId("nika-1")

    @Test fun beideErwachsenGueltigUndOhneSchulbezug() {
        BuiltInFigures.ALL.forEach { f ->
            val c = f.character
            assertTrue((c.age ?: 0) >= 18, f.key)
            c.settings.values.values.forEach { v ->
                val def = Catalog.find(v.key)
                assertTrue(def != null, "unbekannter Schlüssel ${v.key}")
                assertEquals(v.values, def!!.sanitize(v.values), "Wert ${v.key} passt nicht zum Katalog")
            }
            val all = listOf(c.description, c.hobbies) + c.settings.values.values.flatMap { it.values }
            assertNull(RoleClassifier.riskClass(all.joinToString(" ")), "${f.key}: kein Familien-, Schul- oder Alterswort")
            assertTrue(all.none { Regex("""korruption|\bschul|schüler""").containsMatchIn(it.lowercase()) }, "${f.key}: kein Schulbezug (Hochschule ist ok)")
            assertTrue(Opening.plan(c.settings, c.name, null) != null, "${f.key} hat einen Einstieg")
            assertTrue(Opening.hints(c.settings, romanceAllowed = FigureSwitches.romance(c.settings), knownBefore = false)
                .none { it.level == Opening.Level.WARNING }, f.key)
        }
        assertFalse(BuiltInFigures.NIKA.character.settings.friendshipOnly)
        assertTrue(BuiltInFigures.MITSY.character.settings.friendshipOnly)
        db.close()
    }

    @Test fun mitsyBleibtDauerhaftOhneRomantikUnd18() {
        repo.create(mitsy, BuiltInFigures.MITSY.character, 1, chat)
        repo.create(nika, BuiltInFigures.NIKA.character, 2, chat)
        assertTrue(repo.get(mitsy).friendshipOnly)
        assertFalse(FigureSwitches.romance(repo.get(mitsy)))
        assertTrue(FigureSwitches.romance(repo.get(nika)))

        // Editor speichert ohne Flag und mit „Romantik an“: Schutz bleibt
        repo.save(mitsy, repo.get(mitsy).copy(friendshipOnly = false).with("romantik.figur", "an"))
        assertTrue(repo.get(mitsy).friendshipOnly)
        assertFalse(FigureSwitches.romance(repo.get(mitsy)))
        repo.save(mitsy, CharacterSettings())
        assertTrue(repo.get(mitsy).friendshipOnly, "auch leeres Speichern hebt ihn nicht auf")

        // Rolle mit Romantik-Möglichkeit: Gate bleibt gesperrt
        roles.setUserRole(mitsy, "role.nachbar", "Nachbarin")
        val g = roles.gate(mitsy, chat.character(mitsy))
        assertFalse(g.romanceAllowed); assertFalse(g.adultAllowed)
        assertEquals(RoleGate.Reason.FRIENDSHIP_ONLY, g.reason)
        roles.setUserRole(nika, "role.nachbar", "Nachbarin")
        assertTrue(roles.gate(nika, chat.character(nika)).romanceAllowed)

        // Duplizieren, Wiederherstellen und Export/Import behalten den Schutz
        val copy = CharacterId("mitsy-2")
        repo.duplicate(mitsy, copy, "Mitsy (Kopie)", 3, chat)
        assertTrue(repo.get(copy).friendshipOnly)
        repo.versions(mitsy).forEach { repo.restore(mitsy, it.id, chat) }
        assertTrue(repo.get(mitsy).friendshipOnly)
        val text = ProfileCodec.encode(chat.character(mitsy)!!.toPortable(repo.get(mitsy)))
        val back = (ProfileCodec.decode(text) as de.vera.character.ImportResult.Ok).character
        assertTrue(back.settings.friendshipOnly)
        // Reservierter Schlüssel taucht nicht als Katalogwert auf
        assertTrue(repo.get(mitsy).values.keys.none { it.startsWith("_") })
        db.close()
    }

    @Test fun liviaFremdeMitRomantikMoeglichAberOhneVorgeschichte() {
        val livia = CharacterId("livia-1")
        repo.create(livia, BuiltInFigures.LIVIA.character, 1, chat)
        val rec = chat.character(livia)!!
        assertEquals(27, rec.age)
        assertTrue(rec.profile.backstory.isBlank(), "keine erfundene gemeinsame Vergangenheit")
        assertFalse(repo.get(livia).friendshipOnly)
        // „Nonna“ im Profil ist ihre eigene Großmutter: keine Familienrolle zum Nutzer
        roles.setUserRole(livia, "role.nachbar", "Fremde, falsche Nummer")
        assertTrue(roles.gate(livia, rec).romanceAllowed)
        db.close()
    }

    @Test fun yuiOhneErwachsenenbereichAberRomantikMoeglich() {
        val yui = CharacterId("yui-1")
        val f = BuiltInFigures.YUI
        repo.create(yui, f.character, 1, chat)
        roles.setUserRole(yui, f.roleId!!, f.roleLabel)
        val st = repo.get(yui)
        assertTrue(st.adultLocked); assertFalse(st.friendshipOnly)
        assertTrue(FigureSwitches.romance(st)); assertFalse(FigureSwitches.adult(st))
        val g = roles.gate(yui, chat.character(yui))
        assertTrue(g.romanceAllowed, "Mitbewohnerin: Romantik über das Beziehungssystem möglich")
        assertFalse(g.adultAllowed)
        assertEquals(RoleGate.Reason.ADULT_LOCKED, g.reason)
        repo.save(yui, CharacterSettings())
        assertTrue(repo.get(yui).adultLocked, "Speichern hebt die Sperre nie auf")
        val text = ProfileCodec.encode(chat.character(yui)!!.toPortable(repo.get(yui)))
        assertTrue((ProfileCodec.decode(text) as de.vera.character.ImportResult.Ok).character.settings.adultLocked)
        val all = (listOf(f.character.description, f.character.hobbies) + f.character.settings.values.values.flatMap { it.values }).joinToString(" ").lowercase()
        assertTrue("unschuldig" !in all && "kind" !in all.split(Regex("\\W+")))
        db.close()
    }
}
