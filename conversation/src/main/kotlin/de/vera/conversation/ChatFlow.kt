package de.vera.conversation

import de.vera.core.model.CharacterId
import de.vera.memory.ChatEventStore
import de.vera.memory.ConversationStateStore
import java.time.ZoneId

/**
 * Chatverlauf & Ereignissystem 2.0 (ADR-048): Zeitgefühl, Gesprächszustand, offene Punkte und Wiederaufnahme für einen
 * Chat-Zug, in einem Aufruf vor und einem nach der Antwort. Alles regelbasiert, kein zusätzlicher Modellaufruf.
 *
 * Regeln:
 * - Ereignisse nur im Alltags-/Begleitchat, nie im Rollenspiel, in einem Treffen oder in einer gesteigerten Szene.
 * - Höchstens ein offener Punkt pro Antwort, nie zweimal innerhalb von 24 Stunden, nie wenn die Beziehung schon ein
 *   Versprechen aufgreift ([Input.promiseChosen]).
 * - Ein vergangener Punkt, nach dem die Figur einmal gefragt hat, gilt als erledigt (keine zweite Nachfrage).
 */
object ChatFlow {

    data class Input(
        val characterId: CharacterId,
        val conversationId: String,
        val messageId: String,
        val text: String,
        val now: Long,
        /** Zeitpunkt der letzten Nachricht im Verlauf vor dieser (für Gespräche ohne gespeicherten Zustand). */
        val lastMessageAt: Long?,
        /** Ereignisse erkennen und aufgreifen? false in Rollenspiel, Treffen, gesteigerter Szene oder bei ausgeschaltetem Merken. */
        val eventsAllowed: Boolean,
        /** Die Beziehung greift in diesem Zug schon ein offenes Versprechen auf. */
        val promiseChosen: Boolean = false,
        val zone: ZoneId = ZoneId.systemDefault(),
        /** Letzte Antwort der Figur vor dieser Nachricht (Natural Chat N4: worum es bei einer Ankündigung geht). */
        val lastAnswer: String? = null,
    )

    data class Before(
        /** Zeilen für den Zugkontext: Zeitlage, Wiederaufnahme, Bezug, höchstens ein offener Punkt. */
        val lines: List<String>,
        val intent: DialogueStateTracker.Intent,
        val pause: TimeLens.Pause,
        val offeredEventId: String?,
        /** Für die Anzeige („Notiert: …“) neben „Gemerkt: …“. */
        val notes: List<String>,
    )

    private const val DAY = 86_400_000L

    fun before(states: ConversationStateStore, events: ChatEventStore, i: Input): Before = before(FlowStore.of(states, events), i)

