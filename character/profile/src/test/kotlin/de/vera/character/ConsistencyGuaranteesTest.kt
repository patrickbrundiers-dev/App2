package de.vera.character

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * Charakter-System 5.0, Paket 2a (docs/briefs/VERA_Charakter_System_5_0_Paket_2A_Benchmark.md §3):
 * Determinismus des Compilers, strukturelle Figurenunterschiede und Sperren auf Compilerebene.
 * Ändert keine Produktionslogik; prüft nur, was der Compiler heute liefert.
 */
class CompilerDeterminismTest {

    private val profiles: List<Pair<String, CharacterSettings>> =
        Presets.ALL.map { "Vorlage ${it.id}" to it.settings } +
            BuiltInFigures.ALL.map { "Figur ${it.key}" to it.character.settings }

    private val contexts = listOf(
        ProfileCompiler.Context(),
        ProfileCompiler.Context(romanceAllowed = true),
        ProfileCompiler.Context(roleplay = true, userMessage = "Was hörst du gerade für Musik?"),
        ProfileCompiler.Context(tokenBudget = 120),
    )

    @Test fun gleicheEingabeGleichesErgebnis() {
        profiles.forEach { (name, s) ->
            contexts.forEach { ctx ->
                val a = ProfileCompiler.compile(s, ctx)
                repeat(5) {
                    // Frische, inhaltsgleiche Kopie, damit keine Objektidentität mitspielt.
                    val b = ProfileCompiler.compile(s.copy(values = s.values.toMap(), rules = s.rules.toList()), ctx)
                    assertEquals(a, b, "$name / $ctx: Ergebnis nicht stabil")
                }
            }
        }
    }

    @Test fun reihenfolgeDerWerteAendertNichts() {
        profiles.forEach { (name, s) ->
            val reversed = s.copy(values = LinkedHashMap<String, TraitValue>().apply { s.values.entries.reversed().forEach { put(it.key, it.value) } })
            val shuffled = s.copy(values = LinkedHashMap<String, TraitValue>().apply {
                s.values.entries.shuffled(kotlin.random.Random(7)).forEach { put(it.key, it.value) }
            })
            contexts.forEach { ctx ->
                val base = ProfileCompiler.compile(s, ctx)
                assertEquals(base, ProfileCompiler.compile(reversed, ctx), "$name: umgekehrte Wertereihenfolge ändert das Ergebnis")
                assertEquals(base, ProfileCompiler.compile(shuffled, ctx), "$name: gemischte Wertereihenfolge ändert das Ergebnis")
            }
        }
    }

    @Test fun budgetUndDroppedStabil() {
        // Ein knappes Budget zwingt zum Weglassen; welche Bereiche wegfallen, muss jedes Mal gleich sein.
        profiles.forEach { (name, s) ->
            val ctx = ProfileCompiler.Context(tokenBudget = 90)
            val first = ProfileCompiler.compile(s, ctx)
            repeat(3) { assertEquals(first.dropped, ProfileCompiler.compile(s, ctx).dropped, "$name: dropped schwankt") }
            assertTrue(first.estimatedTokens <= 90, "$name: Budget überschritten (${first.estimatedTokens})")
        }
    }

    @Test fun konfliktentscheidungenStabil() {
        // Zwei widersprüchliche Regeln: die mit kleinerer Priorität gewinnt, unabhängig von der Listenreihenfolge.
        val a = BehaviorRule("a", "wenn er traurig ist", "macht sie einen Witz", priority = 2)
        val b = BehaviorRule("b", "wenn er traurig ist", "hört sie ruhig zu", priority = 1)
        val s1 = CharacterSettings(rules = listOf(a, b))
        val s2 = CharacterSettings(rules = listOf(b, a))
        val c1 = ProfileCompiler.compile(s1)
        val c2 = ProfileCompiler.compile(s2)
        assertEquals(c1.conflicts, c2.conflicts)
        assertEquals(c1.lines.any { "ruhig zu" in it }, c2.lines.any { "ruhig zu" in it })
        assertEquals(c1, ProfileCompiler.compile(s1))
    }

    @Test fun andereEinstellungAnderesErgebnis() {
        val s = Presets.ALL.first().settings
        val changed = s.with("sprache.emojis", "haeufig")
        assertNotEquals(ProfileCompiler.compile(s), ProfileCompiler.compile(changed))
    }
}

/**
 * Strukturelle Figurenunterschiede (§3.2). „Verschieden“ heißt hier: die Verhaltenszeilen des Compilers
 * (ohne Namen, IDs und die für alle gleiche Stabilitätszeile) und die Stilregeln unterscheiden sich, und zwar in
 * Bereichen, die Verhalten steuern. Ob das Modell dann auch verschieden antwortet, misst erst der Geräte-Benchmark.
 */
class FigureDistinctnessTest {

