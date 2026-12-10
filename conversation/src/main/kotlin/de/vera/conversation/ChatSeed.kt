package de.vera.conversation

import java.time.LocalDate

/**
 * Conversation Integrity P3 (Befund K2): Startwert für den echten Chat. Vorher immer 0, dadurch ergab gleiche Lage
 * dieselbe Antwort. Jetzt fest je Gespräch und Tag: LiteRT kann das Gespräch weiter fortsetzen (gleicher Sampler,
 * höchstens ein Neuaufbau pro Tag), aber nicht mehr überall gleich. Messläufe setzen ihre Seeds selbst.
 */
object ChatSeed {
    fun of(conversationId: String, day: LocalDate): Int = "$conversationId|$day".hashCode() and 0x7fffffff

    /** Startwert für den zweiten Versuch nach einer Wiederholung (P2). */
    fun retry(seed: Int): Int = (seed + 7919) and 0x7fffffff
}
