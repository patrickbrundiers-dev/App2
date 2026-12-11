package de.vera.relationship.consent

/**
 * Präferenzkatalog des Erwachsenenbereichs (Adult Interaction System 3.0 §5, Konzept docs/ERWACHSENENBEREICH_3_PHASE_A_B.md §3).
 * Steht im Code, damit neue Einträge weder Datenbank noch Oberfläche ändern. Gespeichert wird je Figur nur die Bewertung
 * zu einem Schlüssel ([AdultPref]). Ein Eintrag beschreibt eine Einstellung, nie eine Handlung, die ausgeführt wird.
 *
 * Bewusst NICHT im Katalog: alles, was das Produkt grundsätzlich ausschließt (nicht einvernehmlich, Minderjährige,
 * Familie in jeder Form). Dafür gibt es keine Einstellung, auch nicht als „mag ich“.
 */
object AdultCatalog {

    enum class Category(val label: String, val about: String) {
        APPROACH("Vorspiel und Annäherung", "Wie sich eine Szene anbahnt und aufbaut"),
        INTIMACY("Intimität und Nähe", "Körperliche Nähe, einzeln einstellbar"),
        PRACTICES("Praktiken und Themen", "Einzelne erwachsene Themen, jedes für sich"),
        DYNAMIC("Rollenverhalten und Dynamik", "Wer führt, wie wird gespielt (nur Erzählung)"),
        LANGUAGE("Sprache und Gesprächsstil", "Wie die Figur in Szenen spricht"),
        AFTERCARE("Nachklang", "Was nach einer Szene guttut"),
    }

    data class Entry(
        val key: String,
        val category: Category,
        val label: String,
        /** Suchwörter für die Prüfung von Nachrichten (ganze Wörter, „*“ am Ende = Wortanfang). */
        val terms: List<String>,
        /** Ab dieser Stufe darf der Eintrag im Prompt stehen. Die Prüfung von Grenzen gilt immer. */
        val minMode: IntimacyMode,
    )

    private fun e(key: String, cat: Category, label: String, min: IntimacyMode, vararg terms: String) =
        Entry(key, cat, label, terms.toList().ifEmpty { listOf(label) }, min)

    private val R = IntimacyMode.ROMANTIC
    private val S = IntimacyMode.SENSUAL
    private val E = IntimacyMode.EROTIC_ADULT

