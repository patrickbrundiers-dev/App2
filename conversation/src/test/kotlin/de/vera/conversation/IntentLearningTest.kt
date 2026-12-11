package de.vera.conversation

import de.vera.conversation.IntentLearning.Bias
import de.vera.scenario.MeetupWish
import de.vera.scenario.ScenarioType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IntentLearningTest {

    @Test fun benchCorpusHasNoFalseStartsAndNoMisses() {
        val r = IntentBench.run()
        assertEquals(0, r.falseStarts, r.wrong.joinToString())
        assertEquals(0, r.missed, r.wrong.joinToString())
        assertEquals(r.total, r.correct, r.wrong.joinToString())
        assertTrue(r.lines().first().startsWith("Richtig"))
    }

    @Test fun singleReactionNeverChangesBehaviour() {
        var m = IntentLearning.onAutoStart(IntentLearning.Memory(), "scn-1")
        m = IntentLearning.onMeetupLeft(m, "scn-1", userMessages = 0)
        assertEquals(Bias.NONE, IntentLearning.bias(m))
        assertEquals(Bias.NONE, IntentLearning.bias(IntentLearning.onSuggestionAnswered(IntentLearning.Memory(), yes = true)))
        assertNull(IntentLearning.describe(m))
    }

    @Test fun repeatedQuickEndsPreferAsking() {
        var m = IntentLearning.Memory()
        repeat(3) { n -> m = IntentLearning.onMeetupLeft(IntentLearning.onAutoStart(m, "scn-$n"), "scn-$n", userMessages = 1) }
        assertEquals(Bias.PREFER_ASK, IntentLearning.bias(m))
        val d = ChatIntent.decide(ChatIntent.Input("Lass uns ins Café gehen", false, false, false, bias = Bias.PREFER_ASK))
        assertEquals(ChatIntent.Action.AskMeetup(ScenarioType.CAFE), d.action)
        // Ein Ja auf die Rückfrage startet trotzdem direkt.
        val y = ChatIntent.decide(ChatIntent.Input("Ja, gerne", false, false, false, suggested = ScenarioType.CAFE, bias = Bias.PREFER_ASK))
        assertEquals(ChatIntent.Action.StartMeetup(ScenarioType.CAFE), y.action)
    }

    @Test fun longMeetupsDoNotCountAsQuickEnd() {
        var m = IntentLearning.Memory()
        repeat(5) { n -> m = IntentLearning.onMeetupLeft(IntentLearning.onAutoStart(m, "scn-$n"), "scn-$n", userMessages = 8) }
        assertEquals(Bias.NONE, IntentLearning.bias(m))
    }

    @Test fun otherMeetupIsIgnored() {
        val m = IntentLearning.onMeetupLeft(IntentLearning.onAutoStart(IntentLearning.Memory(), "scn-a"), "scn-b", 0)
        assertEquals(0, m.quickEnds)
    }

    @Test fun mostlyYesPrefersDirect() {
        var m = IntentLearning.Memory()
        repeat(3) { m = IntentLearning.onSuggestionAnswered(m, yes = true) }
        assertEquals(Bias.PREFER_DIRECT, IntentLearning.bias(m))
        val d = ChatIntent.decide(ChatIntent.Input("Ich hätte Lust auf einen Kaffee", false, false, false, bias = Bias.PREFER_DIRECT))
        assertEquals(ChatIntent.Action.StartMeetup(ScenarioType.CAFE), d.action)
        // Pause nach Nein und „nur reden“ gelten weiter.
        assertEquals(ChatIntent.Action.None, ChatIntent.decide(ChatIntent.Input("Ich hätte Lust auf einen Kaffee", false, false, false, declinePause = true, bias = Bias.PREFER_DIRECT)).action)
        assertEquals(ChatIntent.Action.None, ChatIntent.decide(ChatIntent.Input("Ich hätte Lust auf einen Kaffee", false, false, false, mutedToday = true, bias = Bias.PREFER_DIRECT)).action)
        m = IntentLearning.onSuggestionAnswered(IntentLearning.onSuggestionAnswered(m, false), false)
        assertEquals(Bias.NONE, IntentLearning.bias(m))
    }

    @Test fun learningNeverTouchesNearness() {
        val d = ChatIntent.decide(ChatIntent.Input("Lass uns ins Café gehen", false, false, nearness = true, bias = Bias.PREFER_DIRECT))
        assertEquals(ChatIntent.Decision.NONE, d)
    }

    @Test fun encodeDecodeAndGarbage() {
        val m = IntentLearning.Memory(4, 2, 3, 1, "scn-x1")
        assertEquals(m, IntentLearning.Memory.decode(m.encode()))
        assertEquals(IntentLearning.Memory(), IntentLearning.Memory.decode("kaputt"))
        assertEquals(IntentLearning.Memory(), IntentLearning.Memory.decode(null))
    }

    @Test fun countersAreCapped() {
        var m = IntentLearning.Memory()
        repeat(50) { m = IntentLearning.onSuggestionAnswered(m, yes = true) }
        assertEquals(IntentLearning.CAP, m.yes)
    }

    @Test fun noDetection() {
        listOf("Nein danke", "Nö", "lieber nicht", "Keine Lust heute", "Ein andermal").forEach { assertTrue(MeetupWish.isNo(it), it) }
        listOf("Ja gerne", "Nicht schlecht, ja", "Neues Café?").forEach { assertTrue(!MeetupWish.isNo(it), it) }
    }
}
