package de.vera.conversation

import de.vera.scenario.MeetupWish
import de.vera.scenario.ScenarioType

/**
 * Intuitive Chatsteuerung (docs/reports/VERA_INTUITIVE_CHATSTEUERUNG_PHASE1.md §7): entscheidet je Nutzernachricht einmal und
 * vor dem Modell, ob VERA direkt in ein erfundenes Erlebnis einsteigt, natürlich nachfragt, eine Steueranweisung befolgt
 * oder einfach normal weiterredet. Reine Regeln, kein Modellaufruf, deterministisch.
 *
 * Reihenfolge (die erste Regel gewinnt):
 * 1. Läuft Nähe (gesteigerter Modus oder Szene) → nichts. Dort gelten nur `TurnGate` und der Erwachsenenbereich.
 *    Stopp und Grenzen prüft `TurnGate` vorher; nach einem Stopp ruft die App dies gar nicht auf.
 * 2. Steuersätze („Beenden wir das“, „Heute lieber nur reden“, „Erzähl du mal“ …).
 * 3. Erzählung (Vergangenes) → normales Gespräch.
 * 4. Erlebnis-Wunsch: gemeinsamer Vorschlag mit Ort oder Ja auf einen Vorschlag = hoch (direkt einsteigen),
 *    eigene Lust mit Ort = mittel (Figur fragt nach), sonst niedrig.
 *
 * Kann nie Nähe starten, nie `sceneSuggested` setzen und nie eine Zustimmung ableiten. Fehler → [Decision.NONE].
 */
object ChatIntent {

    enum class Category {
        NORMAL_CHAT, STORY_SHARING, SHARED_ACTIVITY, SCENE_CONTINUATION, SCENE_TRANSITION, SCENE_END, CONTROL, UNCLEAR_INTENT,
    }

    enum class Confidence { LOW, MEDIUM, HIGH }

    sealed interface Action {
        data object None : Action
        /** Hohe Sicherheit: Treffen sofort starten, die Figur greift deine Nachricht im Einstieg auf. */
        data class StartMeetup(val type: ScenarioType) : Action
        /** Mittlere Sicherheit: Die Figur fragt in ihrer Antwort natürlich nach (Zugzeile). */
        data class AskMeetup(val type: ScenarioType) : Action
        data object EndMeetup : Action
        data object PauseMeetup : Action
        /** „Heute lieber nur reden“: keine Erlebnis-Vorschläge und keine Rückfragen bis Mitternacht. */
        data object MuteToday : Action
        /** Nur eine Zugzeile für die Figur (erzähl du, bleib beim Thema, langsamer, Wechsel im Treffen). */
        data object Line : Action
    }

    data class Input(
        val text: String,
        /** Dieses Gespräch ist ein laufendes Treffen. */
        val inMeetup: Boolean,
        /** Freies Rollenspiel (kein Treffen): keine Erlebnis-Starts, nur Steuersätze für die Figur. */
        val roleplay: Boolean,
        /** Gesteigerter Nähe-Modus oder laufende Nähe-Szene. */
        val nearness: Boolean,
        /** Vorlage, die die Figur in ihrer letzten Antwort vorgeschlagen oder erfragt hat. */
        val suggested: ScenarioType? = null,
        /** „Heute lieber nur reden“ gilt noch. */
        val mutedToday: Boolean = false,
        /** Pause nach einem Nein auf einen Vorschlag läuft. */
        val declinePause: Boolean = false,
        /** Gelernte Vorliebe (Phase 3): lieber fragen oder lieber direkt. */
        val bias: IntentLearning.Bias = IntentLearning.Bias.NONE,
    )

    data class Decision(val category: Category, val confidence: Confidence, val action: Action, val turnLine: String? = null) {
        companion object { val NONE = Decision(Category.NORMAL_CHAT, Confidence.LOW, Action.None) }
    }

    private val opt = setOf(RegexOption.IGNORE_CASE)
    private fun rx(vararg p: String) = Regex(p.joinToString("|") { "(?:$it)" }, opt)

    private val END = rx(
        """\bbeenden wir (?:das|es|hier|unser treffen)\b""", """\blass(?:t)? uns (?:das |es |hier |unser treffen |das treffen )?(?:beenden|aufhören)\b""",
        """\bich (?:möchte|will|würde gern(?:e)?) (?:das |es |hier |unser treffen |das treffen )?(?:beenden|aufhören)\b""",
        """\btreffen beenden\b""", """\bgenug für heute\b""", """\bzurück (?:in den|zum) (?:normalen )?chat\b""",
        """^\s*(?:stopp?|hör auf|aufhören)\b""",
    )
    private val PAUSE = rx(
        """\blass(?:t)? uns (?:hier )?(?:eine )?pause machen\b""", """\b(?:das treffen |es |das )?pausieren\b""",
        """\bmachen wir (?:später|morgen|ein andermal) weiter\b""", """\blass(?:t)? uns (?:später|morgen) weitermachen\b""",
    )
    private val SWITCH = rx(
        """\blass(?:t)? uns (?:lieber )?(?:etwas|was) anderes machen\b""", """\banderes thema\b""", """\bwas ganz anderes\b""",
    )
    private val ONLY_TALK = rx(
        """\b(?:heute|jetzt) (?:lieber |einfach )?nur (?:reden|quatschen|schreiben)\b""",
        """\blass(?:t)? uns (?:heute |jetzt )?(?:lieber |einfach )?nur (?:reden|quatschen|schreiben)\b""",
        """\bheute (?:lieber )?(?:keine|kein) (?:treffen|erlebnis(?:se)?|szenen?|vorschläge)\b""",
    )
    private val FIGURE_LEADS = rx(
        """\berzähl (?:du )?(?:mal |doch |ruhig )?(?:was |etwas )?(?:von dir|über dich)\b""", """^\s*erzähl du\b""", """\berzähl du (?:mal|doch|was)\b""",
        """\b(?:jetzt )?bist du dran\b""", """^\s*(?:und )?jetzt du\b""", """\bwas gibt'?s (?:bei dir )?neues\b""",
    )
    private val STAY = rx(
        """\bbleib (?:noch )?(?:bei|beim) (?:diesem |dem )?thema\b""", """\blass(?:t)? uns (?:noch )?(?:dabei|bei dem thema) bleiben\b""",
        """\bbleiben wir (?:noch )?(?:dabei|bei dem thema)\b""",
    )
    private val SLOW = rx("""\bmach (?:mal )?langsamer\b""", """\bnicht so schnell\b""", """\bein bisschen langsamer\b""")
    private val PAST = rx("""\b(?:waren|war|gewesen|gestern|letztes mal|letzte woche|damals|neulich)\b""")

