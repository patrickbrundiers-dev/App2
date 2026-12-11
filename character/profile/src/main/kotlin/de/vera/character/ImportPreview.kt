package de.vera.character

/**
 * Vorschau vor dem Speichern eines Imports (Charakter-System 4.0 §4.2): was übernommen wird, was angepasst wurde und
 * welche Widersprüche der Compiler auflöst. Ein Import hebt nie etwas an: kein 18+, keine Zustimmung, keine Rolle; eine
 * Sperre aus der Datei (nur Freundschaft / kein Erwachsenenbereich) wird übernommen, nie entfernt.
 */
data class ImportPreview(
    val character: PortableCharacter,
    /** Hinweise des Lesens (gekürzt, unbekannt, doppelt …). */
    val notes: List<String>,
    /** Widersprüche zwischen Einstellungen, wie der Compiler sie auflöst. */
    val conflicts: List<String>,
    /** Bestehende Figuren mit gleichem Namen (für „ersetzen“). */
    val sameName: List<String>,
) {
    val summary: List<Pair<String, String>> = buildList {
        val c = character
        add("Name" to c.name)
        add("Alter" to (c.age?.toString() ?: "ohne Angabe"))
        c.settings.single("identitaet.kurz")?.let { add("Kurz" to it) }
        listOf("Aussehen" to c.appearance, "Herkunft" to c.origin, "Beruf" to c.job, "Hobbys" to c.hobbies, "Wie ihr euch kennt" to c.backstory)
            .filter { it.second.isNotBlank() }.forEach { add(it.first to it.second.take(160)) }
        val traits = c.settings.values.values.count { it.enabled && it.values.isNotEmpty() && !it.key.startsWith("einstieg.") }
        add("Einstellungen" to "$traits Eigenschaften, ${c.settings.rules.size} eigene Regeln")
        if (Opening.plan(c.settings, c.name, null) != null) add("Chat-Einstieg" to "vorhanden")
        add(
            "Romantik und 18+" to when {
                c.settings.friendshipOnly -> "fest gesperrt (nur Freundschaft)"
                c.settings.adultLocked -> "18+ fest gesperrt"
                else -> "aus, bis du es in der App selbst einschaltest"
            },
        )
    }

    companion object {
        fun of(result: ImportResult.Ok, existingNames: List<String>): ImportPreview {
            val c = result.character
            val conflicts = ProfileCompiler.compile(c.settings).conflicts.map { it.message }
            return ImportPreview(c, result.notes.distinct(), conflicts, existingNames.filter { it.equals(c.name, ignoreCase = true) })
        }
    }
}
