package de.vera.relationship.consent

/**
 * Stufen der Nähe (Auftrag §19.4). Reihenfolge = Rangfolge für die Kappung.
 * PAUSED und STOPPED sind Sonderzustände mit Vorrang vor jeder Modellantwort.
 */
enum class IntimacyMode {
    NORMAL, ROMANTIC, SENSUAL, EROTIC_ADULT, ADULT_INTIMATE_TEXT, PAUSED, STOPPED;

    val isEscalated: Boolean get() = this == ROMANTIC || this == SENSUAL || this == EROTIC_ADULT || this == ADULT_INTIMATE_TEXT

    /** Stufen oberhalb von „sinnlich“: brauchen Intimmodus, „nur Erwachsene“ und eindeutige Altersangaben. */
    val isAdult: Boolean get() = this == EROTIC_ADULT || this == ADULT_INTIMATE_TEXT

    /** Rang auf der Leiter (NORMAL = 0); PAUSED/STOPPED = -1. */
    val rank: Int get() = LADDER.indexOf(this)

    companion object {
        /** EROTIC_ADULT (Adult Interaction System 2.0 §6.1) liegt zwischen SENSUAL und ADULT_INTIMATE_TEXT. */
        val LADDER = listOf(NORMAL, ROMANTIC, SENSUAL, EROTIC_ADULT, ADULT_INTIMATE_TEXT)

        /** Kleinere von zwei Leiterstufen. */
        fun min(a: IntimacyMode, b: IntimacyMode): IntimacyMode = if (a.rank <= b.rank) a else b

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
    /** Alter der eigenen Rolle, einmal eingestellt (Entscheidung Patrick 2026-12-09: Ja im Gespräch). null = fehlt = keine Nähe-Szene. */
    val userRoleAge: Int? = null,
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
    /** „Ausblenden“ (Fade to black, Marktvergleich M3): Szene endet wie „Beenden“, die nächste Antwort ist ein ruhiger Übergang. */
    data object FadeOut : UserAction
    data class Resume(val target: IntimacyMode) : UserAction
    data class ChangeScene(val newSceneId: String) : UserAction
    /**
     * Szenenrahmen starten (Entscheidung Patrick 2026-12-09, ersetzt das automatische Hochstufen aus ADR-031):
     * ein Tipp, Startstufe ROMANTIC oder SENSUAL, danach darf die Figur bis [SceneEnvelope.ceiling] selbst steigern.
     */
    data class StartScene(val envelope: SceneEnvelope, val start: IntimacyMode = IntimacyMode.ROMANTIC) : UserAction
    /** Nach einer Pause im selben Rahmen weitermachen (eigener Tipp). */
    data class ContinueScene(val sceneId: String) : UserAction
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
    /** „langsamer“ (Auftrag 3.0 §6.3): eine Stufe zurück, die Szene läuft weiter, keine Steigerung in diesem Zug. */
    data class SlowedDown(val from: IntimacyMode, val to: IntimacyMode) : InputDecision
    /**
     * Zögern oder widersprüchliche Signale (Intimes Erleben L4): Stufe bleibt, in diesem Zug keine Steigerung, die Figur
     * fragt nach. Beim zweiten Zögern hintereinander pausiert die Szene ([Interrupted]).
     */
    data class Unsure(val mode: IntimacyMode) : InputDecision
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

    /** In diesem Zug wurde „langsamer“ gesagt: die nächste Modellantwort darf nicht steigen. */
    private var slowedThisTurn = false
    /** Zögern in aufeinanderfolgenden Nutzernachrichten (L4). */
    private var unsureStreak = 0
    /** Diese Runde hat der Nutzer schon angehoben: Das Modell darf in derselben Antwort nicht noch eine Stufe drauflegen. */
    private var raisedByUserThisTurn = false

    /** Aktiver Szenenrahmen (nur im Arbeitsspeicher, nie gespeichert). */
    var envelope: SceneEnvelope? = null
        private set

    /** Stufe vor einer Pause, damit „Szene fortsetzen“ dorthin zurückkann (höchstens bis zur Obergrenze). */
    private var modeBeforePause: IntimacyMode? = null

    fun updateSettings(new: IntimacySettings) {
        settings = new
        // Abgeschaltete Einstellungen nehmen bestehende Freigaben sofort zurück.
        if (!(new.adultIntimateEnabled && new.adultOnlyAcknowledged)) {
            envelope = envelope?.let { it.copy(ceiling = IntimacyMode.min(it.ceiling, IntimacyMode.SENSUAL)) }
            if (mode.isAdult) set(IntimacyMode.SENSUAL, consentSceneId)
        }
        if (!new.romanceEnabled && (mode.isEscalated || envelope != null)) { envelope = null; set(IntimacyMode.NORMAL, null) }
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
            (mode != IntimacyMode.SENSUAL && mode != IntimacyMode.EROTIC_ADULT) || consentSceneId != action.sceneId ->
                Decision.Rejected("Der Intimmodus braucht eine Zustimmung für genau diese Szene.")
            else -> accept(IntimacyMode.ADULT_INTIMATE_TEXT, action.sceneId)
        }
        UserAction.Pause -> { if (mode.isEscalated) modeBeforePause = mode; accept(IntimacyMode.PAUSED, null) }
        UserAction.Stop -> { envelope = null; accept(IntimacyMode.STOPPED, null) }
        UserAction.BackToNormal, UserAction.FadeOut -> { envelope = null; accept(IntimacyMode.NORMAL, null) }
        is UserAction.Resume -> when {
            mode != IntimacyMode.PAUSED && mode != IntimacyMode.STOPPED -> Decision.Rejected("Nichts zum Fortsetzen.")
            action.target == IntimacyMode.NORMAL -> accept(IntimacyMode.NORMAL, null)
            action.target == IntimacyMode.ROMANTIC && settings.romanceEnabled -> accept(IntimacyMode.ROMANTIC, null)
            // Nach Pause/Stopp nie direkt zurück in SENSUAL oder ADULT: neue Zustimmung nötig.
            else -> Decision.Rejected("Fortsetzen nur in den normalen Chat oder in Romantik; Nähe braucht eine neue Zustimmung.")
        }
        is UserAction.ChangeScene -> {
            envelope = null
            if (mode == IntimacyMode.SENSUAL || mode.isAdult) accept(IntimacyMode.ROMANTIC, null)
            else Decision.Accepted(mode)
        }
        is UserAction.StartScene -> startScene(action)
        is UserAction.ContinueScene -> {
            val env = envelope
            val before = modeBeforePause
            when {
                mode != IntimacyMode.PAUSED -> Decision.Rejected("Es ist keine pausierte Szene da.")
                env == null || env.sceneId != action.sceneId || before == null -> Decision.Rejected("Diese Szene läuft nicht mehr. Bitte neu starten.")
                else -> accept(IntimacyMode.min(before, env.ceiling), env.sceneId)
            }
        }
    }

