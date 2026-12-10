package de.vera.core.storage

import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Bildimport 2.0 (docs/BILDIMPORT_2_PHASE1.md, Testmatrix A–O): alles, was ohne Android prüfbar ist. */
class ImageImportTest {
    private fun bytes(vararg b: Int) = ByteArray(b.size) { b[it].toByte() }
    private fun ascii(s: String) = s.toByteArray(Charsets.ISO_8859_1)
    private fun ftyp(vararg brands: String): ByteArray {
        // Größe(4) "ftyp" Hauptmarke Minor(4) kompatible Marken…
        val major = brands.first()
        return bytes(0, 0, 0, 0x20) + ascii("ftyp") + ascii(major) + bytes(0, 0, 0, 0) + brands.drop(1).joinToString("").let(::ascii)
    }
    private fun tmp() = Files.createTempDirectory("vera-img").toFile()

    // ---------------------------------------------------------------- Formaterkennung (A–D, F)

    @Test fun `erkennt JPEG PNG WebP GIF BMP am Inhalt`() {
        assertEquals(ImageKind.JPEG, ImageSniffer.detect(bytes(0xFF, 0xD8, 0xFF, 0xE0, 0, 0x10)))
        assertEquals(ImageKind.PNG, ImageSniffer.detect(bytes(0x89) + ascii("PNG\r\n") + bytes(0x1A, 0x0A)))
        assertEquals(ImageKind.WEBP, ImageSniffer.detect(ascii("RIFF") + bytes(1, 2, 3, 4) + ascii("WEBPVP8 ")))
        assertEquals(ImageKind.GIF, ImageSniffer.detect(ascii("GIF89a")))
        assertEquals(ImageKind.BMP, ImageSniffer.detect(ascii("BM") + bytes(0, 0, 0, 0)))
    }

    @Test fun `unterscheidet HEIC AVIF und Video`() {
        assertEquals(ImageKind.HEIF, ImageSniffer.detect(ftyp("heic", "mif1", "heic")))
        assertEquals(ImageKind.HEIF, ImageSniffer.detect(ftyp("mif1", "mif1", "heic")))
        assertEquals(ImageKind.AVIF, ImageSniffer.detect(ftyp("avif", "mif1", "avif")))
        assertEquals(ImageKind.AVIF, ImageSniffer.detect(ftyp("mif1", "mif1", "avif", "miaf")))
        assertEquals(ImageKind.UNKNOWN, ImageSniffer.detect(ftyp("isom", "isom", "mp41")))
    }

    @Test fun `Endung zaehlt nicht – Text oder HTML ist kein Bild`() {
        assertEquals(ImageKind.TEXT, ImageSniffer.detect(ascii("<!DOCTYPE html><html>")))
        assertEquals(ImageKind.TEXT, ImageSniffer.detect(ascii("<?xml version=\"1.0\"?><svg")))
        assertEquals(ImageKind.EMPTY, ImageSniffer.detect(ByteArray(0)))
        assertEquals(ImageKind.UNKNOWN, ImageSniffer.detect(bytes(0x00, 0x13, 0x88, 0xFE, 0x01)))
    }

    // ---------------------------------------------------------------- Fehlergründe (F, D, B1)

    @Test fun `Fehlergruende werden getrennt`() {
        assertEquals(ImageImportError.DECODE_FAILED, ImageImportRules.classifyDecodeFailure(ImageKind.JPEG, incomplete = false))
        assertEquals(ImageImportError.DECODE_FAILED, ImageImportRules.classifyDecodeFailure(ImageKind.PNG, incomplete = true))
        assertEquals(ImageImportError.DECODE_FAILED, ImageImportRules.classifyDecodeFailure(ImageKind.EMPTY, incomplete = false))
        assertEquals(ImageImportError.UNSUPPORTED_FORMAT, ImageImportRules.classifyDecodeFailure(ImageKind.HEIF, incomplete = false))
        assertEquals(ImageImportError.UNSUPPORTED_FORMAT, ImageImportRules.classifyDecodeFailure(ImageKind.AVIF, incomplete = false))
        assertEquals(ImageImportError.UNSUPPORTED_FORMAT, ImageImportRules.classifyDecodeFailure(ImageKind.TEXT, incomplete = false))
        assertEquals(ImageImportError.UNSUPPORTED_FORMAT, ImageImportRules.classifyDecodeFailure(ImageKind.JXL, incomplete = false))
    }

    @Test fun `jede Meldung ist eigen und nennt beim Limit die Zahl`() {
        val messages = ImageImportError.entries.map { it.message() }
        assertEquals(messages.size, messages.toSet().size)
        assertEquals("Du hast bereits 30 Bilder für diesen Charakter gespeichert.", ImageImportError.CHARACTER_IMAGE_LIMIT_REACHED.message())
        assertFalse(ImageImportError.DECODE_FAILED.message().contains("30"))
    }

    // ---------------------------------------------------------------- Größen (G)

    @Test fun `Zielgroesse verkleinert und vergroessert nie`() {
        assertEquals(1536 to 1152, ImageImportRules.targetSize(4032, 3024, 1536))
        assertEquals(1152 to 1536, ImageImportRules.targetSize(3024, 4032, 1536))
        assertEquals(800 to 600, ImageImportRules.targetSize(800, 600, 1536))
        assertEquals(1536 to 1, ImageImportRules.targetSize(20000, 10, 1536))
        assertEquals(8, ImageImportRules.sampleSize(16320, 12240, 1536))
    }

