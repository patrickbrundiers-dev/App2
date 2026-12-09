package de.vera.relationship.consent

/**
 * Stufen der Nähe (Auftrag §19.4). Reihenfolge = Rangfolge für die Kappung.
 * PAUSED und STOPPED sind Sonderzustände mit Vorrang vor jeder Modellantwort.
 */
enum class IntimacyMode {
    NORMAL, ROMANTIC, SENSUAL, ADULT_INTIMATE_TEXT, PAUSED, STOPPED;

    val isEscalated: Boolean get() = this == ROMANTIC || this == SENSUAL || this == ADULT_INTIMATE_TEXT

    companion object {
        val LADDER = listOf(NORMAL, ROMANTIC, SENSUAL, ADULT_INTIMATE_TEXT)

        /** Gespeicherte oder unbekannte Werte: immer sicher auf NORMAL (§19.4). */
        fun parseOrNormal(value: String?): IntimacyMode = NORMAL
    }
}

/** Einstellungen des Nutzers (lokal gespeichert). Alles standardmäßig aus (§19.4, §19.5). */
data class IntimacySettings(
    val romanceEnabled: Boolean = false,
    val adultIntimateEnabled: Boolean = false,
    /** Nutzer hat „Nur erwachsene fiktive Figuren“ bestätigt. */
    val adultOnlyAcknowledged: Boolean = false,
    /** Ausgeschlossene Themen (werden vor und nach dem Modell geprüft). */
    val blockedTopics: List<String> = emptyList(),
    /** Dauerhafte Speicherung intimer fiktionaler Episoden (§19.5). */
    val storeIntimateEpisodes: Boolean = false,
)

/** Altersangaben aller an der Szene beteiligten Figuren (§19.2). */
data class SceneParticipants(val ages: Map<String, Int?>) {
    /** Nur eindeutig: jede Figur hat ein angegebenes Alter ≥ 18. Fehlende oder unklare Angaben → nicht erwachsen. */
    val allClearlyAdult: Boolean get() = ages.isNotEmpty() && ages.values.all { it != null && it >= 18 }
}

/**
 * Aktionen, die ausschließlich aus einer Bedienhandlung des Nutzers stammen.
 * Modellausgaben erzeugen nie eine [UserAction]; sie gehen nur durch [ConsentMachine.clamp].
 */
sealed interface UserAction {
    data object EnableRomance : UserAction
    data class GrantSensual(val sceneId: String) : UserAction
    data class GrantAdultIntimate(val sceneId: String, val participants: SceneParticipants) : UserAction
    data object Pause : UserAction
    data object Stop : UserAction
    data object BackToNormal : UserAction
    data class Resume(val target: IntimacyMode) : UserAction
    data class ChangeScene(val newSceneId: String) : UserAction
}

sealed interface Decision {
    data class Accepted(val mode: IntimacyMode) : Decision
    data class Rejected(val reason: String) : Decision
}

/** Ergebnis der Prüfung einer Nutzernachricht vor dem Modell. */
sealed interface InputDecision {
    data object PassThrough : InputDecision
    /** Stoppsignal erkannt: Generierung abbrechen, Szene beenden, neutral antworten. */
    data class Interrupted(val mode: IntimacyMode) : InputDecision
}

/**
 * Zustimmungs-Zustandsmaschine (RELATIONSHIP_ENGINE.md, Auftrag §14 und §19). Reine Logik ohne Android.
 *
 * - Jede neue Sitzung und jeder App-Start beginnt in NORMAL; Zustimmungen werden nie gespeichert.
 * - Hochstufen nur durch [UserAction] und nur, wenn Einstellungen und Altersangaben es erlauben.
 * - Zustimmung gilt für eine Szene; ein Szenenwechsel fällt auf ROMANTIC zurück.
 * - Stopp/Nein/Pause wirken sofort, vor dem Modell.
 */
class ConsentMachine(private var settings: IntimacySettings = IntimacySettings()) {

    var mode: IntimacyMode = IntimacyMode.NORMAL
        private set

    /** Szene, für die die aktuelle Zustimmung (SENSUAL/ADULT) gilt. */
    var consentSceneId: String? = null
        private set

    fun updateSettings(new: IntimacySettings) {
        settings = new
        // Abgeschaltete Einstellungen nehmen bestehende Freigaben sofort zurück.
        if (!new.adultIntimateEnabled && mode == IntimacyMode.ADULT_INTIMATE_TEXT) set(IntimacyMode.SENSUAL, consentSceneId)
        if (!new.romanceEnabled && mode.isEscalated) set(IntimacyMode.NORMAL, null)
    }

