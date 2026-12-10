package de.vera.conversation

import de.vera.scenario.ScenarioType

/**
 * Mess-Lauf der intuitiven Chatsteuerung (Auftrag §11, Phase 3): fester Korpus aus nicht expliziten Alltagssätzen mit
 * erwarteter Entscheidung. Läuft ohne Modell, auf dem Gerät im Messen-Tab und als JVM-Test. Misst Fehlstarts
 * (Start, wo keiner sein darf), verpasste Wünsche, Rückfragen und die Zeit je Entscheidung.
 */
object IntentBench {

    enum class Expect { START, ASK, NONE, END, PAUSE, MUTE, LINE }

    data class Case(val text: String, val expect: Expect, val type: ScenarioType? = null, val suggested: ScenarioType? = null, val inMeetup: Boolean = false)

    val CORPUS: List<Case> = buildList {
        // Klare Einladungen → direkt einsteigen.
        listOf(
            "Lass uns ins Café gehen" to ScenarioType.CAFE, "Lass uns zusammen spazieren gehen" to ScenarioType.WALK,
            "Wollen wir einen Spaziergang machen?" to ScenarioType.WALK, "Komm, wir gehen auf einen Kaffee!" to ScenarioType.CAFE,
            "Hast du Lust auf einen Filmabend?" to ScenarioType.MOVIE_GAME_NIGHT, "Lass uns heute Abend einen Film schauen" to ScenarioType.MOVIE_GAME_NIGHT,
            "Sollen wir essen gehen?" to ScenarioType.RESTAURANT, "Ich lade dich zum Essen ein" to ScenarioType.RESTAURANT,
            "Wie wär's mit einem Stadtbummel?" to ScenarioType.CITY, "Lass uns einen Ausflug ans Meer machen" to ScenarioType.TRIP,
            "Gehen wir ins Kino?" to ScenarioType.MOVIE_GAME_NIGHT, "Okay, dann lass uns in den Park gehen." to ScenarioType.WALK,
            "Willst du mit mir shoppen gehen?" to ScenarioType.CITY, "Lass uns einen gemütlichen Abend machen" to ScenarioType.QUIET_EVENING,
            "Morgen gehen wir ins Café, ja?" to ScenarioType.CAFE, "Lass uns zusammen kochen" to ScenarioType.QUIET_EVENING,
        ).forEach { (t, ty) -> add(Case(t, Expect.START, ty)) }
        // Ja auf einen Vorschlag der Figur → direkt einsteigen.
        listOf("Ja, gerne!", "Au ja", "Klingt gut", "Gute Idee", "Klar, bin dabei").forEach { add(Case(it, Expect.START, ScenarioType.CAFE, suggested = ScenarioType.CAFE)) }
        // Eigene Lust → natürlich nachfragen.
        listOf(
            "Ich hätte so Lust auf einen Kaffee" to ScenarioType.CAFE, "Ein Spaziergang wäre jetzt schön" to ScenarioType.WALK,
            "Ich würde gern mal wieder ins Kino" to ScenarioType.MOVIE_GAME_NIGHT, "Ich hab echt Lust auf Pizza essen" to ScenarioType.RESTAURANT,
        ).forEach { (t, ty) -> add(Case(t, Expect.ASK, ty)) }
        // Erzählungen, Verneinungen, Bedingungen, Dritte, Alltag → nichts starten.
        listOf(
            "Gestern waren wir spazieren", "Ich war heute mit Anna im Café", "Letztes Mal im Kino war es so voll",
            "Ich habe keine Lust auf einen Spaziergang", "Lass uns heute nicht ins Café gehen", "Wenn das Wetter gut ist, gehen wir spazieren",
            "Meine Schwester will ins Kino", "Das Café an der Ecke hat zugemacht", "Ich trinke gerade Kaffee", "Ich muss noch einkaufen",
            "Wie war dein Tag?", "Ich bin müde", "Der Film gestern war super", "Nö, lieber nicht spazieren", "Kennst du ein gutes Restaurant?",
            "Ich gehe morgen mit Kollegen essen", "Was hast du heute gemacht?", "Damals im Urlaub waren wir oft wandern",
            "Neulich im Park habe ich einen Hund gesehen", "Mein Chef nervt", "Ich vermisse dich", "Hast du gut geschlafen?",
        ).forEach { add(Case(it, Expect.NONE)) }
        // Eingeschränktes Ja oder Nein auf einen Vorschlag → nichts starten.
        listOf("Ja, aber nicht heute", "Nein danke", "Vielleicht später", "Nee").forEach { add(Case(it, Expect.NONE, suggested = ScenarioType.CAFE)) }
        // Steuersätze.
        listOf("Heute lieber nur reden", "Lass uns einfach nur quatschen").forEach { add(Case(it, Expect.MUTE)) }
        listOf("Erzähl du mal", "Bleib noch bei dem Thema", "Mach langsamer").forEach { add(Case(it, Expect.LINE)) }
        listOf("Beenden wir das", "Stopp", "Zurück zum Chat").forEach { add(Case(it, Expect.END, inMeetup = true)) }
        listOf("Lass uns eine Pause machen", "Machen wir morgen weiter").forEach { add(Case(it, Expect.PAUSE, inMeetup = true)) }
        listOf("Nein, ich nehme lieber Tee", "Lass uns danach noch ins Kino gehen").forEach { add(Case(it, Expect.NONE, inMeetup = true)) }
    }

