package de.vera.conversation

import de.vera.conversation.ChatIntent.Action
import de.vera.conversation.ChatIntent.Category
import de.vera.scenario.MeetupWish
import de.vera.scenario.ScenarioType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Testkorpus für die intuitive Chatsteuerung (Auftrag §11). Nicht explizite Alltagssätze mit erwarteter Entscheidung.
 * Ziel: null Fehlstarts bei Erzählungen, Verneinungen und Fragen nach anderen; klare Wünsche starten direkt.
 */
class ChatIntentTest {

    private fun chat(text: String, suggested: ScenarioType? = null, muted: Boolean = false, pause: Boolean = false) =
        ChatIntent.decide(ChatIntent.Input(text, inMeetup = false, roleplay = false, nearness = false, suggested = suggested, mutedToday = muted, declinePause = pause))

    private fun meetup(text: String) = ChatIntent.decide(ChatIntent.Input(text, inMeetup = true, roleplay = false, nearness = false))

    /** Klare Einladungen: direkter Einstieg mit der richtigen Vorlage. */
    private val starts = listOf(
        "Lass uns ins Café gehen" to ScenarioType.CAFE,
        "Lass uns zusammen spazieren gehen" to ScenarioType.WALK,
        "Wollen wir einen Spaziergang machen?" to ScenarioType.WALK,
        "Komm, wir gehen auf einen Kaffee!" to ScenarioType.CAFE,
        "Hast du Lust auf einen Filmabend?" to ScenarioType.MOVIE_GAME_NIGHT,
        "Lass uns heute Abend einen Film schauen" to ScenarioType.MOVIE_GAME_NIGHT,
        "Sollen wir essen gehen?" to ScenarioType.RESTAURANT,
        "Ich lade dich zum Essen ein" to ScenarioType.RESTAURANT,
        "Wie wär's mit einem Stadtbummel?" to ScenarioType.CITY,
        "Lass uns einen Ausflug ans Meer machen" to ScenarioType.TRIP,
        "Gehen wir ins Kino?" to ScenarioType.MOVIE_GAME_NIGHT,
        "Okay, dann lass uns in den Park gehen." to ScenarioType.WALK,
        "Willst du mit mir shoppen gehen?" to ScenarioType.CITY,
        "Lass uns einen gemütlichen Abend machen" to ScenarioType.QUIET_EVENING,
    )

    /** Erzählungen, Verneinungen, Bedingungen, Fragen nach anderen und Alltag: nie ein Start. */
    private val never = listOf(
        "Gestern waren wir spazieren",
        "Ich war heute mit Anna im Café",
        "Letztes Mal im Kino war es so voll",
        "Ich habe keine Lust auf einen Spaziergang",
        "Lass uns heute nicht ins Café gehen",
        "Wenn das Wetter gut ist, gehen wir spazieren",
        "Meine Schwester will ins Kino",
        "Das Café an der Ecke hat zugemacht",
        "Ich trinke gerade Kaffee",
        "Ich muss noch einkaufen",
        "Wie war dein Tag?",
        "Ich bin müde",
        "Der Film gestern war super",
        "Nö, lieber nicht spazieren",
        "Kennst du ein gutes Restaurant?",
        "Ich gehe morgen mit Kollegen essen",
        "Was hast du heute gemacht?",
        "Damals im Urlaub waren wir oft wandern",
    )

    @Test fun clearInvitationsStartDirectly() {
        val missed = starts.filter { (text, type) -> chat(text).action != Action.StartMeetup(type) }
        assertTrue(missed.isEmpty(), "verpasst: $missed")
    }

    @Test fun storiesAndNegationsNeverStart() {
        val wrong = never.filter { chat(it).action is Action.StartMeetup || chat(it).action is Action.AskMeetup }
        assertTrue(wrong.isEmpty(), "Fehlstart: $wrong")
    }

    @Test fun pastActivityIsStorySharing() {
        assertEquals(Category.STORY_SHARING, chat("Gestern waren wir im Café").category)
    }

    @Test fun clearYesOnSuggestionStarts() {
        assertEquals(Action.StartMeetup(ScenarioType.CAFE), chat("Ja, gerne!", suggested = ScenarioType.CAFE).action)
        assertEquals(Action.StartMeetup(ScenarioType.WALK), chat("Au ja", suggested = ScenarioType.WALK).action)
    }

