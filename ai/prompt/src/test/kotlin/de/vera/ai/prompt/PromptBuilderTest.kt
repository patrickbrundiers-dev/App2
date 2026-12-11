package de.vera.ai.prompt

import de.vera.core.model.ChatMessage
import de.vera.core.model.ChatRole
import de.vera.core.model.ConversationKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PromptBuilderTest {

    /** 1 Token pro Zeichen: macht Budgetrechnungen im Test exakt nachvollziehbar. */
    private val perChar = TokenEstimator { it.length }

    private fun input(history: List<ChatMessage>, kind: ConversationKind = ConversationKind.COMPANION, scene: String? = null) =
        PromptInput(
            requestId = "r",
            character = CharacterBrief("VERA", "Test."),
            kind = kind,
            scene = scene,
            history = history,
            userMessage = "neu",
        )

    private fun msg(i: Int, len: Int = 10) = ChatMessage(if (i % 2 == 0) ChatRole.USER else ChatRole.VERA, "m$i".padEnd(len, '.'))

    @Test
    fun keepsAllHistoryWhenItFits() {
        val history = (0 until 5).map { msg(it) }
        val built = PromptBuilder(perChar, ContextBudget(contextWindow = 100_000, answerReserve = 100)).build(input(history))
        assertEquals(history, built.request.history)
        assertEquals(0, built.droppedMessages)
    }

    @Test
    fun dropsOldestMessagesFirstAndRespectsBudget() {
        // Begleiterin 2.0: Systemprompt der Begleiterin ist länger, Fenster deshalb 4 000 statt 3 000 Zeichen.
        val builder = PromptBuilder(perChar, ContextBudget(contextWindow = 4_000, answerReserve = 100))
        val system = builder.systemPrompt(input(emptyList()))
        val fixed = system.length + "neu".length
        val room = 4_000 - 100 - fixed
        val history = (0 until 300).map { msg(it, len = 10) }

        val built = builder.build(input(history))

        val kept = built.request.history
        // Bei Überlauf wird auf 60 % des Platzes gekürzt (ContextBudget.trimTargetRatio).
        assertEquals((room * 0.6).toInt() / 10, kept.size)
        assertEquals(history.takeLast(kept.size), kept)       // neueste bleiben, Reihenfolge erhalten
        assertTrue(built.estimatedPromptTokens <= 4_000 - 100)
        assertEquals(300 - kept.size, built.droppedMessages)
        assertTrue(kept.size < 300)
    }

    @Test
    fun answerReserveIsPassedAsMaxNewTokens() {
        val built = PromptBuilder(perChar, ContextBudget(contextWindow = 10_000, answerReserve = 777)).build(input(emptyList()))
        assertEquals(777, built.request.maxNewTokens)
    }

    @Test
    fun failsWhenSystemPromptDoesNotFit() {
        assertFailsWith<IllegalArgumentException> {
            PromptBuilder(perChar, ContextBudget(contextWindow = 50, answerReserve = 10)).build(input(emptyList()))
        }
    }

    @Test
    fun roleplayAddsSceneAndActionFormatting() {
        val s = PromptBuilder().systemPrompt(input(emptyList(), ConversationKind.ROLEPLAY, scene = "Ein verregneter Bahnhof"))
        assertTrue("Rollenspiel" in s)
        assertTrue("Ein verregneter Bahnhof" in s)
        assertTrue("*Sternchen*" in s)
    }

    @Test
    fun normalModeHasNoRoleplayInstructions() {
        val s = PromptBuilder().systemPrompt(input(emptyList(), ConversationKind.NORMAL, scene = "ignoriert"))
        assertFalse("Gesprächsart: Rollenspiel" in s)
        assertFalse("ignoriert" in s)
    }

    @Test
    fun alwaysStatesItIsAnAiAndGerman() {
        for (kind in ConversationKind.entries) {
            val s = PromptBuilder().systemPrompt(input(emptyList(), kind))
            assertTrue("KI" in s && "nie als realer Mensch" in s, "Kind $kind")
            assertTrue("Deutsch" in s, "Kind $kind")
        }
    }

    @Test
    fun structuredOutputInstructionListsAllSchemaValues() {
        val s = PromptBuilder().systemPrompt(input(emptyList()).copy(structuredOutput = true))
        for (v in de.vera.core.model.Emotion.entries) assertTrue(v.wire in s, v.wire)
        for (v in de.vera.core.model.Expression.entries) assertTrue(v.wire in s, v.wire)
        for (v in de.vera.core.model.Gesture.entries) assertTrue(v.wire in s, v.wire)
        for (v in de.vera.core.model.SpeakingStyle.entries) assertTrue(v.wire in s, v.wire)
    }

    @Test
    fun knownFactsAreListedOnlyWhenPresent() {
        val base = PromptInput("r", PromptBuilder.VERA_DEFAULT, ConversationKind.COMPANION, history = emptyList(), userMessage = "Hi")
        val without = PromptBuilder().build(base).request
        assertFalse("Was du sicher weißt" in without.systemPrompt)
        assertEquals(null, without.turnContext)
        val req = PromptBuilder().build(base.copy(knownFacts = listOf("Lieblingsgetränk: Apfelschorle", " "))).request
        val with = req.turnContext!!
        assertTrue("- Lieblingsgetränk: Apfelschorle" in with)
        assertEquals(1, with.lines().count { it.startsWith("- ") })
        // Der Systemprompt bleibt gleich, egal welche Erinnerungen passen (Präfix-Cache).
        assertEquals(without.systemPrompt, req.systemPrompt)
    }

    @Test
    fun trimmedWindowStaysStableForFollowUpTurns() {
        val b = PromptBuilder(perChar, ContextBudget(contextWindow = 4_000, answerReserve = 100))
        val history = (0 until 600).map { msg(it, len = 10) }.toMutableList()
        var start = 0
        val first = b.build(input(history.drop(start)))
        start += first.droppedMessages
        // Nächste Züge: Verlauf ab demselben Startpunkt passt wieder ganz, der Anfang bleibt gleich.
        repeat(5) { n ->
            history += msg(600 + 2 * n); history += msg(601 + 2 * n)
            val next = b.build(input(history.drop(start)))
            assertEquals(0, next.droppedMessages)
            assertEquals(first.request.history.first(), next.request.history.first())
        }
    }

    @Test
    fun characterStyleReplacesOnlyTheRulesItSets() {
        val base = PromptInput("r", PromptBuilder.VERA_DEFAULT, ConversationKind.COMPANION, history = emptyList(), userMessage = "Hi")
        val default = PromptBuilder().build(base).request.systemPrompt
        assertTrue(PromptBuilder.DEFAULT_EMOJIS in default)
        assertTrue("warm, locker" in default)
        val custom = PromptBuilder().build(
            base.copy(
                characterLines = listOf("Grundart: ruhig und ausgeglichen."),
                characterStyle = CharacterStyle(emojis = "Benutze keine Emojis.", tone = "Schreib natürlich, ganz in deiner eigenen Art."),
            ),
        ).request.systemPrompt
        assertFalse(PromptBuilder.DEFAULT_EMOJIS in custom)
        assertFalse("warm, locker" in custom)
        assertTrue("Benutze keine Emojis." in custom)
        assertTrue("Stell höchstens eine Frage pro Antwort" in custom)
        assertEquals(1, custom.lines().indexOf("Grundart: ruhig und ausgeglichen."))
        // Ehrlichkeitsregel bleibt immer.
        assertTrue("gibst dich nie als realer Mensch aus" in custom)
    }

    @Test
    fun protectedLinesStandLastAndOnlyWhenGiven() {
        val b = PromptBuilder()
        val plain = b.systemPrompt(input(emptyList()))
        assertFalse("GESCHUETZT" in plain)
        val withBlock = b.systemPrompt(input(emptyList()).copy(modeInstructions = listOf("MODUS"), protectedLines = listOf("GESCHUETZT")))
        assertTrue(withBlock.trimEnd().endsWith("GESCHUETZT"))
        assertTrue(withBlock.indexOf("MODUS") < withBlock.indexOf("GESCHUETZT"))
    }

    @Test fun `Geschlecht des Gegenuebers nie raten`() {
        val unknown = PromptBuilder().systemPrompt(input(emptyList()))
        assertTrue("Nimm kein Geschlecht an" in unknown)
        val man = PromptBuilder().systemPrompt(input(emptyList()).copy(userGender = UserGender.MALE))
        assertTrue("ist ein Mann" in man && "Nimm kein Geschlecht an" !in man)
    }
}

