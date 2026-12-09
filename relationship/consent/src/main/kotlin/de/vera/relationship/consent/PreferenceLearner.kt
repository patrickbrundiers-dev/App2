package de.vera.relationship.consent

/**
 * Freigegebenes Präferenzlernen (Adult Interaction System 2.0 §8.3, Phase B §8). Reine Logik, keine Speicherung.
 * Ergebnis sind Änderungen an [AdultItem]s, die der Aufrufer speichert.
 *
 * Regeln: nur Vorlieben/Abneigungen der Figur; eine Einzelaussage wird nur Vorschlag; automatisch aktiv nur bei
 * freigegebener Kategorie und (≥ 2 Szenen oder ausdrücklich allgemein); Grenzen nie; Modellvorschläge nur mit
 * wörtlichem Beleg aus der Nutzernachricht.
 */
object PreferenceLearner {

    /** Kategorien, in die gelernt werden darf. Schlüssel nie umbenennen. */
    val CATEGORIES = listOf("atmosphaere", "tempo", "dynamik", "erzaehlweise", "ausdruck", "thema")

    enum class Polarity { LIKE, DISLIKE }

    /** Vorschlag des Modells. [quote] muss wörtlich in der Nutzernachricht stehen. */
    data class ModelProposal(val category: String, val label: String, val polarity: Polarity, val quote: String)

    data class Context(
        val characterId: String,
        val sceneId: String,
        val settings: AdultCharacterSettings,
        /** Alle Einträge DIESER Figur. */
        val existing: List<AdultItem>,
        /** Szene hatte einen Altersschutz-Treffer: nichts lernen. */
        val ageGuardHit: Boolean = false,
        val now: Long = 0L,
        val newId: () -> String,
    )

    private val LIKE_CUES = listOf("mag ich", "gefaellt mir", "mehr davon", "genau so", "genau das", "liebe ich", "das ist schoen", "bitte mehr")
    private val DISLIKE_CUES = listOf("lieber nicht", "das nicht", "mag ich nicht", "gefaellt mir nicht", "bitte nicht", "weniger davon", "lass das")
    private val GENERAL_CUES = listOf("immer", "generell", "grundsaetzlich", "jedes mal", "allgemein")

    /** Wertung in einem Rohtext (normalisiert intern). */
    fun polarityOfText(raw: String): Polarity? = polarityOf(TextMatch.normalize(raw))

    fun polarityOf(normalized: String): Polarity? = when {
        DISLIKE_CUES.any { TextMatch.containsTerm(normalized, it) } -> Polarity.DISLIKE
        LIKE_CUES.any { TextMatch.containsTerm(normalized, it) } -> Polarity.LIKE
        else -> null
    }

    /** Liefert neue oder geänderte Einträge (Upserts). Leere Liste, wenn nichts gelernt werden darf. */
    fun learn(userMessage: String, proposals: List<ModelProposal>, ctx: Context): List<AdultItem> {
        if (!ctx.settings.enabled || !ctx.settings.learningEnabled || ctx.ageGuardHit) return emptyList()
        val n = TextMatch.normalize(userMessage)
        if (n.isEmpty()) return emptyList()
        val polarity = polarityOf(n)
        val general = GENERAL_CUES.any { TextMatch.containsTerm(n, it) }
        val own = ctx.existing.filter { it.characterId == ctx.characterId }
        val changes = linkedMapOf<String, AdultItem>()

        // (1) Bestätigung bereits bekannter Vorlieben: Begriffe + passende Polarität in der Nachricht.
        if (polarity != null) {
            own.filter { it.source == AdultItemSource.LEARNED_AUTO && it.status in setOf(AdultItemStatus.PROPOSED, AdultItemStatus.ACTIVE) }
                .filter { it.kind == kindOf(polarity) && it.searchTerms().any { t -> TextMatch.containsTerm(n, t) } }
                .forEach { changes[it.itemId] = withEvidence(it, ctx, general) }
        }

        // (2) Neue Vorschläge aus dem Modell, nur mit wörtlichem Beleg und bekannter Kategorie.
        for (p in proposals) {
            val quote = TextMatch.normalize(p.quote)
            val label = p.label.trim().replace(Regex("\\s+"), " ")
            if (quote.length < 3 || !TextMatch.containsTerm(n, quote)) continue
            if (p.category !in CATEGORIES || label.isEmpty() || label.length > 80) continue
            if (polarity != null && polarity != p.polarity) continue // Beleg widerspricht der erkannten Richtung
            val kind = kindOf(p.polarity)
            // Gleiche Bezeichnung schon vorhanden? Dann nur Beleg zählen, nie eine Grenze oder Ablehnung überschreiben.
            val same = own.firstOrNull { TextMatch.normalize(it.label) == TextMatch.normalize(label) }
            if (same != null) {
                if (same.kind == kind && same.source == AdultItemSource.LEARNED_AUTO && same.status != AdultItemStatus.REVOKED && same.status != AdultItemStatus.REJECTED) {
                    changes[same.itemId] = withEvidence(changes[same.itemId] ?: same, ctx, general)
                }
                continue
            }
            val fresh = AdultItem(
                itemId = ctx.newId(), characterId = ctx.characterId, kind = kind, category = p.category, label = label,
                terms = quote, status = AdultItemStatus.PROPOSED, source = AdultItemSource.LEARNED_AUTO, confidence = 0.5,
                evidenceScenes = emptySet(), createdAt = ctx.now, updatedAt = ctx.now,
            )
            changes[fresh.itemId] = withEvidence(fresh, ctx, general)
        }
        return changes.values.toList()
    }

    private fun kindOf(p: Polarity) = if (p == Polarity.LIKE) AdultItemKind.LIKE else AdultItemKind.DISLIKE

    private fun withEvidence(item: AdultItem, ctx: Context, general: Boolean): AdultItem {
        val scenes = item.evidenceScenes + ctx.sceneId
        val autoAllowed = item.category in ctx.settings.learningAutoCategories
        val active = item.status == AdultItemStatus.ACTIVE || (autoAllowed && (scenes.size >= 2 || general))
        return item.copy(
            evidenceScenes = scenes,
            status = if (active) AdultItemStatus.ACTIVE else AdultItemStatus.PROPOSED,
            confidence = minOf(1.0, 0.4 + 0.2 * scenes.size + if (general) 0.2 else 0.0),
            updatedAt = ctx.now,
        )
    }
}
