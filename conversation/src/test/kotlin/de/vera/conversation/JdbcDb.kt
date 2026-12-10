package de.vera.conversation

import de.vera.memory.SqlDb

import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement

/** Test-Adapter: echtes SQLite (mit FTS5) über JDBC, im Arbeitsspeicher. */
class JdbcDb(url: String = "jdbc:sqlite::memory:") : SqlDb, AutoCloseable {
    val conn: Connection = DriverManager.getConnection(url).apply {
        createStatement().use { it.execute("PRAGMA foreign_keys = ON") }
        createStatement().use { it.execute("PRAGMA secure_delete = ON") }
    }
    private var depth = 0

    private fun prepare(sql: String, args: Array<out Any?>): PreparedStatement =
        conn.prepareStatement(sql).apply { args.forEachIndexed { i, a -> setObject(i + 1, a) } }

    override fun execute(sql: String, vararg args: Any?) {
        prepare(sql, args).use { it.execute() }
    }

    override fun <T> query(sql: String, vararg args: Any?, row: (SqlDb.Row) -> T): List<T> =
        prepare(sql, args).use { st ->
            st.executeQuery().use { rs ->
                val r = object : SqlDb.Row {
                    override fun string(index: Int) = rs.getString(index + 1)
                    override fun long(index: Int) = rs.getLong(index + 1).takeUnless { rs.wasNull() }
                    override fun double(index: Int) = rs.getDouble(index + 1).takeUnless { rs.wasNull() }
                }
                buildList { while (rs.next()) add(row(r)) }
            }
        }

    override fun <T> transaction(block: () -> T): T {
        if (depth > 0) { depth++; try { return block() } finally { depth-- } }
        conn.autoCommit = false
        depth = 1
        try {
            val r = block()
            conn.commit()
            return r
        } catch (t: Throwable) {
            conn.rollback()
            throw t
        } finally {
            depth = 0
            conn.autoCommit = true
        }
    }

    override fun close() = conn.close()
}
