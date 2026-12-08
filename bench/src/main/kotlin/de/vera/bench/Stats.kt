package de.vera.bench

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put
import kotlin.math.sqrt

/** Kennzahlen: Median und Streuung (Auftrag Benchmark §7: jede Messung mind. dreimal). */
object Stats {

    fun median(values: List<Double>): Double? {
        if (values.isEmpty()) return null
        val s = values.sorted()
        val m = s.size / 2
        return if (s.size % 2 == 1) s[m] else (s[m - 1] + s[m]) / 2
    }

    fun stddev(values: List<Double>): Double? {
        if (values.size < 2) return null
        val mean = values.average()
        return sqrt(values.sumOf { (it - mean) * (it - mean) } / (values.size - 1))
    }

    fun describe(values: List<Double>): JsonObject = buildJsonObject {
        put("n", values.size)
        put("median", median(values))
        put("min", values.minOrNull())
        put("max", values.maxOrNull())
        put("stddev", stddev(values))
    }

    fun summary(results: List<TurnResult>): JsonObject = buildJsonObject {
        val ok = results.filter { it.error == null }
        put("count", results.size)
        put("errors", results.size - ok.size)
        put("ttft_ms", describe(ok.mapNotNull { it.timeToFirstTokenMillis?.toDouble() }))
        put("total_ms", describe(ok.map { it.totalMillis.toDouble() }))
        put("est_decode_tok_s", describe(ok.mapNotNull { it.estimatedDecodeTokensPerSecond }))
        put("est_answer_tokens", describe(ok.map { it.estimatedAnswerTokens.toDouble() }))
        put("resources", resources(results))
        put("note", "Token-Werte sind Schätzungen (ca. 3 Zeichen pro Token), keine Tokenizer-Zählung.")
    }

    /** Akku, Temperatur und RAM über den Lauf (aus den Momentaufnahmen vor/nach jeder Antwort). */
    fun resources(results: List<TurnResult>): JsonObject = buildJsonObject {
        fun series(key: String) = results.flatMap { listOfNotNull(it.before[key], it.after[key]) }
            .mapNotNull { (it as? JsonPrimitive)?.doubleOrNull }
        val battery = series("battery_percent")
        val temp = series("battery_temp_c")
        val avail = series("avail_mem_mb")
        val pss = series("app_pss_mb")
        put("battery_percent_start", battery.firstOrNull())
        put("battery_percent_end", battery.lastOrNull())
        put("battery_temp_c_start", temp.firstOrNull())
        put("battery_temp_c_max", temp.maxOrNull())
        put("battery_temp_c_end", temp.lastOrNull())
        put("avail_mem_mb_min", avail.minOrNull())
        put("app_pss_mb_max", pss.maxOrNull())
        put("duration_ms", results.sumOf { it.totalMillis })
    }
}
