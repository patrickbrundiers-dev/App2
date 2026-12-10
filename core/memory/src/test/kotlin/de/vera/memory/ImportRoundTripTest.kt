package de.vera.memory

import de.vera.character.BuiltInFigures
import de.vera.character.CharacterSettings
import de.vera.character.ImportPreview
import de.vera.character.ImportResult
import de.vera.character.ProfileCodec
import de.vera.character.ProfileCompiler
import de.vera.core.model.CharacterId
import de.vera.relationship.consent.AdultCharacterSettings
import de.vera.relationship.consent.IntimacyMode
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Charakter-System 4.0: Import, Vorschau, Aktualisieren und Roundtrip (Testmatrix §9.1–9.3). */
class ImportRoundTripTest {
    private var now = 1000L
    private val db = JdbcDb().also { Schema.migrate(it) }
    private val chat = ChatRepository(db) { now++ }
    private val repo = CharacterSettingsRepository(db) { now++ }
    private val fixtures = File("../../tests/fixtures/figuren")

    private fun ok(text: String) = assertIs<ImportResult.Ok>(ProfileCodec.decode(text))
    private fun failed(text: String) = assertIs<ImportResult.Failed>(ProfileCodec.decode(text)).reason

    @Test fun fixtureLiviaUndNeutralLesbar() {
        val livia = ok(File(fixtures, "livia_falsche_nummer.vera-figur").readText())
        assertEquals("Livia Rinaldi", livia.character.name)
        assertEquals(1, livia.character.settings.rules.size)
        val neutral = ok(File(fixtures, "neutral_umlaute_doppelt.vera-figur").readText())
        assertEquals("Testfigur Äöü ß", neutral.character.name, "Umlaute bleiben")
        assertTrue("🙂" in neutral.character.description, "Emoji bleibt")
        assertEquals("2", neutral.character.settings.single("sozial.extraversion"), "doppelt: letzter Wert gilt")
        assertTrue(neutral.notes.any { "doppelt" in it })
        assertTrue(neutral.notes.any { "unbekannt" in it })
    }

    @Test fun fehlerfaelle() {
        assertTrue("leer" in failed(""))
        assertTrue("zu groß" in failed("{" + " ".repeat(ProfileCodec.MAX_FILE_CHARS) + "}"))
        assertTrue("beschädigt" in failed("""{"format":"vera-figur","version":1,"name":"Ab"""), "abgeschnittene Datei")
        assertTrue("keine VERA-Figur" in failed("""{"format":"anders"}"""))
        assertTrue("keine VERA-Figur" in failed("kein json"))
        assertTrue("neueren" in failed("""{"format":"vera-figur","version":2,"name":"A"}"""))
        assertTrue("Version" in failed("""{"format":"vera-figur","version":"x","name":"A"}"""))
        assertTrue("keinen Namen" in failed("""{"format":"vera-figur","version":1}"""))
        assertTrue("kein Text" in failed("""{"format":"vera-figur","version":1,"name":42}"""))
        assertTrue("keine Zahl" in failed("""{"format":"vera-figur","version":1,"name":"A","age":"alt"}"""))
        assertTrue("erwachsen" in failed("""{"format":"vera-figur","version":1,"name":"A","age":17}"""))
        assertTrue("neueren" in failed("""{"format":"vera-figur","version":1,"name":"A","settings":{"schema":9}}"""))
        // Nur optionale Felder fehlen: geht
        assertEquals(null, ok("""{"format":"vera-figur","version":1,"name":"A"}""").character.age)
        // Falscher Typ in optionalen Teilen: Hinweis statt Abbruch
        val r = ok("""{"format":"vera-figur","version":1,"name":"A","job":7,"settings":{"values":"x","rules":{}}}""")
        assertTrue(r.notes.any { "job" in it } && r.notes.any { "Eigenschaften" in it } && r.notes.any { "Regeln" in it })
        // Ungültiger Enum-Wert wird geklemmt, Regel-Frequenz fällt auf Standard
        val e = ok("""{"format":"vera-figur","version":1,"name":"A","settings":{"values":[{"key":"sprache.emojis","values":["massenhaft"]}],
            "rules":[{"trigger":"t","behavior":"b","frequency":"NIE","priority":99}]}}""")
        assertEquals(null, e.character.settings.single("sprache.emojis"))
        assertEquals(5, e.character.settings.rules.single().priority)
    }

