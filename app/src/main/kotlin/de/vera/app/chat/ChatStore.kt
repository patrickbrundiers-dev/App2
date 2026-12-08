package de.vera.app.chat

import android.content.Context
import de.vera.core.storage.ChatHistoryCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Speichert den aktuellen Chatverlauf im privaten App-Speicher (Übergang bis zur verschlüsselten
 * Datenbank in Gedächtnis Phase B). Wird von der Sicherung mit erfasst.
 */
class ChatStore(context: Context) {
    private val file = File(context.filesDir, "chat/verlauf.json")
    private val mutex = Mutex()

    suspend fun load(): ChatHistoryCodec.Stored? = withContext(Dispatchers.IO) {
        mutex.withLock { if (file.exists()) ChatHistoryCodec.decode(file.readText()) else null }
    }

    suspend fun save(stored: ChatHistoryCodec.Stored) = withContext(Dispatchers.IO) {
        mutex.withLock {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, "verlauf.json.tmp")
            tmp.writeText(ChatHistoryCodec.encode(stored))
            if (!tmp.renameTo(file)) { tmp.copyTo(file, overwrite = true); tmp.delete() }
        }
    }
}
