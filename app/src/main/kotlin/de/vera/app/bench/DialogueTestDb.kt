package de.vera.app.bench

import android.content.Context
import de.vera.app.data.SqlCipherDb
import de.vera.bench.DialogueDatabase
import de.vera.memory.SqlDb
import net.zetetic.database.sqlcipher.SQLiteDatabase
import java.io.File
import java.security.SecureRandom

/**
 * Testdatenbank für den Dialogtest §16 (Phase 3): verschlüsselt, im Cache, mit Zufallsschlüssel nur im Speicher.
 * Berührt die echte VERA-Datenbank nie. Neu öffnen = App-Neustart im Test; [wipe] löscht alle Dateien.
 */
class DialogueTestDb(context: Context) : DialogueDatabase {
    private val dir = File(context.cacheDir, "dialog-test")
    private val file = File(dir, "dialog.db")
    private val key: ByteArray = ByteArray(32).also { SecureRandom().nextBytes(it) }
        .let { k -> "x'${k.joinToString("") { "%02x".format(it) }}'".toByteArray() }

    override fun open(): SqlDb {
        System.loadLibrary("sqlcipher")
        dir.mkdirs()
        val raw = SQLiteDatabase.openOrCreateDatabase(file, key, null, null, null)
        raw.rawExecSQL("PRAGMA foreign_keys = ON")
        return SqlCipherDb(raw)
    }

    override fun close(db: SqlDb) {
        (db as? SqlCipherDb)?.raw?.close()
    }

    override fun wipe() {
        dir.listFiles()?.forEach { it.delete() }
    }
}