    /** Wie oben, mit beliebigem Speicher (Datenbank oder [FlowStore.Memory] für den Messen-Tab). */
    fun before(store: FlowStore, i: Input): Before {
        val prev = store.state(i.conversationId) ?: DialogueStateTracker.State()
        val lastAt = maxOf(prev.lastUserAt, prev.lastCharacterAt).takeIf { it > 0 } ?: i.lastMessageAt
        val frame = TimeLens.frame(i.now, lastAt, i.zone)
        val turn = DialogueStateTracker.onUser(prev, i.text, i.now)
        val notes = mutableListOf<String>()
        var offered: String? = null
        var candidates = emptyList<String>()
        val eventLines = mutableListOf<String>()
        if (i.eventsAllowed) {
            val events = store
            events.expire(i.characterId, i.now)
            val open = events.open(i.characterId)
            // 1. Was deine Nachricht mit offenen Punkten macht.
            val ups = EventDetector.updates(i.text, open, i.now, i.zone)
            ups.forEach { u ->
                when (u) {
                    is EventDetector.Update.Done -> { events.setStatus(u.eventId, ChatEventStore.Status.DONE); notes += "Erledigt: ${open.first { it.id == u.eventId }.summary}" }
                    is EventDetector.Update.Cancelled -> { events.setStatus(u.eventId, ChatEventStore.Status.DISCARDED); notes += "Abgesagt: ${open.first { it.id == u.eventId }.summary}" }
                    is EventDetector.Update.Moved -> {
                        val id = "${i.messageId}:${u.replacement.type.name}:moved"
                        events.insert(event(i, id, u.replacement, ChatEventStore.Origin.USER_STATED, 0.8, linked = u.eventId))
                        events.setStatus(u.eventId, ChatEventStore.Status.SUPERSEDED, linkedEventId = id)
                        notes += "Verschoben: ${u.replacement.summary}"
                    }
                }
            }
            val touched = ups.map { it.eventId }.toSet()
            // 2. Neue Punkte (ohne Doppelte: gleicher Typ, gleicher Tag, gemeinsames Schlüsselwort).
            // Szenario 1.0: Ein Treffen-Wunsch („Morgen gehen wir ins Café“) ist ein erfundenes Erlebnis, kein echtes Vorhaben.
            EventDetector.fromUser(i.text, i.now, i.zone).filterNot { de.vera.scenario.MeetupWish.matches(it.summary) }.forEachIndexed { n, f ->
                val dup = open.any { o -> o.type == f.type && o.terms.any { it in f.terms } && sameDay(o.occursAt, f.occursAt, i.zone) }
                if (!dup && events.insert(event(i, "${i.messageId}:${f.type.name}:$n", f, ChatEventStore.Origin.USER_STATED, 0.8))) {
                    notes += "Notiert: ${f.summary}"
                }
            }
            // 3. Anker für Rückbezüge („wie war das noch mal mit dem Termin?“): nur gespeicherte Punkte mit gemeinsamem Wort.
            val words = DialogueStateTracker.terms(i.text)
            val all = events.open(i.characterId)
            if (turn.intent == DialogueStateTracker.Intent.REFERENCE_PAST) {
                candidates = all.filter { e -> e.terms.any { it in words } }.take(3).map { "„${it.summary}“ (${when_(it, i)})" }
            }
            // 3b. Messenger-Chatgefühl M6: Ein laufendes Spiel der Figur steht in jedem Zug, bis es aufgelöst ist (höchstens GAME_TURNS Züge).
            all.firstOrNull(EventDetector::isGame)?.let { g ->
                eventLines += gameLine(g)
                store.markMentioned(g.id, i.now)
                if (g.mentionCount + 1 >= EventDetector.GAME_TURNS) store.setStatus(g.id, ChatEventStore.Status.DONE)
            }
            // 4. Höchstens ein offener Punkt zum Aufgreifen.
            if (!i.promiseChosen && turn.intent != DialogueStateTracker.Intent.REFERENCE_PAST && turn.intent != DialogueStateTracker.Intent.CORRECTION) {
                pick(all.filter { it.id !in touched && it.sourceMessageId != i.messageId && !EventDetector.isGame(it) }, words, frame, i.now)?.let { e ->
                    offered = e.id
                    eventLines += recallLine(e, i)
                    val at = e.occursAt
                    val past = e.type == ChatEventStore.Type.NEWS || (at != null && at < i.now)
                    events.markMentioned(e.id, i.now)
                    if (past) events.setStatus(e.id, ChatEventStore.Status.DONE)
                }
            }
        }
        store.putState(i.conversationId, turn.state)
        val lines = ResumeComposer.lines(frame, prev, turn.intent) +
            DialogueStateTracker.promptLines(turn, prev, i.text, candidates) + eventLines
        return Before(lines, turn.intent, frame.pause, offered, notes)
    }

    /** Nach der fertigen, gespeicherten Antwort: offene Frage der Figur und ihre Zusagen merken. */
    fun after(states: ConversationStateStore, events: ChatEventStore, i: Input, answerId: String, answer: String, at: Long) =
        after(FlowStore.of(states, events), i, answerId, answer, at)

    fun after(store: FlowStore, i: Input, answerId: String, answer: String, at: Long) {
        val prev = store.state(i.conversationId) ?: DialogueStateTracker.State()
        store.putState(i.conversationId, DialogueStateTracker.onCharacter(prev, answer, at))
        if (!i.eventsAllowed) return
        EventDetector.fromCharacter(answer, at, i.zone, listOfNotNull(i.lastAnswer, i.text)).forEach { f ->
            store.insert(event(i.copy(messageId = answerId), "$answerId:${f.type.name}", f, ChatEventStore.Origin.CHARACTER_STATED, 0.7))
        }
        // Messenger-Chatgefühl M6: höchstens ein Spiel zugleich; löst sie es auf, ist es erledigt.
        val game = store.open(i.characterId).firstOrNull(EventDetector::isGame)
        if (game == null) {
            EventDetector.game(answer, at)?.let { f -> store.insert(event(i.copy(messageId = answerId), "$answerId:GAME", f, ChatEventStore.Origin.CHARACTER_STATED, 0.7)) }
        } else if (game.sourceMessageId != answerId && EventDetector.gameResolved(answer)) {
            store.setStatus(game.id, ChatEventStore.Status.DONE)
        }
    }

