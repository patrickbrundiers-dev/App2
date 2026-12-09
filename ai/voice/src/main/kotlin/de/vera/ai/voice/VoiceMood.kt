package de.vera.ai.voice

import de.vera.ai.parser.RoleplaySegmenter

/** Stimmung einer Antwort, abgeleitet aus Handlung (*…*), Gedanken und Wortwahl. */
enum class VoiceMood(val label: String) {
    NEUTRAL("neutral"),
    HAPPY("fröhlich"),
    TENDER("zärtlich"),
    WHISPER("flüsternd"),
    SAD("traurig"),
    EXCITED("aufgeregt"),
    THOUGHTFUL("nachdenklich"),
}

/**
 * Wie gesprochen wird: Tempo ([speed]), Lautstärke und die Pause zwischen Sätzen.
 * Die Tonhöhe wird bewusst nicht mehr verschoben: das nachträgliche Verschieben beim Abspielen klang künstlich
 * (Rückmeldung Patrick 2026-12-09). Die Stimmlage kommt nur noch aus der Stimme selbst.
 */
data class VoiceStyle(
    val speed: Float,
    val volume: Float,
    val sentencePauseMs: Int,
) {
    companion object {
        fun of(mood: VoiceMood): VoiceStyle = when (mood) {
            VoiceMood.NEUTRAL -> VoiceStyle(1.00f, 1.00f, 260)
            VoiceMood.HAPPY -> VoiceStyle(1.05f, 1.00f, 200)
            VoiceMood.TENDER -> VoiceStyle(0.93f, 0.80f, 380)
            VoiceMood.WHISPER -> VoiceStyle(0.92f, 0.55f, 420)
            VoiceMood.SAD -> VoiceStyle(0.92f, 0.80f, 450)
            VoiceMood.EXCITED -> VoiceStyle(1.08f, 1.00f, 160)
            VoiceMood.THOUGHTFUL -> VoiceStyle(0.95f, 0.90f, 400)
        }
    }
}

/** Regelbasiert und vorhersagbar: Hinweise aus Handlung zählen doppelt, die Nähe-Stufe gibt eine Grundtendenz. */
object MoodDetector {
    private val cues: Map<VoiceMood, List<String>> = mapOf(
        VoiceMood.WHISPER to listOf("flüster", "haucht", "raunt", "leise ins ohr", "ganz leise"),
        VoiceMood.TENDER to listOf("zärtlich", "sanft", "streichel", "kuschel", "schmieg", "küss", "umarm", "liebevoll", "hält dich", "lehnt sich an"),
        VoiceMood.SAD to listOf("traurig", "weint", "träne", "seufzt", "schluchz", "tut mir so leid", "vermisse", "einsam", "enttäusch"),
        VoiceMood.EXCITED to listOf("aufgeregt", "hüpft", "springt", "juhu", "wow", "unglaublich", "strahlt über", "kann es kaum erwarten"),
        VoiceMood.HAPPY to listOf("lacht", "lächelt", "grinst", "kichert", "freut sich", "freu mich", "haha", "schön", "toll"),
        VoiceMood.THOUGHTFUL to listOf("überlegt", "nachdenklich", "denkt nach", "hmm", "grübel", "zögert"),
    )

    fun detect(text: String, intimacyMode: String = "NORMAL"): VoiceMood {
        val segments = RoleplaySegmenter.segment(text)
        val score = mutableMapOf<VoiceMood, Int>()
        for (seg in segments) {
            val t = seg.text.lowercase()
            val weight = if (seg.kind == RoleplaySegmenter.Segment.Kind.SPEECH) 1 else 2
            for ((mood, words) in cues) for (w in words) if (w in t) score[mood] = (score[mood] ?: 0) + weight
        }
        val exclamations = segments.filter { it.kind == RoleplaySegmenter.Segment.Kind.SPEECH }.sumOf { s -> s.text.count { it == '!' } }
        if (exclamations >= 2) score[VoiceMood.EXCITED] = (score[VoiceMood.EXCITED] ?: 0) + 1
        when (intimacyMode) {
            "SENSUAL", "ADULT_INTIMATE_TEXT" -> score[VoiceMood.TENDER] = (score[VoiceMood.TENDER] ?: 0) + 2
            "ROMANTIC" -> score[VoiceMood.TENDER] = (score[VoiceMood.TENDER] ?: 0) + 1
        }
        val best = score.maxByOrNull { it.value } ?: return VoiceMood.NEUTRAL
        return if (best.value >= 1) best.key else VoiceMood.NEUTRAL
    }
}
