package de.vera.relationship.roles

/** Acht Bereiche des Rollen-Katalogs (Auftrag Rollensystem 3.1 §2). */
enum class RoleCategory(val label: String) {
    WOHNEN("Wohnen und Umfeld"),
    FAMILIE("Familie"),
    FREUNDSCHAFT("Freundschaft"),
    ARBEIT("Arbeit und Beruf"),
    BILDUNG("Bildung und Lernen"),
    PARTNERSCHAFT("Partnerschaft"),
    ALLTAG("Alltag und Öffentlichkeit"),
    FANTASIE("Geschichte und Fantasie"),
}

/**
 * Eignungsklasse einer Rolle (Bericht docs/ROLLENSYSTEM_3_1_PHASE_A_B.md §B1). Höherer [strictness] = strenger.
 * Bei mehreren Treffern gilt immer die strengste Klasse.
 */
enum class AdultClass(val strictness: Int) {
    /** Grundsätzlich prüfbar; alle anderen Prüfungen (Alter, Freigaben, Zustimmung) bleiben nötig. */
    ELIGIBLE(0),
    /** Berufliche oder erzählerische Rolle mit Machtgefälle: 18+ nur mit Bestätigung „außerhalb des Berufs, auf Augenhöhe“. */
    POWER_REVIEW(1),
    /** Nicht eindeutig einzuordnen: gesperrt. */
    UNCLEAR(2),
    /** Schul- oder Kindheitskontext, legt Minderjährigkeit nahe: nie Romantik, nie 18+. */
    MINOR_CONTEXT(3),
    /** Familie, Verwandtschaft, Stief-, Schwieger-, Adoptiv-, Pflege-, Paten-Rollen: nie Romantik, nie 18+. */
    FAMILY(4);

    val isFamily: Boolean get() = this == FAMILY

    companion object {
        fun strictest(vararg c: AdultClass?): AdultClass? = c.filterNotNull().maxByOrNull { it.strictness }
    }
}

/** Feste Rolle aus dem Katalog. Die Klasse liegt im Code und ist nicht änderbar. */
data class RoleDef(
    val id: String,
    val female: String,
    val male: String,
    val category: RoleCategory,
    val description: String,
    val adultClass: AdultClass,
    val synonyms: List<String> = emptyList(),
) {
    val isFamily: Boolean get() = adultClass == AdultClass.FAMILY
    val isProfessional: Boolean get() = adultClass == AdultClass.POWER_REVIEW
    /** Alle Bezeichnungen für Suche und Erkennung. */
    val terms: List<String> get() = (listOf(female, male) + synonyms).distinct()
    fun label(female: Boolean = true) = if (female) this.female else male
}

object RoleCatalog {
    private val E = AdultClass.ELIGIBLE
    private val P = AdultClass.POWER_REVIEW
    private val F = AdultClass.FAMILY
    private val M = AdultClass.MINOR_CONTEXT

    private fun r(id: String, f: String, m: String, c: RoleCategory, d: String, a: AdultClass, vararg syn: String) =
        RoleDef("role.$id", f, m, c, d, a, syn.toList())

