package de.vera.scenario

/**
 * Szenario- und Interaktionssystem 1.0 (docs/briefs/VERA_SCENARIO_SYSTEM_1_KONZEPT.md). Reine Regeln, ohne Android und ohne Modell.
 *
 * Ein Szenario ist ein fiktives gemeinsames Erlebnis (Treffen) mit eigenem Gespräch. Es speichert bewusst nie Nähe-Stufe,
 * Obergrenze, Zustimmung, Rolle oder Alter: Ein gespeicherter oder importierter Szenariozustand kann so keine Freigabe tragen.
 */
enum class ScenarioType(val label: String, val phases: List<ScenarioPhase>, val defaultSetting: String) {
    CAFE("Café-Besuch", ScenarioPhase.CAFE, "Ein gemütliches Café am Nachmittag."),
    RESTAURANT("Restaurant", ScenarioPhase.GENERIC, "Ein ruhiges Restaurant am Abend."),
    WALK("Spaziergang", ScenarioPhase.GENERIC, "Ein Spaziergang durch einen Park."),
    CITY("Stadtbummel", ScenarioPhase.GENERIC, "Ein Bummel durch die Innenstadt."),
    TRIP("Ausflug", ScenarioPhase.GENERIC, "Ein Tagesausflug ins Grüne."),
    MOVIE_GAME_NIGHT("Film- oder Spieleabend", ScenarioPhase.GENERIC, "Ein gemütlicher Film- oder Spieleabend."),
    QUIET_EVENING("Ruhiger Abend", ScenarioPhase.GENERIC, "Ein ruhiger Abend mit Zeit zum Reden."),
    FREE("Eigenes Erlebnis", ScenarioPhase.GENERIC, ""),
}

/** Grobe Phase als Hinweis an das Modell, kein Skript (Konzept §5). */
enum class ScenarioPhase(val label: String) {
    START("Anfang"), MITTE("Mittendrin"), ABSCHLUSS("Abschluss"),
    VORSCHLAG("Vorschlag"), PLANUNG("Planung"), ANKUNFT("Ankunft"), BEGRUESSUNG("Begrüßung"), PLATZWAHL("Platzwahl"),
    BESTELLUNG("Bestellung"), GESPRAECH("Gespräch"), RUECKBLICK("Rückblick");

    companion object {
        val CAFE = listOf(VORSCHLAG, PLANUNG, ANKUNFT, BEGRUESSUNG, PLATZWAHL, BESTELLUNG, GESPRAECH, ABSCHLUSS, RUECKBLICK)
        val GENERIC = listOf(START, MITTE, ABSCHLUSS)

        /** Freitext des Modells oder der DB auf eine bekannte Phase abbilden; Unbekanntes = null. */
        fun parse(text: String?): ScenarioPhase? {
            val t = text?.trim()?.lowercase()?.replace("ü", "ue")?.replace("ä", "ae")?.replace("ö", "oe") ?: return null
            return entries.firstOrNull { it.name.lowercase() == t || it.label.lowercase().replace("ü", "ue").replace("ä", "ae").replace("ö", "oe") == t }
        }
    }
}

enum class ScenarioStatus { ACTIVE, PAUSED, ENDED, ARCHIVED }

/**
 * Abgeleiteter Modus (Konzept §3.1). Wird nie gespeichert: [ADULT_ROLEPLAY] gilt nur, solange die vorhandene
 * ConsentMachine einen Szenenrahmen hat; ein Szenario allein ergibt höchstens [MEETUP].
 */
enum class InteractionMode {
    CHAT, MEETUP, ADULT_ROLEPLAY;

    companion object {
        fun of(scenario: Scenario?, adultSceneActive: Boolean): InteractionMode = when {
            adultSceneActive -> ADULT_ROLEPLAY
            scenario?.status == ScenarioStatus.ACTIVE -> MEETUP
            else -> CHAT
        }
    }
}

/** Kompakter Fortsetzungszustand (Snapshot). Alles innerhalb der Fiktion. */
data class ScenarioSnapshot(
    val location: String = "",
    val situation: String = "",
    val phase: ScenarioPhase? = null,
    val openPoints: List<String> = emptyList(),
) {
    val isEmpty: Boolean get() = location.isBlank() && situation.isBlank() && phase == null && openPoints.isEmpty()

    companion object {
        const val MAX_LOCATION = 120
        const val MAX_SITUATION = 300
        const val MAX_OPEN_POINTS = 5
        const val MAX_OPEN_POINT = 120
    }
}

data class Scenario(
    val id: String,
    val characterId: String,
    val conversationId: String,
    val type: ScenarioType,
    val status: ScenarioStatus,
    val title: String,
    val setting: String = "",
    val tone: String = "",
    val phase: ScenarioPhase = type.phases.first(),
    val snapshot: ScenarioSnapshot = ScenarioSnapshot(),
    val summary: String = "",
    val summaryVersion: Int = 0,
    val summaryUntilMessage: String? = null,
    val lastMessageId: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val startedAt: Long? = null,
    val endedAt: Long? = null,
) {
    companion object {
        const val MAX_TITLE = 80
        const val MAX_SETTING = 300
        const val MAX_TONE = 80
        const val MAX_SUMMARY = 600
    }
}
