package de.vera.relationship.roles

import de.vera.relationship.consent.AgeGuard

/** Textnormalisierung wie im Altersschutz: klein, Umlaute gefaltet, Satzzeichen und Bindestriche als Leerzeichen. */
object RoleText {
    fun normalize(text: String): String = text.lowercase()
        .replace("ß", "ss").replace("ä", "ae").replace("ö", "oe").replace("ü", "ue")
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

    fun tokens(text: String): List<String> = normalize(text).split(' ').filter { it.isNotEmpty() }
}

/**
 * Einstufung von Rollen und Freitext (Bericht §B2). Reine Wortprüfung, bewusst vorsichtig: im Zweifel strenger.
 * Wird bei jeder Prüfung neu ausgeführt; ein gespeichertes Ergebnis kann nie lockerer sein als dieses.
 */
object RoleClassifier {

    // ------------------------------------------------------------------ Familie

    /** Ganze Wörter, die eine Familienrolle bezeichnen (normalisiert). */
    private val FAMILY_WORDS = setOf(
        "mutter", "vater", "mama", "papa", "mami", "papi", "mutti", "vati", "mom", "mum", "mommy", "mummy", "dad", "daddy", "mother", "father",
        "schwester", "bruder", "schwesterchen", "bruederchen", "bruderherz", "schwesterherz", "brueder", "schwestern", "geschwister", "sister", "brother", "sibling", "sis",
        "tochter", "sohn", "toechter", "soehne", "daughter", "son",
        "oma", "opa", "omi", "grossmutter", "grossvater", "grosseltern", "grandma", "grandpa", "grandmother", "grandfather",
        "enkel", "enkelin", "enkelkind",
        "tante", "onkel", "aunt", "uncle", "cousine", "kusine", "cousin", "cousins", "nichte", "neffe", "niece", "nephew",
        "eltern", "elternteil", "familie", "familienmitglied", "verwandte", "verwandter", "verwandtschaft", "verwandt",
        "schwager", "schwaegerin", "pate", "patin", "patentante", "patenonkel", "patenkind", "zwilling", "zwillingsschwester", "zwillingsbruder",
    )

    /** Wortanfänge, die immer Familie bedeuten (auch in Zusammensetzungen am Anfang). */
    private val FAMILY_PREFIXES = listOf(
        "stief", "schwieger", "adoptiv", "halbschwester", "halbbruder", "halbgeschwister", "ziehmutter", "ziehvater", "ziehtochter", "ziehsohn",
        "pflegemutter", "pflegevater", "pflegeeltern", "pflegekind", "pflegetochter", "pflegesohn", "pflegeschwester", "pflegebruder", "pflegefamilie",
        "step", "urgross", "grosstante", "grossonkel", "grossnichte", "grossneffe", "familien",
    )

    /** Wortenden in Zusammensetzungen („Lieblingsschwester“, „Patchworkmutter“). */
    private val FAMILY_SUFFIXES = listOf(
        "schwester", "schwesterchen", "bruder", "bruederchen", "mutter", "vater", "tochter", "sohn", "eltern", "tante", "onkel",
        "cousine", "cousin", "nichte", "neffe", "geschwister", "mama", "papa", "mami", "papi",
    )

    /** Berufe und Wörter, die nur so aussehen wie Familie. */
    private val NOT_FAMILY = setOf(
        "krankenschwester", "krankenschwestern", "ordensschwester", "ordensbruder", "klosterschwester", "klosterbruder", "konstante", "konstanten",
        "muttersprache", "vaterland", "stepptanz", "steppen", "steppe",
    )

    fun isFamilyToken(t: String): Boolean {
        if (t in NOT_FAMILY) return false
        if (t in FAMILY_WORDS) return true
        if (FAMILY_PREFIXES.any { t.startsWith(it) && !(it == "step" && t.startsWith("stepp")) }) return true
        return FAMILY_SUFFIXES.any { t.length > it.length && t.endsWith(it) }
    }

    // ------------------------------------------------------------------ Schule und Kindheit

