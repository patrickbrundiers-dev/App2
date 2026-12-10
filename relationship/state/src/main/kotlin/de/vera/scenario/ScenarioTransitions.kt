package de.vera.scenario

import de.vera.relationship.consent.AgeGuard
import de.vera.relationship.roles.FamilyGuard

/** Bedienhandlungen am Szenario (Konzept §3.2). Nur der Nutzer löst sie aus, nie das Modell. */
sealed interface ScenarioAction {
    data class Start(val type: ScenarioType, val title: String, val setting: String = "", val tone: String = "") : ScenarioAction
    data object Pause : ScenarioAction
    data object End : ScenarioAction
    data object Resume : ScenarioAction
    data object Archive : ScenarioAction
    data object Reopen : ScenarioAction
    /** App-Start oder Wiederherstellung einer Sicherung: Laufendes wird pausiert. */
    data object AppRestart : ScenarioAction
}

/** Was die Zustandsmaschine wissen muss. [scenario] = das betroffene Szenario (bei Start null). */
data class TransitionInput(
    val activeCharacterId: String,
    val scenario: Scenario?,
    /** Gibt es für diese Figur schon ein anderes laufendes Szenario? */
    val otherActive: Boolean,
    /** Läuft gerade ein Nähe-Szenenrahmen der ConsentMachine? */
    val adultSceneActive: Boolean,
)

sealed interface Transition {
    /**
     * [status] = neuer Status des Szenarios (bei Start: ACTIVE). [stopAdultSceneFirst] = vorher den Nähe-Rahmen per
     * `stopScene()` schließen. [mode] = Modus danach; nie ADULT_ROLEPLAY, denn dorthin führt nur der vorhandene Nähe-Start.
     */
    data class Accepted(val status: ScenarioStatus, val stopAdultSceneFirst: Boolean, val mode: InteractionMode) : Transition
    data class Rejected(val reason: String) : Transition
}

/**
 * Zustandsmaschine für Szenarien. Lehnt unzulässige Übergänge im Code ab; Prompttexte sind nie die Kontrolle.
 * Kein Übergang verändert Nähe-Stufe, Zustimmung oder Freigaben.
 */
object ScenarioTransitions {

    fun apply(i: TransitionInput, action: ScenarioAction): Transition {
        val s = i.scenario
        if (action !is ScenarioAction.Start && action != ScenarioAction.AppRestart) {
            if (s == null) return Transition.Rejected("Kein Szenario gewählt.")
            if (s.characterId != i.activeCharacterId) return Transition.Rejected("Das Szenario gehört zu einer anderen Figur.")
        }
        val stop = i.adultSceneActive
        return when (action) {
            is ScenarioAction.Start -> when {
                action.title.isBlank() -> Transition.Rejected("Bitte gib dem Erlebnis einen Titel.")
                action.title.length > Scenario.MAX_TITLE || action.setting.length > Scenario.MAX_SETTING || action.tone.length > Scenario.MAX_TONE ->
                    Transition.Rejected("Titel, Ausgangslage oder Ton ist zu lang.")
                i.otherActive -> Transition.Rejected("Es läuft schon ein Erlebnis mit dieser Figur. Bitte zuerst pausieren oder beenden.")
                else -> Transition.Accepted(ScenarioStatus.ACTIVE, stop, InteractionMode.MEETUP)
            }
            ScenarioAction.Pause -> if (s!!.status == ScenarioStatus.ACTIVE) Transition.Accepted(ScenarioStatus.PAUSED, stop, InteractionMode.CHAT)
            else Transition.Rejected("Nur ein laufendes Erlebnis kann pausiert werden.")
            ScenarioAction.End -> if (s!!.status == ScenarioStatus.ACTIVE || s.status == ScenarioStatus.PAUSED) Transition.Accepted(ScenarioStatus.ENDED, stop, InteractionMode.CHAT)
            else Transition.Rejected("Das Erlebnis ist schon beendet.")
            ScenarioAction.Resume -> when {
                s!!.status == ScenarioStatus.ACTIVE -> Transition.Accepted(ScenarioStatus.ACTIVE, false, InteractionMode.MEETUP)
                s.status != ScenarioStatus.PAUSED -> Transition.Rejected("Ein beendetes Erlebnis wird nicht von selbst fortgesetzt. Bitte zuerst wieder öffnen.")
                i.otherActive -> Transition.Rejected("Es läuft schon ein anderes Erlebnis mit dieser Figur.")
                // Fortsetzen beginnt immer ohne Nähe-Szene: Ein laufender Rahmen aus dem Chat wird vorher geschlossen.
                else -> Transition.Accepted(ScenarioStatus.ACTIVE, stop, InteractionMode.MEETUP)
            }
            ScenarioAction.Archive -> if (s!!.status == ScenarioStatus.ENDED) Transition.Accepted(ScenarioStatus.ARCHIVED, false, InteractionMode.CHAT)
            else Transition.Rejected("Archivieren geht erst nach dem Beenden.")
            ScenarioAction.Reopen -> if (s!!.status == ScenarioStatus.ENDED || s.status == ScenarioStatus.ARCHIVED) Transition.Accepted(ScenarioStatus.PAUSED, false, InteractionMode.CHAT)
            else Transition.Rejected("Nur beendete oder archivierte Erlebnisse können wieder geöffnet werden.")
            ScenarioAction.AppRestart -> when (s?.status) {
                ScenarioStatus.ACTIVE -> Transition.Accepted(ScenarioStatus.PAUSED, false, InteractionMode.CHAT)
                null -> Transition.Rejected("Kein Szenario gewählt.")
                else -> Transition.Accepted(s.status, false, InteractionMode.CHAT)
            }
        }
    }
}

/**
 * Szenariotexte (Titel, Ausgangslage, Ton, Snapshot) sind nie eine Freigabe. Enthalten sie einen Hinweis auf eine nicht
 * volljährige Figur oder eine Familienrolle, gibt es in diesem Szenario keine Nähe-Angebote. Das ist eine zusätzliche
 * Sperre; aufheben kann ein Szenariotext nie etwas (RoleGate/AdultPolicy bleiben maßgeblich).
 */
object ScenarioGuards {
    fun blocksNearness(s: Scenario): Boolean = blocksNearness(
        listOf(s.title, s.setting, s.tone, s.snapshot.location, s.snapshot.situation) + s.snapshot.openPoints + s.summary,
    )

    fun blocksNearness(texts: List<String>): Boolean {
        val all = texts.filter { it.isNotBlank() }.joinToString(" \n ")
        if (all.isBlank()) return false
        return AgeGuard.checkText(all) is AgeGuard.Result.Hit || FamilyGuard.checkSceneSetting(all) || FamilyGuard.checkTurn(all)
    }

    /** Text darf in den Szenariozustand übernommen werden (kein Alters- oder Familientreffer). */
    fun acceptable(text: String): Boolean = text.isBlank() || !blocksNearness(listOf(text))
}