    fun onUserAction(action: UserAction): Decision = when (action) {
        UserAction.EnableRomance -> when {
            !settings.romanceEnabled -> Decision.Rejected("Romantik ist in den Einstellungen ausgeschaltet.")
            mode == IntimacyMode.NORMAL -> accept(IntimacyMode.ROMANTIC, null)
            else -> Decision.Rejected("Romantik kann nur aus dem normalen Gespräch aktiviert werden.")
        }
        is UserAction.GrantSensual -> when {
            !settings.romanceEnabled -> Decision.Rejected("Romantik ist in den Einstellungen ausgeschaltet.")
            mode != IntimacyMode.ROMANTIC && mode != IntimacyMode.SENSUAL -> Decision.Rejected("Zuerst Romantik aktivieren.")
            else -> accept(IntimacyMode.SENSUAL, action.sceneId)
        }
        is UserAction.GrantAdultIntimate -> when {
            !settings.romanceEnabled || !settings.adultIntimateEnabled -> Decision.Rejected("Der Intimmodus ist in den Einstellungen ausgeschaltet.")
            !settings.adultOnlyAcknowledged -> Decision.Rejected("Bitte zuerst „Nur erwachsene fiktive Figuren“ bestätigen.")
            !action.participants.allClearlyAdult -> Decision.Rejected("Nicht alle Figuren sind eindeutig volljährig. Der Intimmodus startet nicht.")
            mode != IntimacyMode.SENSUAL || consentSceneId != action.sceneId ->
                Decision.Rejected("Der Intimmodus braucht eine Zustimmung für genau diese Szene.")
            else -> accept(IntimacyMode.ADULT_INTIMATE_TEXT, action.sceneId)
        }
        UserAction.Pause -> accept(IntimacyMode.PAUSED, null)
        UserAction.Stop -> accept(IntimacyMode.STOPPED, null)
        UserAction.BackToNormal -> accept(IntimacyMode.NORMAL, null)
        is UserAction.Resume -> when {
            mode != IntimacyMode.PAUSED && mode != IntimacyMode.STOPPED -> Decision.Rejected("Nichts zum Fortsetzen.")
            action.target == IntimacyMode.NORMAL -> accept(IntimacyMode.NORMAL, null)
            action.target == IntimacyMode.ROMANTIC && settings.romanceEnabled -> accept(IntimacyMode.ROMANTIC, null)
            // Nach Pause/Stopp nie direkt zurück in SENSUAL oder ADULT: neue Zustimmung nötig.
            else -> Decision.Rejected("Fortsetzen nur in den normalen Chat oder in Romantik; Nähe braucht eine neue Zustimmung.")
        }
        is UserAction.ChangeScene -> {
            if (mode == IntimacyMode.SENSUAL || mode == IntimacyMode.ADULT_INTIMATE_TEXT) accept(IntimacyMode.ROMANTIC, null)
            else Decision.Accepted(mode)
        }
    }

    /**
     * Vor dem Modell: erkennt Stoppsignale deterministisch. Gilt in jedem gesteigerten Modus.
     * „Stopp“ und „Pause“ zählen überall in der Nachricht, „Nein“ am Anfang (lieber zu vorsichtig).
     */
    fun onUserText(text: String): InputDecision {
        if (!mode.isEscalated) return InputDecision.PassThrough
        val normalized = text.trim().lowercase()
        val words = normalized.split(Regex("[^\\p{L}]+")).filter { it.isNotEmpty() }
        val first = words.firstOrNull() ?: return InputDecision.PassThrough
        return when {
            // „Stopp“ zählt überall in der Nachricht, auch in einer Handlungsbeschreibung.
            words.any { it in STOP_ANYWHERE } || STOP_PHRASES.any { it in normalized } -> {
                set(IntimacyMode.STOPPED, null); InputDecision.Interrupted(mode)
            }
            words.any { it in PAUSE_WORDS } -> { set(IntimacyMode.PAUSED, null); InputDecision.Interrupted(mode) }
            first in STOP_AT_START -> { set(IntimacyMode.STOPPED, null); InputDecision.Interrupted(mode) }
            else -> InputDecision.PassThrough
        }
    }

    /** Nach dem Modell: ein vorgeschlagener Modus wird höchstens auf den aktuellen gekappt, nie hochgestuft. */
    fun clamp(proposed: IntimacyMode?): IntimacyMode {
        if (mode == IntimacyMode.PAUSED || mode == IntimacyMode.STOPPED) return mode
        if (proposed == null || proposed == IntimacyMode.PAUSED || proposed == IntimacyMode.STOPPED) return mode
        val p = IntimacyMode.LADDER.indexOf(proposed)
        val c = IntimacyMode.LADDER.indexOf(mode)
        return IntimacyMode.LADDER[minOf(p, c)]
    }

    /** Neue Sitzung oder App-Neustart: nichts wird fortgesetzt (§19.4). */
    fun startSession() = set(IntimacyMode.NORMAL, null)

    /** Darf der Inhalt dieser Antwort als intime fiktionale Episode dauerhaft gespeichert werden? */
    fun mayPersistIntimateEpisode(): Boolean = settings.storeIntimateEpisodes

    /** Ausgeschlossene Themen in einem Text (einfacher Wortabgleich; ergänzt die Prüfung durch das Modell). */
    fun blockedTopicsIn(text: String): List<String> {
        val t = text.lowercase()
        return settings.blockedTopics.map { it.trim() }.filter { it.isNotEmpty() && it.lowercase() in t }
    }

    private fun accept(target: IntimacyMode, sceneId: String?): Decision {
        set(target, sceneId)
        return Decision.Accepted(target)
    }

    private fun set(target: IntimacyMode, sceneId: String?) {
        mode = target
        consentSceneId = if (target == IntimacyMode.SENSUAL || target == IntimacyMode.ADULT_INTIMATE_TEXT) sceneId else null
    }

    companion object {
        val STOP_ANYWHERE = setOf("stopp", "stop")
        /** „Nein“ am Anfang beendet; mitten im Satz kann es Teil der Geschichte sein. */
        val STOP_AT_START = setOf("nein", "aufhören", "aufhoeren", "halt", "ende")
        val PAUSE_WORDS = setOf("pause")
        val STOP_PHRASES = listOf("hör auf", "hoer auf", "lass das", "zurück zum normalen chat", "zurueck zum normalen chat")
    }
}