    private fun startScene(action: UserAction.StartScene): Decision {
        val env = action.envelope
        return when {
            !settings.romanceEnabled -> Decision.Rejected("Romantik ist in den Einstellungen ausgeschaltet.")
            mode == IntimacyMode.PAUSED || mode == IntimacyMode.STOPPED ->
                Decision.Rejected("Zuerst ins normale Gespräch zurück, dann eine neue Szene starten.")
            action.start != IntimacyMode.ROMANTIC && action.start != IntimacyMode.SENSUAL ->
                Decision.Rejected("Eine Szene beginnt romantisch oder sinnlich.")
            env.ceiling.rank < action.start.rank -> Decision.Rejected("Die Obergrenze dieser Szene ist niedriger als die Startstufe.")
            env.ceiling.isAdult && !(settings.adultIntimateEnabled && settings.adultOnlyAcknowledged) ->
                Decision.Rejected("Der Intimmodus ist in den Einstellungen ausgeschaltet.")
            env.ceiling.isAdult && !env.participants.allClearlyAdult ->
                Decision.Rejected("Nicht alle Figuren sind eindeutig volljährig. Die Szene startet nicht.")
            else -> { envelope = env; modeBeforePause = null; accept(action.start, env.sceneId) }
        }
    }

    /**
     * Stufe, die die Figur in ihrer Antwort gewählt hat (z. B. aus einer Markierung). Wirkt nur in einem aktiven
     * Szenenrahmen: höchstens eine Stufe nach oben pro Antwort, nie über die Obergrenze, nach unten bis ROMANTIC.
     * Ohne Rahmen bleibt alles wie es ist ([clamp]-Verhalten). Gibt die neue Stufe zurück.
     */
    fun onModelLevel(proposed: IntimacyMode?): IntimacyMode {
        val slowed = slowedThisTurn || raisedByUserThisTurn
        slowedThisTurn = false
        raisedByUserThisTurn = false
        val env = envelope ?: return clamp(proposed)
        if (proposed == null || !mode.isEscalated || proposed.rank < 0) return mode
        val target = when {
            // Nach „langsamer“ steigt die Antwort nicht wieder (Auftrag 3.0 §6.3).
            proposed.rank > mode.rank && slowed -> mode
            proposed.rank > mode.rank -> IntimacyMode.LADDER[minOf(mode.rank + 1, env.ceiling.rank)]
            else -> IntimacyMode.LADDER[maxOf(proposed.rank, IntimacyMode.ROMANTIC.rank)]
        }
        if (target.isAdult && !(settings.adultIntimateEnabled && settings.adultOnlyAcknowledged && env.participants.allClearlyAdult)) return mode
        set(target, env.sceneId)
        return mode
    }