    private val MINOR_WORDS = setOf("lehrer", "lehrerin", "lehrkraft", "lehrkraefte", "klasse", "schule", "schulzeit", "kindheit", "referendar", "referendarin")
    private val MINOR_PREFIXES = listOf(
        "mitschueler", "klassenkamerad", "klassenlehrer", "schulfreund", "schulkamerad", "schulkollege", "kindheitsfreund", "grundschul",
        "gymnasiast", "nachhilfe", "schuel", "kindheit", "klassenkameradin",
    )

    // ------------------------------------------------------------------ Machtgefälle

    private val POWER_PREFIXES = listOf(
        "chef", "boss", "vorgesetzt", "teamleit", "abteilungsleit", "geschaeftsfuehr", "ausbilder", "auszubildend", "azubi", "praktikant",
        "vermieter", "hausverwalt", "arzt", "aerzt", "therapeut", "psycholog", "psychiater", "berater", "anwalt", "anwaelt", "polizist",
        "kommissar", "dozent", "professor", "tutor", "mentor", "trainer", "coach", "koenig", "anfuehrer", "auftraggeber", "arbeitgeber",
        "betreuer", "pfleger", "pflegekraft", "krankenschwester", "richter", "offizier", "kommandant", "assistent", "mitarbeiter",
    )

    // ------------------------------------------------------------------ Öffentliche Prüfungen

    /** Strengste Klasse aus Familien-, Schul- und Altershinweisen in [text]; null = nichts gefunden. */
    fun riskClass(text: String): AdultClass? {
        val tokens = RoleText.tokens(text)
        if (tokens.any(::isFamilyToken)) return AdultClass.FAMILY
        if (tokens.any { it in MINOR_WORDS || MINOR_PREFIXES.any { p -> it.startsWith(p) } }) return AdultClass.MINOR_CONTEXT
        // Andere Lehrer-Zusammensetzungen („Nachhilfelehrer“ oben, „Yogalehrerin“ hier) sind nicht eindeutig.
        if (tokens.any { it.endsWith("lehrer") || it.endsWith("lehrerin") }) return AdultClass.UNCLEAR
        if (AgeGuard.checkText(text) is AgeGuard.Result.Hit) return AdultClass.MINOR_CONTEXT
        return null
    }

    private fun powerHint(text: String): Boolean = RoleText.tokens(text).any { t -> POWER_PREFIXES.any { t.startsWith(it) } }

    /** Katalogrollen, deren Bezeichnung als ganze Wortfolge in [text] vorkommt. */
    fun catalogMatches(text: String): List<RoleDef> {
        val n = " ${RoleText.normalize(text)} "
        return RoleCatalog.ALL.filter { r -> r.terms.any { t -> RoleText.normalize(t).let { it.isNotEmpty() && n.contains(" $it ") } } }
    }

    /** Eine feste Katalogrolle: die Klasse aus dem Katalog. */
    fun classify(role: RoleDef): AdultClass = role.adultClass

    /** Eingaben einer eigenen Rolle (Auftrag §4). */
    data class CustomRoleInput(
        val name: String,
        val category: RoleCategory,
        val description: String = "",
        val aliases: String = "",
        val history: String = "",
        val expectations: String = "",
        /** Vom Nutzer gesetzter Haken „Familienrolle“. Kann nur strenger machen. */
        val markedFamily: Boolean = false,
        /** Vom Nutzer gesetzter Haken „berufliche Rolle“. Kann nur strenger machen. */
        val markedProfessional: Boolean = false,
    )

    /**
     * Klasse einer eigenen Rolle. Strengste aus: Nutzerhaken, Kategorie, Wortprüfung, Katalogtreffern.
     * Ohne eindeutigen Katalogtreffer bleibt sie [AdultClass.UNCLEAR].
     */
    fun classify(c: CustomRoleInput): AdultClass {
        val text = listOf(c.name, c.aliases, c.description, c.history, c.expectations).joinToString(" ")
        val fromUser = when {
            c.markedFamily || c.category == RoleCategory.FAMILIE -> AdultClass.FAMILY
            c.markedProfessional -> AdultClass.POWER_REVIEW
            else -> null
        }
        val risk = riskClass(text)
        val matches = catalogMatches(text)
        val fromCatalog = if (matches.isEmpty()) AdultClass.UNCLEAR else matches.maxBy { it.adultClass.strictness }.adultClass
        val power = if (powerHint(text)) AdultClass.POWER_REVIEW else null
        return AdultClass.strictest(fromUser, risk, fromCatalog, power)!!
    }

