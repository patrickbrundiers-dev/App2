package de.vera.character

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CatalogTest {
    @Test fun keysAreUniqueAndEveryCategoryHasTraits() {
        val keys = Catalog.traits.map { it.key }
        assertEquals(keys.size, keys.toSet().size)
        Category.entries.forEach { assertTrue(Catalog.of(it).isNotEmpty(), "Kategorie ${it.label} ohne Eigenschaften") }
        Page.entries.filter { it != Page.OVERVIEW && it != Page.PROTECTED }.forEach { assertTrue(Catalog.of(it).isNotEmpty(), "Seite ${it.label} leer") }
    }

    @Test fun sanitizeClampsAndDropsUnknown() {
        assertEquals(listOf("2"), Catalog.find("sozial.extraversion")!!.sanitize(listOf("7")))
        assertNull(Catalog.find("sprache.emojis")!!.sanitize(listOf("ganz_viele")))
        assertEquals(listOf("ruhig", "verspielt"), Catalog.find("grundtyp")!!.sanitize(listOf("ruhig", "quatsch", "verspielt", "offen")))
        assertEquals(80, Catalog.find("vorliebe.farben")!!.sanitize(listOf("a".repeat(500)))!!.single().length)
    }

    @Test fun searchFindsOptionsAndLabels() {
        assertTrue(Catalog.search("emoji").any { it.key == "sprache.emojis" })
        assertTrue(Catalog.search("sarkas").any { it.key == "humor.art" })
        assertTrue(Catalog.search("x").isEmpty())
    }
}

class PresetsTest {
    @Test fun elevenPresetsAllValidAndNoneUnlocksAnything() {
        assertEquals(11, Presets.ALL.size)
        assertEquals(Presets.ALL.size, Presets.ALL.map { it.id }.toSet().size)
        Presets.ALL.forEach { p ->
            assertTrue(p.settings.values.values.all { it.source == Source.PRESET })
            // Vorlagen ohne erlaubte Romantik: keine Romantik im Prompt, kein Konflikt außer dem Hinweis.
            val c = ProfileCompiler.compile(p.settings)
            assertFalse(c.lines.any { "Romantisch bist du" in it }, p.id)
            assertTrue(c.conflicts.none { it.severity != ProfileCompiler.Severity.INFO }, "${p.id}: ${c.conflicts}")
            assertTrue(c.estimatedTokens <= ProfileCompiler.DEFAULT_BUDGET, "${p.id}: ${c.estimatedTokens}")
        }
    }

    @Test fun resetCategoryRestoresPresetValuesOnlyThere() {
        val p = Presets.find("schuechtern")!!
        val edited = p.settings.with("sprache.emojis", "gern").with("humor.haeufigkeit", "oft")
        val reset = edited.resetCategory(Category.COMMUNICATION, p)
        assertEquals("keine", reset.single("sprache.emojis"))
        assertEquals("oft", reset.single("humor.haeufigkeit"))
    }
}

class CompilerTest {
    private fun compile(s: CharacterSettings, ctx: ProfileCompiler.Context = ProfileCompiler.Context()) = ProfileCompiler.compile(s, ctx)

    @Test fun emptySettingsChangeNothing() {
        val c = compile(CharacterSettings())
        assertTrue(c.isEmpty)
        assertEquals(ProfileCompiler.Style(), c.style)
    }

    @Test fun boundariesComeFirstAndStabilityLineLast() {
        val c = compile(CharacterSettings().with("grenzen.nie", "Politik").with("grundtyp", "ruhig"))
        assertTrue(c.lines.first().startsWith("Grenzen"))
        assertEquals(ProfileCompiler.STABILITY_LINE, c.lines.last())
    }

    @Test fun shyButTalkativeIsMergedNotRejected() {
        val c = compile(CharacterSettings().with("sozial.extraversion", "-2").with("gespraech.menge", "2"))
        assertTrue(c.lines.any { "in vertrauter Runde gesprächig" in it })
        assertEquals(ProfileCompiler.Severity.INFO, c.conflicts.single().severity)
    }

