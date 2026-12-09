package de.vera.character

/**
 * Eigenschaften-Test (Wunsch Patrick 2026-12-09): dieselbe Nachricht mit mehreren Werten einer Eigenschaft
 * beantworten lassen und nebeneinander zeigen. Alle anderen Einstellungen bleiben, wie sie gerade sind.
 */
object TraitComparison {
    const val MAX_VARIANTS = 6

    data class Variant(val label: String, val settings: CharacterSettings)

    /** Kategorien ohne Wirkung auf die Antwort (Schalter in der App, reine Anzeige) sind nicht testbar. */
    private val NOT_TESTABLE = setOf(Category.MEMORY_SWITCHES, Category.NOTIFY, Category.PUBLIC, Category.OPENING, Category.OPENING_VARIANTS, Category.WARDROBE)

    fun testable(def: TraitDef): Boolean = def.category !in NOT_TESTABLE && def.key != "romantik.figur"

    fun testableTraits(area: Area): List<TraitDef> = area.categories.flatMap { Catalog.of(it) }.filter(::testable)

    /** Varianten: „ohne“ plus je Option bzw. Stufe; höchstens [MAX_VARIANTS]. */
    fun variants(s: CharacterSettings, def: TraitDef): List<Variant> {
        val base = s.without(def.key)
        val list = buildList {
            add(Variant("ohne Einstellung", base))
            when (val k = def.kind) {
                is Kind.Choice -> k.options.forEach { add(Variant(it.label, base.with(def.key, it.key))) }
                is Kind.Multi -> k.options.forEach { add(Variant(it.label, base.with(def.key, it.key))) }
                is Kind.Scale -> {
                    add(Variant("sehr ${k.left}", base.with(def.key, "-2")))
                    add(Variant("sehr ${k.right}", base.with(def.key, "2")))
                }
                is Kind.Text -> s.single(def.key)?.let { add(Variant("„${it.take(30)}“", base.with(def.key, it))) }
            }
        }
        return list.take(MAX_VARIANTS)
    }

    /** Passende Testnachricht für eine Eigenschaft (sonst die Begrüßung). */
    fun suggestedMessage(def: TraitDef): String {
        val label = when {
            def.key == "reaktion.lob" -> "Lob"
            def.key == "reaktion.traurig" || def.key == "reaktion.unsicher" -> "Schlechter Tag"
            def.key == "reaktion.erfolg" -> "Erfolg"
            def.key == "reaktion.pause" -> "Nach einer Pause"
            def.key == "konflikt.missverstaendnis" -> "Missverständnis"
            def.category == Category.HUMOR -> "Witz"
            def.category == Category.CONFLICT -> "Kritik"
            def.category == Category.ROMANCE -> "Flirt"
            def.category == Category.INITIATIVE || def.category == Category.VALUES -> "Ihre Meinung"
            def.category == Category.EMOTIONS -> "Schlechter Tag"
            else -> "Begrüßung"
        }
        return PreviewSituations.ALL.first { it.label == label }.message
    }
}