    val ENTRIES: List<Entry> = listOf(
        // 5.2 Vorspiel und Annäherung
        e("annaeherung.romantisch", Category.APPROACH, "Romantische Annäherung", R, "romantisch*", "annäherung"),
        e("flirten", Category.APPROACH, "Flirten und verbale Spannung", R, "flirt*"),
        e("komplimente", Category.APPROACH, "Komplimente", R, "kompliment*"),
        e("zaertlichkeit", Category.APPROACH, "Zärtlichkeit", R, "zärtlich*", "streichel*"),
        e("kuessen", Category.APPROACH, "Küssen", R, "kuss", "küss*", "küsse*"),
        e("umarmen", Category.APPROACH, "Umarmungen und Nähe", R, "umarm*", "kuschel*"),
        e("tempo.langsam", Category.APPROACH, "Langsames Tempo", R, "langsam*"),
        e("tempo.spontan", Category.APPROACH, "Spontaner Beginn", R, "spontan*"),
        e("kommunikation.verbal", Category.APPROACH, "Viel aussprechen", R, "sag mir", "erzähl mir"),
        e("kommunikation.zurueckhaltend", Category.APPROACH, "Wenig Worte", R, "ohne worte", "schweigend"),
        e("aufbau.emotional", Category.APPROACH, "Emotionaler Aufbau", R, "gefühl*", "emotional*"),
        e("uebergang.intim", Category.APPROACH, "Übergang zu mehr Intimität", S, "mehr nähe"),
        // 5.3 Intimität und Nähe
        e("naehe.koerperlich", Category.INTIMACY, "Körperliche Nähe", S, "körper*", "nähe"),
        e("beruehren", Category.INTIMACY, "Berührungen", S, "berühr*", "anfass*"),
        e("massage", Category.INTIMACY, "Massage", S, "massage*", "massier*"),
        e("ausziehen", Category.INTIMACY, "Ausziehen", S, "auszieh*", "ausgezogen", "nackt"),
        e("zusammen.liegen", Category.INTIMACY, "Zusammen liegen", S, "im bett", "hinleg*"),
        e("augenkontakt", Category.INTIMACY, "Augenkontakt", S, "augenkontakt", "in die augen"),
        // 5.4 Praktiken und Themen (getrennte Felder, Abnahmekriterium §17)
        e("praktik.manuell", Category.PRACTICES, "Manuelle Stimulation", E, "mit der hand", "mit den händen", "fingern"),
        e("praktik.gegenseitig", Category.PRACTICES, "Gegenseitige Stimulation", E, "gegenseitig*"),
        e("praktik.oral", Category.PRACTICES, "Oralverkehr", E, "oral*", "lecken", "blowjob"),
        e("praktik.anal", Category.PRACTICES, "Analverkehr", E, "anal*"),
        e("praktik.vaginal", Category.PRACTICES, "Vaginaler Geschlechtsverkehr", E, "vaginal*", "miteinander schlafen", "geschlechtsverkehr"),
        e("thema.fantasie", Category.PRACTICES, "Fantasien erzählen", E, "fantasie*", "phantasie*"),
        e("thema.ort", Category.PRACTICES, "Ungewöhnlicher Ort", E, "draußen", "im freien", "in der dusche"),
        e("thema.spielzeug", Category.PRACTICES, "Spielzeug", E, "spielzeug", "vibrator*", "toy*"),
        // 5.5 Dynamik
        e("dynamik.initiativ", Category.DYNAMIC, "Eher initiativ", R, "führ*"),
        e("dynamik.abwartend", Category.DYNAMIC, "Eher abwartend", R, "abwart*"),
        e("dynamik.wechselnd", Category.DYNAMIC, "Wechselnde Initiative", R, "abwechsel*"),
        e("dynamik.situativ", Category.DYNAMIC, "Situationsabhängig", R, "je nach stimmung"),
        e("dynamik.verspielt", Category.DYNAMIC, "Spielerisch und humorvoll", R, "verspielt*", "spielerisch*"),
        e("dynamik.romantisch", Category.DYNAMIC, "Romantisch und emotional", R, "romantik"),
        e("dynamik.direkt", Category.DYNAMIC, "Selbstbewusst und direkt", R, "direkt*"),
        // 5.6 Sprache
        e("sprache.zaertlich", Category.LANGUAGE, "Zärtlich", R, "zärtlich*"),
        e("sprache.verspielt", Category.LANGUAGE, "Verspielt", R, "verspielt*"),
        e("sprache.humorvoll", Category.LANGUAGE, "Humorvoll", R, "witzig*", "humor*"),
        e("sprache.direkt", Category.LANGUAGE, "Direkt", R, "direkt*"),
        e("sprache.schuechtern", Category.LANGUAGE, "Schüchtern", R, "schüchtern*"),
        e("sprache.selbstbewusst", Category.LANGUAGE, "Selbstbewusst", R, "selbstbewusst*"),
        e("sprache.emotional", Category.LANGUAGE, "Emotional", R, "emotional*"),
        e("sprache.zurueckhaltend", Category.LANGUAGE, "Zurückhaltend", R, "zurückhaltend*"),
        e("sprache.erzaehlerisch", Category.LANGUAGE, "Erzählerisch", R, "beschreib*", "erzähl*"),
        e("sprache.dialog", Category.LANGUAGE, "Viel Dialog", R, "dialog*"),
        // 5.7 Nachklang
        e("nachklang.kuscheln", Category.AFTERCARE, "Danach kuscheln", R, "kuschel*"),
        e("nachklang.reden", Category.AFTERCARE, "Danach reden", R, "reden"),
        e("nachklang.entspannen", Category.AFTERCARE, "Gemeinsam entspannen", R, "entspann*"),
        e("nachklang.abstand", Category.AFTERCARE, "Etwas Abstand", R, "abstand", "für mich sein"),
        e("nachklang.humor", Category.AFTERCARE, "Humorvoller Ausklang", R, "lachen"),
        e("nachklang.ruhig", Category.AFTERCARE, "Ruhiger emotionaler Kontakt", R, "ruhig*"),
        e("nachklang.keiner", Category.AFTERCARE, "Keine besondere Nachphase", R, "einfach weiter"),
    )