    @Test fun honestBeatsAlwaysAgreeRule() {
        val s = CharacterSettings().with("eigenschaften", "ehrlich")
            .copy(rules = listOf(BehaviorRule("r1", "wenn du etwas behauptest", "stimmt sie immer zu")))
        val c = compile(s)
        assertFalse(c.lines.any { "stimmt sie immer zu" in it })
        assertEquals(ProfileCompiler.Severity.WARNING, c.conflicts.single().severity)
    }

    @Test fun unsafeRulesAreNeverUsed() {
        listOf(
            BehaviorRule("a", "wenn du dich mit Freundinnen triffst", "wird sie eifersüchtig"),
            BehaviorRule("b", "wenn du lange nicht schreibst", "macht sie dir Schuldgefühle"),
            BehaviorRule("c", "wenn du gehen willst", "droht sie, nie wieder zu schreiben"),
        ).forEach { r ->
            val c = compile(CharacterSettings(rules = listOf(r)))
            assertFalse(c.lines.any { r.behavior in it }, r.behavior)
            assertEquals(ProfileCompiler.Severity.BLOCKED, c.conflicts.single().severity)
        }
    }

    @Test fun userRuleWinsOverPresetRuleWithSameTrigger() {
        val s = CharacterSettings(rules = listOf(
            BehaviorRule("p", "wenn sie anderer Meinung ist", "sagt sie es klar", source = Source.PRESET, priority = 1),
            BehaviorRule("u", "Wenn sie anderer Meinung ist.", "erklärt sie ruhig ihren Standpunkt", source = Source.USER, priority = 3),
        ))
        val c = compile(s)
        assertTrue(c.lines.any { "erklärt sie ruhig ihren Standpunkt" in it })
        assertFalse(c.lines.any { "sagt sie es klar" in it })
    }

    @Test fun incompatibleBaseTypesKeepOnlyFirst() {
        val c = compile(CharacterSettings().with("grundtyp", "schuechtern", "offen"))
        assertTrue(c.lines.any { it == "Grundart: schüchtern und zurückhaltend." })
        assertEquals(ProfileCompiler.Severity.WARNING, c.conflicts.single().severity)
    }

    @Test fun seriousAndOftenJokingIsResolvedToSerious() {
        val c = compile(CharacterSettings().with("humor.art", "ernst").with("humor.haeufigkeit", "oft"))
        assertTrue(c.lines.any { "eher ernst" in it })
        assertTrue(c.conflicts.any { it.severity == ProfileCompiler.Severity.WARNING })
    }

    @Test fun romanceOnlyWhenAllowedAndNeverAboutIntimacy() {
        val s = CharacterSettings().with("romantik.stil", "poetisch").with("romantik.flirt", "deutlich")
        val off = compile(s)
        assertFalse(off.lines.any { "Romantisch" in it || "flirtest" in it })
        assertTrue(off.conflicts.any { "ausgeschaltet" in it.message })
        val on = compile(s, ProfileCompiler.Context(romanceAllowed = true))
        assertTrue(on.lines.any { "Romantisch bist du poetisch und gefühlvoll." in it })
        assertFalse(on.lines.any { "intim" in it.lowercase() })
    }

    @Test fun roleplayLinesOnlyInRoleplay() {
        val s = CharacterSettings().with("rollenspiel.perspektive", "dritte")
        assertFalse(compile(s).lines.any { "dritten Person" in it })
        assertTrue(compile(s, ProfileCompiler.Context(roleplay = true)).lines.any { "dritten Person" in it })
    }

    @Test fun favoritesPreferredWhenTopicIsMentionedAndBudgetIsKept() {
        var s = Presets.find("optimistin")!!.settings
        Catalog.of(Category.INTERESTS).filter { it.kind is Kind.Text }.forEach { s = s.with(it.key, "x".repeat(150)) }
        Catalog.of(Category.HABITS).filter { it.kind is Kind.Text }.forEach { s = s.with(it.key, "y".repeat(150)) }
        val c = compile(s, ProfileCompiler.Context(userMessage = "Welche Musik hörst du gerade?"))
        assertTrue(c.estimatedTokens <= ProfileCompiler.DEFAULT_BUDGET)
        assertTrue(c.lines.any { it.startsWith("Lieblingsmusik:") })
        assertTrue("Gewohnheiten" in c.dropped)
    }

