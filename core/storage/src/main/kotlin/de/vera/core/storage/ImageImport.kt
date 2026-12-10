package de.vera.core.storage

/**
 * Bildimport 2.0 (docs/BILDIMPORT_2_PHASE1.md): reine Regeln ohne Android, damit sie auf der JVM getestet werden können.
 * Das eigentliche Lesen (ImageDecoder) steckt in der App (`de.vera.app.data.ImageImporter`).
 */

/** Getrennte Fehlergründe statt einer Sammelmeldung (Auftrag §9). */
enum class ImageImportError {
    PERMISSION_DENIED,
    URI_ACCESS_FAILED,
    UNSUPPORTED_FORMAT,
    DECODE_FAILED,
    FILE_TOO_LARGE,
    INVALID_DIMENSIONS,
    CHARACTER_IMAGE_LIMIT_REACHED,
    STORAGE_FAILED,
    DATABASE_FAILED,
    UNKNOWN_IMPORT_ERROR;

    /** Verständliche deutsche Meldung für die Oberfläche. */
    fun message(limit: Int = ImageImportRules.GALLERY_LIMIT): String = when (this) {
        PERMISSION_DENIED -> "Auf diese Bilddatei kann nicht zugegriffen werden. Bitte wähle sie erneut aus."
        URI_ACCESS_FAILED -> "Die Bilddatei ließ sich nicht öffnen. Bitte wähle sie erneut aus."
        UNSUPPORTED_FORMAT -> "Dieses Bildformat wird nicht unterstützt. Versuch es mit einem JPG- oder PNG-Bild."
        DECODE_FAILED -> "Das Bild ist beschädigt und konnte nicht geöffnet werden."
        FILE_TOO_LARGE -> "Das Bild ist zu groß (mehr als ${ImageImportRules.MAX_BYTES / (1024 * 1024)} MB)."
        INVALID_DIMENSIONS -> "Die Bildgröße wird nicht unterstützt (zu klein oder zu groß)."
        CHARACTER_IMAGE_LIMIT_REACHED -> "Du hast bereits $limit Bilder für diesen Charakter gespeichert."
        STORAGE_FAILED -> "Das Bild konnte nicht lokal gespeichert werden. Bitte versuche es erneut."
        DATABASE_FAILED -> "Das Bild wurde gelesen, aber nicht beim Charakter eingetragen. Bitte versuche es erneut."
        UNKNOWN_IMPORT_ERROR -> "Beim Übernehmen des Bildes ist ein unerwarteter Fehler aufgetreten."
    }
}

/** Was die ersten Bytes einer Datei verraten – unabhängig von Dateiendung und gemeldetem MIME-Typ. */
enum class ImageKind(val label: String) {
    JPEG("JPEG"), PNG("PNG"), WEBP("WebP"), GIF("GIF"), BMP("BMP"), HEIF("HEIF/HEIC"), AVIF("AVIF"),
    TIFF("TIFF/DNG"), JXL("JPEG XL"), ICO("ICO"), TEXT("Text/SVG/HTML"), EMPTY("leer"), UNKNOWN("unbekannt");

    /** Formate, die Android grundsätzlich lesen kann (HEIF/AVIF je nach Gerät). */
    val decodable: Boolean get() = this in setOf(JPEG, PNG, WEBP, GIF, BMP, HEIF, AVIF, ICO, TIFF)
}

object ImageSniffer {
    /** Anzahl Bytes, die für die Erkennung gelesen werden. */
    const val HEAD_BYTES = 64

    fun detect(head: ByteArray): ImageKind {
        if (head.isEmpty()) return ImageKind.EMPTY
        fun at(i: Int) = if (i < head.size) head[i].toInt() and 0xFF else -1
        fun ascii(from: Int, len: Int): String =
            if (from + len > head.size) "" else String(head, from, len, Charsets.ISO_8859_1)

        return when {
            at(0) == 0xFF && at(1) == 0xD8 && at(2) == 0xFF -> ImageKind.JPEG
            at(0) == 0x89 && ascii(1, 3) == "PNG" -> ImageKind.PNG
            ascii(0, 4) == "RIFF" && ascii(8, 4) == "WEBP" -> ImageKind.WEBP
            ascii(0, 4) == "GIF8" -> ImageKind.GIF
            ascii(0, 2) == "BM" -> ImageKind.BMP
            ascii(4, 4) == "ftyp" -> ftyp(head)
            (ascii(0, 4) == "II*\u0000") || (ascii(0, 4) == "MM\u0000*") -> ImageKind.TIFF
            (at(0) == 0xFF && at(1) == 0x0A) || ascii(4, 4) == "JXL " -> ImageKind.JXL
            at(0) == 0 && at(1) == 0 && at(2) == 1 && at(3) == 0 -> ImageKind.ICO
            looksLikeText(head) -> ImageKind.TEXT
            else -> ImageKind.UNKNOWN
        }
    }

    /** ISO-BMFF: Hauptmarke plus kompatible Marken (z. B. „mif1“ + „avif“). */
    private fun ftyp(head: ByteArray): ImageKind {
        val brands = buildList {
            var i = 8
            while (i + 4 <= head.size && i < 8 + 4 * 10) {
                if (i != 12) add(String(head, i, 4, Charsets.ISO_8859_1)) // 12..16 = Minor-Version
                i += 4
            }
        }
        return when {
            brands.any { it == "avif" || it == "avis" } -> ImageKind.AVIF
            brands.any { it in setOf("heic", "heix", "hevc", "hevx", "heim", "heis", "mif1", "msf1") } -> ImageKind.HEIF
            else -> ImageKind.UNKNOWN // z. B. ein Video (mp4/isom)
        }
    }

