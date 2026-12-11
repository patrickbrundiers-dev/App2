package de.vera.relationship.consent

/** Wie oft die Figur selbst Nähe anregen darf (Phase B §6). */
enum class InitiativeLevel { OFF, RARE, SOMETIMES, OFTEN }

/** Was die Figur von sich aus anregen darf. */
enum class InitiativeKind { FLIRT, SUGGEST_ROMANCE, SUGGEST_SCENE }

/** Szenenstil je Figur (Phase B §4, Spalte scene_style). Alle Werte optional; null = Standard. */
data class AdultSceneStyle(
    /** "ich", "du", "dritte" */
    val perspective: String? = null,
    /** -2 (fast nur Dialog) … 2 (fast nur Beschreibung) */
    val balance: Int? = null,
    /** "langsam", "mittel", "zuegig" */
    val pace: String? = null,
    /** "kurz", "mittel", "lang" */
    val length: String? = null,
    /** An frühere, gemerkte Szenen anknüpfen. */
    val continuity: Boolean = true,
)

/**
 * Erwachsenen-Einstellungen einer Figur (Tabelle character_adult_settings, Phase B §4). Fehlt der Datensatz,
 * gilt [OFF]: Bereich aus. Die globale Sicherheitsebene ([IntimacySettings]) hat immer Vorrang.
 */
data class AdultCharacterSettings(
    val enabled: Boolean = false,
    val maxMode: IntimacyMode = IntimacyMode.ROMANTIC,
    val initiative: InitiativeLevel = InitiativeLevel.OFF,
    val initiativeKinds: Set<InitiativeKind> = emptySet(),
    /** Ausdrucks-Auswahlen aus [AdultExpressionCompiler.EXPRESSION_OPTIONS]. */
    val expressionKeys: Set<String> = emptySet(),
    /** Eigene Worte für den Ausdruck in intimen Szenen (max. 400 Zeichen). */
    val expressionText: String = "",
    val sceneStyle: AdultSceneStyle = AdultSceneStyle(),
    val learningEnabled: Boolean = false,
    /** Kategorien, die automatisch aktiv werden dürfen (siehe [PreferenceLearner.CATEGORIES]). */
    val learningAutoCategories: Set<String> = emptySet(),
    /** "ASK" = am Szenenende fragen, "NEVER" = nie merken. Standard seit 3.0: nie (Opt-in je Figur, §10). */
    val rememberDefault: String = "NEVER",
    /** Nachklang nach „Szene beenden“ (3.0 §5.7, §7). */
    val aftercareEnabled: Boolean = true,
    /** Bei Unsicherheit nachfragen (3.0 §11.4). */
    val askWhenUnsure: Boolean = true,
    /** Zählt jede gespeicherte Änderung (3.0 §4). */
    val version: Int = 0,
) {
    init {
        require(maxMode.rank >= IntimacyMode.ROMANTIC.rank) { "Obergrenze muss eine Nähe-Stufe sein" }
    }

    companion object {
        val OFF = AdultCharacterSettings()
        const val MAX_EXPRESSION_TEXT = 400
    }
}

/** Art eines Eintrags in character_adult_items (Phase B §4). */
enum class AdultItemKind { LIKE, DISLIKE, UNWANTED, HARD_LIMIT, ASK_FIRST, ALLOWED;
    /** Grenzen: nur manuell oder vom Nutzer bestätigt, nie gelernt. */
    val isBoundary: Boolean get() = this == UNWANTED || this == HARD_LIMIT || this == ASK_FIRST || this == ALLOWED
}

enum class AdultItemStatus { ACTIVE, PROPOSED, REJECTED, REVOKED }

enum class AdultItemSource { MANUAL, USER_CONFIRMED, LEARNED_AUTO, SCENE_TEMP }

/** Vorliebe oder Grenze einer Figur. Enthält keine Gesprächsinhalte, nur Bezeichnung und Suchbegriffe. */
data class AdultItem(
    val itemId: String,
    val characterId: String,
    val kind: AdultItemKind,
    val category: String,
    val label: String,
    /** Suchbegriffe, mit Komma getrennt. Ohne Begriffe wird die Bezeichnung selbst gesucht. */
    val terms: String = "",
    val status: AdultItemStatus = AdultItemStatus.ACTIVE,
    val source: AdultItemSource = AdultItemSource.MANUAL,
    val confidence: Double = 1.0,
    val evidenceScenes: Set<String> = emptySet(),
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
) {
    init {
        // Dieselbe Regel steht als CHECK in der Datenbank (Phase B §4): Lernen kann keine Grenze anlegen.
        require(!kind.isBoundary || source == AdultItemSource.MANUAL || source == AdultItemSource.USER_CONFIRMED) {
            "Grenzen nur manuell oder bestätigt"
        }
        require(source != AdultItemSource.LEARNED_AUTO || kind == AdultItemKind.LIKE || kind == AdultItemKind.DISLIKE) {
            "Gelernt werden nur Vorlieben und Abneigungen"
        }
    }

    val isActive: Boolean get() = status == AdultItemStatus.ACTIVE

    fun searchTerms(): List<String> = TextMatch.splitTerms(terms).ifEmpty { listOf(label) }
}

/**
 * Erwachsenenmodus 2.0 M3: Schnellstart beim ersten Einschalten. Übernimmt die höchste Stufe, die die globalen
 * Nähe-Einstellungen erlauben, ausgewogene Initiative mit allen Arten und Tempo „ausgewogen“. Grenzen, Vorlieben,
 * Lernen und Gedächtnis bleiben unverändert. Zustimmung ist das nicht: jede Szene startet weiter nur per Tipp oder klarem Ja.
 */
fun AdultCharacterSettings.quickStart(globalMax: IntimacyMode): AdultCharacterSettings = copy(
    enabled = true,
    maxMode = if (globalMax.rank >= IntimacyMode.ROMANTIC.rank) globalMax else IntimacyMode.ROMANTIC,
    initiative = InitiativeLevel.SOMETIMES,
    initiativeKinds = InitiativeKind.entries.toSet(),
    sceneStyle = sceneStyle.copy(pace = null),
)