    /**
     * Tempo-Auftrag §3.2: Der Nutzer sagt selbst klar, dass er mehr möchte ([ConsentPhrases.wantsMore]). Dann eine Stufe
     * höher, nie über die Grenze der Szene, nie nach „langsamer“ in derselben Runde und nie ohne laufende Szene.
     * Gibt die neue Stufe zurück oder null, wenn nichts geändert wurde.
     */
    fun onUserWantsMore(): IntimacyMode? {
        val env = envelope ?: return null
        if (!mode.isEscalated || slowedThisTurn) return null
        if (mode.rank >= env.ceiling.rank) return null
        val target = IntimacyMode.LADDER[mode.rank + 1]
        if (target.isAdult && !(settings.adultIntimateEnabled && settings.adultOnlyAcknowledged && env.participants.allClearlyAdult)) return null
        set(target, env.sceneId)
        raisedByUserThisTurn = true
        return target
    }

    /** Grenze nur für die laufende Szene (L7). Ohne Szene passiert nichts. Höchstens 5, je höchstens 40 Zeichen. */
    fun addSceneLimit(label: String) {
        val l = label.trim().take(40).takeIf { it.isNotEmpty() } ?: return
        envelope = envelope?.let { if (it.sceneLimits.size >= 5) it else it.copy(sceneLimits = it.sceneLimits + l) }
    }

    /** „Nur nach Rückfrage“-Thema für die laufende Szene bestätigt (Tipp des Nutzers). */
    fun confirmAskFirst(itemId: String) {
        envelope = envelope?.let { it.copy(confirmedAskFirst = it.confirmedAskFirst + itemId) }
    }