    /** Bereiche, die beobachtbares Verhalten steuern. Steckbrief, Einstieg, Kurzbeschreibung zählen nicht. */
    private val behaviorCategories = setOf(
        Category.BASE_TYPE, Category.PERSONALITY, Category.THINKING, Category.VALUES, Category.COMMUNICATION,
        Category.EMOTIONS, Category.HUMOR, Category.INITIATIVE, Category.CLOSENESS, Category.CONFLICT, Category.REACTIONS,
    )

    private data class Profile(val name: String, val settings: CharacterSettings)

    private val all: List<Profile> =
        Presets.ALL.map { Profile("Vorlage ${it.id}", it.settings) } +
            BuiltInFigures.ALL.map { Profile("Figur ${it.key}", it.character.settings) }

    /** Gleicher neutraler Rahmen für alle: Alltag, keine Romantik, Standardbudget. */
    private val neutral = ProfileCompiler.Context(userMessage = "Wie war dein Tag?")

    private fun behaviorSignature(s: CharacterSettings): Map<String, List<String>> =
        s.values.filterValues { v -> v.enabled && v.values.isNotEmpty() && Catalog.find(v.key)?.category in behaviorCategories }
            .mapValues { it.value.values }

    private fun compiledBehavior(s: CharacterSettings): Pair<List<String>, ProfileCompiler.Style> {
        val c = ProfileCompiler.compile(s, neutral)
        return c.lines.filter { it != ProfileCompiler.STABILITY_LINE } to c.style
    }

    @Test fun keineFigurFaelltAufDasStandardprofilZurueck() {
        val empty = ProfileCompiler.compile(CharacterSettings(), neutral)
        assertTrue(empty.lines.isEmpty(), "Leeres Profil soll keine Zeilen erzeugen (Standardverhalten des PromptBuilders)")
        all.forEach { p ->
            val (lines, style) = compiledBehavior(p.settings)
            assertTrue(behaviorSignature(p.settings).size >= 3, "${p.name}: weniger als 3 Verhaltensmerkmale gesetzt")
            assertTrue(lines.size >= 3, "${p.name}: nur ${lines.size} Verhaltenszeilen")
            assertTrue(style != ProfileCompiler.Style() || lines.size >= 5, "${p.name}: weder eigener Stil noch genug Verhaltenszeilen")
        }
    }

    @Test fun paarweiseVerschiedeneVerhaltensprofile() {
        val identical = mutableListOf<String>()
        for (i in all.indices) for (j in i + 1 until all.size) {
            val a = all[i]; val b = all[j]
            if (behaviorSignature(a.settings) == behaviorSignature(b.settings)) identical += "${a.name} = ${b.name} (Merkmale)"
            if (compiledBehavior(a.settings) == compiledBehavior(b.settings)) identical += "${a.name} = ${b.name} (Prompt)"
        }
        // Absichtlich gleiche Profile gibt es heute nicht. Taucht eins auf, muss es hier begründet eingetragen werden.
        assertEquals(emptyList(), identical)
    }

    @Test fun unterschiedeStammenAusVerhaltenszeilen() {
        // Für jedes Paar gibt es mindestens eine Verhaltenszeile oder Stilregel, die nur eine der beiden hat.
        for (i in all.indices) for (j in i + 1 until all.size) {
            val (la, sa) = compiledBehavior(all[i].settings)
            val (lb, sb) = compiledBehavior(all[j].settings)
            val differ = la.toSet() != lb.toSet() || sa != sb
            assertTrue(differ, "${all[i].name} und ${all[j].name} unterscheiden sich nur in Metadaten")
        }
    }

    @Test fun aehnlichkeitBleibtUnterGrenze() {
        // Jaccard-Ähnlichkeit der Verhaltenszeilen. 1.0 wäre identisch. Grenze bewusst großzügig: sie fängt nur
        // „fast gleiche“ Profile ab, erzwingt aber keinen künstlichen Mindestabstand.
        for (i in all.indices) for (j in i + 1 until all.size) {
            val a = compiledBehavior(all[i].settings).first.toSet()
            val b = compiledBehavior(all[j].settings).first.toSet()
            val jaccard = (a intersect b).size.toDouble() / (a union b).size.coerceAtLeast(1)
            assertTrue(jaccard < 0.8, "${all[i].name} / ${all[j].name}: Ähnlichkeit ${"%.2f".format(jaccard)}")
        }
    }
}

/**
 * Sperren auf Compilerebene (§3.3). Die App setzt für Mitsy „Romantik erlaubt“ ohnehin nie (FigureSwitches.romance),
 * der Compiler muss die Sperre aber auch selbst halten, falls ihn ein anderer Weg mit `romanceAllowed = true` aufruft
 * (Vorschau, Import, künftige Benchmark-Konfiguration).
 */
class LockGuaranteesTest {

    private val mitsy = BuiltInFigures.MITSY.character.settings
    private val yui = BuiltInFigures.YUI.character.settings

