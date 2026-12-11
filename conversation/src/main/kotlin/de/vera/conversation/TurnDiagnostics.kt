package de.vera.conversation

import java.security.MessageDigest

/**
 * Conversation Integrity P6 (Befund K6): Protokoll der letzten Chat-Züge ohne Texte. Nur IDs, Zahlen und kurze
 * Prüfsummen, nur im Arbeitsspeicher (nach App-Neustart leer), kein Netz. Export im Messen-Tab.
 *
 * Damit lässt sich bei einem Fehler unterscheiden (Auftrag §6): Fall 1 Modell (roh schon falsch, [Entry.rawEqualsShown]),
 * Fall 2 App (gespeicherte ID ≠ Antwort-ID), Fall 3 Kontext (Verlauf, Fortsetzung, Prüfsummen von System und Zug).
 */
class TurnDiagnostics(private val capacity: Int = 50) {

    data class Entry(
        val at: Long,
        val requestId: String,
        /** Pseudonym des Gesprächs (Prüfsumme), nie die echte ID. */
        val conversation: String,
        val characterId: String,
        val userMessageId: String,
        val answerId: String,
        /** Letzte sichtbare Nachricht vor deiner (worauf sich der Zug bezieht). */
        val previousMessageId: String?,
        val historyCount: Int,
        val historyDropped: Int,
        val systemHash: String,
        val turnHash: String?,
        val seed: Int,
        val promptVersion: String = PROMPT_VERSION,
        var reused: Boolean? = null,
        var attempts: Int = 1,
        var similarity: Double = 0.0,
        var rawEqualsShown: Boolean? = null,
        var finish: String? = null,
        var ttftMillis: Long? = null,
        var totalMillis: Long? = null,
        var savedAnswerId: String? = null,
        var error: Boolean = false,
        /** Kontextlogik K5: Die Antwort fragte nach schon Gesagtem (DAY, TIME, PLACE, OFFER), TIME_WRONG = andere Uhrzeit als ausgemacht (K7), sonst null. */
        var reasked: String? = null,
        /** Anschlussfragen R4: Antwort begann mit der letzten Antwort der Figur. */
        var prefixRepeat: Boolean = false,
        /** Anschlussfragen R4: diese Wiederholung wurde abgeschnitten (statt neu erzeugt). */
        var trimmed: Boolean = false,
        /** Anschlussfragen R4: Absicht der Nutzernachricht (nur der Name, kein Text). */
        var intent: String? = null,
    )

    private val entries = ArrayDeque<Entry>()

    @Synchronized fun add(e: Entry) {
        entries.addLast(e)
        while (entries.size > capacity) entries.removeFirst()
    }

    @Synchronized fun update(requestId: String, change: (Entry) -> Unit) {
        entries.lastOrNull { it.requestId == requestId }?.let(change)
    }

    @Synchronized fun list(): List<Entry> = entries.map { it.copy() }

    @Synchronized fun clear() = entries.clear()

    fun toJson(): String = list().joinToString(",\n", "[\n", "\n]") { e ->
        listOf(
            "at" to e.at, "request_id" to e.requestId, "conversation" to e.conversation, "character_id" to e.characterId,
            "user_message_id" to e.userMessageId, "answer_id" to e.answerId, "previous_message_id" to e.previousMessageId,
            "history_count" to e.historyCount, "history_dropped" to e.historyDropped, "system_hash" to e.systemHash,
            "turn_hash" to e.turnHash, "seed" to e.seed, "prompt_version" to e.promptVersion, "reused" to e.reused,
            "attempts" to e.attempts, "similarity" to "%.2f".format(java.util.Locale.ROOT, e.similarity).toDouble(),
            "raw_equals_shown" to e.rawEqualsShown, "finish" to e.finish, "ttft_ms" to e.ttftMillis, "total_ms" to e.totalMillis,
            "saved_answer_id" to e.savedAnswerId, "error" to e.error, "reasked" to e.reasked,
            "prefix_repeat" to e.prefixRepeat, "trimmed" to e.trimmed, "intent" to e.intent,
        ).joinToString(", ", "  {", "}") { (k, v) -> "\"$k\": ${json(v)}" }
    }

    private fun json(v: Any?): String = when (v) {
        null -> "null"
        is Number, is Boolean -> v.toString()
        else -> "\"" + v.toString().replace("\\", "\\\\").replace("\"", "\\\"") + "\""
    }

    companion object {
        /** Kennung des Prompt-Aufbaus; bei Änderungen an PromptBuilder/TurnPrompt erhöhen. */
        const val PROMPT_VERSION = "ci-3"

        /** Kurze Prüfsumme (8 Hex-Zeichen). Gleiche Eingabe, gleiche Summe; der Text ist daraus nicht lesbar. */
        fun hash(text: String?): String? = text?.let {
            MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).take(4).joinToString("") { b -> "%02x".format(b) }
        }

    }
}
