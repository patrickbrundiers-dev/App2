package de.vera.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import de.vera.core.model.CharacterId
import de.vera.character.CharacterSettings
import de.vera.character.ImportResult
import de.vera.character.ProfileCodec
import de.vera.memory.CharacterRecord
import de.vera.memory.CharacterSettingsRepository
import de.vera.memory.toPortable
import de.vera.core.storage.ImageFileStore
import de.vera.core.storage.ImageImportError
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
 * Bilder liegen unter `files/avatars/<id>.png` bzw. `<id>.jpg` (Bildimport 2.0) und werden mitgesichert.
 */
class Characters(
    private val context: Context,
    private val database: VeraDatabase,
    private val importer: ImageImporter,
) {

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

    /** Stimmungsbild übernehmen (Bildimport 2.0): PNG, höchstens [EXPRESSION_EDGE] Pixel, atomar geschrieben. */
    suspend fun importExpression(id: CharacterId, e: Expression, uri: Uri): ImageResult = withContext(Dispatchers.IO) {
        when (val r = importer.decode(ImageImporter.Input.FromUri(uri), EXPRESSION_EDGE, "ausdruck")) {
            is ImageImporter.Outcome.Failed -> ImageResult(r.error, importer.lastShort)
            is ImageImporter.Outcome.Ok -> {
                val w = ImageFileStore.writeAtomically(expressionFile(id, e)) { r.bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                if (w is ImageFileStore.WriteResult.Failed) {
                    importer.logStep("ausdruck", w.error, w.cause)
                    ImageResult(w.error, w.cause)
                } else {
                    _expressions.update { all -> all + (id to ((all[id] ?: emptyMap()) + (e to r.bitmap))) }
                    ImageResult.OK
                }
            }
        }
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

    // ------------------------------------------------------------ Charaktereditor 2.0 (ADR-038)

    suspend fun settings(id: CharacterId): CharacterSettings = database.use { it.characterSettings.get(id) }

    /** Speichert Profil und Einstellungen zusammen und legt eine Version ab (letzte 10 bleiben). */
    suspend fun saveAll(c: CharacterRecord, settings: CharacterSettings) {
        database.use { h ->
            h.db.transaction {
                h.chat.upsertCharacter(c)
                h.characterSettings.save(c.id, settings, versionLabel = "Gespeichert", character = c)
            }
        }
        refresh()
    }

    suspend fun versions(id: CharacterId): List<CharacterSettingsRepository.Version> = database.use { it.characterSettings.versions(id) }

    suspend fun restoreVersion(id: CharacterId, versionId: Long): Boolean {
        val ok = database.use { h -> h.characterSettings.restore(id, versionId, h.chat) }
        refresh()
        return ok
    }

    /** Legt eine mitgelieferte Figur als neue Figur an; bestehende Figuren bleiben unverändert. */
    suspend fun addBuiltIn(figure: de.vera.character.BuiltInFigures.Figure): CharacterId {
        val newId = draft().id
        val order = (_list.value.maxOfOrNull { it.sortOrder } ?: 0) + 1
        database.use { h -> de.vera.memory.BuiltInSetup(h.db, h.chat, h.characterSettings, h.roles).install(figure, newId, order) }
        refresh()
        return newId
    }

    /** Legt ein mitgeliefertes Paar (Mara und Daniel) neu an, mit Partnerschaft im Rollennetz. Gibt die erste Figur zurück. */
    suspend fun addBuiltInPair(a: de.vera.character.BuiltInFigures.Figure, b: de.vera.character.BuiltInFigures.Figure): CharacterId {
        val aId = draft().id
        val bId = generateSequence { draft().id }.first { it != aId }
        val order = (_list.value.maxOfOrNull { it.sortOrder } ?: 0) + 1
        database.use { h -> de.vera.memory.BuiltInSetup(h.db, h.chat, h.characterSettings, h.roles).installPair(a, aId, b, bId, order) }
        refresh()
        return aId
    }

    /** Kopie ohne Bild, Verlauf, Gedächtnis und Beziehung. */
    suspend fun duplicate(id: CharacterId): CharacterId? {
        val source = _list.value.firstOrNull { it.id == id } ?: return null
        val newId = draft().id
        val order = (_list.value.maxOfOrNull { it.sortOrder } ?: 0) + 1
        val ok = database.use { h -> h.characterSettings.duplicate(id, newId, "${source.name} (Kopie)".take(60), order, h.chat) }
        refresh()
        return newId.takeIf { ok }
    }

    /** Exportiert eine Figur als „.vera-figur“ (ohne Gedächtnis, Verlauf, Bilder und 18+-Bereich). */
    suspend fun export(id: CharacterId, uri: Uri): Boolean {
        val c = _list.value.firstOrNull { it.id == id } ?: return false
        val text = ProfileCodec.encode(c.toPortable(settings(id)))
        return withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) } != null }.getOrDefault(false)
        }
    }

    /** Liest eine Importdatei, ohne etwas zu speichern (Charakter-System 4.0: erst Vorschau, dann bestätigen). */
    suspend fun readImport(uri: Uri): ImportResult {
        val text = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    // Ein Byte mehr lesen als erlaubt: so wird eine zu große Datei erkannt statt still abgeschnitten.
                    val bytes = ByteArray(MAX_IMPORT_BYTES + 1)
                    var n = 0
                    while (n < bytes.size) { val r = input.read(bytes, n, bytes.size - n); if (r < 0) break; n += r }
                    if (n > MAX_IMPORT_BYTES) null else bytes.copyOf(n).decodeToString()
                }
            }.getOrNull()
        } ?: return ImportResult.Failed("Die Datei ließ sich nicht lesen oder ist zu groß (höchstens 256 KB).")
        return ProfileCodec.decode(text)
    }

    /** Speichert einen gelesenen Import: als neue Figur oder, mit [replace], als Aktualisierung (alter Stand bleibt als Version). */
    suspend fun commitImport(character: de.vera.character.PortableCharacter, replace: CharacterId? = null): CharacterId? {
        val id = if (replace != null) {
            replace.takeIf { database.use { h -> h.characterSettings.replaceFrom(replace, character, h.chat) } }
        } else {
            val newId = draft().id
            val order = (_list.value.maxOfOrNull { it.sortOrder } ?: 0) + 1
            database.use { h -> h.characterSettings.create(newId, character, order, h.chat) }
            newId
        }
        refresh()
        return id
    }

    // ------------------------------------------------------------ Charakter-Zentrale 3.0: eigene Vorlagen

    private val templatesFile get() = File(context.filesDir, "eigene_vorlagen.json")
    private val _templates = MutableStateFlow<List<de.vera.character.OwnTemplate>>(emptyList())
    val templates: StateFlow<List<de.vera.character.OwnTemplate>> = _templates.asStateFlow()

    suspend fun loadTemplates() {
        _templates.value = withContext(Dispatchers.IO) {
            runCatching { de.vera.character.OwnTemplates.decode(templatesFile.readText()) }.getOrDefault(emptyList())
        }
    }

    /** Speichert die Einstellungen als eigene Vorlage. false, wenn schon [de.vera.character.OwnTemplates.MAX] da sind. */
    suspend fun saveTemplate(name: String, settings: CharacterSettings): Boolean {
        loadTemplates()
        if (_templates.value.size >= de.vera.character.OwnTemplates.MAX) return false
        val t = de.vera.character.OwnTemplate(UUID.randomUUID().toString(), name.trim().take(de.vera.character.OwnTemplates.MAX_NAME), System.currentTimeMillis(), settings)
        writeTemplates(_templates.value + t)
        return true
    }

    suspend fun deleteTemplate(id: String) {
        loadTemplates()
        writeTemplates(_templates.value.filter { it.id != id })
    }

    private suspend fun writeTemplates(list: List<de.vera.character.OwnTemplate>) {
        withContext(Dispatchers.IO) {
            val tmp = File(context.filesDir, "eigene_vorlagen.json.tmp")
            tmp.writeText(de.vera.character.OwnTemplates.encode(list))
            tmp.renameTo(templatesFile)
        }
        _templates.value = list
    }

    /** Was zu dieser Figur gespeichert ist (Speicherübersicht im Bereich „Profil und Daten“). */
    data class Storage(val memories: Int, val diary: Int, val feedback: Int, val versions: Int)

    suspend fun storage(id: CharacterId): Storage = database.use { h ->
        Storage(h.memory.list(id).size, h.diary.list(id).size, h.style.count(id), h.characterSettings.versions(id).size)
    }

    /** Löscht Charakter, Verlauf, Gedächtnis und Bild. */
    suspend fun delete(id: CharacterId) {
        val c = _list.value.firstOrNull { it.id == id }
        database.use { it.chat.deleteCharacter(id) }
        withContext(Dispatchers.IO) {
            // Szenario 1.0 Paket 3: Initiative-Gedächtnis der Figur (ChatViewModel, vera_initiative).
            context.getSharedPreferences("vera_initiative", android.content.Context.MODE_PRIVATE).edit().remove(id.value).apply()
            c?.avatarFile?.let { File(dir, it).delete() }
            Expression.entries.forEach { expressionFile(id, it).delete() }
            // Galerie der Figur (Gallery, files/galerie/<id>/)
            File(File(context.filesDir, "galerie"), ImageFileStore.safeName(id.value)).deleteRecursively()
        }
        _avatars.update { it - id }
        _expressions.update { it - id }
        refresh()
    }

    /** Profilbild über die Bildauswahl übernehmen (Bildimport 2.0). */
    suspend fun importAvatar(id: CharacterId, uri: Uri): ImageResult = importAvatarFrom(id, ImageImporter.Input.FromUri(uri))

    /** Ein Galeriebild als Profilbild verwenden (Bildimport 2.0, P8). Die Galerie bleibt unverändert. */
    suspend fun importAvatarFromGallery(id: CharacterId, file: File): ImageResult = importAvatarFrom(id, ImageImporter.Input.FromFile(file))

    /**
     * Lesen, prüfen, verkleinern; mit Transparenz als PNG, sonst als JPEG unter `files/avatars/<id>.png|.jpg`.
     * Erst wenn Datei und Datenbankeintrag stehen, wird das alte Bild entfernt.
     */
    private suspend fun importAvatarFrom(id: CharacterId, input: ImageImporter.Input): ImageResult {
        val c = _list.value.firstOrNull { it.id == id } ?: return ImageResult(ImageImportError.DATABASE_FAILED, "no-character")
        val r = withContext(Dispatchers.IO) { importer.decode(input, MAX_EDGE, "profilbild") }
        if (r is ImageImporter.Outcome.Failed) return ImageResult(r.error, importer.lastShort)
        val bitmap = (r as ImageImporter.Outcome.Ok).bitmap
        val alpha = bitmap.hasAlpha()
        val name = id.value + if (alpha) ".png" else ".jpg"
        val target = File(dir, name)
        val w = withContext(Dispatchers.IO) {
            ImageFileStore.writeAtomically(target) {
                if (alpha) bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) else bitmap.compress(Bitmap.CompressFormat.JPEG, AVATAR_JPEG_QUALITY, it)
            }
        }
        if (w is ImageFileStore.WriteResult.Failed) {
            importer.logStep("profilbild", w.error, w.cause)
            return ImageResult(w.error, w.cause)
        }
        val old = c.avatarFile
        try {
            save(c.copy(avatarFile = name))
        } catch (e: Exception) {
            if (old != name) withContext(Dispatchers.IO) { target.delete() }
            importer.logStep("profilbild", ImageImportError.DATABASE_FAILED, e.javaClass.simpleName)
            return ImageResult(ImageImportError.DATABASE_FAILED, e.javaClass.simpleName)
        }
        // Altes Bild nur löschen, wenn es eindeutig zu dieser Figur gehört (<id>.png/.jpg) und nicht das neue ist.
        if (old != null && old != name && old.startsWith(id.value + ".")) withContext(Dispatchers.IO) { File(dir, old).delete() }
        _avatars.update { it + (id to bitmap) }
        return ImageResult.OK
    }

    suspend fun removeAvatar(id: CharacterId) {
        val c = _list.value.firstOrNull { it.id == id } ?: return
        withContext(Dispatchers.IO) { c.avatarFile?.let { File(dir, it).delete() } }
        _avatars.update { it - id }
        save(c.copy(avatarFile = null))
    }

    private companion object {
        const val KEY_ACTIVE = "active_character"
        const val MAX_EDGE = 1536
        const val EXPRESSION_EDGE = 1024
        const val AVATAR_JPEG_QUALITY = 92
        const val MAX_IMPORT_BYTES = 256 * 1024
    }
}