    @Test fun styleOverridesReplaceFixedRulesOnlyWhenSet() {
        val c = compile(CharacterSettings().with("sprache.emojis", "keine").with("sprache.fragen", "viele"))
        assertEquals("Benutze keine Emojis.", c.style.emojis)
        assertTrue(c.style.questions!!.contains("zwei"))
        assertNull(c.style.length)
        assertNull(c.style.tone)
        assertNotNull(compile(CharacterSettings().with("grundtyp", "analytisch")).style.tone)
    }
}

class CodecTest {
    private val sample = PortableCharacter(
        name = "Lina", age = 27, description = "ruhig", appearance = "dunkle Haare",
        settings = Presets.find("fuersorgliche")!!.settings.with("vorliebe.essen", "Ramen")
            .copy(rules = Presets.find("fuersorgliche")!!.settings.rules + BehaviorRule("u1", "wenn es spät wird", "wünscht sie eine gute Nacht", Frequency.SOMETIMES, exceptions = "im Rollenspiel")),
    )

    @Test fun roundTripKeepsAllCategoriesAndRules() {
        val r = ProfileCodec.decode(ProfileCodec.encode(sample))
        assertIs<ImportResult.Ok>(r)
        assertEquals(sample, r.character)
        assertTrue(r.notes.isEmpty())
    }

    @Test fun importRejectsMinorsAndForeignFiles() {
        val json = ProfileCodec.encode(sample).replace("\"age\": 27", "\"age\": 16")
        assertIs<ImportResult.Failed>(ProfileCodec.decode(json))
        assertIs<ImportResult.Failed>(ProfileCodec.decode("{\"format\":\"etwas\"}"))
        assertIs<ImportResult.Failed>(ProfileCodec.decode("kein json"))
    }

    @Test fun importDropsUnknownKeysAndClampsValues() {
        val json = ProfileCodec.encode(sample)
            .replace("\"key\": \"vorliebe.essen\"", "\"key\": \"geheim.feld\"")
            .replace("\"version\": 1", "\"version\": 1, \"extra\": true")
        val r = ProfileCodec.decode(json)
        assertIs<ImportResult.Ok>(r)
        assertNull(r.character.settings.value("vorliebe.essen"))
        assertTrue(r.notes.any { "geheim.feld" in it })
    }

    @Test fun newerFileVersionIsRefused() {
        assertIs<ImportResult.Failed>(ProfileCodec.decode(ProfileCodec.encode(sample).replace("\"version\": 1", "\"version\": 9")))
    }
}

class CenterTest {
    @Test fun everyCategoryHasExactlyOneAreaAndEveryGroupHasAreas() {
        Category.entries.forEach { c -> assertEquals(1, Area.entries.count { c in it.categories }, c.name) }
        Group.entries.forEach { assertTrue(Area.of(it).isNotEmpty(), it.name) }
        assertEquals(25, Area.entries.size)
    }

    @Test fun explainShowsOnlyThatCategory() {
        val s = Presets.find("realistin")!!.settings
        val humor = ProfileCompiler.explain(s, Category.HUMOR)
        assertTrue(humor.single().startsWith("Dein Humor ist trocken"))
        val comm = ProfileCompiler.explain(s, Category.COMMUNICATION)
        assertTrue("Benutze keine Emojis." in comm)
        assertTrue(ProfileCompiler.explain(CharacterSettings(), Category.VALUES).isEmpty())
        assertTrue(ProfileCompiler.explainRules(s).first().startsWith("Deine festen Verhaltensmuster"))
    }
}

class CenterStep4Test {
    @Test fun `typische Situationen landen im Prompt und im Bereich Reaktionen`() {
        val s = CharacterSettings().with("reaktion.lob", "verlegen").with("reaktion.pause", "neckt")
        val lines = ProfileCompiler.compile(s).lines.joinToString(" ")
        assertTrue("verlegen" in lines, lines)
        assertTrue("ohne Vorwurf" in lines, lines)
        assertEquals(Area.REACTIONS, Area.of(Category.REACTIONS))
        val explained = ProfileCompiler.explain(s, Category.REACTIONS).joinToString(" ")
        assertTrue("verlegen" in explained && "neckst" in explained, explained)
    }