    /** Zugzeile für ein laufendes Spiel der Figur (M6). */
    fun gameLine(e: ChatEventStore.Event): String =
        "Ihr spielt gerade ein kleines Spiel, das du vorgeschlagen hast: „${e.summary.removePrefix(EventDetector.GAME_PREFIX)}“. " +
            "Halte dich an deine Regeln und an das, was du versprochen hast. Ist es entschieden, sag es und löse dein Versprechen ein."

    /**
     * Auswahl: (a) Punkt, den deine Nachricht berührt; sonst (b) nach einer Pause ein fälliger oder gerade vergangener
     * Termin/Vorhaben bzw. eine Neuigkeit von gestern oder früher; sonst nichts. Nie zweimal binnen 24 Stunden.
     */
    internal fun pick(open: List<ChatEventStore.Event>, words: List<String>, frame: TimeLens.Frame, now: Long): ChatEventStore.Event? {
        val fresh = open.filter { e -> e.lastMentionedAt.let { it == null || now - it >= DAY } }
        fresh.filter { e -> e.terms.any { it in words } }.maxByOrNull { e -> e.terms.count { it in words } }?.let { return it }
        val afterPause = frame.pause in setOf(TimeLens.Pause.LATER_TODAY, TimeLens.Pause.NEXT_DAY, TimeLens.Pause.DAYS, TimeLens.Pause.LONG)
        if (!afterPause) return null
        return fresh.filter { e ->
            when (e.type) {
                ChatEventStore.Type.NEWS -> now - e.recordedAt >= DAY / 2 && now - e.recordedAt < 7 * DAY && e.mentionCount == 0
                ChatEventStore.Type.APPOINTMENT, ChatEventStore.Type.PLAN, ChatEventStore.Type.PROMISE_CHARACTER ->
                    e.occursAt.let { it != null && it <= now && now - it < 7 * DAY }
                else -> false
            }
        }.minByOrNull { it.occursAt ?: it.recordedAt }
    }

    /**
     * Marktvergleich M2 (nach Phase D): Benachrichtigung mit Bezug auf Erzähltes. Ein offener Termin, ein Vorhaben oder eine
     * Zusage, die bis zum Meldezeitpunkt [slotAt] fällig ist (höchstens 7 Tage alt) oder eine Neuigkeit von vor mindestens
     * einem halben Tag. Nur, wenn der Meldezeitpunkt mindestens 6 Stunden nach deiner letzten Nachricht liegt; nie Fiktion
     * (der Abruf schließt sie aus), nie zweimal binnen 24 Stunden. Rückgabe: Punkt und Zeile für die Anweisung an das Modell.
     */
    fun notificationPick(events: ChatEventStore, characterId: CharacterId, now: Long, slotAt: Long, lastUserAt: Long, zone: ZoneId = ZoneId.systemDefault()): Pair<ChatEventStore.Event, String>? {
        if (slotAt - lastUserAt < 6 * 3_600_000L) return null
        events.expire(characterId, now)
        // Kurzfristige Ankündigungen („bin gleich da“) taugen nicht für eine Benachrichtigung Stunden später.
        val e = events.open(characterId).filter { it.participants != EventDetector.ERRAND }.filter { e -> e.lastMentionedAt.let { it == null || slotAt - it >= DAY } }.filter { e ->
            when (e.type) {
                ChatEventStore.Type.NEWS -> slotAt - e.recordedAt >= DAY / 2 && slotAt - e.recordedAt < 7 * DAY && e.mentionCount == 0
                ChatEventStore.Type.APPOINTMENT, ChatEventStore.Type.PLAN, ChatEventStore.Type.PROMISE_CHARACTER ->
                    e.occursAt.let { it != null && it <= slotAt && slotAt - it < 7 * DAY }
                else -> false
            }
        }.minByOrNull { it.occursAt ?: it.recordedAt } ?: return null
        val at = e.occursAt
        val whenText = if (at != null) TimeLens.relativeDay(at, slotAt, zone) else TimeLens.relativeDay(e.recordedAt, slotAt, zone)
        val line = when (e.type) {
            ChatEventStore.Type.PROMISE_CHARACTER -> "Du hattest zugesagt: „${e.summary}“ ($whenText). Löse das in deiner Nachricht ein."
            ChatEventStore.Type.NEWS -> "Dein Gegenüber hatte erzählt: „${e.summary}“ ($whenText). Frag in deiner Nachricht beiläufig, wie es damit läuft."
            else -> "Dein Gegenüber hatte erwähnt: „${e.summary}“ ($whenText). Frag in deiner Nachricht beiläufig, wie es war."
        } + " Erfinde nichts dazu."
        return e to line
    }

