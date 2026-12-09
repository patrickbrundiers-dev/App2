package de.vera.relationship.domain

import java.time.LocalDate

/** Kleine Helfer für reproduzierbare Testdialoge. */
internal class Sim(characterId: String = "vera") {
    var model = RelationshipModel(characterId)
    var day: LocalDate = LocalDate.of(2026, 1, 1)
    var now = 1_000_000L
    private var msg = 0
    val accepted = mutableListOf<RelEvent>()

    fun newDay(gap: Long = 1) {
        day = day.plusDays(gap)
        now += gap * 24 * EmotionalState.HOUR
        model = StateUpdater.onDay(model, day)
    }

    /** Eine Nutzernachricht mit Vorschlägen (Zitat = ganze Nachricht, wenn nicht anders angegeben). */
    fun say(text: String, vararg types: EventType, source: EventSource = EventSource.RULE, intimate: Boolean = false): TurnResult {
        now += 60_000
        val ctx = TurnContext(model.characterId, "m${++msg}", text, now, intimateScene = intimate)
        val r = StateUpdater.turn(model, types.map { EventProposal(it, text, source, it.label) }, ctx)
        model = r.model
        accepted += r.accepted
        return r
    }
}
