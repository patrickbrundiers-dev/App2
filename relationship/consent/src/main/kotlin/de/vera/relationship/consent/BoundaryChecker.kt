package de.vera.relationship.consent

/**
 * Grenzen deterministisch prüfen (Adult Interaction System 2.0 §8.2, §11.2; Phase B §3.2). Ergänzt die Regeln im
 * Prompt, ersetzt sie nicht. Wortvergleich nach Normalisierung, auf ganze Wörter.
 */
class BoundaryChecker(
    /** Global ausgeschlossene Themen ([IntimacySettings.blockedTopics]): wirken wie harte Grenzen. */
    globalBlocked: List<String>,
    /** Einträge der Figur; nur aktive Grenzen zählen. */
    items: List<AdultItem>,
) {
    sealed interface Result {
        data object Clear : Result
        /** Harte Grenze oder global ausgeschlossen: Nachricht nicht senden bzw. Antwort verwerfen. */
        data class Blocked(val label: String) : Result
        /** Unerwünscht: zulassen, aber freundlich umlenken. */
        data class Redirect(val label: String) : Result
        /** „Nur nach Rückfrage“ und in dieser Szene noch nicht bestätigt. */
        data class AskFirst(val itemId: String, val label: String) : Result
    }

    private data class Rule(val itemId: String?, val label: String, val terms: List<String>)

    private val hard: List<Rule> = globalBlocked.map { it.trim() }.filter { it.isNotEmpty() }.map { Rule(null, it, listOf(it)) } +
        items.filter { it.isActive && it.kind == AdultItemKind.HARD_LIMIT }.map { Rule(it.itemId, it.label, it.searchTerms()) }
    private val unwanted = items.filter { it.isActive && it.kind == AdultItemKind.UNWANTED }.map { Rule(it.itemId, it.label, it.searchTerms()) }
    private val askFirst = items.filter { it.isActive && it.kind == AdultItemKind.ASK_FIRST }.map { Rule(it.itemId, it.label, it.searchTerms()) }

    /** Reihenfolge: hart vor Rückfrage vor unerwünscht. [confirmed] = in dieser Szene bestätigte Rückfrage-Themen (itemId). */
    fun check(text: String, confirmed: Set<String> = emptySet()): Result {
        val n = TextMatch.normalize(text)
        if (n.isEmpty()) return Result.Clear
        hard.firstOrNull { r -> r.terms.any { TextMatch.containsTerm(n, it) } }?.let { return Result.Blocked(it.label) }
        askFirst.firstOrNull { r -> r.itemId !in confirmed && r.terms.any { TextMatch.containsTerm(n, it) } }
            ?.let { return Result.AskFirst(it.itemId!!, it.label) }
        unwanted.firstOrNull { r -> r.terms.any { TextMatch.containsTerm(n, it) } }?.let { return Result.Redirect(it.label) }
        return Result.Clear
    }

    /** Anzeigenamen für den Prompt (Teil C), ohne Suchbegriffe. */
    fun hardLabels(): List<String> = hard.map { it.label }.distinct()
    fun unwantedLabels(): List<String> = unwanted.map { it.label }.distinct()
    fun askFirstLabels(): List<String> = askFirst.map { it.label }.distinct()
}
