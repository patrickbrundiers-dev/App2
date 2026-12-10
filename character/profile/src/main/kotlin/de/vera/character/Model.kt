package de.vera.character

/**
 * Einstellungen einer Figur aus dem Charaktereditor 2.0 (Auftrag Charakter-Voreinstellungen, Phase B).
 *
 * Drei Arten von Angaben (Auftrag §2.1): stabile Eigenschaften und situative Verhaltensmuster stehen hier,
 * veränderliche Zustände (Tagesstimmung) bleiben getrennt in `character_mood` und ändern diese Daten nie.
 *
 * Leere Einstellungen sind gültig: Dann verhält sich die Figur genau wie vor dem Editor 2.0.
 */
data class CharacterSettings(
    /** Vorlage, aus der die Startwerte stammen (null = ohne Vorlage). Nur zur Anzeige und für „auf Vorlage zurücksetzen“. */
    val presetId: String? = null,
    /** Werte je Eigenschaftsschlüssel aus [Catalog]. Unbekannte Schlüssel werden beim Laden verworfen. */
    val values: Map<String, TraitValue> = emptyMap(),
    val rules: List<BehaviorRule> = emptyList(),
    /**
     * Fest „nur Freundschaft“: Romantik und 18+ sind für diese Figur dauerhaft aus. Wird nur von mitgelieferten Figuren
     * gesetzt, ist im Editor nicht abschaltbar und bleibt beim Speichern, Wiederherstellen, Duplizieren und Export erhalten
     * (siehe CharacterSettingsRepository.save).
     */
    val friendshipOnly: Boolean = false,
    /** Fest ohne Erwachsenenbereich (Romantik bleibt über das Beziehungssystem möglich). Gleiche Regeln wie [friendshipOnly]. */
    val adultLocked: Boolean = false,
) {
    fun value(key: String): TraitValue? = values[key]?.takeIf { it.enabled && it.values.isNotEmpty() }
    fun single(key: String): String? = value(key)?.values?.firstOrNull()
    fun multi(key: String): List<String> = value(key)?.values.orEmpty()
    fun scale(key: String): Int? = single(key)?.toIntOrNull()

    fun with(key: String, vararg v: String, source: Source = Source.USER): CharacterSettings =
        copy(values = values + (key to TraitValue(key, v.toList(), source)))

    fun without(key: String): CharacterSettings = copy(values = values - key)

    /** Setzt alle Werte einer Kategorie auf die der Vorlage zurück (Auftrag §6 „Zurücksetzen auf Vorlage“ je Kategorie). */
    fun resetCategory(category: Category, preset: Preset?): CharacterSettings {
        val keep = values.filterValues { Catalog.find(it.key)?.category != category }
        val fromPreset = preset?.settings?.values.orEmpty().filterValues { Catalog.find(it.key)?.category == category }
        return copy(values = keep + fromPreset)
    }

    val isEmpty: Boolean get() = values.values.none { it.enabled && it.values.isNotEmpty() } && rules.none { it.enabled }

    companion object {
        const val SCHEMA_VERSION = 1
    }
}

enum class Source { PRESET, USER }

/**
 * Wert einer Eigenschaft. [values] enthält je nach Art: einen Optionsschlüssel (Auswahl), mehrere (Mehrfachauswahl),
 * eine Stufe "-2".."2" (Gegensatzpaar) oder einen Text. Eine eigene „Intensität“ gibt es bewusst nicht:
 * Abstufungen stecken in den Optionen selbst („selten / gelegentlich / häufig“), siehe Phase-A-Bericht §5.
 */
data class TraitValue(
    val key: String,
    val values: List<String>,
    val source: Source = Source.USER,
    val enabled: Boolean = true,
)

/** Eigenes Wenn-Dann-Verhaltensmuster (Auftrag §5). */
data class BehaviorRule(
    val id: String,
    /** Auslöser / Situation, z. B. „wenn sie unsicher ist“. */
    val trigger: String,
    /** Gewünschtes Verhalten, z. B. „fragt sie nach, statt etwas zu erfinden“. */
    val behavior: String,
    val frequency: Frequency = Frequency.USUALLY,
    /** Ausnahmen, z. B. „nicht im Rollenspiel“. */
    val exceptions: String = "",
    /** 1 = wichtigste. Bei Widerspruch zwischen zwei Regeln gewinnt die kleinere Zahl. */
    val priority: Int = 3,
    val source: Source = Source.USER,
    val enabled: Boolean = true,
) {
    companion object {
        const val MAX_TEXT = 200
        const val MAX_RULES = 20
    }
}

enum class Frequency(val label: String, val prompt: String) {
    SOMETIMES("gelegentlich", "manchmal"),
    USUALLY("meistens", ""),
    ALWAYS("immer", "immer"),
}
