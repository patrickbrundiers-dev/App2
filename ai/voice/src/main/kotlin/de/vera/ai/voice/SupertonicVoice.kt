package de.vera.ai.voice

import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream

/**
 * Supertonic 3 (Supertone, Modell OpenRAIL-M, Code MIT) als natürlichere Stimme über sherpa-onnx (ADR-035).
 * Braucht kein espeak; Deutsch wird beim Erzeugen über `lang=de` gewählt.
 *
 * Das Paket enthält 10 Sprecherinnen und Sprecher. Welche Nummer eine Frauenstimme ist, steht nicht in den Dateien;
 * gemessen am 2026-12-09 mit sherpa-onnx 1.13.8 (Grundfrequenz eines deutschen Testsatzes):
 * 0 → 192 Hz, 1 → 212 Hz, 2 → 170 Hz, 3 → 200 Hz, 4 → 160 Hz (Frauen); 5–9 → 91–136 Hz (Männer, nicht angeboten).
 */
object SupertonicVoice {
    const val ID = "supertonic-3"
    const val LANGUAGE = "de"

    /** Nur Frauenstimmen (Wunsch Patrick). Bezeichnung so, wie sie in der App erscheint. */
    val FEMALE_SPEAKERS: List<Pair<Int, String>> = listOf(
        1 to "Supertonic – Frau 1 (hell)",
        3 to "Supertonic – Frau 2",
        0 to "Supertonic – Frau 3",
        2 to "Supertonic – Frau 4",
        4 to "Supertonic – Frau 5 (tief)",
    )

    /** Zielname je Rolle; die Paketdateien heißen z. B. `text_encoder.int8.onnx`. */
    val REQUIRED = listOf(
        "duration_predictor.onnx", "text_encoder.onnx", "vector_estimator.onnx", "vocoder.onnx",
        "tts.json", "unicode_indexer.bin", "voice.bin",
    )

    class InvalidPackage(message: String) : Exception(message)

    /** Ordnet einen Dateinamen aus dem Paket seiner Rolle zu, oder null für alles andere (README, Bilder …). */
    fun targetName(fileName: String): String? {
        val n = fileName.substringAfterLast('/').substringAfterLast('\\').lowercase()
        return when {
            n.endsWith(".onnx") && n.startsWith("duration_predictor") -> "duration_predictor.onnx"
            n.endsWith(".onnx") && n.startsWith("text_encoder") -> "text_encoder.onnx"
            n.endsWith(".onnx") && n.startsWith("vector_estimator") -> "vector_estimator.onnx"
            n.endsWith(".onnx") && n.startsWith("vocoder") -> "vocoder.onnx"
            n == "tts.json" -> "tts.json"
            n == "unicode_indexer.bin" -> "unicode_indexer.bin"
            n == "voice.bin" -> "voice.bin"
            n == "license" || n == "license.txt" -> "LICENSE"
            else -> null
        }
    }

    fun isArchive(fileName: String): Boolean = fileName.lowercase().let { it.endsWith(".tar.bz2") || it.endsWith(".tbz2") }

    /**
     * Entpackt das .tar.bz2 direkt vom Datenstrom in [dir]. Übernommen werden nur bekannte Dateien unter festen Namen,
     * Pfade aus dem Archiv werden nie verwendet. Gibt die geschriebenen Zielnamen zurück.
     */
    fun extractArchive(compressed: InputStream, dir: File, maxFileBytes: Long = 400L shl 20): Set<String> {
        dir.mkdirs()
        val written = mutableSetOf<String>()
        try {
            TarArchiveInputStream(BZip2CompressorInputStream(BufferedInputStream(compressed, 1 shl 16), true)).use { tar ->
                while (true) {
                    val entry = tar.nextEntry ?: break
                    if (!entry.isFile) continue
                    val target = targetName(entry.name) ?: continue
                    if (entry.size > maxFileBytes) throw InvalidPackage("${entry.name} ist unerwartet groß.")
                    copyLimited(tar, File(dir, target), maxFileBytes)
                    written += target
                }
            }
        } catch (e: InvalidPackage) {
            throw e
        } catch (e: java.io.IOException) {
            throw InvalidPackage("Das Paket ließ sich nicht entpacken (${e.message}). Ist der Download vollständig?")
        }
        return written
    }

    /** Kopiert eine einzeln ausgewählte Datei unter ihrem Zielnamen. */
    fun copyFile(input: InputStream, dir: File, target: String, maxFileBytes: Long = 400L shl 20) {
        dir.mkdirs()
        copyLimited(input, File(dir, target), maxFileBytes)
    }

    /** Prüft Vollständigkeit und dass es das mehrsprachige Supertonic 3 ist (Version 2 kann kein Deutsch). */
    fun validate(dir: File) {
        val missing = REQUIRED.filterNot { File(dir, it).isFile && File(dir, it).length() > 0 }
        if (missing.isNotEmpty()) throw InvalidPackage("Im Supertonic-Paket fehlt: ${missing.joinToString()}.")
        val json = File(dir, "tts.json").readText()
        if (!json.contains("multilingual")) {
            throw InvalidPackage("Dieses Supertonic-Paket kann kein Deutsch. Bitte „supertonic-3“ verwenden.")
        }
    }

    private fun copyLimited(input: InputStream, file: File, maxBytes: Long) {
        val part = File(file.parentFile, file.name + ".part")
        var total = 0L
        part.outputStream().use { out ->
            val buf = ByteArray(1 shl 16)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                total += n
                if (total > maxBytes) { part.delete(); throw InvalidPackage("${file.name} ist unerwartet groß.") }
                out.write(buf, 0, n)
            }
        }
        if (!part.renameTo(file)) { file.delete(); if (!part.renameTo(file)) throw InvalidPackage("${file.name} konnte nicht gespeichert werden.") }
    }
}
