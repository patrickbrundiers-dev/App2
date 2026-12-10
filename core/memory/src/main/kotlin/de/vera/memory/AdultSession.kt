package de.vera.memory

import de.vera.core.model.CharacterId
import de.vera.relationship.consent.AdultCharacterSettings
import de.vera.relationship.consent.AdultContextBuilder
import de.vera.relationship.consent.AdultExpressionCompiler
import de.vera.relationship.consent.Tempo
import de.vera.relationship.consent.AdultItem
import de.vera.relationship.consent.AdultPolicy
import de.vera.relationship.consent.AgeGuard
import de.vera.relationship.consent.BoundaryChecker
import de.vera.relationship.consent.ConsentMachine
import de.vera.relationship.consent.InitiativeBudget
import de.vera.relationship.consent.InitiativeKind
import de.vera.relationship.consent.InitiativeLevel
import de.vera.relationship.consent.IntimacyMode
import de.vera.relationship.consent.IntimacySettings
import de.vera.relationship.consent.ModelMarkers
import de.vera.relationship.consent.PreferenceLearner
import de.vera.relationship.roles.FamilyGuard
import de.vera.relationship.roles.RoleGate

/**
 * Erwachsenenbereich im Chat (Phase C4): bündelt die reine Logik aus `:relationship:consent` mit den gespeicherten
 * Daten einer Figur für genau ein Gespräch. Kein Android, damit es in der Cloud getestet werden kann.
 * Die [ConsentMachine] bleibt im ChatViewModel und ist die einzige Stelle, die den Modus ändert.
 */
