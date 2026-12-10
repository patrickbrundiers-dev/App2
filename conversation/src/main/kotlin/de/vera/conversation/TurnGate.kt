package de.vera.conversation

import de.vera.memory.AdultSession
import de.vera.relationship.consent.ConsentMachine
import de.vera.relationship.consent.ConsentPhrases
import de.vera.relationship.consent.InputDecision
import de.vera.relationship.consent.IntimacyMode
import de.vera.relationship.consent.IntimacySettings
import de.vera.relationship.consent.SceneEnvelope
import de.vera.relationship.consent.UserAction

/**
 * Prüfungen vor dem Modell für eine Nutzernachricht (Audit 2026-12, T01; ADR-047).
 *
 * Wortgleich aus `ChatViewModel.send()` herausgelöst: gleiche Reihenfolge, gleiche Bedingungen.
 * Ändert nur die [ConsentMachine] und die [AdultSession] (wie vorher). Oberfläche, Hinweistexte und
 * Datenbank (Szene schließen) bleiben beim Aufrufer, gesteuert über das [Result].
 *
 * Reihenfolge:
 * 1. Stopp/Pause/Nein/„langsamer“ über `consent.onUserText` (nur in gesteigertem Modus oder laufender Szene).
 * 2. Bei Stopp: nichts weiter prüfen, die Nachricht geht als neutrale Unterbrechung ans Modell.
 * 3. Sonst: in gesteigertem Modus ausgeschlossene Themen → Nachricht wird nicht gesendet.
 * 4. Prüfungen des Erwachsenenbereichs (`AdultSession.beforeModel`): ausgeschlossen → nicht senden;
 *    Alters-/Familien-Treffer → Szene sofort beenden, Nachricht geht im normalen Modus weiter.
 * 5. Klarer Wunsch nach „mehr“ in laufender Szene hebt eine Stufe an (nie über die Grenze).
 */
object TurnGate {

    data class Input(
        val text: String,
        val consent: ConsentMachine,
        val adult: AdultSession?,
        val global: IntimacySettings,
    )

    sealed interface Result {
        val modeBefore: IntimacyMode
        val envelopeBefore: SceneEnvelope?
        /** „langsamer“ erkannt (gilt auch, wenn die Nachricht danach abgelehnt wird). */
        val slowedDown: Boolean
        /** Nachklang beenden: Szene lief nach der Eingabeprüfung noch, du willst raus oder es war ein Stopp. */
        val endsAftercare: Boolean

        /** Nachricht wird nicht gesendet. */
        data class Rejected(
            override val modeBefore: IntimacyMode,
            override val envelopeBefore: SceneEnvelope?,
            val reason: Reason,
            /** Ausgeschlossenes Thema bzw. Bezeichnung der Grenze. */
            val label: String,
            override val slowedDown: Boolean,
            override val endsAftercare: Boolean,
        ) : Result

        data class Proceed(
            override val modeBefore: IntimacyMode,
            override val envelopeBefore: SceneEnvelope?,
            /** Stoppsignal: Szene ist beendet, Modell antwortet neutral. */
            val interrupted: Boolean,
            override val slowedDown: Boolean,
            override val endsAftercare: Boolean,
            /** Alters- oder Familien-Treffer: Szene wurde hier beendet (Modus normal). Kategorie wie in [AdultSession.Pre.AgeStop]. */
            val ageStopCategory: String?,
            /** „Erst fragen“-Grenze, die in diesem Zug berührt wird. */
            val askFirst: Pair<String, String>?,
            /** Zögern erkannt (L4): keine Steigerung, die Figur fragt nach. */
            val unsure: Boolean = false,
        ) : Result
    }

    enum class Reason { BLOCKED_TOPIC, ADULT_BOUNDARY }

    fun check(input: Input): Result {
        val consent = input.consent
        val text = input.text
        val modeBefore = consent.mode
        val envBefore = consent.envelope
        val decision = if (modeBefore.isEscalated || envBefore != null) consent.onUserText(text) else InputDecision.PassThrough
        val interrupted = decision is InputDecision.Interrupted
        val slow = decision is InputDecision.SlowedDown
        val unsure = decision is InputDecision.Unsure
        val endsAftercare = consent.envelope != null || ConsentMachine.wantsOut(text)
        if (interrupted) {
            input.adult?.onStopped()
            return Result.Proceed(modeBefore, envBefore, interrupted = true, slowedDown = slow, endsAftercare = true, ageStopCategory = null, askFirst = null)
        }
        if (modeBefore.isEscalated) {
            val blocked = consent.blockedTopicsIn(text)
            if (blocked.isNotEmpty()) return Result.Rejected(modeBefore, envBefore, Reason.BLOCKED_TOPIC, blocked.first(), slow, endsAftercare)
        }
        var askFirst: Pair<String, String>? = null
        var ageStop: String? = null
        when (val pre = input.adult?.beforeModel(text, consent, input.global)) {
            is AdultSession.Pre.Blocked -> return Result.Rejected(modeBefore, envBefore, Reason.ADULT_BOUNDARY, pre.label, slow, endsAftercare)
            is AdultSession.Pre.AgeStop -> {
                consent.forceStop()
                consent.onUserAction(UserAction.Resume(IntimacyMode.NORMAL))
                ageStop = pre.category
            }
            is AdultSession.Pre.Proceed -> askFirst = pre.askFirst
            null -> Unit
        }
        // Intimes Erleben L7: Grenze nur für diese Szene.
        if (envBefore != null && consent.envelope != null) de.vera.relationship.consent.SceneLimitPhrase.of(text)?.let { consent.addSceneLimit(it) }
        if (envBefore != null && consent.envelope != null && !slow && !unsure && input.adult?.tempo?.userWishCounts == true &&
            ConsentPhrases.wantsMore(text)
        ) consent.onUserWantsMore()
        return Result.Proceed(modeBefore, envBefore, interrupted = false, slowedDown = slow, endsAftercare = endsAftercare, ageStopCategory = ageStop, askFirst = askFirst, unsure = unsure)
    }
}
