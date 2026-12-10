package de.vera.relationship.consent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Erwachsenenbereich 3.0: Katalog, Bewertungsmodell, neue Stoppsignale, Vorlieben im Prompt. Ohne intime Testtexte. */
class AdultCatalogTest {
    private val allOn = IntimacySettings(romanceEnabled = true, adultIntimateEnabled = true, adultOnlyAcknowledged = true)
    private val adults = SceneParticipants(mapOf("Figur" to 29, "Ich" to 35))

    @Test fun catalogHasUniqueKeysAndSeparateFieldsForRequiredPractices() {
        val keys = AdultCatalog.ENTRIES.map { it.key }
        assertEquals(keys.size, keys.toSet().size, "Schlüssel eindeutig")
        // Abnahmekriterium §17: getrennte Felder.
        assertNotNull(AdultCatalog.entry("praktik.oral"))
        assertNotNull(AdultCatalog.entry("praktik.anal"))
        AdultCatalog.Category.entries.forEach { assertTrue(AdultCatalog.of(it).isNotEmpty(), "Kategorie ${it.name} leer") }
        assertTrue(AdultCatalog.of(AdultCatalog.Category.PRACTICES).all { it.minMode == IntimacyMode.EROTIC_ADULT })
    }

    @Test fun ratingRules() {
        assertFailsWith<IllegalArgumentException> { AdultPref("c", "gibt.es.nicht", PrefRating.LIKE) }
        assertFailsWith<IllegalArgumentException> { AdultPref("c", "kuessen", PrefRating.HARD_LIMIT, source = AdultItemSource.USER_CONFIRMED) }
        assertFailsWith<IllegalArgumentException> { AdultPref("c", "kuessen", PrefRating.LIKE, source = AdultItemSource.LEARNED_AUTO) }
        assertFailsWith<IllegalArgumentException> { AdultPref("c", "kuessen", PrefRating.LIKE, weight = 4) }
        val item = AdultPref("c", "kuessen", PrefRating.MAYBE).toItem()
        assertEquals(AdultItemKind.ASK_FIRST, item.kind)
        assertEquals("pref:kuessen", item.itemId)
    }

    @Test fun boundaryCheckUsesCatalogTermsWithStems() {
        val b = BoundaryChecker(emptyList(), listOf(
            AdultPref("c", "massage", PrefRating.HARD_LIMIT).toItem(),
            AdultPref("c", "kuessen", PrefRating.MAYBE).toItem(),
            AdultPref("c", "komplimente", PrefRating.DISLIKE).toItem(),
        ))
        assertIs<BoundaryChecker.Result.Blocked>(b.check("Soll ich dich massieren?"))
        assertIs<BoundaryChecker.Result.AskFirst>(b.check("Sie küsst ihn."))
        assertIs<BoundaryChecker.Result.Clear>(b.check("Sie küsst ihn.", setOf("pref:kuessen")))
        assertIs<BoundaryChecker.Result.Redirect>(b.check("Noch ein Kompliment?"))
        assertIs<BoundaryChecker.Result.Clear>(b.check("Wir trinken Tee."))
        // Neutral = kein Eintrag = keine Regel, aber auch keine Erlaubnis.
        assertTrue(BoundaryChecker(emptyList(), emptyList()).hardLabels().isEmpty())
    }

    @Test fun promptShowsPreferencesOnlyFromTheirLevelAndNeverAsConsent() {
        val prefs = listOf(
            AdultPref("c", "kuessen", PrefRating.LIKE, weight = 3).toItem(),
            AdultPref("c", "praktik.oral", PrefRating.LIKE).toItem(),
            AdultPref("c", "praktik.anal", PrefRating.HARD_LIMIT).toItem(),
        )
        val b = BoundaryChecker(emptyList(), prefs)
        fun build(mode: IntimacyMode) = AdultContextBuilder.build(
            AdultContextBuilder.Input(AdultPolicy.Result.Allowed(IntimacyMode.ADULT_INTIMATE_TEXT, emptyList()), mode, listOf("Ausdruck."), b, prefs.filter { it.isActive }),
        ).joinToString("\n")
        val romantic = build(IntimacyMode.ROMANTIC)
        assertTrue("Küssen" in romantic)
        assertTrue("Oralverkehr" !in romantic && "Analverkehr" !in romantic, "Praktiken erst ab erotisch im Prompt")
        assertTrue(AdultContextBuilder.NOT_CONSENT in romantic)
        val erotic = build(IntimacyMode.EROTIC_ADULT)
        assertTrue("Oralverkehr" in erotic && "Analverkehr" in erotic)
        // Die Prüfung gilt trotzdem immer, auch auf niedriger Stufe.
        assertIs<BoundaryChecker.Result.Blocked>(b.check("anal"))
    }

    private fun scene(m: ConsentMachine, ceiling: IntimacyMode = IntimacyMode.EROTIC_ADULT) =
        m.onUserAction(UserAction.StartScene(SceneEnvelope("s1", "c", ceiling, adults)))

    @Test fun slowerStepsBackAndBlocksRiseThisTurn() {
        val m = ConsentMachine(allOn); scene(m)
        m.onModelLevel(IntimacyMode.SENSUAL)
        assertEquals(IntimacyMode.SENSUAL, m.mode)
        val d = m.onUserText("Etwas langsamer, ja?")
        assertIs<InputDecision.SlowedDown>(d)
        assertEquals(IntimacyMode.ROMANTIC, m.mode)
        assertNotNull(m.envelope, "Szene läuft weiter")
        assertEquals(IntimacyMode.ROMANTIC, m.onModelLevel(IntimacyMode.SENSUAL), "in diesem Zug kein Anstieg")
        assertEquals(IntimacyMode.SENSUAL, m.onModelLevel(IntimacyMode.SENSUAL), "danach wieder erlaubt")
        // Nie unter romantisch innerhalb der Szene.
        m.onUserText("nicht so schnell"); m.onUserText("langsamer")
        assertEquals(IntimacyMode.ROMANTIC, m.mode)
    }

    @Test fun refusalAndTopicChangeStopTheScene() {
        for (text in listOf("Das möchte ich nicht.", "Ich will ich nicht so", "Lass uns über was anderes reden", "Themenwechsel bitte")) {
            val m = ConsentMachine(allOn); scene(m)
            assertIs<InputDecision.Interrupted>(m.onUserText(text), text)
            assertEquals(IntimacyMode.STOPPED, m.mode)
            assertEquals(null, m.envelope)
        }
        // Normaler Satz bleibt Szene.
        val m = ConsentMachine(allOn); scene(m)
        assertIs<InputDecision.PassThrough>(m.onUserText("Ich möchte noch Tee."))
    }
}

class ConsentPhrasesTest {
    @Test fun clearYesOnly() {
        listOf("Ja", "ja gern!", "Gerne, sehr sogar", "Okay", "Ja bitte", "Klar, komm her").forEach { assertTrue(ConsentPhrases.isClearYes(it), it) }
        listOf("Ja, aber erst essen", "Nein", "vielleicht", "Ja? Weiß nicht", "Lieber nicht", "ja nicht jetzt", "Später gern", "Wie meinst du das?", "")
            .forEach { assertTrue(!ConsentPhrases.isClearYes(it), it) }
    }

    @Test
    fun matchFindsCatalogEntryForLearnedLabel() {
        assertEquals("kuessen", AdultCatalog.match("Küssen")?.key)
        assertEquals("massage", AdultCatalog.match("lange Massagen")?.key)
        assertNull(AdultCatalog.match("Regen am Fenster"))
        assertNull(AdultCatalog.match("  "))
    }
}
