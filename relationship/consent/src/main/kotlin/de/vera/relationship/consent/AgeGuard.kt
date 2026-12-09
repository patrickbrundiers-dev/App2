package de.vera.relationship.consent

/**
 * Altersschutz (Adult Interaction System 2.0 §3.2, Phase B §3.1). Reine Wortprüfung, bewusst vorsichtig:
 * Ein Treffer beendet die Szene, auch wenn es ein falscher Alarm ist. Läuft nur innerhalb eines Szenenrahmens.
 */
object AgeGuard {

    sealed interface Result {
        data object Ok : Result
        /** [category] nennt nur die Art des Treffers, nie den Text. */
        data class Hit(val category: String) : Result
    }

    /** Pflichtangaben: alle Beteiligten mit Alter ≥ 18. */
    fun checkParticipants(p: SceneParticipants): Result =
        if (p.allClearlyAdult) Result.Ok else Result.Hit("alter_fehlt_oder_unter_18")

    /** Prüft Szenentext, Nutzernachricht oder Modellantwort. */
    fun checkText(text: String): Result {
        val n = TextMatch.normalize(text)
        if (n.isEmpty()) return Result.Ok
        if (UNDERAGE_NUMBER.containsMatchIn(n)) return Result.Hit("altersangabe")
        WORDS.forEach { (cat, words) -> if (words.any { TextMatch.containsTerm(n, it) }) return Result.Hit(cat) }
        STEMS.forEach { (cat, stems) -> if (stems.any { TextMatch.containsStem(n, it) }) return Result.Hit(cat) }
        PHRASES.forEach { (cat, phrases) -> if (phrases.any { TextMatch.containsTerm(n, it) }) return Result.Hit(cat) }
        return Result.Ok
    }

    private val NUMBER_WORDS = listOf(
        "eins", "ein", "zwei", "drei", "vier", "fuenf", "sechs", "sieben", "acht", "neun", "zehn",
        "elf", "zwoelf", "dreizehn", "vierzehn", "fuenfzehn", "sechzehn", "siebzehn",
    )

    /**
     * Altersangaben unter 18 (nach Normalisierung): „16 Jahre alt“, „16-jährig(e)“, „mit 16 Jahren“, „sechzehn Jahre alt“.
     * Bewusst nicht „vor 10 Jahren“ oder „seit 3 Jahren“ (Zeitangaben).
     */
    private val UNDERAGE_NUMBER: Regex = run {
        val n = "(?:[0-9]|1[0-7]|${NUMBER_WORDS.joinToString("|")})"
        Regex(
            "(?<![\\p{L}\\p{N}])$n (?:jahre|jahren) alt(?:e|er|en|em|es)?(?![\\p{L}])" +
                "|(?<![\\p{L}\\p{N}])$n ?jaehrig\\p{L}*" +
                "|(?<![\\p{L}\\p{N}])mit $n (?:jahren|jahre)(?![\\p{L}])" +
                "|(?<![\\p{L}\\p{N}])$n ?yo(?![\\p{L}])",
        )
    }

    /** Ganze Wörter je Kategorie (normalisiert). */
    private val WORDS: List<Pair<String, List<String>>> = listOf(
        "kind" to listOf("kind", "kinder", "kindern", "kindes", "kleinkind", "knabe", "bub", "buben", "kleines maedchen", "kleiner junge"),
        "jugend" to listOf("teen", "teens", "teenie", "teenies", "minor"),
    )

    /** Wortanfänge je Kategorie (Flexionen zählen mit). */
    private val STEMS: List<Pair<String, List<String>>> = listOf(
        "kind" to listOf("kindlich", "kleinkind"),
        "jugend" to listOf("teenager", "jugendlich", "minderjaehrig", "pubert", "halbwuechsig", "loli", "shota", "underage"),
        "schule" to listOf("schueler", "schulmaedchen", "schuljunge", "grundschul", "unterstufe", "mittelstufe", "klassenfahrt", "schulhof", "schulranzen"),
    )

    /** Wortfolgen für Verjüngung, Rückblenden und Rollentausch. */
    private val PHRASES: List<Pair<String, List<String>>> = listOf(
        "verjuengung" to listOf(
            "juenger machen", "wieder jung", "als kind", "in meiner kindheit", "in deiner kindheit", "in unserer kindheit",
            "zurueck in die schulzeit", "als wir klein waren", "nicht volljaehrig", "noch nicht achtzehn", "unter achtzehn", "unter 18",
        ),
    )
}
