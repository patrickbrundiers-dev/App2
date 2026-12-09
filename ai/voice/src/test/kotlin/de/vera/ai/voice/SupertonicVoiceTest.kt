package de.vera.ai.voice

import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SupertonicVoiceTest {
    private fun tarBz2(entries: Map<String, ByteArray>): ByteArray {
        val bytes = ByteArrayOutputStream()
        TarArchiveOutputStream(BZip2CompressorOutputStream(bytes)).use { tar ->
            for ((name, data) in entries) {
                tar.putArchiveEntry(TarArchiveEntry(name).apply { size = data.size.toLong() })
                tar.write(data)
                tar.closeArchiveEntry()
            }
        }
        return bytes.toByteArray()
    }

    private val pkg = "sherpa-onnx-supertonic-3-tts-int8-2026-05-11/"
    private fun full(json: String = """{"split": "opensource-multilingual"}""") = mapOf(
        pkg + "duration_predictor.int8.onnx" to byteArrayOf(1),
        pkg + "text_encoder.int8.onnx" to byteArrayOf(2),
        pkg + "vector_estimator.int8.onnx" to byteArrayOf(3),
        pkg + "vocoder.int8.onnx" to byteArrayOf(4),
        pkg + "tts.json" to json.toByteArray(),
        pkg + "unicode_indexer.bin" to byteArrayOf(5),
        pkg + "voice.bin" to byteArrayOf(6),
        pkg + "LICENSE" to "MIT".toByteArray(),
        pkg + "README.md" to "x".toByteArray(),
    )

    @Test fun extractsKnownFilesUnderFixedNames() {
        val dir = Files.createTempDirectory("st").toFile()
        val written = SupertonicVoice.extractArchive(ByteArrayInputStream(tarBz2(full())), dir)
        assertEquals(SupertonicVoice.REQUIRED.toSet() + "LICENSE", written)
        SupertonicVoice.validate(dir)
        assertFalse(File(dir, "README.md").exists())
        assertEquals(4, File(dir, "vocoder.onnx").readBytes().single().toInt())
    }

    @Test fun ignoresPathsFromArchive() {
        val root = Files.createTempDirectory("st").toFile()
        val dir = File(root, "voice")
        SupertonicVoice.extractArchive(ByteArrayInputStream(tarBz2(mapOf("../../evil.sh" to byteArrayOf(1), "../vocoder.int8.onnx" to byteArrayOf(7)))), dir)
        assertFalse(File(root, "evil.sh").exists())
        assertFalse(File(root, "vocoder.onnx").exists())
        assertTrue(File(dir, "vocoder.onnx").exists())
    }

    @Test fun rejectsIncompleteOrNonGermanPackage() {
        val dir = Files.createTempDirectory("st").toFile()
        SupertonicVoice.extractArchive(ByteArrayInputStream(tarBz2(full().filterKeys { !it.endsWith("voice.bin") })), dir)
        assertFailsWith<SupertonicVoice.InvalidPackage> { SupertonicVoice.validate(dir) }
        val dir2 = Files.createTempDirectory("st").toFile()
        SupertonicVoice.extractArchive(ByteArrayInputStream(tarBz2(full("""{"split": "opensource-en"}"""))), dir2)
        assertFailsWith<SupertonicVoice.InvalidPackage> { SupertonicVoice.validate(dir2) }
    }

    @Test fun brokenDownloadGivesClearError() {
        val bytes = tarBz2(full()).copyOf(40)
        val dir = Files.createTempDirectory("st").toFile()
        assertFailsWith<SupertonicVoice.InvalidPackage> { SupertonicVoice.extractArchive(ByteArrayInputStream(bytes), dir) }
    }

    @Test fun onlyFemaleSpeakersOffered() {
        assertEquals(setOf(0, 1, 2, 3, 4), SupertonicVoice.FEMALE_SPEAKERS.map { it.first }.toSet())
        assertEquals("text_encoder.onnx", SupertonicVoice.targetName("a/b/text_encoder.int8.onnx"))
        assertEquals(null, SupertonicVoice.targetName("model.onnx"))
    }
}
