package de.vera.conversation

import de.vera.core.model.CharacterId
import de.vera.memory.CharacterRecord
import de.vera.memory.ChatEventStore
import de.vera.memory.ChatRepository
import de.vera.memory.ConversationStateStore
import de.vera.memory.Schema
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Zeitgefühl, Zustand und offene Punkte im Chat-Zug (Chatverlauf 2.0, ADR-048), mit echtem SQLite. */
class ChatFlowTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val lena = CharacterId("lena")
    private val mara = CharacterId("mara")
    private lateinit var chat: ChatRepository
    private lateinit var states: ConversationStateStore
    private lateinit var events: ChatEventStore
    private lateinit var conv: String
    private var n = 0

    private fun at(d: Int, h: Int, m: Int = 0) = LocalDateTime.of(2026, 12, d, h, m).atZone(zone).toInstant().toEpochMilli()

    @BeforeTest fun setUp() {
        val db = JdbcDb(); Schema.migrate(db)
        chat = ChatRepository(db)
        chat.upsertCharacter(CharacterRecord(lena, "Lena", "ruhig", null, null, 29, 0))
        chat.upsertCharacter(CharacterRecord(mara, "Mara", "offen", null, null, 34, 1))
        conv = chat.newConversation(lena, "COMPANION").conversationId
        states = ConversationStateStore(db); events = ChatEventStore(db)
    }

    private fun input(text: String, now: Long, who: CharacterId = lena, allowed: Boolean = true, promise: Boolean = false) =
        ChatFlow.Input(who, conv, "m${n++}", text, now, null, allowed, promise, zone)
    private fun user(text: String, now: Long, who: CharacterId = lena, allowed: Boolean = true, promise: Boolean = false) =
        ChatFlow.before(states, events, input(text, now, who, allowed, promise))
    private fun answer(text: String, now: Long) = input("", now).let { ChatFlow.after(states, events, it, "a${n++}", text, now) }

    @Test fun appointmentIsNotedAndAskedOnceNextDay() {
        val b = user("Ich hab morgen um 10 einen Zahnarzttermin, ich hab voll Angst.", at(10, 20))
        assertEquals(1, b.notes.count { it.startsWith("Notiert") }, b.notes.toString())
        val e = events.open(lena).single()
        assertEquals(ChatEventStore.Type.APPOINTMENT, e.type)
        assertEquals(at(11, 10), e.occursAt, "Zeitpunkt aus „morgen um 10“")
        assertEquals(ChatEventStore.Origin.USER_STATED, e.origin)
        answer("Oh, das schaffst du.", at(10, 20, 1))

        // Am nächsten Abend: einmal nachfragen …
        val next = user("Hey, da bin ich wieder", at(11, 19))
        assertTrue(next.lines.any { "wie es war" in it && "Zahnarzt" in it }, next.lines.toString())
        assertEquals(e.id, next.offeredEventId)
        assertEquals(ChatEventStore.Status.DONE, events.get(e.id)!!.status, "vergangen + gefragt = erledigt")
        // … und danach nie wieder.
        assertNull(user("Was machst du so?", at(12, 19)).offeredEventId)
    }

    @Test fun cancelledAndDoneByUser() {
        user("Ich hab am Freitag eine Prüfung in Statistik.", at(10, 10))
        val id = events.open(lena).single().id
        val b = user("Die Prüfung in Statistik ist abgesagt!", at(10, 12))
        assertTrue(b.notes.any { it.startsWith("Abgesagt") })
        assertEquals(ChatEventStore.Status.DISCARDED, events.get(id)!!.status)
        user("Ich hab nächste Woche ein Vorstellungsgespräch bei der Bank.", at(10, 13))
        val id2 = events.open(lena).single().id
        user("Das Vorstellungsgespräch lief richtig gut!", at(10, 14))
        assertEquals(ChatEventStore.Status.DONE, events.get(id2)!!.status)
    }

    @Test fun movedAppointmentIsLinked() {
        user("Ich hab morgen einen Termin beim Friseur.", at(10, 10))
        val old = events.open(lena).single()
        user("Der Friseur hat den Termin auf Montag verschoben.", at(10, 11))
        val now = events.open(lena).single()
        assertEquals(ChatEventStore.Status.SUPERSEDED, events.get(old.id)!!.status)
        assertEquals(old.id, now.linkedEventId)
        assertEquals(at(14, 12), now.occursAt)
    }

    @Test fun noDuplicates() {
        user("Ich hab morgen Zahnarzt.", at(10, 10))
        user("Wie gesagt, morgen Zahnarzt, ich hab Angst.", at(10, 11))
        assertEquals(1, events.open(lena).size)
    }

    @Test fun nothingInRoleplayOrSceneOrForOtherFigure() {
        user("Ich hab morgen Zahnarzt.", at(10, 10), allowed = false)
        assertTrue(events.open(lena).isEmpty(), "keine Ereignisse, wenn nicht erlaubt (Rollenspiel, Treffen, Szene)")
        user("Ich hab morgen Zahnarzt.", at(10, 10))
        assertTrue(events.open(mara).isEmpty(), "Punkte gehören nur zur Figur, mit der man spricht")
    }

    @Test fun hypotheticalAndQuestionsAreSkipped() {
        user("Wenn ich morgen frei hätte, würde ich zum Arzt gehen.", at(10, 10))
        user("Hast du morgen einen Termin?", at(10, 11))
        user("Ich hab morgen keinen Termin.", at(10, 12))
        assertTrue(events.open(lena).isEmpty(), events.open(lena).toString())
    }

    @Test fun promiseFromRelationshipWins() {
        user("Ich hab heute um 9 Zahnarzt.", at(10, 7))
        assertNull(user("Bin wieder da!", at(10, 18), promise = true).offeredEventId)
    }

    @Test fun referenceUsesStoredEventOnly() {
        user("Ich hab am Montag einen Termin beim Amt.", at(10, 10))
        val b = user("Wie war das noch mal mit dem Termin?", at(10, 11))
        assertTrue(b.lines.any { "Gespeichert ist dazu" in it && "Amt" in it }, b.lines.toString())
    }

    @Test fun stateSurvivesRestartAndTimeLineIsAlwaysThere() {
        user("Ich koche heute Lasagne für meine Schwester.", at(10, 18))
        answer("Lecker! Was gibt es zum Nachtisch?", at(10, 18, 1))
        // „Neustart“: neue Stores auf derselben Datenbank lesen denselben Zustand.
        val r = states.get(conv)!!
        assertEquals("Was gibt es zum Nachtisch?", r.openCharacterQuestion)
        val b = user("Guten Morgen", at(11, 8))
        assertTrue(b.lines.first().startsWith("Jetzt ist Freitag, 11. Dezember, morgens"), b.lines.toString())
        assertTrue(b.lines.any { "nach einer Pause" in it && "Lasagne" in it }, b.lines.toString())
    }

    @Test fun characterPromiseIsKeptLater() {
        user("Morgen hab ich frei.", at(10, 20))
        answer("Dann frag ich dich morgen, wie dein freier Tag war.", at(10, 20, 1))
        assertEquals(ChatEventStore.Type.PROMISE_CHARACTER, events.open(lena).single().type)
        val b = user("Hi!", at(11, 21))
        assertTrue(b.lines.any { "Du hattest gesagt" in it }, b.lines.toString())
    }

    @Test fun clearingChatResetsState() {
        user("Ich koche heute.", at(10, 18))
        chat.clearConversation(conv)
        assertNull(states.get(conv))
    }

    @Test fun notificationAsksAboutDueAppointmentOnceAndNotTooSoon() {
        user("Ich hab morgen um 10 ein Vorstellungsgespräch bei der Bank.", at(10, 20))
        // Abendnachricht am nächsten Tag, 22 h nach deiner letzten Nachricht: fällig.
        val pick = ChatFlow.notificationPick(events, lena, at(10, 21), at(11, 18), lastUserAt = at(10, 20), zone = zone)!!
        assertTrue("Vorstellungsgespräch" in pick.second && "wie es war" in pick.second, pick.second)
        // Zu kurz nach deiner letzten Nachricht: nichts.
        assertNull(ChatFlow.notificationPick(events, lena, at(11, 14), at(11, 18), lastUserAt = at(11, 14), zone = zone))
        // Noch nicht fällig (Morgen-Slot vor dem Termin): nichts.
        assertNull(ChatFlow.notificationPick(events, lena, at(10, 21), at(11, 8), lastUserAt = at(10, 20), zone = zone))
        ChatFlow.notificationUsed(events, pick.first, at(11, 18))
        assertNull(ChatFlow.notificationPick(events, lena, at(12, 21), at(13, 18), lastUserAt = at(10, 20), zone = zone), "nur einmal")
        assertNull(user("Bin wieder da", at(11, 19)).offeredEventId, "im Chat nicht gleich noch einmal")
    }

    @Test fun invertedWordOrderPlanIsNoted() {
        // Gefunden mit dem Messfall NP (Phase E): „Am Samstag gehe ich …“ wurde vorher nicht als Vorhaben erkannt.
        val f = EventDetector.fromUser("Am Samstag gehe ich mit meiner Schwester klettern.", at(11, 15), zone)
        assertEquals(ChatEventStore.Type.PLAN, f.single().type)
        assertEquals(ChatEventStore.Type.PLAN, EventDetector.fromUser("Morgen fahren wir an die Ostsee.", at(11, 15), zone).single().type)
    }

    @Test fun memoryStoreBehavesLikeDatabase() {
        // Gleiche Folge mit Datenbank und mit FlowStore.Memory (Messen-Tab): gleiche Zeilen, gleiche Notizen.
        val mem = FlowStore.Memory()
        val db = FlowStore.of(states, events)
        val script = listOf(
            "Morgen um 10 Uhr habe ich einen Zahnarzttermin." to at(10, 18),
            "Gute Nacht!" to at(10, 18, 5),
            "Hey, da bin ich wieder." to at(11, 14),
            "Was machst du heute noch?" to at(11, 14, 5),
        )
        script.forEachIndexed { k, (text, t) ->
            val i = ChatFlow.Input(lena, conv, "s$k", text, t, null, true, false, zone)
            val a = ChatFlow.before(db, i)
            val b = ChatFlow.before(mem, i)
            assertEquals(a.lines, b.lines)
            assertEquals(a.notes, b.notes)
            ChatFlow.after(db, i, "a$k", "Okay.", t + 60_000)
            ChatFlow.after(mem, i, "a$k", "Okay.", t + 60_000)
        }
        assertEquals(events.list(lena).map { it.status }.sorted(), mem.all.map { it.status }.sorted())
    }

    // ---------------------------------------------------------------- Messenger-Chatgefühl M6: Spiele als kurzer Faden

    @Test fun gameOfTheCharacterStaysInTheTurnUntilResolved() {
        val i1 = input("Rate doch mal", at(11, 18))
        ChatFlow.before(states, events, i1)
        ChatFlow.after(states, events, i1, "a1", "ha, du willst also raten? 😏 ich geb dir drei Versuche, und wenn du richtig liegst, darfst du dir was wünschen\n\nalso los. was mach ich?", at(11, 18, 1))
        val game = events.open(lena).single { EventDetector.isGame(it) }
        assertTrue(game.summary.contains("drei Versuche"))
        val i2 = input("Friseurin?", at(11, 18, 2))
        val b = ChatFlow.before(states, events, i2)
        assertTrue(b.lines.any { it.startsWith("Ihr spielt gerade") && it.contains("drei Versuche") }, b.lines.toString())
        ChatFlow.after(states, events, i2, "a2", "ok wow, erster Versuch und gleich richtig 😅\n\ndann kriegst du deinen Wunsch.", at(11, 18, 3))
        assertTrue(events.open(lena).none { EventDetector.isGame(it) })
    }

    @Test fun gameEndsAfterSixTurnsAndNeverWithoutRule() {
        assertNull(EventDetector.game("Rate mal, was ich heute gemacht habe!", at(11, 18)))
        val i1 = input("Erzähl", at(11, 18))
        ChatFlow.after(states, events, i1, "a1", "Wollen wir wetten? Wer verliert, muss das Essen zahlen.", at(11, 18, 1))
        repeat(EventDetector.GAME_TURNS) { k ->
            assertTrue(events.open(lena).any { EventDetector.isGame(it) }, "Zug $k")
            ChatFlow.before(states, events, input("Hm, weiß nicht", at(11, 18, 2 + k)))
        }
        assertTrue(events.open(lena).none { EventDetector.isGame(it) })
    }
}