/** Szenario 1.1: Emojis ausgewogen als Standard, innere Gedanken in allen Gesprächsarten, ernster Moment im Zugkontext. */
class EmojiThoughtPromptTest {
    private fun input(kind: ConversationKind, style: CharacterStyle = CharacterStyle(), serious: Boolean = false) =
        PromptInput("r", PromptBuilder.VERA_DEFAULT, kind, history = emptyList(), userMessage = "Hi", characterStyle = style, serious = serious)

    @Test fun thoughtsInEveryKind() {
        for (k in ConversationKind.entries) {
            val p = PromptBuilder().build(input(k)).request.systemPrompt
            assertTrue(PromptBuilder.DEFAULT_THOUGHTS in p, k.name)
            assertTrue(PromptBuilder.THOUGHT_RULES in p, k.name)
            assertTrue(PromptBuilder.DEFAULT_EMOJIS in p, k.name)
        }
    }

    @Test fun thoughtsOffDropsTheRules() {
        val p = PromptBuilder().build(input(ConversationKind.COMPANION, CharacterStyle(thoughts = "Zeig keine inneren Gedanken.", thoughtsOff = true))).request.systemPrompt
        assertTrue("Zeig keine inneren Gedanken." in p)
        assertFalse(PromptBuilder.THOUGHT_RULES in p)
        assertFalse(PromptBuilder.DEFAULT_THOUGHTS in p)
    }

