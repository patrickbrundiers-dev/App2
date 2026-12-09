package de.vera.bench

/**
 * Notabbruch (Benchmark-Auftrag §8): wird vor jeder Antwort geprüft.
 * Liefert einen Grund, wenn der Test sofort abgebrochen werden muss, sonst `null`.
 */
fun interface SafetyGuard {
    fun check(): String?

    companion object {
        val NONE = SafetyGuard { null }
    }
}

class SafetyAbort(val reason: String, val completedTurns: Int) : Exception("Abbruch: $reason")