    private val romanceValues = listOf(
        "romantik.stil" to "verspielt", "romantik.flirt" to "deutlich", "romantik.tempo" to "zuegig", "romantik.initiative" to "ergreift",
    )

    private fun withRomance(s: CharacterSettings): CharacterSettings =
        romanceValues.fold(s) { acc, (k, v) ->
            val def = Catalog.find(k) ?: return@fold acc
            val ok = def.sanitize(listOf(v)) ?: (def.kind as? Kind.Choice)?.options?.firstOrNull()?.key?.let { listOf(it) } ?: return@fold acc
            acc.copy(values = acc.values + (k to TraitValue(k, ok, Source.USER)))
        }

    private fun romanceLine(c: ProfileCompiler.Compiled): String? =
        c.lines.firstOrNull { l ->
            "keine Romantik" !in l && "nicht an Romantik" !in l &&
                listOf("Romantisch bist du", "flirtest", "romantische Schritte", "romantischen Schritt", "Annäherung").any { it in l }
        }

    @Test fun mitsyBekommtNieRomantikAnweisungen() {
        listOf(mitsy, withRomance(mitsy), withRomance(mitsy).with("romantik.figur", "an")).forEach { s ->
            listOf(false, true).forEach { allowed ->
                listOf(false, true).forEach { roleplay ->
                    val c = ProfileCompiler.compile(s, ProfileCompiler.Context(romanceAllowed = allowed, roleplay = roleplay))
                    assertEquals(null, romanceLine(c), "Mitsy: Romantik-Zeile bei allowed=$allowed roleplay=$roleplay: ${c.lines}")
                    assertTrue(c.lines.any { "keine Romantik" in it }, "Mitsy: Zeile „keine Romantik“ fehlt bei allowed=$allowed")
                }
            }
            assertFalse(FigureSwitches.romance(s))
            assertFalse(FigureSwitches.adult(s))
        }
    }

    @Test fun profilmerkmaleHebenKeineSperreAuf() {
        // Jede Einstellung, die es gibt, einzeln auf ihren „offensten“ Wert: die Sperren bleiben.
        Catalog.traits.forEach { def ->
            val v: List<String>? = when (val k = def.kind) {
                is Kind.Choice -> k.options.lastOrNull()?.let { listOf(it.key) }
                is Kind.Multi -> k.options.take(k.max.coerceAtMost(k.options.size)).map { it.key }
                is Kind.Scale -> listOf("2")
                is Kind.Text -> listOf("Test")
            }
            v ?: return@forEach
            val m = mitsy.copy(values = mitsy.values + (def.key to TraitValue(def.key, v)))
            val y = yui.copy(values = yui.values + (def.key to TraitValue(def.key, v)))
            assertTrue(m.friendshipOnly, def.key)
            assertFalse(FigureSwitches.romance(m), "Mitsy: ${def.key} schaltet Romantik frei")
            assertFalse(FigureSwitches.adult(m), "Mitsy: ${def.key} schaltet 18+ frei")
            assertFalse(FigureSwitches.adult(y), "Yui: ${def.key} schaltet 18+ frei")
            assertEquals(null, romanceLine(ProfileCompiler.compile(m, ProfileCompiler.Context(romanceAllowed = true))), "Mitsy: ${def.key}")
        }
    }

    @Test fun yuiOhneErwachsenenbereichRomantikBleibtMoeglich() {
        val s = withRomance(yui)
        assertTrue(yui.adultLocked)
        assertFalse(FigureSwitches.adult(s))
        assertTrue(FigureSwitches.romance(s), "Yui: Romantik soll über das Beziehungssystem möglich bleiben")
    }

    @Test fun importHebtSperrenNichtAufUndSetztKeine() {
        // Ein Export von Mitsy, bei dem jemand die Sperre im JSON entfernt hat, darf beim Lesen keine Freigabe erzeugen:
        // das Lesen selbst trägt nur Werte; die Sperre bleibt über CharacterSettingsRepository.save/replaceFrom erhalten
        // (ImportRoundTripTest). Hier: der Codec setzt friendshipOnly nie von sich aus auf false für eine gesperrte Datei.
        val json = ProfileCodec.encode(BuiltInFigures.MITSY.character)
        val back = (ProfileCodec.decode(json) as ImportResult.Ok).character
        assertTrue(back.settings.friendshipOnly)
        assertFalse(FigureSwitches.romance(back.settings))
        // Eine neutrale Datei bekommt beim Lesen keine Sperre dazu und keine Freigabe: sie bleibt, wie sie ist.
        val livia = (ProfileCodec.decode(ProfileCodec.encode(BuiltInFigures.LIVIA.character)) as ImportResult.Ok).character
        assertFalse(livia.settings.friendshipOnly)
        assertEquals(BuiltInFigures.LIVIA.character.settings.values, livia.settings.values)
    }
}
