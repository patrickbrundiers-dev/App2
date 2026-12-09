package de.vera.core.storage

import de.vera.core.model.ChatMessage
import de.vera.core.model.ChatRole
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BackupArchiveTest {
    private fun tmp() = Files.createTempDirectory("vera").toFile()

    private fun sample(dir: File) {
        File(dir, "files/avatar").mkdirs(); File(dir, "files/avatar/avatar.png").writeText("BILD")
        File(dir, "files/chat").mkdirs(); File(dir, "files/chat/verlauf.json").writeText("{}")
        File(dir, "files/models").mkdirs(); File(dir, "files/models/big.litertlm").writeText("MODELL")
        File(dir, "files/models/models.json").writeText("[]")
        File(dir, "files/x.part").writeText("halb")
        File(dir, "databases").mkdirs(); File(dir, "databases/vera.db").writeText("DB")
    }

    private fun export(dir: File, pw: String? = null): ByteArray =
        ByteArrayOutputStream().also { BackupArchive.export(dir, it, "1.0", "2026-12-08", pw?.toCharArray()) }.toByteArray()

    @Test fun roundtrip_restores_data_and_keeps_models() {
        val a = tmp(); sample(a)
        val bytes = export(a)
        val b = tmp()
        File(b, "files/models").mkdirs(); File(b, "files/models/neu.litertlm").writeText("NEU")
        File(b, "files/alt.txt").apply { parentFile.mkdirs(); writeText("alt") }
        val s = BackupArchive.restore(b, ByteArrayInputStream(bytes))
        assertEquals(3, s.files)
        assertEquals("BILD", File(b, "files/avatar/avatar.png").readText())
        assertEquals("DB", File(b, "databases/vera.db").readText())
        assertEquals("NEU", File(b, "files/models/neu.litertlm").readText(), "Modelle bleiben erhalten")
        assertFalse(File(b, "files/models/big.litertlm").exists(), "Modelle werden nicht gesichert")
        assertFalse(File(b, "files/x.part").exists())
        assertFalse(File(b, "files/alt.txt").exists(), "alte Daten werden ersetzt")
        assertFalse(File(b, "files/restore-tmp").exists())
    }

    @Test fun extras_roundtrip_and_invalid_names_rejected() {
        val a = tmp(); sample(a)
        val key = ByteArray(32) { it.toByte() }
        val bytes = ByteArrayOutputStream().also {
            BackupArchive.export(a, it, "1.0", "2026-12-08", "pw".toCharArray(), extras = mapOf("db_key" to key))
        }.toByteArray()
        val s = BackupArchive.restore(tmp(), ByteArrayInputStream(bytes), "pw".toCharArray())
        assertTrue(s.extras["db_key"]!!.contentEquals(key))
        assertEquals(3, s.files)
        assertFailsWith<IllegalArgumentException> {
            BackupArchive.export(a, ByteArrayOutputStream(), "1.0", "x", null, extras = mapOf("../x" to key))
        }
    }

    @Test fun encrypted_roundtrip_and_wrong_password() {
        val a = tmp(); sample(a)
        val bytes = export(a, "geheim")
        assertTrue(BackupArchive.isEncrypted(bytes))
        assertFalse(String(bytes, Charsets.ISO_8859_1).contains("BILD"))
        val b = tmp()
        assertFailsWith<BackupArchive.BackupException> { BackupArchive.restore(b, ByteArrayInputStream(bytes)) }
        assertFailsWith<BackupArchive.BackupException> { BackupArchive.restore(b, ByteArrayInputStream(bytes), "falsch".toCharArray()) }
        BackupArchive.restore(b, ByteArrayInputStream(bytes), "geheim".toCharArray())
        assertEquals("BILD", File(b, "files/avatar/avatar.png").readText())
    }

    private fun zip(vararg entries: Pair<String, String>): ByteArray = ByteArrayOutputStream().also { bo ->
        ZipOutputStream(bo).use { z -> entries.forEach { (n, c) -> z.putNextEntry(ZipEntry(n)); z.write(c.toByteArray()); z.closeEntry() } }
    }.toByteArray()

    private val manifest = """{"format":"vera-sicherung","formatVersion":1}"""

    @Test fun rejects_path_traversal_and_keeps_existing_data() {
        val b = tmp(); File(b, "files").mkdirs(); File(b, "files/keep.txt").writeText("bleibt")
        val evil = zip("manifest.json" to manifest, "data/files/../../boese.txt" to "x")
        assertFailsWith<BackupArchive.BackupException> { BackupArchive.restore(b, ByteArrayInputStream(evil)) }
        assertEquals("bleibt", File(b, "files/keep.txt").readText())
        assertFalse(File(b.parentFile, "boese.txt").exists())
    }

    @Test fun rejects_foreign_and_newer_files() {
        val b = tmp()
        assertFailsWith<BackupArchive.BackupException> { BackupArchive.restore(b, ByteArrayInputStream(zip("data/files/a" to "x"))) }
        assertFailsWith<BackupArchive.BackupException> {
            BackupArchive.restore(b, ByteArrayInputStream(zip("manifest.json" to """{"format":"vera-sicherung","formatVersion":99}""")))
        }
        assertFailsWith<BackupArchive.BackupException> { BackupArchive.restore(b, ByteArrayInputStream(zip("data/files/models/m.gguf" to "x", "manifest.json" to manifest))) }
    }

    @Test fun chat_codec_roundtrip_skips_broken_entries() {
        val s = ChatHistoryCodec.Stored("COMPANION", "", listOf(ChatMessage(ChatRole.USER, "Hallo „du“\n*winkt*"), ChatMessage(ChatRole.VERA, "Hi")))
        assertEquals(s, ChatHistoryCodec.decode(ChatHistoryCodec.encode(s)))
        val broken = """{"messages":[{"role":"ALIEN","text":"x"},{"role":"USER","text":"ok"}]}"""
        assertEquals(listOf(ChatMessage(ChatRole.USER, "ok")), ChatHistoryCodec.decode(broken)!!.messages)
        assertEquals(null, ChatHistoryCodec.decode("kein json"))
    }

    @Test fun large_reimportable_files_are_not_backed_up() {
        for (p in listOf("files/models/a.litertlm", "files/voices/lila/model.onnx", "files/stt/encoder.onnx", "files/espeak-ng-data/de_dict", "files/voices"))
            kotlin.test.assertTrue(BackupArchive.isExcluded(p), p)
        for (p in listOf("files/avatars/vera.png", "databases/vera.db", "files/voicesnotes.txt"))
            kotlin.test.assertFalse(BackupArchive.isExcluded(p), p)
    }
}