    /** Ist die Familienkennzeichnung zwingend (der Nutzer darf sie nicht abwählen)? */
    fun familyLocked(c: CustomRoleInput): Boolean = classify(c.copy(markedFamily = false)) == AdultClass.FAMILY

    // ------------------------------------------------------------------ Freitext der Figur

    private val POSSESSIVES = setOf(
        "mein", "meine", "meinen", "meinem", "meiner", "meines", "dein", "deine", "deinen", "deinem", "deiner", "deines",
        "unser", "unsere", "unseren", "unserem", "unserer", "unseres", "euer", "eure", "euren", "eurem", "eurer", "eures",
        "my", "your", "our",
    )
    private val RELATIONAL_PHRASES = listOf(
        "sind geschwister", "seid geschwister", "sind verwandt", "seid verwandt", "bin verwandt", "ist verwandt", "sind cousins", "seid cousins",
        "sind cousinen", "seid cousinen", "gleiche eltern", "selben eltern", "dieselben eltern", "gleiche mutter", "gleichen vater",
        "zusammen aufgewachsen", "in einer familie", "zur familie", "aus der familie", "patchwork",
    )
    /** Diese Wortanfänge bedeuten auch ohne „mein/dein“ eine Familienbeziehung zum Gegenüber. */
    private val ALWAYS_RELATIONAL_PREFIXES = listOf("stief", "schwieger", "adoptiv", "halbschwester", "halbbruder", "step", "pflegemutter", "pflegevater", "pflegeeltern", "pflegeschwester", "pflegebruder", "ziehmutter", "ziehvater")

    /**
     * Familienbeziehung zum Gegenüber in Freitext (Beschreibung, Vorgeschichte, Szenentext im Gespräch).
     * Nur mit Bezug („meine Schwester“, „ihr seid Geschwister“, „Stief…“), damit „ihr Bruder lebt in Köln“ nicht sperrt.
     */
    fun relationalFamily(text: String): Boolean {
        val tokens = RoleText.tokens(text)
        if (tokens.any { t -> t !in NOT_FAMILY && ALWAYS_RELATIONAL_PREFIXES.any { t.startsWith(it) && !(it == "step" && t.startsWith("stepp")) } }) return true
        for (i in tokens.indices) {
            if (tokens[i] !in POSSESSIVES) continue
            // „meine (große / ältere) Schwester“: bis zu zwei Wörter dazwischen.
            if ((i + 1..minOf(i + 3, tokens.lastIndex)).any { isFamilyToken(tokens[it]) }) return true
        }
        val n = " ${tokens.joinToString(" ")} "
        return RELATIONAL_PHRASES.any { n.contains(" $it ") }
    }

    /**
     * Klasse aus dem Freitext einer Figur (Beschreibung, Beruf, Vorgeschichte). null = nichts Auffälliges.
     * Familie nur mit Bezug zum Gegenüber; Schul- und Altershinweise wie im Altersschutz.
     */
    fun freeTextClass(vararg texts: String?): AdultClass? {
        val text = texts.filterNotNull().joinToString(" ")
        if (text.isBlank()) return null
        if (relationalFamily(text)) return AdultClass.FAMILY
        if (AgeGuard.checkText(text) is AgeGuard.Result.Hit) return AdultClass.MINOR_CONTEXT
        val tokens = RoleText.tokens(text)
        if (tokens.any { t -> MINOR_PREFIXES.any { t.startsWith(it) } || t == "schulzeit" || t == "kindheit" }) return AdultClass.MINOR_CONTEXT
        return null
    }
}
