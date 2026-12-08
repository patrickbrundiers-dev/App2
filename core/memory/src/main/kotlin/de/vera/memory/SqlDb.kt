package de.vera.memory

/**
 * Schmale Datenbank-Schnittstelle (ADR-028). Auf dem Gerät: SQLCipher. In Tests: SQLite per JDBC.
 * Argumente: String, Long, Int, Double, ByteArray oder null.
 */
interface SqlDb {
    fun execute(sql: String, vararg args: Any?)
    fun <T> query(sql: String, vararg args: Any?, row: (Row) -> T): List<T>
    fun <T> transaction(block: () -> T): T

    interface Row {
        fun string(index: Int): String?
        fun long(index: Int): Long?
        fun double(index: Int): Double?
    }
}

fun SqlDb.longValue(sql: String, vararg args: Any?): Long = query(sql, *args) { it.long(0) ?: 0L }.firstOrNull() ?: 0L