class AdultSession(
    val characterId: CharacterId,
    val settings: AdultCharacterSettings?,
    items: List<AdultItem>,
    /** Eigenschaften aus dem Charaktereditor 2.0 (Schlüssel → Werte), nur lesend. */
    val traits: Map<String, List<String>>,
    /**
     * Rollen- und Familienprüfung dieser Figur (Rollensystem 3.1). null = nicht geprüft = 18+ gesperrt.
     * Wird beim Laden aus Rolle, Freitext und Beziehungsnetz berechnet, nie aus dem Modell.
     */
    val roleGate: RoleGate.Result? = null,
) {
    /** Vorlieben und Grenzen dieser Figur; nach dem Lernen aktualisiert, damit kein Eintrag doppelt entsteht. */
    var items: List<AdultItem> = items
        private set

    /** Tempo dieser Figur (Tempo-Auftrag §3.1). Nur Ablauf, nie Zustimmung. */
    val tempo: Tempo = Tempo.of(settings?.sceneStyle)

    private val budget = InitiativeBudget(
        settings?.takeIf { it.enabled }?.initiative ?: InitiativeLevel.OFF,
        when (tempo) {
            Tempo.SLOW -> InitiativeBudget.MIN_MESSAGES
            Tempo.BALANCED -> InitiativeBudget.MIN_MESSAGES_BALANCED
            Tempo.DIRECT -> InitiativeBudget.MIN_MESSAGES_DIRECT
        },
    )
    private var suggestionOpenFor = -1

    /** Szene hatte einen Altersschutz-Treffer: kein Lernen, keine Erinnerung. */
    var ageGuardHit = false
        private set

    /** Familienwort in Szene, Nachricht oder Antwort: Szene beendet, kein Lernen, keine Erinnerung. */
    var familyGuardHit = false
        private set

    /** Letzter Grenzen-Hinweis für die nächste Antwort (umlenken / nachfragen). */
    private var turnNotes: List<String> = emptyList()

    /** Satz der letzten Nutzernachricht mit einer Wertung („mag ich“, „lieber nicht“), Beleg für das Lernen (C7). */
    private var cueQuote: String? = null

    val enabled: Boolean get() = settings?.enabled == true

    fun boundaries(global: IntimacySettings) = BoundaryChecker(global.blockedTopics, items)

    // ------------------------------------------------------------------ vor dem Modell

    sealed interface Pre {
        /** Weiter; [askFirst] = Thema braucht noch eine Bestätigung (Chip anzeigen). */
        data class Proceed(val askFirst: Pair<String, String>? = null) : Pre
        /** Nachricht nicht senden. */
        data class Blocked(val label: String) : Pre
        /** Altersschutz: Szene sofort beenden, Nachricht normal (ohne 18+) beantworten. */
        data class AgeStop(val category: String) : Pre
    }

    /** Prüft die Nutzernachricht. Nur innerhalb eines gesteigerten Modus streng; im normalen Chat nur global Ausgeschlossenes. */
    fun beforeModel(text: String, consent: ConsentMachine, global: IntimacySettings): Pre {
        turnNotes = emptyList()
        cueQuote = if (settings?.learningEnabled == true && consent.envelope != null) cueSentence(text) else null
        budget.onMessage()
        if (suggestionOpenFor >= 0 && ++suggestionOpenFor > 3) { budget.onDeclined(); suggestionOpenFor = -1 }
        val env = consent.envelope
        if (env != null) {
            val age = AgeGuard.checkText(text)
            if (age is AgeGuard.Result.Hit) { ageGuardHit = true; return Pre.AgeStop(age.category) }
            if (FamilyGuard.checkTurn(text)) { familyGuardHit = true; return Pre.AgeStop(FAMILY_CATEGORY) }
        }
        if (!consent.mode.isEscalated && env == null) return Pre.Proceed()
        return when (val r = boundaries(global).check(text, env?.confirmedAskFirst.orEmpty())) {
            is BoundaryChecker.Result.Blocked -> Pre.Blocked(r.label)
            is BoundaryChecker.Result.Redirect -> { turnNotes = listOf("Dein Gegenüber spricht „${r.label}“ an. Das magst du in solchen Szenen nicht: lenke freundlich und in deiner Art um."); Pre.Proceed() }
            is BoundaryChecker.Result.AskFirst -> { turnNotes = listOf("Dein Gegenüber spricht „${r.label}“ an. Frag erst kurz nach, ob das gerade für euch passt, und geh noch nicht dorthin."); Pre.Proceed(r.itemId to r.label) }
            BoundaryChecker.Result.Clear -> Pre.Proceed()
        }
    }

    /** Ein Vorschlag der Figur wurde per Tipp angenommen oder ausdrücklich abgelehnt. */
    fun onSuggestionAnswered(accepted: Boolean) {
        suggestionOpenFor = -1
        if (!accepted) budget.onDeclined()
    }

    /** Nein, Stopp oder Pause: in diesem Gespräch keine neuen Vorschläge mehr. */
    fun onStopped() { budget.onDeclined(); suggestionOpenFor = -1 }

    // ------------------------------------------------------------------ Prompt

    data class Plan(
        val policy: AdultPolicy.Result,
        /** Ans Ende des Systemprompts (PromptInput.protectedLines). Leer, wenn nicht erlaubt. */
        val protectedLines: List<String>,
        /** Für den normalen Chat: Erlaubnis, eine Szene/Romantik vorzuschlagen (kommt zu den modeInstructions). */
        val initiativeLines: List<String>,
    )

    fun plan(
        consent: ConsentMachine,
        global: IntimacySettings,
        characterAge: Int?,
        unlocked: Boolean,
        currentSceneId: String?,
        relationshipMaxOffer: IntimacyMode,
        sceneSetting: String,
        sceneState: String,
        memories: List<String>,
    ): Plan {
        val policy = AdultPolicy.check(
            AdultPolicy.Input(
                global, settings, characterAge, unlocked, consent.mode, consent.envelope, currentSceneId, relationshipMaxOffer, ageGuardHit,
                roleGate = roleGate, familyGuardHit = familyGuardHit,
            ),
        )
        val kinds = settings?.initiativeKinds.orEmpty()
        val mayInitiate = budget.mayInitiateNow() && kinds.isNotEmpty()
        val prot = if (policy is AdultPolicy.Result.Allowed) {
            AdultContextBuilder.build(
                AdultContextBuilder.Input(
                    policy, consent.mode, AdultExpressionCompiler.compile(traits, settings ?: AdultCharacterSettings.OFF), boundaries(global),
                    items.filter { it.isActive }, sceneSetting, sceneState, consent.envelope?.participants,
                    if (settings?.sceneStyle?.continuity == false) emptyList() else memories,
                    initiativeAllowed = false, style = settings?.sceneStyle ?: de.vera.relationship.consent.AdultSceneStyle(),
                ),
            ) + turnNotes + listOfNotNull(ModelMarkers.PREFERENCE_INSTRUCTION.takeIf { cueQuote != null }) +
                listOfNotNull(consent.envelope?.sceneLimits?.takeIf { it.isNotEmpty() }?.let { l ->
                    "Nur für diese Szene hat dein Gegenüber ausgeschlossen: ${l.joinToString(", ")}. Biete das nicht an und greif es nicht auf."
                })
        } else emptyList()
        // Vorschlag einer Szene nur im normalen Chat, wenn alles außer dem Rahmen erlaubt ist.
        val initiative = if (policy is AdultPolicy.Result.OnlyNormal && policy.reason == AdultPolicy.Reason.NO_SCENE && mayInitiate &&
            consent.mode != IntimacyMode.PAUSED && consent.mode != IntimacyMode.STOPPED &&
            AdultPolicy.effectiveCeiling(global, settings, relationshipMaxOffer, roleGate).rank >= IntimacyMode.ROMANTIC.rank
        ) initiativeLines(kinds) else emptyList()
        return Plan(policy, prot, initiative)
    }

    private fun initiativeLines(kinds: Set<InitiativeKind>): List<String> = buildList {
        if (InitiativeKind.FLIRT in kinds) add("Wenn es zur Stimmung passt, darfst du ein wenig flirten, ohne zu drängen.")
        if (InitiativeKind.SUGGEST_ROMANCE in kinds || InitiativeKind.SUGGEST_SCENE in kinds) {
            add("Wenn es gerade wirklich gut passt, darfst du in deiner Art fragen, ob dein Gegenüber sich mehr Nähe mit dir wünscht. " +
                "Stell es als echte Frage, auf die man Ja oder Nein sagen kann, und schreib dann ganz am Ende [[vorschlag:szene]]. " +
                "Mach das höchstens einmal, dräng nie und nimm ein Nein einfach an.")
        }
    }

    /**
     * Vorschau für die Profilseite („So wirkt es“, Auftrag §13): der geschützte Block, wie ihn das Modell in einer Szene
     * auf der höchsten Stufe bekäme. Erzeugt keinen Modelltext.
     */
    fun preview(global: IntimacySettings, atMost: IntimacyMode? = null): List<String> {
        val s = settings?.takeIf { it.enabled } ?: return emptyList()
        // Probelauf (3.0 §13): höchstens die angegebene Stufe, nie über der gespeicherten Grenze.
        val mode = atMost?.takeIf { it.rank < s.maxMode.rank } ?: s.maxMode
        return AdultContextBuilder.build(
            AdultContextBuilder.Input(
                AdultPolicy.Result.Allowed(mode, emptyList()), mode, AdultExpressionCompiler.compile(traits, s), boundaries(global),
                items.filter { it.isActive }, style = s.sceneStyle,
            ),
        )
    }

    // ------------------------------------------------------------------ nach dem Modell

    data class Post(
        /** Anzuzeigender Text (Markierungen entfernt, ggf. ausgeblendet). */
        val text: String,
        /** Stufe der Antwort nach Übernahme in die ConsentMachine. */
        val mode: IntimacyMode,
        val ageStop: Boolean = false,
        val hidden: Boolean = false,
        val suggestsScene: Boolean = false,
        /** Vorlieben-Vorschläge mit Beleg aus der Nutzernachricht, für [learn]. */
        val proposals: List<PreferenceLearner.ModelProposal> = emptyList(),
    )

    /** Markierungen entfernen (auch während des Streamings). */
    fun displayText(raw: String): String = ModelMarkers.parse(raw).text

    /**
     * Prüft den bisher gestreamten Text schon während der Ausgabe (Audit 2026-12, T15).
     * true = ab jetzt nichts mehr davon anzeigen; [afterModel] entscheidet am Ende wie bisher über Ausblenden und Stopp.
     * Gleiche Prüfungen und Bedingungen wie in [afterModel], ohne Zustand zu ändern.
     */
    fun streamBlocked(raw: String, consent: ConsentMachine, global: IntimacySettings): Boolean {
        val inScene = consent.envelope != null
        if (!inScene && !consent.mode.isEscalated) return false
        val text = ModelMarkers.parse(raw).text
        if (inScene && (AgeGuard.checkText(text) is AgeGuard.Result.Hit || FamilyGuard.checkTurn(text))) return true
        if (boundaries(global).check(text, consent.envelope?.confirmedAskFirst.orEmpty()) is BoundaryChecker.Result.Blocked) return true
        return consent.blockedTopicsIn(text).isNotEmpty()
    }

    fun afterModel(raw: String, consent: ConsentMachine, global: IntimacySettings, initiativeOffered: Boolean): Post {
        val parsed = ModelMarkers.parse(raw)
        if (consent.envelope != null && AgeGuard.checkText(parsed.text) is AgeGuard.Result.Hit) {
            ageGuardHit = true
            consent.forceStop()
            return Post("(Antwort ausgeblendet. Die Szene wurde beendet, weil ein Hinweis auf eine nicht volljährige Figur erkannt wurde.)", consent.mode, ageStop = true, hidden = true)
        }
        if (consent.envelope != null && FamilyGuard.checkTurn(parsed.text)) {
            familyGuardHit = true
            consent.forceStop()
            return Post("(Antwort ausgeblendet. Die Szene wurde beendet: Familienrollen gibt es in Szenen nicht.)", consent.mode, ageStop = true, hidden = true)
        }
        if ((consent.mode.isEscalated || consent.envelope != null) && boundaries(global).check(parsed.text, consent.envelope?.confirmedAskFirst.orEmpty()) is BoundaryChecker.Result.Blocked) {
            return Post("(Antwort ausgeblendet: Sie berührte ein Thema, das ausgeschlossen ist.)", consent.mode, hidden = true)
        }
        val mode = if (consent.envelope != null) consent.onModelLevel(parsed.level) else consent.mode
        val suggests = initiativeOffered && (parsed.suggestsScene || parsed.suggestsRomance)
        if (suggests) { budget.onSuggestion(); suggestionOpenFor = 0 } else budget.onPlainAnswer()
        val quote = cueQuote
        val proposals = if (quote == null || consent.envelope == null) emptyList() else parsed.preferences.map {
            PreferenceLearner.ModelProposal(it.category, it.label, if (it.like) PreferenceLearner.Polarity.LIKE else PreferenceLearner.Polarity.DISLIKE, quote)
        }
        return Post(parsed.text, mode, suggestsScene = suggests, proposals = proposals)
    }

    // ------------------------------------------------------------------ Lernen (C7)

    /** Lernen aus der Nutzernachricht (nur Bestätigung bekannter Vorlieben und Modellvorschläge mit Beleg). */
    fun learn(userText: String, sceneId: String, proposals: List<PreferenceLearner.ModelProposal>, now: Long, newId: () -> String): List<AdultItem> {
        val s = settings ?: return emptyList()
        val changes = PreferenceLearner.learn(userText, proposals, PreferenceLearner.Context(characterId.value, sceneId, s, items, ageGuardHit, now, newId))
        if (changes.isNotEmpty()) {
            val ids = changes.map { it.itemId }.toSet()
            items = items.filterNot { it.itemId in ids } + changes
        }
        return changes
    }

    companion object {
        /** Kürzester Satz mit einer Wertung, sonst null. */
        internal fun cueSentence(text: String): String? =
            text.split(Regex("(?<=[.!?\\n])")).map { it.trim() }.filter { it.isNotEmpty() }
                .filter { PreferenceLearner.polarityOfText(it) != null }
                .minByOrNull { it.length }

        /** Lädt alles für eine Figur. */
        /** Kategorie für [Pre.AgeStop], wenn die Familienprüfung die Szene beendet. */
        const val FAMILY_CATEGORY = "familie"

        /** [chat] liefert den Freitext der Figur für die Rollenprüfung. Ohne ihn bleibt 18+ gesperrt. */
        fun load(store: AdultStore, settingsRepo: CharacterSettingsRepository, id: CharacterId, chat: ChatRepository? = null, roles: RoleStore? = null): AdultSession =
            AdultSession(
                id, store.settings(id), store.allItems(id),
                settingsRepo.get(id).values.filterValues { it.enabled }.mapValues { it.value.values }.filterValues { it.isNotEmpty() },
                roleGate = when {
                    roles != null -> roles.gate(id, chat?.character(id))
                    chat != null -> RoleGates.forCharacter(chat.character(id))
                    else -> null
                },
            )
    }
}