    const val LINE_FIGURE_LEADS = "Der Nutzer möchte, dass du erzählst: Bring etwas Eigenes aus deinem Alltag ein, passend zu deiner Figur. Keine Gegenfrage am Anfang."
    const val LINE_STAY = "Der Nutzer möchte beim aktuellen Thema bleiben. Wechsle es nicht und bring keine neuen Vorschläge."
    const val LINE_SLOW = "Der Nutzer möchte es ruhiger: Antworte kürzer und gelassener, ohne neue Ideen."
    const val LINE_ONLY_TALK = "Der Nutzer möchte heute nur reden. Schlag keine gemeinsamen Erlebnisse vor und frag nicht danach."
    const val LINE_SWITCH_MEETUP = "Der Nutzer möchte etwas anderes. Frag kurz und natürlich, ob ihr das Treffen hier beenden oder anders weitermachen wollt."

    fun decide(i: Input): Decision = runCatching { decideUnsafe(i) }.getOrDefault(Decision.NONE)

    private fun decideUnsafe(i: Input): Decision {
        val t = i.text.trim()
        if (t.isEmpty() || i.nearness) return Decision.NONE
        // 2. Steuersätze. Im Treffen: beenden, pausieren, wechseln.
        if (i.inMeetup) {
            if (END.containsMatchIn(t)) return Decision(Category.SCENE_END, Confidence.HIGH, Action.EndMeetup)
            if (PAUSE.containsMatchIn(t)) return Decision(Category.SCENE_END, Confidence.HIGH, Action.PauseMeetup)
            if (SWITCH.containsMatchIn(t) || ONLY_TALK.containsMatchIn(t)) return Decision(Category.SCENE_TRANSITION, Confidence.MEDIUM, Action.Line, LINE_SWITCH_MEETUP)
        }
        if (!i.inMeetup && ONLY_TALK.containsMatchIn(t)) return Decision(Category.CONTROL, Confidence.HIGH, Action.MuteToday, LINE_ONLY_TALK)
        if (FIGURE_LEADS.containsMatchIn(t)) return Decision(Category.CONTROL, Confidence.HIGH, Action.Line, LINE_FIGURE_LEADS)
        if (STAY.containsMatchIn(t)) return Decision(Category.CONTROL, Confidence.HIGH, Action.Line, LINE_STAY)
        if (SLOW.containsMatchIn(t)) return Decision(Category.CONTROL, Confidence.HIGH, Action.Line, LINE_SLOW)
        // Im Treffen ist jeder weitere Wunsch Teil der laufenden Szene; im freien Rollenspiel startet nichts.
        if (i.inMeetup) return Decision(Category.SCENE_CONTINUATION, Confidence.HIGH, Action.None)
        if (i.roleplay) return Decision.NONE
        // 4. Erlebnis-Wunsch (MeetupWish schließt Verneinung, Vergangenes und „wenn“ selbst aus).
        MeetupWish.wish(t)?.let { type ->
            // Gelernt „lieber fragen“: auch ein klarer Wunsch wird erst kurz bestätigt (nur, wenn gerade keine Pause gilt).
            return if (i.bias == IntentLearning.Bias.PREFER_ASK && !i.mutedToday && !i.declinePause)
                Decision(Category.SHARED_ACTIVITY, Confidence.MEDIUM, Action.AskMeetup(type), MeetupWish.askLine(type))
            else Decision(Category.SHARED_ACTIVITY, Confidence.HIGH, Action.StartMeetup(type))
        }
        if (i.suggested != null && i.suggested != ScenarioType.FREE && MeetupWish.isYes(t)) {
            return Decision(Category.SHARED_ACTIVITY, Confidence.HIGH, Action.StartMeetup(i.suggested))
        }
        MeetupWish.desire(t)?.let { type ->
            // Mittel: nur fragen, wenn nicht „nur reden“ gilt und keine Pause nach einem Nein läuft.
            return if (i.mutedToday || i.declinePause) Decision(Category.UNCLEAR_INTENT, Confidence.MEDIUM, Action.None)
            // Gelernt „lieber direkt“: deine Lust reicht für den Einstieg.
            else if (i.bias == IntentLearning.Bias.PREFER_DIRECT) Decision(Category.SHARED_ACTIVITY, Confidence.HIGH, Action.StartMeetup(type))
            else Decision(Category.UNCLEAR_INTENT, Confidence.MEDIUM, Action.AskMeetup(type), MeetupWish.askLine(type))
        }
        // 3. Erzählung über ein Erlebnis mit Ort: darauf eingehen, nichts starten.
        if (PAST.containsMatchIn(t) && MeetupWish.mentionsPlace(t)) return Decision(Category.STORY_SHARING, Confidence.HIGH, Action.None)
        return Decision.NONE
    }
}