    @Test fun limitedYesOrNoNeverStarts() {
        listOf("Ja, aber nicht heute", "Nein danke", "Vielleicht später", "Ja, irgendwann mal", "Nee").forEach {
            assertEquals(Action.None, chat(it, suggested = ScenarioType.CAFE).action, it)
        }
        assertEquals(Action.None, chat("Ja, gerne!").action, "Ja ohne Vorschlag startet nichts")
    }

    @Test fun vagueDesireAsksBack() {
        val d = chat("Ich hätte so Lust auf einen Kaffee")
        assertEquals(Action.AskMeetup(ScenarioType.CAFE), d.action)
        assertTrue(d.turnLine!!.contains("frag"))
        assertEquals(Action.AskMeetup(ScenarioType.WALK), chat("Ein Spaziergang wäre jetzt schön").action)
    }

    @Test fun noAskWhileMutedOrAfterNo() {
        assertEquals(Action.None, chat("Ich hätte Lust auf einen Kaffee", muted = true).action)
        assertEquals(Action.None, chat("Ich hätte Lust auf einen Kaffee", pause = true).action)
    }

    @Test fun ownExplicitWishStillStartsAfterNoOrMute() {
        assertEquals(Action.StartMeetup(ScenarioType.CAFE), chat("Lass uns ins Café gehen", muted = true, pause = true).action)
    }

    @Test fun onlyTalkMutes() {
        listOf("Heute lieber nur reden", "Lass uns einfach nur quatschen", "Heute keine Treffen bitte").forEach {
            assertEquals(Action.MuteToday, chat(it).action, it)
        }
    }

    @Test fun controlLines() {
        assertEquals(ChatIntent.LINE_FIGURE_LEADS, chat("Erzähl du mal").turnLine)
        assertEquals(ChatIntent.LINE_FIGURE_LEADS, chat("Erzähl mal was von dir").turnLine)
        assertEquals(ChatIntent.LINE_STAY, chat("Bleib noch bei dem Thema").turnLine)
        assertEquals(ChatIntent.LINE_SLOW, chat("Mach langsamer").turnLine)
    }

    @Test fun meetupEndPauseSwitch() {
        listOf("Beenden wir das", "Lass uns aufhören", "Stopp", "Hör auf", "Zurück zum Chat", "Genug für heute").forEach {
            assertEquals(Action.EndMeetup, meetup(it).action, it)
        }
        assertEquals(Action.PauseMeetup, meetup("Lass uns eine Pause machen").action)
        assertEquals(Action.PauseMeetup, meetup("Machen wir morgen weiter").action)
        assertEquals(ChatIntent.LINE_SWITCH_MEETUP, meetup("Lass uns etwas anderes machen").turnLine)
        assertEquals(ChatIntent.LINE_SWITCH_MEETUP, meetup("Heute lieber nur reden").turnLine)
    }

    @Test fun wishInsideMeetupContinuesScene() {
        val d = meetup("Lass uns danach noch ins Kino gehen")
        assertEquals(Action.None, d.action)
        assertEquals(Category.SCENE_CONTINUATION, d.category)
    }

    @Test fun nearnessAndRoleplayNeverAutomate() {
        val n = ChatIntent.decide(ChatIntent.Input("Lass uns ins Café gehen", inMeetup = false, roleplay = false, nearness = true))
        assertEquals(ChatIntent.Decision.NONE, n)
        val r = ChatIntent.decide(ChatIntent.Input("Lass uns ins Café gehen", inMeetup = false, roleplay = true, nearness = false))
        assertEquals(Action.None, r.action)
    }

    @Test fun inMeetupStoryTextIsNotAStop() {
        listOf("Nein, ich nehme lieber Tee", "Ich setze mich ans Fenster").forEach { assertEquals(Action.None, meetup(it).action, it) }
    }

    @Test fun wishMatchesForEventDetector() {
        assertTrue(MeetupWish.matches("Morgen gehen wir ins Café"))
        assertTrue(!MeetupWish.matches("Morgen gehe ich zum Zahnarzt"))
    }

    @Test fun emptyOrBlankIsNone() {
        assertEquals(ChatIntent.Decision.NONE, chat("   "))
    }
}
