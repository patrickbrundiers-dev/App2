package de.vera.conversation

/**
 * Wiederaufnahme nach Pausen (Chatverlauf 2.0 Phase B, ADR-048). Ergänzt die Beziehungsregel `AbsencePolicy`, die erst
 * ab zwei Tagen greift: Hier geht es um Minuten bis einen Tag. Immer dabei ist die Zeitlage, damit „heute Abend“,
 * „gestern“ oder „vorhin“ richtig verstanden werden.
 */
object ResumeComposer {

    fun lines(frame: TimeLens.Frame, prev: DialogueStateTracker.State, intent: DialogueStateTracker.Intent): List<String> = buildList {
        add(TimeLens.line(frame))
        val topic = prev.topicLabel.takeIf { it.isNotEmpty() }
        when (frame.pause) {
            TimeLens.Pause.LATER_TODAY, TimeLens.Pause.NEXT_DAY -> {
                val greeting = if (intent == DialogueStateTracker.Intent.GREETING) "Grüß kurz zurück, ohne große Begrüßung."
                else "Keine neue Begrüßung nötig; knüpf locker an."
                add("Ihr schreibt nach einer Pause weiter. $greeting" +
                    (if (topic != null && intent != DialogueStateTracker.Intent.TOPIC_SWITCH) " Zuletzt ging es um „$topic“; greif es nur auf, wenn es passt." else ""))
            }
            TimeLens.Pause.SAME_FLOW, TimeLens.Pause.SHORT ->
                if (intent == DialogueStateTracker.Intent.GREETING && prev.lastUserAt > 0) add("Ihr seid mitten im Gespräch; begrüß dein Gegenüber nicht noch einmal ausführlich.")
            else -> Unit // ab zwei Tagen: AbsencePolicy (Beziehung)
        }
    }
}