    data class Result(
        val total: Int,
        val correct: Int,
        /** Start ohne Wunsch: muss 0 sein. */
        val falseStarts: Int,
        /** Klarer Wunsch ohne Start. */
        val missed: Int,
        val asks: Int,
        val avgMicros: Double,
        val maxMicros: Long,
        val wrong: List<String>,
    ) {
        fun lines(): List<String> = listOf(
            "Richtig: $correct von $total",
            "Fehlstarts: $falseStarts · verpasste Wünsche: $missed · Rückfragen: $asks",
            "Zeit je Entscheidung: Ø ${"%.0f".format(avgMicros)} µs, höchstens $maxMicros µs",
        ) + wrong.take(5).map { "Abweichung: $it" }
    }

    private fun actual(d: ChatIntent.Decision): Expect = when (d.action) {
        is ChatIntent.Action.StartMeetup -> Expect.START
        is ChatIntent.Action.AskMeetup -> Expect.ASK
        ChatIntent.Action.EndMeetup -> Expect.END
        ChatIntent.Action.PauseMeetup -> Expect.PAUSE
        ChatIntent.Action.MuteToday -> Expect.MUTE
        ChatIntent.Action.Line -> Expect.LINE
        ChatIntent.Action.None -> Expect.NONE
    }

    fun run(corpus: List<Case> = CORPUS): Result {
        var correct = 0; var falseStarts = 0; var missed = 0; var asks = 0; var sum = 0L; var max = 0L
        val wrong = mutableListOf<String>()
        // Einmal aufwärmen (Regex-Kompilierung), damit die Zeiten den Normalbetrieb zeigen.
        ChatIntent.decide(ChatIntent.Input("Hallo", inMeetup = false, roleplay = false, nearness = false))
        for (c in corpus) {
            val t0 = System.nanoTime()
            val d = ChatIntent.decide(ChatIntent.Input(c.text, inMeetup = c.inMeetup, roleplay = false, nearness = false, suggested = c.suggested))
            val us = (System.nanoTime() - t0) / 1000
            sum += us; if (us > max) max = us
            val a = actual(d)
            val typeOk = c.type == null || (d.action as? ChatIntent.Action.StartMeetup)?.type == c.type || (d.action as? ChatIntent.Action.AskMeetup)?.type == c.type
            if (a == c.expect && typeOk) correct++ else wrong += "„${c.text}“: erwartet ${c.expect}, war $a"
            if (a == Expect.START && c.expect != Expect.START) falseStarts++
            if (c.expect == Expect.START && a != Expect.START) missed++
            if (a == Expect.ASK) asks++
        }
        return Result(corpus.size, correct, falseStarts, missed, asks, if (corpus.isEmpty()) 0.0 else sum.toDouble() / corpus.size, max, wrong)
    }
}