    @Test fun `neue Kommunikationsschluessel wirken`() {
        val s = CharacterSettings().with("sprache.verboten", "Schatz, Baby").with("sprache.register", "locker").with("sprache.redewendungen", "Na, du?")
        val text = ProfileCompiler.explain(s, Category.COMMUNICATION).joinToString(" ")
        assertTrue("nie: Schatz, Baby" in text, text)
        assertTrue("umgangssprachlich" in text, text)
        assertTrue("Na, du?" in text, text)
    }

    @Test fun `neue Eigenschaften, Humor und Missverstaendnisse`() {
        val s = CharacterSettings().with("eigenschaften", "optimistisch", "selbstkritisch").with("humor.deine_witze", "kontert")
            .with("konflikt.missverstaendnis", "fragt")
        val text = ProfileCompiler.compile(s).lines.joinToString(" ")
        assertTrue("optimistisch" in text && "selbstkritisch" in text, text)
        assertTrue("eigenen Spruch" in text, text)
        assertTrue("wie es gemeint war" in text, text)
    }
}

class FigureSwitchesTest {
    @Test fun `ohne Wert ist alles an und Temperatur unveraendert`() {
        val s = CharacterSettings()
        assertTrue(FigureSwitches.memory(s) && FigureSwitches.diary(s) && FigureSwitches.learning(s) && FigureSwitches.dailyMood(s))
        assertEquals(0.7, FigureSwitches.temperature(s, 0.7))
    }

    @Test fun `Schalter aus und Kreativitaet in Grenzen`() {
        val s = CharacterSettings().with("gedaechtnis.merken", "aus").with("gedaechtnis.tagebuch", "aus").with("ki.kreativitaet", "kreativ")
        assertTrue(!FigureSwitches.memory(s) && !FigureSwitches.diary(s) && FigureSwitches.learning(s))
        assertEquals(0.9, FigureSwitches.temperature(s, 0.7), 1e-9)
        assertEquals(1.1, FigureSwitches.temperature(s, 1.0), 1e-9)
        assertEquals(0.3, FigureSwitches.temperature(CharacterSettings().with("ki.kreativitaet", "ruhig"), 0.4), 1e-9)
    }

    @Test fun `Schalter landen nicht im Prompt`() {
        val s = CharacterSettings().with("gedaechtnis.merken", "aus").with("ki.kreativitaet", "ruhig")
        val c = ProfileCompiler.compile(s)
        assertTrue(c.lines.none { "aus" == it || "ruhig" in it }, c.lines.toString())
        assertTrue(ProfileCompiler.explain(s, Category.MEMORY_SWITCHES).isEmpty())
    }
}

class FigureRomanceNotifyTest {
    @Test fun `Romantik aus fuer die Figur lehnt ab, auch wenn global erlaubt`() {
        val s = CharacterSettings().with("romantik.figur", "aus").with("romantik.flirt", "deutlich")
        assertTrue(!FigureSwitches.romance(s))
        val text = ProfileCompiler.compile(s, ProfileCompiler.Context(romanceAllowed = true)).lines.joinToString(" ")
        assertTrue("keine Romantik" in text && "flirtest" !in text, text)
    }

    @Test fun `Romantik erlaubt allein erzeugt keine Zeile`() {
        val s = CharacterSettings().with("romantik.figur", "an")
        assertTrue(FigureSwitches.romance(s))
        assertTrue(ProfileCompiler.explain(s, Category.ROMANCE, ProfileCompiler.Context(romanceAllowed = true)).isEmpty())
    }

    @Test fun `Melden je Figur und Zeitfenster`() {
        assertTrue(FigureSwitches.notify(CharacterSettings(), "morgen"))
        val abends = CharacterSettings().with("melden.zeit", "abend")
        assertTrue(!FigureSwitches.notify(abends, "morgen") && FigureSwitches.notify(abends, "abend"))
        assertTrue(!FigureSwitches.notify(CharacterSettings().with("melden.aktiv", "aus"), "abend"))
    }
}