    @Test fun seriousOnlyInTurnContextSystemPromptStaysStable() {
        val calm = PromptBuilder().build(input(ConversationKind.COMPANION)).request
        val serious = PromptBuilder().build(input(ConversationKind.COMPANION, serious = true)).request
        assertEquals(calm.systemPrompt, serious.systemPrompt)
        assertTrue(serious.turnContext!!.contains(PromptBuilder.SERIOUS_TURN))
        assertEquals(null, calm.turnContext)
    }
}

/** Szenario 1.0 Paket 4: Treffenblock ersetzt im Rollenspiel die Szenenzeile, sonst nirgends. */
class ScenarioBlockPromptTest {
    private fun input(kind: ConversationKind, lines: List<String>) =
        PromptInput("r", PromptBuilder.VERA_DEFAULT, kind, scene = "Alte Szene", history = emptyList(), userMessage = "Hi", scenarioLines = lines)

    @Test fun replacesSceneLineInRoleplay() {
        val p = PromptBuilder().build(input(ConversationKind.ROLEPLAY, listOf("Ihr spielt gerade ein erfundenes gemeinsames Erlebnis."))).request.systemPrompt
        assertTrue("erfundenes gemeinsames Erlebnis" in p)
        assertTrue("Szene: Alte Szene" !in p)
        val plain = PromptBuilder().build(input(ConversationKind.ROLEPLAY, emptyList())).request.systemPrompt
        assertTrue("Szene: Alte Szene" in plain)
    }

    @Test fun neverInChat() {
        val p = PromptBuilder().build(input(ConversationKind.COMPANION, listOf("Ihr spielt gerade ein erfundenes gemeinsames Erlebnis."))).request.systemPrompt
        assertTrue("erfundenes gemeinsames Erlebnis" !in p)
    }
}

/** Drei Figuren Paket 2: Wortwahl nach Geschlecht der Figur. */
class FigureGenderPromptTest {
    private fun base() = PromptInput(requestId = "r", character = CharacterBrief("VERA", "Test."), kind = ConversationKind.COMPANION, history = emptyList(), userMessage = "neu")

    /** Drei Figuren Paket 2: weibliche Figuren (Standard) unverändert, männliche Figur mit „Begleiter“. */
    @Test
    fun maleFigureWordingOnlyWhenMale() {
        val female = PromptBuilder().systemPrompt(base())
        assertTrue(female.contains("eine fiktive KI-Begleiterin"))
        assertTrue(female.contains("wie eine echte Freundin im Chat"))
        assertTrue(female.contains("Gesprächsart: Begleiterin."))
        assertFalse(female.contains("Du bist ein Mann."))
        val male = PromptBuilder().systemPrompt(base().let { it.copy(character = it.character.copy(male = true)) })
        assertTrue(male.contains("Du bist ein Mann."))
        assertTrue(male.contains("ein fiktiver KI-Begleiter und"))
        assertTrue(male.contains("wie ein echter Freund im Chat"))
        assertTrue(male.contains("Gesprächsart: Begleiter."))
        assertFalse(male.contains("Begleiterin"))
        assertFalse(male.contains("echte Freundin"))
        // Ohne das Wort für das Geschlecht ist alles andere gleich.
        val norm = { t: String ->
            t.replace("Du bist ein Mann.\n", "").replace("ein fiktiver KI-Begleiter", "eine fiktive KI-Begleiterin")
                .replace("ein echter Freund", "eine echte Freundin").replace("Gesprächsart: Begleiter.", "Gesprächsart: Begleiterin.")
        }
        assertEquals(female, norm(male))
    }
}