    /** Nach dem Vormerken der Benachrichtigung: Punkt gilt als angesprochen (zum Meldezeitpunkt) und, weil vergangen, als erledigt. */
    fun notificationUsed(events: ChatEventStore, e: ChatEventStore.Event, slotAt: Long) {
        events.markMentioned(e.id, slotAt)
        events.setStatus(e.id, ChatEventStore.Status.DONE)
    }

    private fun recallLine(e: ChatEventStore.Event, i: Input): String {
        val past = e.occursAt.let { it != null && it < i.now }
        return when {
            e.type == ChatEventStore.Type.PROMISE_CHARACTER ->
                "Du hattest gesagt: „${e.summary}“ (${when_(e, i)}). Löse das jetzt beiläufig ein, wenn es passt."
            e.type == ChatEventStore.Type.NEWS ->
                "Dein Gegenüber hatte erzählt: „${e.summary}“ (${TimeLens.relativeDay(e.recordedAt, i.now, i.zone)}). Frag höchstens einmal beiläufig nach, wie es damit läuft, wenn es passt."
            past ->
                "Dein Gegenüber hatte erwähnt: „${e.summary}“ (${when_(e, i)} geplant). Frag beiläufig, wie es war, wenn es passt; nur dieses eine Mal."
            else ->
                "Dazu weißt du: „${e.summary}“ (${when_(e, i)}). Bezieh dich nur darauf, wenn es passt, und erfinde nichts dazu."
        }
    }

    private fun when_(e: ChatEventStore.Event, i: Input): String {
        val at = e.occursAt
        return when {
            at != null && e.precision == ChatEventStore.Precision.WEEK -> "für die Woche ab ${TimeLens.relativeDayAny(at, i.now, i.zone)}"
            at != null && e.precision == ChatEventStore.Precision.WEEKEND -> TimeLens.weekendLabel(at, i.now, i.zone)
            at != null -> TimeLens.relativeDayAny(at, i.now, i.zone)
            else -> "erwähnt ${TimeLens.relativeDay(e.recordedAt, i.now, i.zone)}, Zeitpunkt unklar"
        }
    }

    private fun sameDay(a: Long?, b: Long?, zone: ZoneId) = (a == null && b == null) ||
        (a != null && b != null && TimeLens.day(a, zone) == TimeLens.day(b, zone))

    private fun event(i: Input, id: String, f: EventDetector.Found, origin: ChatEventStore.Origin, confidence: Double, linked: String? = null) =
        ChatEventStore.Event(
            id = id, characterId = i.characterId.value, conversationId = i.conversationId, type = f.type, summary = f.summary, terms = f.terms,
            occursAt = f.occursAt.takeIf { f.precision !in setOf(ChatEventStore.Precision.VAGUE, ChatEventStore.Precision.NONE) },
            precision = f.precision, recordedAt = i.now, participants = if (f.errand) EventDetector.ERRAND else "", sourceMessageId = i.messageId, origin = origin,
            confidence = confidence, status = ChatEventStore.Status.OPEN, linkedEventId = linked,
        )

    // ---------------------------------------------------------------- Abbildung Zustand <-> Datensatz

    fun ConversationStateStore.Record.toState() = DialogueStateTracker.State(
        topicTerms, topicLabel, previousTerms, previousLabel, openUserQuestion, openCharacterQuestion,
        lastIntent?.let { n -> DialogueStateTracker.Intent.entries.firstOrNull { it.name == n } }, lastUserAt, lastCharacterAt, sessionStartedAt,
    )

    fun DialogueStateTracker.State.toRecord() = ConversationStateStore.Record(
        topicTerms, topicLabel, previousTerms, previousLabel, openUserQuestion, openCharacterQuestion, lastIntent?.name,
        lastUserAt, lastCharacterAt, sessionStartedAt,
    )
}
