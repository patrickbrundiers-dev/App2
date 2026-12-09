package de.vera.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import de.vera.core.model.CharacterId
import de.vera.memory.CharacterRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Charaktere mit eigenem Bild, Profil, Verlauf und Gedächtnis (Wunsch Patrick 2026-12-08).
 * Bilder liegen unter `files/avatars/<id>.png` und werden mitgesichert.
 */
class Characters(private val context: Context, private val database: VeraDatabase) {

    private val prefs = context.getSharedPreferences("vera_ui", Context.MODE_PRIVATE)

    private val _list = MutableStateFlow<List<CharacterRecord>>(emptyList())
    val list: StateFlow<List<CharacterRecord>> = _list.asStateFlow()

    private val _activeId = MutableStateFlow(CharacterId(prefs.getString(KEY_ACTIVE, null) ?: CharacterId.VERA_DEFAULT.value))
    val activeId: StateFlow<CharacterId> = _activeId.asStateFlow()

    /** Geladene Avatarbilder nach Charakter. */
    private val _avatars = MutableStateFlow<Map<CharacterId, Bitmap>>(emptyMap())
    val avatars: StateFlow<Map<CharacterId, Bitmap>> = _avatars.asStateFlow()

    private val dir get() = File(context.filesDir, "avatars").apply { mkdirs() }

    /** Zusätzliche Bilder je Gesichtsausdruck (Vorschlag 5): `files/avatars/<id>__<ausdruck>.png`. */
    private val _expressions = MutableStateFlow<Map<CharacterId, Map<Expression, Bitmap>>>(emptyMap())
    val expressions: StateFlow<Map<CharacterId, Map<Expression, Bitmap>>> = _expressions.asStateFlow()

    private fun expressionFile(id: CharacterId, e: Expression) = File(dir, "${id.value}__${e.key}.png")

    suspend fun importExpression(id: CharacterId, e: Expression, uri: Uri): Boolean {
        val bitmap = withContext(Dispatchers.IO) { decodeScaled(uri, EXPRESSION_EDGE) } ?: return false
        withContext(Dispatchers.IO) { expressionFile(id, e).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        _expressions.update { all -> all + (id to ((all[id] ?: emptyMap()) + (e to bitmap))) }
        return true
    }

    suspend fun removeExpression(id: CharacterId, e: Expression) {
        withContext(Dispatchers.IO) { expressionFile(id, e).delete() }
        _expressions.update { all -> all + (id to ((all[id] ?: emptyMap()) - e)) }
    }

    fun active(): CharacterRecord? = _list.value.firstOrNull { it.id == _activeId.value } ?: _list.value.firstOrNull()

    suspend fun refresh() {
        val all = database.use { it.chat.characters() }
        _list.value = all
        if (all.none { it.id == _activeId.value } && all.isNotEmpty()) select(all.first().id)
        withContext(Dispatchers.IO) {
            val loaded = all.mapNotNull { c ->
                val f = c.avatarFile?.let { File(dir, it) }?.takeIf { it.exists() } ?: return@mapNotNull null
                val cached = _avatars.value[c.id]
                c.id to (cached ?: BitmapFactory.decodeFile(f.absolutePath) ?: return@mapNotNull null)
            }.toMap()
            _avatars.value = loaded
            _expressions.value = all.associate { c ->
                c.id to Expression.entries.mapNotNull { e ->
                    val f = expressionFile(c.id, e)
                    if (!f.exists()) null else (_expressions.value[c.id]?.get(e) ?: BitmapFactory.decodeFile(f.absolutePath))?.let { e to it }
                }.toMap()
            }
        }
    }

    fun select(id: CharacterId) {
        _activeId.value = id
        prefs.edit().putString(KEY_ACTIVE, id.value).apply()
    }

    /** Neuer Charakter mit Vorgaben; wird erst mit [save] dauerhaft. */
    fun draft(): CharacterRecord = CharacterRecord(
        id = CharacterId("c-" + UUID.randomUUID().toString().take(8)),
        name = "",
        description = "",
        userAddress = null,
        avatarFile = null,
        age = null,
        sortOrder = (_list.value.maxOfOrNull { it.sortOrder } ?: 0) + 1,
    )

    suspend fun save(c: CharacterRecord) {
        database.use { it.chat.upsertCharacter(c) }
        refresh()
    }

    /** Löscht Charakter, Verlauf, Gedächtnis und Bild. */
    suspend fun delete(id: CharacterId) {
        val c = _list.value.firstOrNull { it.id == id }
        database.use { it.chat.deleteCharacter(id) }
        withContext(Dispatchers.IO) {
            c?.avatarFile?.let { File(dir, it).delete() }
            Expression.entries.forEach { expressionFile(id, it).delete() }
        }
        _avatars.update { it - id }
        _expressions.update { it - id }
        refresh()
    }

    /** Bild über die Dateiauswahl übernehmen: verkleinert, als PNG im privaten Speicher. */
    suspend fun importAvatar(id: CharacterId, uri: Uri): Boolean {
        val bitmap = withContext(Dispatchers.IO) { decodeScaled(uri) } ?: return false
        val name = "${id.value}.png"
        withContext(Dispatchers.IO) { File(dir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        _avatars.update { it + (id to bitmap) }
        _list.value.firstOrNull { it.id == id }?.let { save(it.copy(avatarFile = name)) }
        return true
    }

    suspend fun removeAvatar(id: CharacterId) {
        val c = _list.value.firstOrNull { it.id == id } ?: return
        withContext(Dispatchers.IO) { c.avatarFile?.let { File(dir, it).delete() } }
        _avatars.update { it - id }
        save(c.copy(avatarFile = null))
    }

    private fun decodeScaled(uri: Uri, maxEdge: Int = MAX_EDGE): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxEdge) sample *= 2
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
    }

    private companion object {
        const val KEY_ACTIVE = "active_character"
        const val MAX_EDGE = 1536
        const val EXPRESSION_EDGE = 1024
    }
}