    private fun looksLikeText(head: ByteArray): Boolean {
        val s = String(head, Charsets.ISO_8859_1).trimStart('﻿', 'ï', '»', '¿', ' ', '\n', '\r', '\t')
        return s.startsWith("<") || head.all { val b = it.toInt() and 0xFF; b == 9 || b == 10 || b == 13 || b in 32..126 }
    }
}

object ImageImportRules {
    /** Maximal 30 Bilder je Charakter in der Galerie (docs/LIVIA_PLAN.md §1). */
    const val GALLERY_LIMIT = 30

    /** Größte angenommene Datei. Großzügig: auch 200-MP-Fotos bleiben darunter. */
    const val MAX_BYTES = 64L * 1024 * 1024

    /** Kleinste und größte erlaubte Kante sowie Gesamtpixel (Schutz vor kaputten Kopfdaten). */
    const val MIN_EDGE = 16
    const val MAX_PIXELS = 300_000_000L

    /** Freier Speicher, der nach dem Speichern noch bleiben soll. */
    const val MIN_FREE_BYTES = 32L * 1024 * 1024

    /** Halbfertige Dateien, die älter sind, stammen aus einem abgebrochenen Import und werden entfernt. */
    const val STALE_TMP_MILLIS = 10 * 60 * 1000L

    fun dimensionsOk(width: Int, height: Int): Boolean =
        width >= MIN_EDGE && height >= MIN_EDGE && width.toLong() * height <= MAX_PIXELS

    /** Zielgröße: längste Kante höchstens [maxEdge], Seitenverhältnis bleibt, nie vergrößern. */
    fun targetSize(width: Int, height: Int, maxEdge: Int): Pair<Int, Int> {
        val longest = maxOf(width, height)
        if (longest <= maxEdge) return width to height
        val scale = maxEdge.toDouble() / longest
        return maxOf(1, Math.round(width * scale).toInt()) to maxOf(1, Math.round(height * scale).toInt())
    }

    /** Zweierpotenz zum Vorab-Verkleinern beim alten BitmapFactory-Weg (Ergebnis bleibt ≥ [maxEdge]). */
    fun sampleSize(width: Int, height: Int, maxEdge: Int): Int {
        var sample = 1
        while (maxOf(width, height) / (sample * 2) >= maxEdge) sample *= 2
        return sample
    }

    /** Fertiges Galeriebild (nur diese zählen fürs Limit und erscheinen in der Galerie). */
    fun isGalleryImage(fileName: String): Boolean = fileName.endsWith(".jpg") && !fileName.startsWith(".")

    fun isTemp(fileName: String): Boolean = fileName.endsWith(".tmp")

    /**
     * Grund, wenn das Lesen gescheitert ist. [incomplete] = Datei endet mitten im Bild.
     * Unbekanntes oder Nicht-Bild → Format nicht unterstützt; HEIF/AVIF, das das Gerät nicht lesen kann, ebenso.
     */
    fun classifyDecodeFailure(kind: ImageKind, incomplete: Boolean): ImageImportError = when {
        kind == ImageKind.EMPTY -> ImageImportError.DECODE_FAILED
        incomplete -> ImageImportError.DECODE_FAILED
        !kind.decodable -> ImageImportError.UNSUPPORTED_FORMAT
        kind == ImageKind.HEIF || kind == ImageKind.AVIF -> ImageImportError.UNSUPPORTED_FORMAT
        else -> ImageImportError.DECODE_FAILED
    }
}

/**
 * Datensparsames Diagnoseprotokoll (Auftrag §9/§13): nur technische Metadaten, kein Bildinhalt, kein Dateiname, kein Pfad.
 * Eine Zeile je Import, die letzten [MAX_LINES] bleiben.
 */
object ImageImportLog {
    const val MAX_LINES = 30

    data class Entry(
        val timeMillis: Long,
        val target: String,
        val reportedMime: String?,
        val kind: ImageKind,
        val bytes: Long?,
        val width: Int?,
        val height: Int?,
        val result: String,
        val cause: String? = null,
    ) {
        /** Kurzform für die Oberfläche, z. B. „HEIF/HEIC · 4032×3024 · 3,1 MB · DECODE_FAILED“. */
        fun short(): String = listOfNotNull(
            kind.label,
            if (width != null && height != null) "${width}×$height" else null,
            bytes?.let { formatBytes(it) },
            result,
        ).joinToString(" · ")

        fun line(): String = listOf(
            timeMillis.toString(), target, reportedMime ?: "-", kind.name, bytes?.toString() ?: "-",
            width?.toString() ?: "-", height?.toString() ?: "-", result, cause?.let(::clean) ?: "-",
        ).joinToString("\t")
    }

    fun append(existing: List<String>, entry: Entry): List<String> = (existing + entry.line()).takeLast(MAX_LINES)

    fun formatBytes(bytes: Long): String = when {
        bytes >= 1024 * 1024 -> String.format(java.util.Locale.GERMANY, "%.1f MB", bytes / 1048576.0)
        bytes >= 1024 -> "${bytes / 1024} KB"
        else -> "$bytes B"
    }

    /** Ursache ohne Pfade oder Nutzerdaten: nur Klassenname und ein kurzer, bereinigter Code. */
    private fun clean(s: String): String = s.replace(Regex("[\\t\\n\\r]"), " ").replace(Regex("(/|content:)[^ ]*"), "…").take(120)
}
