package de.vera.app.data

import android.content.Context
import de.vera.app.memory.DbKeyManager
import de.vera.core.model.CharacterId
import de.vera.core.storage.ChatHistoryCodec
import de.vera.memory.ChatRepository
import de.vera.memory.CharacterRecord
import de.vera.memory.MemoryRepository
import de.vera.memory.Schema
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import net.zetetic.database.sqlcipher.SQLiteConnection
import net.zetetic.database.sqlcipher.SQLiteDatabase
import net.zetetic.database.sqlcipher.SQLiteDatabaseHook
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Die verschlüsselte App-Datenbank (ADR-028): Charaktere, Verläufe, Gedächtnis.
 * Alle Zugriffe laufen über [io] (ein Thread), damit Transaktionen nie zwischen Threads springen.
 */
class VeraDatabase(private val context: Context) {

    data class Handle(val db: SqlCipherDb, val chat: ChatRepository, val memory: MemoryRepository, val style: de.vera.memory.StyleRepository, val relationship: de.vera.memory.RelationshipRepository, val mood: de.vera.memory.MoodRepository, val diary: de.vera.memory.DiaryRepository)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val io: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)

    private val mutex = Mutex()
    @Volatile private var handle: Handle? = null

    /** Hinweis für die Einstellungen, falls eine unlesbare Datenbank beiseitegelegt werden musste. */
    @Volatile var notice: String? = null
        private set

    val file: File get() = context.getDatabasePath(NAME)
    val keys = DbKeyManager(context)

    suspend fun get(): Handle = handle ?: mutex.withLock { handle ?: withContext(io) { open().also { handle = it } } }

    /** Führt [block] auf dem Datenbank-Thread aus. */
    suspend fun <T> use(block: (Handle) -> T): T { val h = get(); return withContext(io) { block(h) } }

    /** Vor Sicherung: WAL in die Hauptdatei schreiben, damit die Kopie vollständig ist. */
    suspend fun checkpoint() = use { it.db.query("PRAGMA wal_checkpoint(TRUNCATE)") { r -> r.long(0) } }

    /** Vor Wiederherstellung: Datenbank schließen, damit die Dateien ersetzt werden können. */
    suspend fun close() = mutex.withLock {
        withContext(io) { handle?.db?.raw?.close(); handle = null }
    }

    private fun open(): Handle {
        System.loadLibrary("sqlcipher")
        file.parentFile?.mkdirs()
        val raw = openOrSetAside()
        val db = SqlCipherDb(raw)
        Schema.migrate(db)
        val chat = ChatRepository(db)
        val memory = MemoryRepository(db)
        seed(chat)
        return Handle(db, chat, memory, de.vera.memory.StyleRepository(db), de.vera.memory.RelationshipRepository(db), de.vera.memory.MoodRepository(db), de.vera.memory.DiaryRepository(db))
    }

    /**
     * Öffnet die Datenbank. Beiseitegelegt wird sie nur noch, wenn SQLCipher sicher meldet, dass der Schlüssel
     * nicht passt („file is not a database“, z. B. nach Neuinstallation ohne Sicherung). Alle anderen Fehler
     * (Datei gesperrt, Speicher voll, Keystore kurz nicht erreichbar …) werden bis zu dreimal wiederholt und dann
     * gemeldet, ohne die Datei anzufassen. Vorher (bis Build 77) wurde bei jedem Fehler eine neue Datenbank angelegt.
     */
    private fun openOrSetAside(): SQLiteDatabase {
        var last: Throwable? = null
        repeat(3) { attempt ->
            try {
                return openWithKey()
            } catch (t: Throwable) {
                last = t
                if (!file.exists()) throw t
                if (isWrongKey(t)) {
                    val aside = setAside()
                    notice = "Die bisherige Datenbank passt nicht zum Schlüssel (${t.message}) und wurde als ${aside.name} beiseitegelegt. VERA hat eine neue angelegt."
                    return openWithKey()
                }
                Thread.sleep(300L * (attempt + 1))
            }
        }
        val t = last!!
        notice = "Die Datenbank ließ sich gerade nicht öffnen (${t.javaClass.simpleName}: ${t.message}). Sie wurde nicht verändert. Bitte VERA neu starten."
        throw t
    }

    private fun isWrongKey(t: Throwable): Boolean {
        val m = generateSequence(t) { it.cause }.mapNotNull { it.message?.lowercase() }.joinToString(" | ")
        return "file is not a database" in m || "code 26" in m || "sqlite_notadb" in m
    }

    /** Legt die Datei samt WAL beiseite (die WAL enthält die jüngsten Änderungen und darf nicht verloren gehen). */
    private fun setAside(): File {
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
        val aside = File(file.parentFile, "vera-unlesbar-$stamp.db")
        file.renameTo(aside)
        File(file.path + "-wal").let { if (it.exists()) it.renameTo(File(aside.path + "-wal")) }
        File(file.path + "-shm").delete()
        return aside
    }

    /** Beiseitegelegte Datenbanken (neueste zuerst), z. B. „vera-unlesbar-20261209-152311.db“. */
    fun setAsideFiles(): List<File> =
        file.parentFile?.listFiles { f -> f.name.startsWith("vera-unlesbar-") && f.name.endsWith(".db") }.orEmpty().sortedByDescending { it.name }

    /**
     * Holt eine beiseitegelegte Datenbank zurück: zuerst Probe-Öffnen mit dem aktuellen Schlüssel, dann Tausch.
     * Die aktuelle Datenbank wird nicht gelöscht, sondern als „vera-ersetzt-…“ aufgehoben.
     * Gibt die Zahl der Nachrichten in der zurückgeholten Datei zurück. Danach muss die App neu starten.
     */
    suspend fun restoreSetAside(aside: File): Long = mutex.withLock {
        withContext(io) {
            System.loadLibrary("sqlcipher")
            val messages = probe(aside)
            handle?.db?.raw?.close(); handle = null
            val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
            val replaced = File(file.parentFile, "vera-ersetzt-$stamp.db")
            if (file.exists()) file.renameTo(replaced)
            File(file.path + "-wal").let { if (it.exists()) it.renameTo(File(replaced.path + "-wal")) }
            File(file.path + "-shm").delete()
            aside.renameTo(file)
            File(aside.path + "-wal").let { if (it.exists()) it.renameTo(File(file.path + "-wal")) }
            File(aside.path + "-shm").delete()
            notice = null
            messages
        }
    }

    /** Öffnet eine Datei probeweise mit dem aktuellen Schlüssel und zählt die Nachrichten; wirft, wenn es nicht geht. */
    private fun probe(f: File): Long {
        val key = keys.getOrCreate().key
        val password = "x'${key.joinToString("") { "%02x".format(it) }}'".toByteArray()
        key.fill(0)
        val db = SQLiteDatabase.openDatabase(f.path, password, null, SQLiteDatabase.OPEN_READWRITE, null, null)
        password.fill(0)
        return try {
            db.rawQuery("SELECT count(*) FROM messages", arrayOf<String>()).use { it.moveToFirst(); it.getLong(0) }
        } finally { db.close() }
    }

    private fun openWithKey(): SQLiteDatabase {
        val key = keys.getOrCreate().key
        val password = "x'${key.joinToString("") { "%02x".format(it) }}'".toByteArray()
        key.fill(0)
        val hook = object : SQLiteDatabaseHook {
            override fun preKey(connection: SQLiteConnection) = Unit
            override fun postKey(connection: SQLiteConnection) {
                // Gelöschte Inhalte auf der Platte überschreiben (E2), für jede Verbindung.
                connection.executeForLong("PRAGMA secure_delete = ON", null, null)
            }
        }
        val db = SQLiteDatabase.openOrCreateDatabase(file, password, null, null, hook)
        password.fill(0)
        db.rawQuery("SELECT count(*) FROM sqlite_master", arrayOf<String>()).use { it.moveToFirst() }
        db.setForeignKeyConstraintsEnabled(true)
        db.enableWriteAheadLogging()
        return db
    }

    /** Erststart: Standardcharakter VERA anlegen und den alten JSON-Verlauf übernehmen. */
    private fun seed(chat: ChatRepository) {
        if (chat.characters().isNotEmpty()) return
        val legacyAvatar = File(context.filesDir, "avatar/avatar.png")
        val avatarName = if (legacyAvatar.exists()) {
            val target = File(context.filesDir, "avatars/${CharacterId.VERA_DEFAULT.value}.png")
            target.parentFile?.mkdirs()
            if (legacyAvatar.renameTo(target)) target.name else null
        } else null
        chat.upsertCharacter(
            CharacterRecord(
                id = CharacterId.VERA_DEFAULT,
                name = "VERA",
                description = DEFAULT_DESCRIPTION,
                userAddress = null,
                avatarFile = avatarName,
                age = 27,
                sortOrder = 0,
            ),
        )
        val legacy = File(context.filesDir, "chat/verlauf.json")
        if (legacy.exists()) {
            ChatHistoryCodec.decode(legacy.readText())?.let { stored ->
                val conv = chat.newConversation(CharacterId.VERA_DEFAULT, stored.kind.ifBlank { "COMPANION" }, stored.scene)
                stored.messages.forEach { m -> chat.appendMessage(conv.conversationId, if (m.role.name == "USER") "USER" else "ASSISTANT", m.text) }
            }
            legacy.delete()
        }
    }

    companion object {
        const val NAME = "vera.db"
        const val DEFAULT_DESCRIPTION = "Du bist verspielt, humorvoll, charmant, selbstbewusst, liebevoll, leicht frech und aufmerksam; " +
            "gesprächig, aber nicht aufdringlich."
    }
}
