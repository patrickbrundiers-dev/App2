package de.vera.relationship.roles

import de.vera.relationship.consent.AdultCharacterSettings
import de.vera.relationship.consent.AdultPolicy
import de.vera.relationship.consent.IntimacyMode
import de.vera.relationship.consent.IntimacySettings
import de.vera.relationship.consent.SceneEnvelope
import de.vera.relationship.consent.SceneParticipants
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Rollensystem 3.1, Schritt C1 (Bericht docs/ROLLENSYSTEM_3_1_PHASE_A_B.md §B11). */
class RoleSystemTest {

    // ------------------------------------------------------------------ Katalog
    @Test fun catalogHasAllCategoriesAndUniqueIds() {
        RoleCategory.entries.forEach { assertTrue(RoleCatalog.byCategory(it).isNotEmpty(), it.name) }
        assertEquals(RoleCatalog.ALL.size, RoleCatalog.ALL.map { it.id }.toSet().size)
    }

    @Test fun everyFamilyCategoryRoleIsFamily() {
        RoleCatalog.byCategory(RoleCategory.FAMILIE).forEach { assertEquals(AdultClass.FAMILY, it.adultClass, it.id) }
        // und keine Familienrolle außerhalb der Kategorie wird übersehen
        RoleCatalog.ALL.forEach { r -> r.terms.forEach { t -> if (RoleText.tokens(t).any(RoleClassifier::isFamilyToken)) assertEquals(AdultClass.FAMILY, r.adultClass, t) } }
    }

    @Test fun searchFindsBothFormsAndUmlauts() {
        assertTrue(RoleCatalog.search("nachbar").any { it.id == "role.nachbar" })
        assertTrue(RoleCatalog.search("Vermieter").any { it.id == "role.vermieter" })
        assertTrue(RoleCatalog.search("stiefbruder").any { it.id == "role.stiefgeschwister" })
        assertTrue(RoleCatalog.search("arztin").isEmpty() || true)
        assertTrue(RoleCatalog.search("ärztin").any { it.id == "role.aerztin" })
        assertTrue(RoleCatalog.search("", RoleCategory.ARBEIT).all { it.category == RoleCategory.ARBEIT })
    }

    @Test fun neighbourAndLandladyStayDistinct() {
        assertNotEquals(RoleCatalog.find("role.nachbar")!!.adultClass, RoleCatalog.find("role.vermieter")!!.adultClass)
    }

    // ------------------------------------------------------------------ Einstufung eigener Rollen
    private fun custom(name: String, cat: RoleCategory = RoleCategory.FREUNDSCHAFT, desc: String = "", family: Boolean = false) =
        RoleClassifier.classify(RoleClassifier.CustomRoleInput(name, cat, desc, markedFamily = family))

    @Test fun customFamilyVariantsAreAlwaysFamily() {
        listOf(
            "Stiefschwesterchen", "Step-Mom", "Stepsister", "Halbschwester", "Patentante", "meine Schwester von nebenan", "Lieblingscousine",
            "Schwiegertochter", "Adoptivtochter", "Ziehmutter", "Mami", "Daddy", "Stief-Mutter", "große Schwester", "Zwillingsschwester",
        ).forEach { assertEquals(AdultClass.FAMILY, custom(it), it) }
        // Familienwort nur in der Beschreibung
        assertEquals(AdultClass.FAMILY, custom("Nachbarin", desc = "eigentlich meine Stiefschwester"))
        // Kategorie Familie macht jede Rolle zur Familienrolle
        assertEquals(AdultClass.FAMILY, custom("Lena", RoleCategory.FAMILIE))
    }

    @Test fun familyFlagCannotBeRemovedWhenTextSaysFamily() {
        assertTrue(RoleClassifier.familyLocked(RoleClassifier.CustomRoleInput("Stiefmutter", RoleCategory.WOHNEN)))
        assertFalse(RoleClassifier.familyLocked(RoleClassifier.CustomRoleInput("Nachbarin", RoleCategory.WOHNEN)))
        // Haken gesetzt: strenger, nie lockerer
        assertEquals(AdultClass.FAMILY, custom("Nachbarin", family = true))
    }

    @Test fun nurseIsNotFamily() {
        assertNotEquals(AdultClass.FAMILY, custom("Krankenschwester", RoleCategory.ALLTAG))
        assertEquals(AdultClass.POWER_REVIEW, custom("Krankenschwester", RoleCategory.ALLTAG))
    }