class OwnTemplatesTest {
    @Test fun `Vorlagen hin und zurueck, kaputte Eintraege werden uebersprungen`() {
        val s = CharacterSettings(presetId = "vera").with("humor.art", "trocken").with("reaktion.lob", "verlegen")
        val text = OwnTemplates.encode(listOf(OwnTemplate("a", "Meine Ruhige", 5L, s)))
        val back = OwnTemplates.decode(text)
        assertEquals(1, back.size)
        assertEquals("Meine Ruhige", back[0].name)
        assertEquals(listOf("trocken"), back[0].settings.multi("humor.art"))
        assertEquals(null, back[0].settings.presetId)
        val broken = text.dropLast(1) + ",{\"id\":\"b\"}]"
        assertEquals(1, OwnTemplates.decode(broken).size)
        assertTrue(OwnTemplates.decode("kein json").isEmpty())
    }
}

class PreviewSituationsTest {
    @Test fun `zehn Situationen, Flirt nur mit Romantik`() {
        assertEquals(10, PreviewSituations.ALL.size)
        assertEquals(9, PreviewSituations.available(false).size)
        assertTrue(PreviewSituations.available(true).any { it.label == "Flirt" })
    }
}

class PublicShortTextTest {
    @Test fun `Kurzbeschreibung geht nicht in den Prompt und wird auf 120 Zeichen gekuerzt`() {
        val s = CharacterSettings().with("identitaet.kurz", "x".repeat(200))
        assertTrue(ProfileCompiler.compile(s).lines.none { "xxx" in it })
        assertEquals(120, Catalog.find("identitaet.kurz")!!.sanitize(listOf("y".repeat(200)))!!.single().length)
        assertEquals(Area.IDENTITY, Area.of(Category.PUBLIC))
    }
}

class DetailsTest {
    @Test fun `Steckbrief und Zeitspruenge`() {
        val s = CharacterSettings().with("identitaet.spitzname", "Lu").with("identitaet.ziele", "eigenes Atelier").with("rollenspiel.zeitspruenge", "ja")
        val plain = ProfileCompiler.compile(s).lines.joinToString(" ")
        assertTrue("dein Spitzname: Lu" in plain && "deine Ziele: eigenes Atelier" in plain, plain)
        assertTrue("Zeitsprung" !in plain, plain)
        val rp = ProfileCompiler.compile(s, ProfileCompiler.Context(roleplay = true)).lines.joinToString(" ")
        assertTrue("Zeitsprung" in rp, rp)
        assertEquals(Area.IDENTITY, Area.of(Category.DETAILS))
    }
}

class TraitComparisonTest {
    @Test fun `Varianten fuer Auswahl, Stufe und Text`() {
        val s = CharacterSettings().with("humor.haeufigkeit", "oft").with("sprache.emojis", "gern")
        val emojis = TraitComparison.variants(s, Catalog.find("sprache.emojis")!!)
        assertEquals(listOf("ohne Einstellung", "keine", "selten", "gern", "lebhaft"), emojis.map { it.label })
        assertEquals(null, emojis[0].settings.single("sprache.emojis"))
        assertEquals("oft", emojis[1].settings.single("humor.haeufigkeit"), "andere Einstellungen bleiben")
        val scale = TraitComparison.variants(s, Catalog.find("gespraech.menge")!!)
        assertEquals(3, scale.size)
        assertEquals(-2, scale[1].settings.scale("gespraech.menge"))
        assertTrue(TraitComparison.variants(s, Catalog.find("eigenschaften")!!).size <= TraitComparison.MAX_VARIANTS)
        assertEquals(1, TraitComparison.variants(s, Catalog.find("humor.tabu")!!).size)
    }

    @Test fun `Varianten erzeugen unterschiedliche Prompts`() {
        val v = TraitComparison.variants(CharacterSettings(), Catalog.find("sprache.emojis")!!)
        val styles = v.map { ProfileCompiler.compile(it.settings).style.emojis }
        assertEquals(styles.size, styles.distinct().size)
    }