    @Test fun `ungueltige Abmessungen werden erkannt`() {
        assertTrue(ImageImportRules.dimensionsOk(4032, 3024))
        assertTrue(ImageImportRules.dimensionsOk(16320, 12240)) // 200 MP
        assertFalse(ImageImportRules.dimensionsOk(0, 100))
        assertFalse(ImageImportRules.dimensionsOk(8, 8))
        assertFalse(ImageImportRules.dimensionsOk(30000, 30000))
    }

    // ---------------------------------------------------------------- Ablage (H, I, K, M, E/J)

    private fun ImageFileStore.addBytes(id: String, b: ByteArray = byteArrayOf(1, 2, 3)) =
        addToGallery(id) { it.write(b); true }

    @Test fun `Limit zaehlt nur fertige Bilder, nicht Reste`() {
        val store = ImageFileStore(tmp())
        repeat(29) { assertIs<ImageFileStore.WriteResult.Ok>(store.addBytes("lena")) }
        File(store.dirOf("lena"), "abc.jpg.tmp").writeText("rest")
        File(store.dirOf("lena"), "notiz.txt").writeText("x")
        assertEquals(29, store.count("lena"))
        assertFalse(store.isFull("lena"))
        store.addBytes("lena")
        assertTrue(store.isFull("lena"))
    }

    @Test fun `Bilder von Lena und Mara bleiben getrennt, Loeschen trifft nur eins`() {
        val store = ImageFileStore(tmp())
        val l1 = (store.addBytes("lena") as ImageFileStore.WriteResult.Ok).file
        store.addBytes("lena")
        val m1 = (store.addBytes("mara") as ImageFileStore.WriteResult.Ok).file
        assertEquals(2, store.images("lena").size)
        assertEquals(listOf(m1.name), store.images("mara").map { it.name })
        // Maras Bild über Lenas Galerie löschen geht nicht, auch nicht per Pfad-Trick.
        assertFalse(store.remove("lena", m1.name))
        assertFalse(store.remove("lena", "../mara/${m1.name}"))
        assertTrue(m1.exists())
        assertTrue(store.remove("lena", l1.name))
        assertEquals(1, store.images("lena").size)
        assertEquals(1, store.images("mara").size)
    }

    @Test fun `ID mit Sonderzeichen fuehrt nicht aus dem Ordner`() {
        val root = tmp()
        val store = ImageFileStore(root)
        assertEquals(root, store.dirOf("../../x").parentFile)
    }

    @Test fun `Kodierfehler und Ausnahme hinterlassen keine Reste`() {
        val store = ImageFileStore(tmp())
        assertEquals(ImageImportError.STORAGE_FAILED, (store.addToGallery("lena") { false } as ImageFileStore.WriteResult.Failed).error)
        val thrown = store.addToGallery("lena") { it.write(1); throw IOException("Datenträger voll") }
        assertEquals(ImageImportError.STORAGE_FAILED, (thrown as ImageFileStore.WriteResult.Failed).error)
        assertEquals(ImageImportError.STORAGE_FAILED, (store.addToGallery("lena") { true } as ImageFileStore.WriteResult.Failed).error)
        assertEquals(0, store.dirOf("lena").listFiles().orEmpty().size)
    }

    @Test fun `bestehendes Profilbild bleibt bei Fehler erhalten`() {
        val target = File(tmp(), "c-1.jpg").apply { writeText("alt") }
        ImageFileStore.writeAtomically(target) { it.write(9); throw IOException() }
        assertEquals("alt", target.readText())
        assertIs<ImageFileStore.WriteResult.Ok>(ImageFileStore.writeAtomically(target) { it.write("neu".toByteArray()); true })
        assertEquals("neu", target.readText())
    }

    @Test fun `alte Reste werden aufgeraeumt, frische nicht`() {
        var now = 1_000_000_000L
        val root = tmp()
        val store = ImageFileStore(root) { now }
        val dir = store.dirOf("lena").apply { mkdirs() }
        val old = File(dir, "a.jpg.tmp").apply { writeText("x"); setLastModified(now - ImageImportRules.STALE_TMP_MILLIS - 1) }
        val fresh = File(dir, "b.jpg.tmp").apply { writeText("x"); setLastModified(now) }
        val image = File(dir, "c.jpg").apply { writeText("x"); setLastModified(now - 10 * ImageImportRules.STALE_TMP_MILLIS) }
        assertEquals(1, store.cleanupStale())
        assertFalse(old.exists()); assertTrue(fresh.exists()); assertTrue(image.exists())
        now += ImageImportRules.STALE_TMP_MILLIS * 2
        assertEquals(1, store.cleanupStale())
    }

    @Test fun `Galerie ueberlebt neuen Store (App-Neustart)`() {
        val root = tmp()
        ImageFileStore(root).apply { addBytes("lena"); addBytes("lena") }
        assertEquals(2, ImageFileStore(root).count("lena"))
    }

    // ---------------------------------------------------------------- Diagnose (P3)

    @Test fun `Diagnose enthaelt keine Pfade und bleibt kurz`() {
        val e = ImageImportLog.Entry(1L, "galerie", "image/heic", ImageKind.HEIF, 3_250_000, 4032, 3024, "DECODE_FAILED",
            "DecodeException content://media/picker/0/com.android.providers.media.photopicker/media/1000 x")
        assertFalse(e.line().contains("content:"))
        assertEquals("HEIF/HEIC · 4032×3024 · 3,1 MB · DECODE_FAILED", e.short())
        var lines = emptyList<String>()
        repeat(40) { lines = ImageImportLog.append(lines, e) }
        assertEquals(ImageImportLog.MAX_LINES, lines.size)
    }
}