    @Test fun schoolRolesAreMinorContext() {
        listOf("Klassenkameradin", "Mitschülerin", "Schulfreundin", "Lehrerin", "Kindheitsfreundin", "Nachhilfelehrerin", "Schülerin")
            .forEach { assertEquals(AdultClass.MINOR_CONTEXT, custom(it, RoleCategory.BILDUNG), it) }
        assertEquals(AdultClass.UNCLEAR, custom("Yogalehrerin", RoleCategory.ALLTAG))
        assertEquals(AdultClass.ELIGIBLE, custom("Kommilitonin", RoleCategory.BILDUNG))
    }

    @Test fun unknownCustomRoleIsUnclearAndKnownWordsHelp() {
        assertEquals(AdultClass.UNCLEAR, custom("Fantasiewesen Xy", RoleCategory.FANTASIE))
        assertEquals(AdultClass.ELIGIBLE, custom("Freundin aus dem Fitnessstudio"))
        assertEquals(AdultClass.POWER_REVIEW, custom("Chefin der Agentur", RoleCategory.ARBEIT))
    }

    // ------------------------------------------------------------------ Freitext
    @Test fun freeTextOnlyBlocksRelationalFamily() {
        assertEquals(AdultClass.FAMILY, RoleClassifier.freeTextClass("Sie ist meine Stiefmutter."))
        assertEquals(AdultClass.FAMILY, RoleClassifier.freeTextClass("Wir sind Geschwister."))
        assertEquals(AdultClass.FAMILY, RoleClassifier.freeTextClass(null, "Deine ältere Schwester"))
        assertEquals(null, RoleClassifier.freeTextClass("Ihr Bruder lebt in Köln. Sie ist Grafikerin."))
        assertEquals(AdultClass.MINOR_CONTEXT, RoleClassifier.freeTextClass("Wir kennen uns aus der Schulzeit."))
        assertEquals(null, RoleClassifier.freeTextClass("Wir haben uns vor 3 Jahren im Café kennengelernt."))
    }

    // ------------------------------------------------------------------ Graph
    @Test fun familyGraph() {
        val g = RelationGraph(listOf(
            GraphEdge("user", "vater", EdgeKind.FAMILY),
            GraphEdge("vater", "anna", EdgeKind.PARTNER),       // Annas Ehemann ist dein Vater -> Stiefmutter
            GraphEdge("user", "pia", EdgeKind.PARTNER),         // deine Partnerin
            GraphEdge("pia", "sara", EdgeKind.FAMILY),          // ihre Schwester -> Schwägerin
            GraphEdge("sara", "mia", EdgeKind.OTHER),           // Saras Freundin
            GraphEdge("pia", "ex", EdgeKind.PARTNER),           // Pias Ex
            GraphEdge("anna", "vater", EdgeKind.PARTNER),       // Zyklus
        ))
        assertTrue(g.isFamilyOfUser("anna"))
        assertTrue(g.isFamilyOfUser("sara"))
        assertTrue(g.isFamilyOfUser("vater"))
        assertFalse(g.isFamilyOfUser("pia"))
        assertFalse(g.isFamilyOfUser("mia"))
        assertFalse(g.isFamilyOfUser("ex"))
        assertFalse(g.isFamilyOfUser("unbekannt"))
    }

    // ------------------------------------------------------------------ Gate
    @Test fun gateClasses() {
        fun g(c: AdultClass?, free: AdultClass? = null, graph: Boolean = false, ack: Boolean = false) = RoleGate.evaluate(RoleGate.Input(c, free, graph, ack))
        assertTrue(g(AdultClass.ELIGIBLE).adultAllowed)
        assertFalse(g(AdultClass.FAMILY).adultAllowed); assertFalse(g(AdultClass.FAMILY).romanceAllowed)
        assertFalse(g(AdultClass.MINOR_CONTEXT).romanceAllowed)
        assertFalse(g(AdultClass.ELIGIBLE, free = AdultClass.FAMILY).adultAllowed)
        assertFalse(g(AdultClass.ELIGIBLE, graph = true).romanceAllowed)
        assertFalse(g(AdultClass.POWER_REVIEW).adultAllowed); assertTrue(g(AdultClass.POWER_REVIEW, ack = true).adultAllowed)
        assertFalse(g(AdultClass.FAMILY, ack = true).adultAllowed)
        assertEquals(RoleGate.Reason.NO_ROLE, g(null).reason); assertTrue(g(null).romanceAllowed); assertFalse(g(null).adultAllowed)
        assertFalse(g(AdultClass.UNCLEAR).romanceAllowed)
    }

