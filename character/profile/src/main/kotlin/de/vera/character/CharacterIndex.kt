package de.vera.character

/**
 * Navigation 2.0 (docs/NAVIGATION_2_PHASE_A_B.md §3, §6, §8): lesbare Kartendaten, Profil-Abschnitte sowie Suche,
 * Filter und Sortierung der Charakterübersicht. Reine Logik ohne Android, nur lesend; ändert nie Einstellungen.
 *
 * Nicht durchsucht und nie angezeigt: Prompt-Freitext, Regeln, Grenzen, Romantik, 18+-Bereich.
 */
object CharacterIndex {

    /** Sichtbare Kurzbeschreibung (Zentrale, nicht im Prompt). */
    const val KEY_SHORT = "identitaet.kurz"
    private const val KEY_INTERESTS = "interessen"

    /** Eingabe je Figur; alles, was die App schon hat. */
    data class Entry(
        val id: String,
        val name: String,
        val age: Int?,
        val job: String = "",
        val origin: String = "",
        val hobbies: String = "",
        val settings: CharacterSettings = CharacterSettings(),
        val isDefault: Boolean = false,
        val favorite: Boolean = false,
        val createdAt: Long = 0,
        /** Zeit der letzten Nachricht, null = noch kein Gespräch. */
        val lastUsedAt: Long? = null,
    )

    data class Card(
        val entry: Entry,
        /** Eine Zeile unter dem Namen. Leer, wenn nichts Sichtbares eingetragen ist. */
        val subtitle: String,
        /** Vorlagenname und Interessen, höchstens [MAX_TAGS]. */
        val tags: List<String>,
        val interests: List<String>,
        val fromPreset: Boolean,
        internal val searchText: String,
    ) {
        val id: String get() = entry.id
    }

    enum class Sort(val label: String) { RECENT("Zuletzt benutzt"), ADDED("Neu hinzugefügt"), ALPHA("A–Z"), FAVORITES("Favoriten zuerst") }

    sealed interface Filter {
        val label: String
        data object All : Filter { override val label = "Alle" }
        data object Favorites : Filter { override val label = "Favoriten" }
        data object Recent : Filter { override val label = "Zuletzt benutzt" }
        data object Own : Filter { override val label = "Eigene" }
        data object FromPreset : Filter { override val label = "Aus Vorlage" }
        data class Interest(override val label: String) : Filter
    }

    const val MAX_TAGS = 4
    const val RECENT_WINDOW_MS = 7L * 24 * 60 * 60 * 1000

    fun card(e: Entry): Card {
        val preset = Presets.find(e.settings.presetId)
        val interests = interestLabels(e.settings)
        val subtitle = e.settings.single(KEY_SHORT)?.trim()?.takeIf { it.isNotEmpty() }
            ?: listOf(e.job.trim(), e.origin.trim().let { if (it.isEmpty()) it else "aus $it" }).filter { it.isNotEmpty() }.joinToString(" · ").takeIf { it.isNotEmpty() }
            ?: preset?.name
            ?: if (e.isDefault) "Standard" else ""
        val tags = (listOfNotNull(preset?.name) + interests).distinct().take(MAX_TAGS)
        val search = listOf(e.name, subtitle, e.job, e.origin, e.hobbies, preset?.name.orEmpty(), interests.joinToString(" "))
            .joinToString(" ").let(::norm)
        return Card(e, subtitle.take(120), tags, interests, preset != null, search)
    }

    /** Filter, die es tatsächlich gibt (Auftrag §4.3: nur anzeigen, wenn Daten vorhanden). */
    fun availableFilters(cards: List<Card>, now: Long): List<Filter> = buildList {
        add(Filter.All)
        if (cards.any { it.entry.favorite }) add(Filter.Favorites)
        if (cards.any { isRecent(it, now) }) add(Filter.Recent)
        if (cards.any { it.fromPreset } && cards.any { !it.fromPreset }) { add(Filter.Own); add(Filter.FromPreset) }
        cards.flatMap { it.interests }.groupingBy { it }.eachCount().entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .forEach { add(Filter.Interest(it.key)) }
    }

    fun apply(cards: List<Card>, query: String, filter: Filter, sort: Sort, now: Long): List<Card> {
        val words = norm(query).split(' ').filter { it.isNotEmpty() }
        return cards.asSequence()
            .filter { c -> words.all { w -> c.searchText.contains(w) } }
            .filter { c ->
                when (filter) {
                    Filter.All -> true
                    Filter.Favorites -> c.entry.favorite
                    Filter.Recent -> isRecent(c, now)
                    Filter.Own -> !c.fromPreset
                    Filter.FromPreset -> c.fromPreset
                    is Filter.Interest -> filter.label in c.interests
                }
            }
            .sortedWith(comparator(sort))
            .toList()
    }

    private fun comparator(sort: Sort): Comparator<Card> {
        val byName = compareBy<Card, String>(String.CASE_INSENSITIVE_ORDER) { it.entry.name }.thenBy { it.id }
        val recent = compareByDescending<Card> { it.entry.lastUsedAt ?: Long.MIN_VALUE }.thenByDescending { it.entry.createdAt }
        return when (sort) {
            Sort.RECENT -> recent.then(byName)
            Sort.ADDED -> compareByDescending<Card> { it.entry.createdAt }.then(byName)
            Sort.ALPHA -> byName
            Sort.FAVORITES -> compareByDescending<Card> { it.entry.favorite }.then(recent).then(byName)
        }
    }

    private fun isRecent(c: Card, now: Long) = c.entry.lastUsedAt?.let { now - it <= RECENT_WINDOW_MS } ?: false

    fun interestLabels(s: CharacterSettings): List<String> {
        val def = Catalog.find(KEY_INTERESTS) ?: return emptyList()
        return s.multi(KEY_INTERESTS).mapNotNull { def.option(it)?.label }
    }

    /**
     * Lesbare Stichworte einer Kategorie für die Profilseite: Auswahl-Labels, bei Gegensatzpaaren die gewählte Seite,
     * bei Text den Text. Neutrale Stufen fehlen.
     */
    fun labels(s: CharacterSettings, category: Category): List<String> =
        Catalog.of(category).flatMap { d ->
            if (d.key == KEY_SHORT) return@flatMap emptyList()
            val v = s.value(d.key) ?: return@flatMap emptyList()
            when (val k = d.kind) {
                is Kind.Choice, is Kind.Multi -> v.values.mapNotNull { d.option(it)?.label }
                is Kind.Scale -> when (v.values.firstOrNull()?.toIntOrNull()) {
                    -2, -1 -> listOf(k.left); 1, 2 -> listOf(k.right)
                    else -> emptyList()
                }
                is Kind.Text -> v.values.take(1)
            }
        }.distinct()

    /** Kleinschreibung, ß→ss, Umlaute ohne Punkte, damit „Koln“ auch „Köln“ findet. */
    fun norm(text: String): String = text.lowercase()
        .replace("ß", "ss").replace("ä", "a").replace("ö", "o").replace("ü", "u")
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
}