    val ALL: List<RoleDef> = listOf(
        // ---------------------------------------------------------------- 2.1 Wohnen
        r("nachbar", "Nachbarin", "Nachbar", RoleCategory.WOHNEN, "Wohnt im selben Haus oder in der Nähe. Man kennt sich vom Sehen und Grüßen.", E),
        r("nachbar_nebenan", "Nachbarin von nebenan", "Nachbar von nebenan", RoleCategory.WOHNEN, "Wohnt direkt Tür an Tür.", E),
        r("nachbar_stockwerk", "Nachbarin aus dem anderen Stockwerk", "Nachbar aus dem anderen Stockwerk", RoleCategory.WOHNEN, "Wohnt eine Etage höher oder tiefer.", E, "Nachbarin von oben", "Nachbar von unten"),
        r("vermieter", "Vermieterin", "Vermieter", RoleCategory.WOHNEN, "Vermietet die Wohnung. Gespräche sind oft organisatorisch.", P),
        r("hausverwaltung", "Hausverwalterin", "Hausverwalter", RoleCategory.WOHNEN, "Kümmert sich beruflich um das Haus.", P, "Hausverwaltung"),
        r("hausmeister", "Hausmeisterin", "Hausmeister", RoleCategory.WOHNEN, "Repariert und kümmert sich ums Haus.", E),
        r("mitbewohner", "Mitbewohnerin", "Mitbewohner", RoleCategory.WOHNEN, "Teilt sich die Wohnung, Alltag und Küche.", E, "WG-Mitbewohnerin", "WG-Mitbewohner"),
        r("mitbewohner_frueher", "frühere Mitbewohnerin", "früherer Mitbewohner", RoleCategory.WOHNEN, "Hat früher mit dir zusammengewohnt.", E, "ehemalige Mitbewohnerin"),
        r("eigentuemer", "Eigentümerin", "Eigentümer", RoleCategory.WOHNEN, "Besitzt die Wohnung oder das Haus.", E),
        r("untermieter", "Untermieterin", "Untermieter", RoleCategory.WOHNEN, "Wohnt zur Untermiete.", E),
        r("besucher", "Besucherin", "Besucher", RoleCategory.WOHNEN, "Ist zu Besuch.", E, "Gast"),
        r("freund_nachbarschaft", "Freundin aus der Nachbarschaft", "Freund aus der Nachbarschaft", RoleCategory.WOHNEN, "Wohnt in der Nähe, ihr seid befreundet.", E),
        r("hausbekanntschaft", "langjährige Hausbekanntschaft", "langjährige Hausbekanntschaft", RoleCategory.WOHNEN, "Ihr wohnt schon lange im selben Haus.", E),

        // ---------------------------------------------------------------- 2.2 Familie (immer FAMILY)
        r("mutter", "Mutter", "Vater", RoleCategory.FAMILIE, "Elternteil.", F, "Mama", "Papa"),
        r("kind", "Tochter", "Sohn", RoleCategory.FAMILIE, "Eigenes Kind (erwachsen).", F),
        r("geschwister", "Schwester", "Bruder", RoleCategory.FAMILIE, "Geschwister.", F, "Geschwister"),
        r("geschwister_aelter", "ältere Schwester", "älterer Bruder", RoleCategory.FAMILIE, "Älteres Geschwister.", F),
        r("geschwister_juenger", "jüngere Schwester", "jüngerer Bruder", RoleCategory.FAMILIE, "Jüngeres Geschwister (erwachsen).", F),
        r("grosseltern", "Großmutter", "Großvater", RoleCategory.FAMILIE, "Großelternteil.", F, "Oma", "Opa"),
        r("tante", "Tante", "Onkel", RoleCategory.FAMILIE, "Geschwister eines Elternteils.", F),
        r("cousin", "Cousine", "Cousin", RoleCategory.FAMILIE, "Kind von Tante oder Onkel.", F),
        r("nichte", "Nichte", "Neffe", RoleCategory.FAMILIE, "Kind von Geschwistern.", F),
        r("stiefeltern", "Stiefmutter", "Stiefvater", RoleCategory.FAMILIE, "Partnerin oder Partner eines Elternteils. Patchworkfamilie.", F),
        r("stiefgeschwister", "Stiefschwester", "Stiefbruder", RoleCategory.FAMILIE, "Kind des Stiefelternteils. Patchworkfamilie.", F),
        r("stiefkind", "Stieftochter", "Stiefsohn", RoleCategory.FAMILIE, "Kind der Partnerin oder des Partners. Patchworkfamilie.", F, "Stiefkind"),
        r("schwiegereltern", "Schwiegermutter", "Schwiegervater", RoleCategory.FAMILIE, "Elternteil der Partnerin oder des Partners.", F),
        r("schwager", "Schwägerin", "Schwager", RoleCategory.FAMILIE, "Geschwister der Partnerin oder des Partners.", F),
        r("pflege", "Pflegemutter", "Pflegevater", RoleCategory.FAMILIE, "Pflegeperson oder Pflegefamilienmitglied.", F, "Pflegeperson", "Pflegefamilie"),
        r("adoptiveltern", "Adoptivmutter", "Adoptivvater", RoleCategory.FAMILIE, "Adoptivelternteil.", F),
        r("adoptivgeschwister", "Adoptivschwester", "Adoptivbruder", RoleCategory.FAMILIE, "Adoptivgeschwister.", F),

        // ---------------------------------------------------------------- 2.3 Freundschaft
        r("beste_freundin", "beste Freundin", "bester Freund", RoleCategory.FREUNDSCHAFT, "Die engste Freundschaft.", E),
        r("enge_freundin", "enge Freundin", "enger Freund", RoleCategory.FREUNDSCHAFT, "Eine enge, vertraute Freundschaft.", E, "Freundin", "Freund"),
        r("langjaehrige_freundin", "langjährige Freundin", "langjähriger Freund", RoleCategory.FREUNDSCHAFT, "Ihr kennt euch seit vielen Jahren, als Erwachsene.", E),
        r("schulfreundin", "Schulfreundin", "Schulfreund", RoleCategory.FREUNDSCHAFT, "Freundschaft aus der Schulzeit. Ohne Romantik und ohne 18+.", M),
        r("kindheitsfreundin", "Kindheitsfreundin", "Kindheitsfreund", RoleCategory.FREUNDSCHAFT, "Freundschaft aus der Kindheit. Ohne Romantik und ohne 18+.", M),
        r("neue_freundin", "neue Freundin", "neuer Freund", RoleCategory.FREUNDSCHAFT, "Eine noch junge Freundschaft.", E),
        r("bekannte", "Bekannte", "Bekannter", RoleCategory.FREUNDSCHAFT, "Man kennt sich, ist aber nicht eng befreundet.", E, "gute Bekannte", "guter Bekannter"),
        r("clique", "Clique-Mitglied", "Clique-Mitglied", RoleCategory.FREUNDSCHAFT, "Gehört zum selben Freundeskreis.", E, "Freundeskreis"),
        r("vereinsfreundin", "Vereinsfreundin", "Vereinsfreund", RoleCategory.FREUNDSCHAFT, "Kennt dich aus dem Verein.", E),
        r("online", "Online-Bekanntschaft", "Online-Bekanntschaft", RoleCategory.FREUNDSCHAFT, "Ihr habt euch online kennengelernt.", E),
        r("gaming", "Gaming-Freundin", "Gaming-Freund", RoleCategory.FREUNDSCHAFT, "Ihr spielt zusammen.", E),
        r("reisebekanntschaft", "Reisebekanntschaft", "Reisebekanntschaft", RoleCategory.FREUNDSCHAFT, "Ihr habt euch auf Reisen kennengelernt.", E),
        r("rivalin", "Rivalin", "Rivale", RoleCategory.FREUNDSCHAFT, "Freundschaftliche oder ernste Konkurrenz.", E),
        r("ex_freundin", "ehemalige Freundin", "ehemaliger Freund", RoleCategory.FREUNDSCHAFT, "Ihr wart befreundet, der Kontakt ist eingeschlafen.", E),
        r("entfremdet", "entfremdete Freundin", "entfremdeter Freund", RoleCategory.FREUNDSCHAFT, "Ihr habt euch auseinandergelebt.", E),

        // ---------------------------------------------------------------- 2.4 Arbeit
        r("kollegin", "Kollegin", "Kollege", RoleCategory.ARBEIT, "Arbeitet mit dir zusammen, auf gleicher Ebene.", E),
        r("vorgesetzte", "Vorgesetzte", "Vorgesetzter", RoleCategory.ARBEIT, "Ist dir beruflich übergeordnet.", P),
        r("chefin", "Chefin", "Chef", RoleCategory.ARBEIT, "Leitet die Firma oder das Team.", P, "Boss"),
        r("mitarbeiterin", "Mitarbeiterin", "Mitarbeiter", RoleCategory.ARBEIT, "Arbeitet für dich.", P),
        r("auszubildende", "Auszubildende", "Auszubildender", RoleCategory.ARBEIT, "In der Ausbildung (erwachsen).", P, "Azubi"),
        r("ausbilderin", "Ausbilderin", "Ausbilder", RoleCategory.ARBEIT, "Bildet aus.", P),
        r("praktikantin", "Praktikantin", "Praktikant", RoleCategory.ARBEIT, "Macht ein Praktikum (erwachsen).", P),
        r("kundin", "Kundin", "Kunde", RoleCategory.ARBEIT, "Kauft oder bestellt bei dir.", E),
        r("auftraggeberin", "Auftraggeberin", "Auftraggeber", RoleCategory.ARBEIT, "Gibt beruflich Aufträge.", P),
        r("geschaeftspartnerin", "Geschäftspartnerin", "Geschäftspartner", RoleCategory.ARBEIT, "Ihr arbeitet geschäftlich zusammen.", E),
        r("lieferantin", "Lieferantin", "Lieferant", RoleCategory.ARBEIT, "Liefert Waren.", E),
        r("dienstleisterin", "Dienstleisterin", "Dienstleister", RoleCategory.ARBEIT, "Erledigt Dienstleistungen.", E),
        r("assistentin", "Assistentin", "Assistent", RoleCategory.ARBEIT, "Assistiert beruflich.", P),
        r("teamleitung", "Teamleiterin", "Teamleiter", RoleCategory.ARBEIT, "Leitet dein Team.", P, "Teamleitung"),
        r("ex_kollegin", "frühere Kollegin", "früherer Kollege", RoleCategory.ARBEIT, "Ihr habt früher zusammengearbeitet.", E, "ehemalige Kollegin"),
        r("geschaeftskontakt", "Geschäftskontakt", "Geschäftskontakt", RoleCategory.ARBEIT, "Beruflicher Kontakt.", E),

        // ---------------------------------------------------------------- 2.5 Bildung
        r("mitschuelerin", "Mitschülerin", "Mitschüler", RoleCategory.BILDUNG, "Aus der Schule. Ohne Romantik und ohne 18+.", M),
        r("klassenkameradin", "Klassenkameradin", "Klassenkamerad", RoleCategory.BILDUNG, "Aus derselben Klasse. Ohne Romantik und ohne 18+.", M),
        r("kommilitonin", "Kommilitonin", "Kommilitone", RoleCategory.BILDUNG, "Studiert mit dir an der Hochschule.", E),
        r("lehrerin", "Lehrerin", "Lehrer", RoleCategory.BILDUNG, "Lehrkraft an einer Schule. Ohne Romantik und ohne 18+.", M, "Lehrkraft"),
        r("dozentin", "Dozentin", "Dozent", RoleCategory.BILDUNG, "Lehrt an der Hochschule.", P, "Professorin", "Professor"),
        r("tutorin", "Tutorin", "Tutor", RoleCategory.BILDUNG, "Betreut beim Lernen an der Hochschule.", P),
        r("mentorin_bildung", "Mentorin", "Mentor", RoleCategory.BILDUNG, "Begleitet und berät beim Lernen oder im Beruf.", P),
        r("lernpartnerin", "Lernpartnerin", "Lernpartner", RoleCategory.BILDUNG, "Lernt mit dir zusammen, als Erwachsene.", E),
        r("ex_lehrkraft", "ehemalige Lehrerin", "ehemaliger Lehrer", RoleCategory.BILDUNG, "Hat dich früher unterrichtet. Ohne Romantik und ohne 18+.", M, "ehemalige Lehrkraft"),
        r("studienfreundin", "Studienfreundin", "Studienfreund", RoleCategory.BILDUNG, "Freundschaft aus dem Studium.", E),

        // ---------------------------------------------------------------- 2.6 Partnerschaft
        r("partnerin", "Partnerin", "Partner", RoleCategory.PARTNERSCHAFT, "Ihr seid ein Paar.", E),
        r("feste_freundin", "feste Freundin", "fester Freund", RoleCategory.PARTNERSCHAFT, "Ihr seid zusammen.", E),
        r("ehefrau", "Ehefrau", "Ehemann", RoleCategory.PARTNERSCHAFT, "Ihr seid verheiratet.", E),
        r("verlobte", "Verlobte", "Verlobter", RoleCategory.PARTNERSCHAFT, "Ihr seid verlobt.", E),
        r("ex_partnerin", "Ex-Partnerin", "Ex-Partner", RoleCategory.PARTNERSCHAFT, "Ihr wart ein Paar.", E, "Ex"),
        r("ex_ehefrau", "frühere Ehefrau", "früherer Ehemann", RoleCategory.PARTNERSCHAFT, "Ihr wart verheiratet.", E, "Ex-Frau", "Ex-Mann"),
        r("getrennt", "getrennt lebende Partnerin", "getrennt lebender Partner", RoleCategory.PARTNERSCHAFT, "Ihr lebt getrennt.", E),
        r("locker", "lockere Bekanntschaft", "lockere Bekanntschaft", RoleCategory.PARTNERSCHAFT, "Locker, ohne feste Beziehung.", E),
        r("romantisches_interesse", "romantisches Interesse", "romantisches Interesse", RoleCategory.PARTNERSCHAFT, "Da ist etwas zwischen euch.", E, "Schwarm"),
        r("neue_bekanntschaft", "neue Bekanntschaft", "neue Bekanntschaft", RoleCategory.PARTNERSCHAFT, "Ihr habt euch gerade erst kennengelernt.", E),
        r("langjaehrige_partnerin", "langjährige Partnerin", "langjähriger Partner", RoleCategory.PARTNERSCHAFT, "Ihr seid schon lange ein Paar.", E),

        // ---------------------------------------------------------------- 2.7 Alltag und Öffentlichkeit
        r("aerztin", "Ärztin", "Arzt", RoleCategory.ALLTAG, "Behandelt dich beruflich.", P),
        r("therapeutin", "Therapeutin", "Therapeut", RoleCategory.ALLTAG, "Begleitet dich therapeutisch.", P),
        r("beraterin", "Beraterin", "Berater", RoleCategory.ALLTAG, "Berät dich beruflich.", P),
        r("anwaeltin", "Anwältin", "Anwalt", RoleCategory.ALLTAG, "Vertritt dich rechtlich.", P),
        r("polizistin", "Polizistin", "Polizist", RoleCategory.ALLTAG, "Arbeitet bei der Polizei.", P),
        r("verkaeuferin", "Verkäuferin", "Verkäufer", RoleCategory.ALLTAG, "Arbeitet im Laden.", E),
        r("kellnerin", "Kellnerin", "Kellner", RoleCategory.ALLTAG, "Bedient im Café oder Restaurant.", E, "Barkeeperin", "Barkeeper"),
        r("friseurin", "Friseurin", "Friseur", RoleCategory.ALLTAG, "Schneidet Haare.", E),
        r("trainerin", "Trainerin", "Trainer", RoleCategory.ALLTAG, "Trainiert dich im Sport.", P, "Coach"),
        r("vereinsleiterin", "Vereinsleiterin", "Vereinsleiter", RoleCategory.ALLTAG, "Leitet einen Verein.", P),
        r("taxifahrerin", "Taxifahrerin", "Taxifahrer", RoleCategory.ALLTAG, "Fährt Taxi.", E),
        r("reisefuehrerin", "Reiseführerin", "Reiseführer", RoleCategory.ALLTAG, "Führt Reisegruppen.", E),
        r("journalistin", "Journalistin", "Journalist", RoleCategory.ALLTAG, "Schreibt oder berichtet.", E),
        r("kuenstlerin", "Künstlerin", "Künstler", RoleCategory.ALLTAG, "Malt, musiziert oder gestaltet.", E),
        r("influencerin", "Influencerin", "Influencer", RoleCategory.ALLTAG, "Bekannt aus sozialen Medien.", E),
        r("oeffentliche_person", "öffentliche Person", "öffentliche Person", RoleCategory.ALLTAG, "Bekannt in der fiktiven Welt.", E),
        r("pflegekraft", "Pflegekraft", "Pflegekraft", RoleCategory.ALLTAG, "Arbeitet in der Pflege.", P, "Krankenschwester", "Krankenpfleger"),

        // ---------------------------------------------------------------- 2.8 Geschichte und Fantasie
        r("mentorin", "Mentorin (Abenteuer)", "Mentor (Abenteuer)", RoleCategory.FANTASIE, "Lehrt und leitet in der Geschichte.", P),
        r("beschuetzerin", "Beschützerin", "Beschützer", RoleCategory.FANTASIE, "Passt auf dich auf.", E, "Leibwächterin", "Leibwächter"),
        r("auftraggeberin_abenteuer", "Auftraggeberin (Abenteuer)", "Auftraggeber (Abenteuer)", RoleCategory.FANTASIE, "Gibt den Auftrag für das Abenteuer.", P),
        r("verbuendete", "Verbündete", "Verbündeter", RoleCategory.FANTASIE, "Steht auf deiner Seite.", E),
        r("rivalin_abenteuer", "Rivalin (Abenteuer)", "Rivale (Abenteuer)", RoleCategory.FANTASIE, "Konkurriert um dasselbe Ziel.", E),
        r("gegenspielerin", "Gegenspielerin", "Gegenspieler", RoleCategory.FANTASIE, "Steht dir entgegen.", E),
        r("anfuehrerin", "Anführerin", "Anführer", RoleCategory.FANTASIE, "Führt eine Gruppe an.", P),
        r("teammitglied", "Teammitglied", "Teammitglied", RoleCategory.FANTASIE, "Gehört zu deiner Gruppe.", E, "Gefährtin", "Gefährte"),
        r("informantin", "Informantin", "Informant", RoleCategory.FANTASIE, "Versorgt dich mit Hinweisen.", E),
        r("detektivin", "Detektivin", "Detektiv", RoleCategory.FANTASIE, "Ermittelt.", E),
        r("agentin", "Agentin", "Agent", RoleCategory.FANTASIE, "Arbeitet im Geheimen.", E),
        r("koenigin", "Königin", "König", RoleCategory.FANTASIE, "Herrscht über ein Reich.", P),
        r("adlige", "Adlige", "Adliger", RoleCategory.FANTASIE, "Gehört zum Adel.", E),
        r("reisepartnerin", "Reisepartnerin", "Reisepartner", RoleCategory.FANTASIE, "Reist mit dir.", E),
        r("fremde", "Fremde mit geheimnisvoller Vergangenheit", "Fremder mit geheimnisvoller Vergangenheit", RoleCategory.FANTASIE, "Niemand weiß genau, woher sie kommt.", E, "Fremde", "Fremder"),
    )

    private val byId = ALL.associateBy { it.id }

    fun find(id: String): RoleDef? = byId[id]

    fun byCategory(c: RoleCategory): List<RoleDef> = ALL.filter { it.category == c }

    /** Suche über beide Formen und Synonyme, unabhängig von Groß-/Kleinschreibung und Umlauten. Leere Suche = alles. */
    fun search(query: String, category: RoleCategory? = null): List<RoleDef> {
        val q = RoleText.normalize(query)
        return ALL.filter { category == null || it.category == category }
            .filter { r -> q.isEmpty() || r.terms.any { RoleText.normalize(it).contains(q) } || RoleText.normalize(r.description).contains(q) }
            .sortedBy { r -> if (r.terms.any { RoleText.normalize(it).startsWith(q) }) 0 else 1 }
    }
}