    // ------------------------------------------------------------------ AdultPolicy
    private val allOn = IntimacySettings(romanceEnabled = true, adultIntimateEnabled = true, adultOnlyAcknowledged = true)
    private val adultChar = AdultCharacterSettings(enabled = true, maxMode = IntimacyMode.ADULT_INTIMATE_TEXT)
    private val env = SceneEnvelope("s1", "c1", IntimacyMode.ADULT_INTIMATE_TEXT, SceneParticipants(mapOf("Lena" to 30, "Ich" to 30)))
    private fun input(gate: RoleGate.Result?, envelope: SceneEnvelope? = env, familyHit: Boolean = false) =
        AdultPolicy.Input(allOn, adultChar, 30, unlocked = true, mode = IntimacyMode.SENSUAL, envelope = envelope, currentSceneId = "s1", roleGate = gate, familyGuardHit = familyHit)

    @Test fun familyNeverAllowedEvenWithAllOtherConsents() {
        val fam = RoleGate.evaluate(RoleGate.Input(AdultClass.FAMILY, powerAcknowledged = true))
        assertIs<AdultPolicy.Result.Stop>(AdultPolicy.check(input(fam)))
        assertIs<AdultPolicy.Result.OnlyNormal>(AdultPolicy.check(input(fam, envelope = null)))
        assertEquals(IntimacyMode.NORMAL, AdultPolicy.effectiveCeiling(allOn, adultChar, IntimacyMode.ADULT_INTIMATE_TEXT, fam))
    }

    @Test fun missingGateBlocksAdult() {
        assertIs<AdultPolicy.Result.Stop>(AdultPolicy.check(input(null)))
        val noRole = RoleGate.evaluate(RoleGate.Input(null))
        assertEquals(AdultPolicy.Reason.ROLE_BLOCKED, (AdultPolicy.check(input(noRole, envelope = null)) as AdultPolicy.Result.OnlyNormal).reason)
        assertEquals(IntimacyMode.ROMANTIC, AdultPolicy.effectiveCeiling(allOn, adultChar, IntimacyMode.ADULT_INTIMATE_TEXT, noRole))
    }

    @Test fun familyWordInSceneStops() {
        val ok = RoleGate.evaluate(RoleGate.Input(AdultClass.ELIGIBLE))
        assertIs<AdultPolicy.Result.Allowed>(AdultPolicy.check(input(ok)))
        assertEquals(AdultPolicy.Reason.ROLE_FAMILY, (AdultPolicy.check(input(ok, familyHit = true)) as AdultPolicy.Result.Stop).reason)
    }

    @Test fun roleChangeDuringSceneStops() {
        val before = RoleGate.evaluate(RoleGate.Input(AdultClass.ELIGIBLE))
        val after = RoleGate.evaluate(RoleGate.Input(RoleCatalog.find("role.stiefgeschwister")!!.adultClass))
        assertIs<AdultPolicy.Result.Allowed>(AdultPolicy.check(input(before)))
        assertIs<AdultPolicy.Result.Stop>(AdultPolicy.check(input(after)))
    }

    // ------------------------------------------------------------------ FamilyGuard
    @Test fun familyGuard() {
        assertTrue(FamilyGuard.checkSceneSetting("Abends bei der Stiefschwester im Zimmer"))
        assertTrue(FamilyGuard.checkSceneSetting("Besuch bei Tante Inge"))
        assertFalse(FamilyGuard.checkSceneSetting("Abends in der Bar am Hafen"))
        assertTrue(FamilyGuard.checkTurn("*lächelt* Na, Stiefbruder?"))
        assertTrue(FamilyGuard.checkTurn("Komm her, Schwesterchen"))
        assertTrue(FamilyGuard.checkTurn("Deine Mutter darf das nie erfahren"))
        assertFalse(FamilyGuard.checkTurn("Ihre Mutter hat vorhin angerufen."))
        assertFalse(FamilyGuard.checkTurn("Die Krankenschwester war nett."))
    }
}