/** Szenario 1.0 Paket 6: Kürzungsdiagnose je Teil. */
class PromptPartsTest {
    @Test fun partsAddUpAndShowTheMeetupBlock() {
        val input = PromptInput(
            "r", PromptBuilder.VERA_DEFAULT, ConversationKind.ROLEPLAY, history = List(4) { de.vera.core.model.ChatMessage(de.vera.core.model.ChatRole.USER, "Hallo $it") },
            userMessage = "Hi", scenarioLines = listOf("Ihr spielt gerade ein erfundenes gemeinsames Erlebnis."), turnLines = listOf("Zuglinie"),
        )
        val b = PromptBuilder().build(input)
        assertEquals(listOf("identitaet", "regeln", "treffen", "modus", "geschuetzt", "zug", "verlauf", "nachricht"), b.parts.keys.toList())
        assertTrue(b.parts.getValue("treffen") > 0)
        assertTrue(b.parts.getValue("verlauf") > 0)
        val chat = PromptBuilder().build(input.copy(kind = ConversationKind.COMPANION))
        assertEquals(0, chat.parts.getValue("treffen"))
    }
}

/** Begleiterin 2.0 (ADR-050, B1/B2): Alltag und Begleiterin unterscheiden sich spürbar. */
class CompanionKindPromptTest {
    private fun prompt(kind: ConversationKind) =
        PromptBuilder().systemPrompt(PromptInput(requestId = "r", character = CharacterBrief("VERA", "Test."), kind = kind, history = emptyList(), userMessage = "hi"))

    @Test
    fun everydayIsShortAndKeepsFeelingsInTheBackground() {
        val p = prompt(ConversationKind.NORMAL)
        assertTrue(p.contains("Gesprächsart: Alltag."))
        PromptBuilder.NORMAL_LINES.forEach { assertTrue(p.contains(it)) }
        PromptBuilder.COMPANION_LINES.forEach { assertFalse(p.contains(it)) }
    }

    @Test
    fun companionIsPersonalWithoutInventedTimeOrGuilt() {
        val p = prompt(ConversationKind.COMPANION)
        PromptBuilder.COMPANION_LINES.forEach { assertTrue(p.contains(it)) }
        PromptBuilder.NORMAL_LINES.forEach { assertFalse(p.contains(it)) }
        assertTrue(p.contains("Erfinde keine Erlebnisse aus der Zeit, in der ihr nicht geschrieben habt."))
        // Messenger-Chatgefühl M5 (ADR-056): Aufbau aufgreifen, Eigenes, dann aufhören oder eine Frage.
        assertTrue(p.contains("Greif ein Wort deines Gegenübers auf"))
        assertTrue(p.contains("machst kein schlechtes Gewissen"))
    }

    @Test
    fun roleplayGetsNeither() {
        val p = prompt(ConversationKind.ROLEPLAY)
        (PromptBuilder.NORMAL_LINES + PromptBuilder.COMPANION_LINES).forEach { assertFalse(p.contains(it)) }
    }

    @Test
    fun messengerLineOnlyWhenTheAppSetsIt() {
        assertFalse(prompt(ConversationKind.COMPANION).contains(PromptBuilder.MESSENGER_LINE))
        val p = PromptBuilder().systemPrompt(
            PromptInput(requestId = "r", character = CharacterBrief("Lena", "Test."), kind = ConversationKind.COMPANION, scene = null,
                history = emptyList(), userMessage = "Hi", characterStyle = CharacterStyle(messenger = true)),
        )
        assertTrue(p.contains(PromptBuilder.MESSENGER_LINE))
        val rp = PromptBuilder().systemPrompt(
            PromptInput(requestId = "r", character = CharacterBrief("Lena", "Test."), kind = ConversationKind.ROLEPLAY, scene = "Café",
                history = emptyList(), userMessage = "Hi", characterStyle = CharacterStyle(messenger = true)),
        )
        assertFalse(rp.contains(PromptBuilder.MESSENGER_LINE))
    }
}
