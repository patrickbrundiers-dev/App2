package de.vera.relationship.consent

/**
 * Nachklang nach „Beenden“ (Erwachsenenbereich 3.0 §6.4). Nur im Speicher, nur nach ruhigem Beenden, nie nach Stopp,
 * Themenwechsel oder Sperre. Läuft auf normaler Stufe und steigert nie.
 */
object Aftercare {
    /** So viele Antworten der Figur bekommen den Hinweis. */
    const val TURNS = 3

    /**
     * Hinweise für die nächsten Antworten. Nutzt nur Einträge der Kategorie „Nachklang“ mit „Mag ich“ und lässt
     * „Nicht gewünscht“/„Harte Grenze“ weg. Leer, wenn der Nachklang aus ist oder „Keine besondere Nachphase“ gewählt wurde.
     */
    fun lines(settings: AdultCharacterSettings?, items: List<AdultItem>): List<String> {
        if (settings == null || !settings.enabled || !settings.aftercareEnabled) return emptyList()
        val after = items.filter { AdultCatalog.keyOfItem(it.itemId)?.let(AdultCatalog::entry)?.category == AdultCatalog.Category.AFTERCARE }
        if (after.any { it.kind == AdultItemKind.LIKE && AdultCatalog.keyOfItem(it.itemId) == "nachklang.keiner" }) return emptyList()
        val likes = after.filter { it.kind == AdultItemKind.LIKE }.sortedByDescending { it.confidence }.map { it.label }
        val avoid = after.filter { it.kind == AdultItemKind.UNWANTED || it.kind == AdultItemKind.HARD_LIMIT }.map { it.label }
        return buildList {
            add("Die intime Szene ist vorbei. Bleib warm und ruhig, frag kurz, wie es deinem Gegenüber geht. Nichts Explizites, keine neue Steigerung.")
            if (likes.isNotEmpty()) add("Was nach einer Szene guttut: " + likes.take(3).joinToString(", ") + ".")
            if (avoid.isNotEmpty()) add("Danach nicht: " + avoid.take(3).joinToString(", ") + ".")
            add("Wenn dein Gegenüber das Thema wechselt, geh einfach mit.")
        }
    }
}
