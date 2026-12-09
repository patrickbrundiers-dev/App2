package de.vera.app.data

import de.vera.ai.voice.VoiceMood
import de.vera.relationship.state.DayMood

/**
 * Gesichtsausdrücke für mehrere Bilder je Charakter (Vorschlag 5, freigegeben 2026-12-08). Fehlt ein Bild,
 * wird das Hauptbild gezeigt. Gewählt wird nach der Stimmung der letzten Antwort, sonst nach der Tagesstimmung.
 */
enum class Expression(val key: String, val label: String) {
    HAPPY("froh", "Lächeln"),
    TENDER("verliebt", "Verliebt"),
    PLAYFUL("verspielt", "Verspielt"),
    THOUGHTFUL("nachdenklich", "Nachdenklich"),
    SAD("traurig", "Traurig"),
    EXCITED("begeistert", "Begeistert");

    companion object {
        fun forAnswer(mood: VoiceMood): Expression? = when (mood) {
            VoiceMood.HAPPY -> HAPPY
            VoiceMood.TENDER, VoiceMood.WHISPER -> TENDER
            VoiceMood.SAD -> SAD
            VoiceMood.EXCITED -> EXCITED
            VoiceMood.THOUGHTFUL -> THOUGHTFUL
            VoiceMood.NEUTRAL -> null
        }

        fun forDay(mood: DayMood): Expression? = when (mood) {
            DayMood.CHEERFUL -> HAPPY
            DayMood.PLAYFUL -> PLAYFUL
            DayMood.THOUGHTFUL, DayMood.TIRED -> THOUGHTFUL
            DayMood.LOW, DayMood.HURT -> SAD
            DayMood.MISSED_YOU -> TENDER
            DayMood.CALM -> null
        }
    }
}