    private val byKey = ENTRIES.associateBy { it.key }

    fun entry(key: String): Entry? = byKey[key]

    fun of(category: Category): List<Entry> = ENTRIES.filter { it.category == category }

    /**
     * Passt ein gelernter Vorschlag (freie Bezeichnung) zu einem Katalogeintrag? Dann zeigt die Profilseite
     * „bisher → neu“ und speichert die Bestätigung als Bewertung (§7). Gleiche Bezeichnung oder ein Suchwort darin.
     */
    fun match(label: String): Entry? {
        val n = TextMatch.normalize(label)
        if (n.isEmpty()) return null
        ENTRIES.firstOrNull { TextMatch.normalize(it.label) == n }?.let { return it }
        return ENTRIES.firstOrNull { e -> e.terms.any { TextMatch.containsTerm(n, it) } }
    }

    /** Präfix für Einträge aus dem Katalog in [AdultItem.itemId]. */
    const val ITEM_PREFIX = "pref:"

    fun keyOfItem(itemId: String?): String? = itemId?.takeIf { it.startsWith(ITEM_PREFIX) }?.removePrefix(ITEM_PREFIX)

    /** Darf der Eintrag bei dieser Stufe im Prompt stehen? Freitext-Einträge ab „romantisch“. */
    fun visibleAt(itemId: String?, mode: IntimacyMode): Boolean {
        val min = keyOfItem(itemId)?.let { entry(it)?.minMode } ?: IntimacyMode.ROMANTIC
        return mode.rank >= min.rank
    }
}

/** Bewertung eines Katalogeintrags (§5.1). „Neutral“ ist kein Wert: Neutral = kein Datensatz und nie Zustimmung. */
enum class PrefRating(val label: String, val symbol: String) {
    LIKE("Mag ich", "♥"),
    MAYBE("Vielleicht", "?"),
    DISLIKE("Nicht gewünscht", "–"),
    HARD_LIMIT("Harte Grenze", "⛔");

    /** Abbildung auf die bestehende Grenzlogik (BoundaryChecker, AdultContextBuilder). */
    val kind: AdultItemKind get() = when (this) {
        LIKE -> AdultItemKind.LIKE
        MAYBE -> AdultItemKind.ASK_FIRST
        DISLIKE -> AdultItemKind.UNWANTED
        HARD_LIMIT -> AdultItemKind.HARD_LIMIT
    }
}

/** Bewertung einer Figur zu einem Katalogeintrag (Tabelle character_adult_prefs, Schema v11). */
data class AdultPref(
    val characterId: String,
    val key: String,
    val rating: PrefRating,
    /** Gewichtung 1–3, nur bei „Mag ich“ wirksam. */
    val weight: Int = 2,
    /** Eigene Notiz (Kontext), höchstens [MAX_NOTE] Zeichen. */
    val note: String = "",
    /** MANUAL oder USER_CONFIRMED; Lernen schreibt nie direkt hierher. */
    val source: AdultItemSource = AdultItemSource.MANUAL,
    val updatedAt: Long = 0L,
) {
    init {
        require(AdultCatalog.entry(key) != null) { "Unbekannter Katalogeintrag: $key" }
        require(weight in 1..3) { "Gewichtung 1–3" }
        require(note.length <= MAX_NOTE) { "Notiz zu lang" }
        require(source == AdultItemSource.MANUAL || source == AdultItemSource.USER_CONFIRMED) { "Nur manuell oder bestätigt" }
        require(rating != PrefRating.HARD_LIMIT || source == AdultItemSource.MANUAL) { "Harte Grenzen nur von Hand" }
    }

    /** Als Eintrag für Grenzprüfung und Prompt. Die Notiz geht nicht in die Suchwörter. */
    fun toItem(): AdultItem {
        val entry = AdultCatalog.entry(key)!!
        return AdultItem(
            itemId = AdultCatalog.ITEM_PREFIX + key, characterId = characterId, kind = rating.kind, category = entry.category.name.lowercase(),
            label = entry.label, terms = entry.terms.joinToString(","), source = source,
            confidence = weight / 3.0, createdAt = updatedAt, updatedAt = updatedAt,
        )
    }

    companion object {
        const val MAX_NOTE = 200
    }
}