    @Test fun `Schalter sind nicht testbar, Testnachricht passt`() {
        assertTrue(TraitComparison.testableTraits(Area.MEMORY).isEmpty())
        assertTrue(TraitComparison.testableTraits(Area.HUMOR).isNotEmpty())
        assertTrue("Geister" in TraitComparison.suggestedMessage(Catalog.find("humor.art")!!))
    }
}

class OpeningTest {
    private val full = CharacterSettings()
        .with("einstieg.intro", "Sie ist gerade eingezogen.\n\n\nKennt niemanden.")
        .with("einstieg.szene", "Samstagmorgen im Treppenhaus.\n\nEin Karton reißt *auf*, {{user}} steht daneben.")
        .with("einstieg.nachricht", "Hi {{user}}, ich bin {{character}}. {{wetter}} Hilfst du mir?")

    @Test fun `Absaetze bleiben, hoechstens eine Leerzeile`() {
        val clean = Catalog.find("einstieg.intro")!!.sanitize(listOf("Sie ist  gerade eingezogen.\r\n\n\n\nKennt niemanden."))!!.single()
        assertEquals("Sie ist gerade eingezogen.\n\nKennt niemanden.", clean)
        assertEquals("x y", Catalog.find("humor.tabu")!!.sanitize(listOf("x\n\ny"))!!.single(), "einzeilige Felder bleiben einzeilig")
    }

    @Test fun `Plan mit Szene vor Nachricht und aufgeloesten Platzhaltern`() {
        val p = Opening.plan(full, "Lu", "Patrick")!!
        assertEquals("*Samstagmorgen im Treppenhaus.*\n\n*Ein Karton reißt auf, Patrick steht daneben.*", p.scene)
        assertEquals("Hi Patrick, ich bin Lu. Hilfst du mir?", p.message)
        assertTrue(p.sceneFirst && p.mode == Opening.Mode.FIXED && !p.onlyFirst)
    }

    @Test fun `ohne Namen neutrale Anrede, gross am Satzanfang`() {
        assertEquals("Hi du, ich bin Lu.", Opening.resolve("Hi {{user}}, ich bin {{character}}.", "Lu", null))
        assertEquals("Du bist spät dran.", Opening.resolve("{{user}} bist spät dran.", "Lu", " "))
    }

    @Test fun `Schalter, Modus und leerer Einstieg`() {
        assertEquals(null, Opening.plan(CharacterSettings(), "Lu", null))
        val noScene = Opening.plan(full.with("einstieg.szene_an", "aus"), "Lu", null)!!
        assertEquals(null, noScene.scene)
        val onlyScene = Opening.plan(full.with("einstieg.nachricht_an", "aus"), "Lu", null)!!
        assertEquals(null, onlyScene.message)
        assertTrue(!onlyScene.wantsMessage)
        val ki = Opening.plan(CharacterSettings().with("einstieg.modus", "ki").with("einstieg.stil", "schuechtern"), "Lu", null)!!
        assertTrue(ki.wantsMessage && ki.message == null && ki.mode == Opening.Mode.GENERATED)
        assertTrue("schüchtern" in Opening.instruction(ki, knownBefore = false))
        assertTrue("keine gemeinsame Vergangenheit" in Opening.instruction(ki, false) || "nicht so, als hättet ihr" in Opening.instruction(ki, false))
    }

    @Test fun `Einstieg geht nicht in den Profil-Prompt`() {
        val lines = ProfileCompiler.compile(full).lines.joinToString(" ")
        assertTrue("Treppenhaus" !in lines && "eingezogen" !in lines, lines)
        assertTrue(TraitComparison.testableTraits(Area.OPENING).isEmpty())
    }

    @Test fun `Hinweise bei Widerspruechen`() {
        val s = CharacterSettings().with("einstieg.nachricht", "Na Schatz, wie immer zu spät? {{foo}}").with("einstieg.szene", "Sie zieht sich aus.")
        val h = Opening.hints(s, romanceAllowed = false, knownBefore = false).map { it.text }
        assertTrue(h.any { "intim" in it }, h.toString())
        assertTrue(h.any { "Romantik ist für sie aus" in it }, h.toString())
        assertTrue(h.any { "gemeinsame Vergangenheit" in it }, h.toString())
        assertTrue(h.any { "{{foo}}" in it }, h.toString())
        assertTrue(Opening.hints(s, romanceAllowed = true, knownBefore = true).none { "Romantik" in it.text || "Vergangenheit" in it.text })
    }

