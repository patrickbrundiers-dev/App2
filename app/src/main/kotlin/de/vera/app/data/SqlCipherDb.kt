package de.vera.app.data

import de.vera.memory.SqlDb
import net.zetetic.database.sqlcipher.SQLiteDatabase

/** [SqlDb] auf SQLCipher (ADR-028). Verschachtelte Transaktionen unterstützt SQLiteDatabase selbst. */
class SqlCipherDb(val raw: SQLiteDatabase) : SqlDb {

    override fun execute(sql: String, vararg args: Any?) {
        if (args.isEmpty()) raw.execSQL(sql) else raw.execSQL(sql, args.map(::bindable).toTypedArray())
    }

    override fun <T> query(sql: String, vararg args: Any?, row: (SqlDb.Row) -> T): List<T> =
        raw.rawQuery(sql, *args.map(::bindable).toTypedArray()).use { c ->
            val r = object : SqlDb.Row {
                override fun string(index: Int): String? = if (c.isNull(index)) null else c.getString(index)
                override fun long(index: Int): Long? = if (c.isNull(index)) null else c.getLong(index)
                override fun double(index: Int): Double? = if (c.isNull(index)) null else c.getDouble(index)
            }
            buildList { while (c.moveToNext()) add(row(r)) }
        }

    override fun <T> transaction(block: () -> T): T {
        raw.beginTransaction()
        try {
            val result = block()
            raw.setTransactionSuccessful()
            return result
        } finally {
            raw.endTransaction()
        }
    }

    private fun bindable(a: Any?): Any? = when (a) {
        is Int -> a.toLong()
        is Float -> a.toDouble()
        is Boolean -> if (a) 1L else 0L
        else -> a
    }
}