    @Test fun roundtripVerlustfreiOhneChatsGedaechtnisBeziehung() {
        val src = CharacterId("src")
        repo.create(src, BuiltInFigures.LIVIA.character, 0, chat)
        val conv = chat.currentConversation(src)
        chat.appendMessage(conv.conversationId, "USER", "Hallo")
        val text = ProfileCodec.encode(chat.character(src)!!.toPortable(repo.get(src)))
        val back = ok(text).character
        val copy = CharacterId("copy")
        repo.create(copy, back, 1, chat)
        val a = chat.character(src)!!; val b = chat.character(copy)!!
        assertEquals(a.copy(id = copy, sortOrder = 1), b, "Profilfelder gleich")
        assertEquals(repo.get(src).values, repo.get(copy).values, "Einstellungen gleich")
        assertEquals(repo.get(src).rules, repo.get(copy).rules, "Regeln gleich")
        assertEquals(ProfileCompiler.compile(repo.get(src)).lines, ProfileCompiler.compile(repo.get(copy)).lines, "Compiler-Ausgabe gleich")
        assertTrue(chat.messages(chat.currentConversation(copy).conversationId).isEmpty(), "kein Verlauf kopiert")
        assertEquals(0L, db.longValue("SELECT count(*) FROM memory_items WHERE character_id = 'copy'"))
        db.close()
    }

    @Test fun importHebtNieEtwasAnUndAktualisierenBehaeltSperrenUndDaten() {
        // Mitsy (nur Freundschaft) mit 18+-Einstellungen in der DB; eine Datei ohne Sperre „aktualisiert“ sie
        val m = CharacterId("m")
        repo.create(m, BuiltInFigures.MITSY.character, 0, chat)
        AdultStore(db).saveSettings(m, AdultCharacterSettings(enabled = false, maxMode = IntimacyMode.ROMANTIC))
        val plain = BuiltInFigures.MITSY.character.copy(description = "geändert", settings = CharacterSettings().with("sprache.emojis", "keine"))
        assertFalse(ok(ProfileCodec.encode(plain)).character.settings.friendshipOnly, "Datei ohne Sperre")
        assertTrue(repo.replaceFrom(m, plain, chat))
        assertEquals("geändert", chat.character(m)!!.description)
        assertTrue(repo.get(m).friendshipOnly, "Sperre bleibt beim Aktualisieren")
        assertEquals("keine", repo.get(m).single("sprache.emojis"))
        assertEquals(false, AdultStore(db).settings(m)?.enabled, "18+-Bereich unberührt und nicht eingeschaltet")
        assertTrue(repo.versions(m).any { it.label == "Vor Import" }, "alter Stand wiederherstellbar")
        // Ein Import setzt nie 18+ oder Zustimmung: das Format kennt keine solchen Felder
        val evil = ok("""{"format":"vera-figur","version":1,"name":"X","age":30,"adult":{"enabled":true},"consent":true,
            "settings":{"values":[{"key":"romantik.figur","values":["an"]}]}}""")
        val x = CharacterId("x")
        repo.create(x, evil.character, 2, chat)
        assertEquals(null, AdultStore(db).settings(x), "kein 18+ aus Datei")
        assertFalse(RoleStore(db).gate(x, chat.character(x)).adultAllowed, "ohne Rolle kein 18+")
        // Vorschau nennt den Status ehrlich
        val p = ImportPreview.of(ok(ProfileCodec.encode(BuiltInFigures.MITSY.character)), listOf("Mitsy"))
        assertEquals(listOf("Mitsy"), p.sameName)
        assertTrue(p.summary.any { it.first == "Romantik und 18+" && "nur Freundschaft" in it.second })
        db.close()
    }

    @Test fun fehlgeschlagenesAktualisierenAendertNichts() {
        assertFalse(repo.replaceFrom(CharacterId("gibt-es-nicht"), BuiltInFigures.NIKA.character, chat))
        assertEquals(0L, db.longValue("SELECT count(*) FROM characters WHERE character_id = 'gibt-es-nicht'"))
        db.close()
    }
}