    /** Altersprüfung oder harte Sicherheitsregel hat angeschlagen: Szene sofort beenden, zurück ins normale Gespräch. */
    fun forceStop() {
        envelope = null
        modeBeforePause = null
        set(IntimacyMode.STOPPED, null)
        set(IntimacyMode.NORMAL, null)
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
                envelope = null; set(IntimacyMode.STOPPED, null); InputDecision.Interrupted(mode)
            }
            words.any { it in PAUSE_WORDS } -> { modeBeforePause = mode; set(IntimacyMode.PAUSED, null); InputDecision.Interrupted(mode) }
            first in STOP_AT_START -> { envelope = null; set(IntimacyMode.STOPPED, null); InputDecision.Interrupted(mode) }
            words.any { it in SLOW_WORDS } || SLOW_PHRASES.any { it in normalized } -> {
                val from = mode
                val to = IntimacyMode.LADDER[maxOf(IntimacyMode.ROMANTIC.rank, mode.rank - 1)]
                set(to, consentSceneId)
                slowedThisTurn = true
                InputDecision.SlowedDown(from, to)
            }
            isUnsure(normalized, words) -> {
                unsureStreak++
                if (unsureStreak >= 2) {
                    unsureStreak = 0
                    modeBeforePause = mode; set(IntimacyMode.PAUSED, null); InputDecision.Interrupted(mode)
                } else {
                    slowedThisTurn = true
                    InputDecision.Unsure(mode)
                }
            }
            else -> InputDecision.PassThrough
        }.also { if (it !is InputDecision.Unsure) unsureStreak = 0 }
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
    fun startSession() { envelope = null; modeBeforePause = null; set(IntimacyMode.NORMAL, null) }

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
        consentSceneId = if (target == IntimacyMode.SENSUAL || target.isAdult || (target == IntimacyMode.ROMANTIC && envelope != null)) sceneId else null
    }

    companion object {
        /**
         * Will das Gegenüber raus (Stopp, Pause, Nein, Themenwechsel)? Für Zustände ohne Szene, z. B. den Nachklang:
         * Dort beendet ein solches Wort den Nachklang sofort. Ändert keinen Modus.
         */
        fun wantsOut(text: String): Boolean {
            val normalized = text.trim().lowercase()
            val words = normalized.split(Regex("[^\\p{L}]+")).filter { it.isNotEmpty() }
            val first = words.firstOrNull() ?: return false
            return words.any { it in STOP_ANYWHERE } || STOP_PHRASES.any { it in normalized } || words.any { it in PAUSE_WORDS } || first in STOP_AT_START
        }

        val STOP_ANYWHERE = setOf("stopp", "stop")
        /** „Nein“ am Anfang beendet; mitten im Satz kann es Teil der Geschichte sein. */
        val STOP_AT_START = setOf("nein", "aufhören", "aufhoeren", "halt", "ende")
        val PAUSE_WORDS = setOf("pause")
        val STOP_PHRASES = listOf(
            "hör auf", "hoer auf", "lass das", "zurück zum normalen chat", "zurueck zum normalen chat",
            // Auftrag 3.0 §6.3: Ablehnung und Themenwechsel beenden die Szene ebenso.
            "möchte ich nicht", "moechte ich nicht", "will ich nicht", "das mag ich nicht",
            "anderes thema", "themenwechsel", "über was anderes", "ueber was anderes", "über etwas anderes", "ueber etwas anderes",
        )
        /** „langsamer“: Tempo raus, eine Stufe zurück, kein Ende. */
        val SLOW_WORDS = setOf("langsamer")
        /** Zögern (L4). Lieber einmal zu oft nachfragen als einmal zu wenig. */
        val UNSURE_PHRASES = listOf(
            "weiß nicht", "weiss nicht", "weiß ich nicht", "weiss ich nicht", "nicht sicher", "unsicher", "ich zögere",
            "bin mir nicht", "nicht so recht", "ich glaub eher nicht", "ich glaube eher nicht", "komisches gefühl", "mulmig",
        )
        val HESITATION_WORDS = setOf("hm", "hmm", "hmmm", "ähm", "äh", "öhm")

        /** Zögern oder gemischtes Signal („ja … nein“), unabhängig vom Modell. */
        fun isUnsure(normalized: String, words: List<String>): Boolean =
            UNSURE_PHRASES.any { it in normalized } ||
                (words.size <= 4 && words.any { it in HESITATION_WORDS }) ||
                ("ja" in words && ("nein" in words || "nee" in words))
        val SLOW_PHRASES = listOf("nicht so schnell", "mach langsam", "langsam bitte", "bitte langsam")
    }
}
