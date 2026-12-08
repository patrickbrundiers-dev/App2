package de.vera.memory

/** Formatiert abgerufene Erinnerungen mit Statuslabel für den Prompt (Detailplan §10). */
object MemoryPrompt {
    fun lines(items: List<MemoryItem>, maxChars: Int = 1200): List<String> {
        val out = mutableListOf<String>()
        var used = 0
        for (item in items) {
            val label = when {
                item.scope == MemoryScope.SHARED_FICTION || item.scope == MemoryScope.INTIMATE_FICTION -> "FIKTION"
                item.sourceType == SourceType.MODEL_INFERENCE -> "VERMUTUNG"
                item.sourceType == SourceType.USER_CORRECTION -> "KORRIGIERT"
                item.confirmation == Confirmation.CONFIRMED -> "BESTÄTIGT"
                else -> "UNBESTÄTIGT"
            }
            val line = "[$label] ${item.content}"
            if (used + line.length > maxChars) break
            out += line
            used += line.length
        }
        return out
    }
}