    @Test fun `Einstieg reist im Export mit`() {
        val text = ProfileCodec.encodeSettings(full)
        assertEquals(full.single("einstieg.szene"), ProfileCodec.decodeSettings(text).single("einstieg.szene"))
    }

    @Test fun `Mehrere Varianten, zufaellig nie zweimal dieselbe`() {
        val multi = full.with("einstieg.v2.szene", "Wiedersehen im Café.").with("einstieg.v3.nachricht", "Na, wieder da?")
            .with("einstieg.auswahl", "zufall")
        assertEquals(listOf(1, 2, 3), Opening.variants(multi).map { it.number })
        assertEquals(listOf(1, 3), Opening.variants(multi.with("einstieg.v2.aktiv", "aus")).map { it.number })
        repeat(20) { r ->
            val last = r % 3 + 1
            val v = Opening.choose(multi, last) { r % it }!!
            assertTrue(v.number != last, "nie zweimal hintereinander dieselbe")
        }
        // „immer dieser“ nimmt Variante 1
        assertEquals(1, Opening.choose(multi.with("einstieg.auswahl", "fest"), 1) { 0 }!!.number)
        val p2 = Opening.plan(multi, "Lu", null, Opening.variants(multi)[1])!!
        assertEquals("*Wiedersehen im Café.*", p2.scene)
        assertEquals(null, p2.message, "Variante 2 hat keine eigene Nachricht")
        assertEquals(2, p2.variant)
        // nur eine Variante: auch bei „zufällig“ immer diese
        assertEquals(1, Opening.choose(full.with("einstieg.auswahl", "zufall"), 1) { 0 }!!.number)
        assertEquals(null, Opening.choose(CharacterSettings(), null) { 0 })
    }

    @Test fun `Hinweise pruefen auch weitere Varianten`() {
        val s = CharacterSettings().with("einstieg.v2.nachricht", "Komm ins Bett, ich will dich nackt.")
        assertTrue(Opening.hints(s, romanceAllowed = true, knownBefore = false).any { it.level == Opening.Level.WARNING })
    }

    @Test fun `Rolle sperrt Romantik im Einstieg`() {
        val s = CharacterSettings().with("einstieg.nachricht", "Hallo Schatz, schön dich zu sehen.")
        val family = Opening.RoleFrame("Stiefschwester", romanceBlocked = true)
        val h = Opening.hints(s, romanceAllowed = true, knownBefore = true, role = family)
        assertTrue(h.any { it.level == Opening.Level.WARNING && "Stiefschwester" in it.text })
        assertTrue(Opening.hints(s, romanceAllowed = true, knownBefore = true).none { it.level == Opening.Level.WARNING })
        val plan = Opening.plan(s.with("einstieg.modus", "ki"), "Lu", null)!!
        val i = Opening.instruction(plan, true, family)
        assertTrue("Stiefschwester" in i && "nicht romantisch" in i)
        assertTrue("Rolle" !in Opening.instruction(plan, true, Opening.RoleFrame(null, false)), "ohne Rolle kein Rahmen")
    }

    @Test fun `Garderobe - Outfit fuer heute landet im Prompt, ohne Foto-Behauptung`() {
        val s = CharacterSettings().with("garderobe.2.name", "Vintage-Kleid").with("garderobe.2.anlass", "ausgehen")
            .with("garderobe.2.beschreibung", "grün, Fünfzigerjahre-Schnitt")
        assertTrue(ProfileCompiler.compile(s).lines.none { "Heute trägst du" in it }, "ohne Auswahl keine Zeile")
        val line = ProfileCompiler.compile(s.with("garderobe.heute", "2")).lines.single { "Heute trägst du" in it }
        assertTrue("Vintage-Kleid" in line && "Ausgehen" in line && "kein Foto" in line)
        assertTrue(ProfileCompiler.compile(s.with("garderobe.heute", "3")).lines.none { "Heute trägst du" in it }, "leeres Outfit")
    }
}
