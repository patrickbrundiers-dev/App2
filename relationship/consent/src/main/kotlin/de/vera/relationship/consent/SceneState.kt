package de.vera.relationship.consent

/**
 * Intimes Erleben L3: der Szenenzustand als Ganzes, wie der Plan ihn benennt. Reine Ableitung aus dem vorhandenen
 * Zustand ([ConsentMachine] plus Anzeige-Flags im Chat), kein zweiter Automat. Dient Tests und Anzeige; eine höhere
 * Stufe entsteht weiterhin nur über [UserAction] und die Regeln der [ConsentMachine].
 */
enum class SceneState {
    NORMAL_CONVERSATION, ROMANTIC_CONTEXT, CLOSENESS_BUILDUP, INTIMATE_SCENE_PROPOSED, CONSENT_PENDING,
    CONSENT_CONFIRMED, SCENE_ACTIVE, PAUSED, FADE_OUT, SCENE_COMPLETED, STOPPED;

    data class Input(
        val mode: IntimacyMode,
        val inScene: Boolean,
        /** Figur hat eine Szene vorgeschlagen, Ja-Chips sichtbar. */
        val sceneSuggested: Boolean = false,
        /** „Erst fragen“-Thema wartet auf Tipp. */
        val askFirstPending: Boolean = false,
        /** Szene wurde gerade gestartet, noch keine Antwort in ihr. */
        val justStarted: Boolean = false,
        /** „Ausblenden“ getippt, Übergangssatz steht noch aus. */
        val fadePending: Boolean = false,
        /** Szene ruhig beendet, Frage „merken?“ offen. */
        val endedPending: Boolean = false,
        /** Figur hat Gefühle und darf flirten (ModeInstructions.Feelings ≠ NONE). */
        val inLove: Boolean = false,
    )

    companion object {
        fun of(i: Input): SceneState = when {
            i.mode == IntimacyMode.STOPPED -> STOPPED
            i.mode == IntimacyMode.PAUSED -> PAUSED
            i.fadePending -> FADE_OUT
            i.endedPending -> SCENE_COMPLETED
            i.inScene && i.askFirstPending -> CONSENT_PENDING
            i.inScene && i.justStarted -> CONSENT_CONFIRMED
            i.inScene && i.mode.isAdult -> SCENE_ACTIVE
            i.inScene -> CLOSENESS_BUILDUP
            i.sceneSuggested -> INTIMATE_SCENE_PROPOSED
            i.mode == IntimacyMode.ROMANTIC || i.inLove -> ROMANTIC_CONTEXT
            else -> NORMAL_CONVERSATION
        }
    }
}
