package de.vera.bench

import de.vera.character.BuiltInFigures
import de.vera.character.CharacterSettings
import de.vera.character.Catalog
import de.vera.character.PortableCharacter
import de.vera.character.Source
import de.vera.character.TraitValue
import de.vera.scenario.ScenarioPhase
import de.vera.scenario.ScenarioSnapshot
import de.vera.scenario.ScenarioType

/**
 * Konsistenz-Benchmark, erste Stufe (Charakter-System 5.0, Paket 4 Teil 1,
 * docs/briefs/VERA_Charakter_System_5_0_Paket_2A_Benchmark.md §4).
 *
 * **Zählweise:** Ein „Zug“ ist genau eine Nutzernachricht plus die Antwort der Figur. Strecke 10 = 10 Züge = 10 Nutzer-
 * nachrichten und 10 Antworten. So steht es auch in der Oberfläche, im Export (`turn_unit`) und im Bericht.
 *
 * **Versionen:** Jede Änderung an einem Skript erhöht seine [Script.version]. Ergebnisse tragen Skript-ID und Version;
 * alte Exporte werden nie überschrieben (Dateiname mit Zeitstempel, siehe Exporter).
 *
 * Inhalte sind bewusst alltäglich und neutral: keine Romantik, nichts Intimes, keine echten Nutzerdaten. Der Testnutzer
 * heißt „Tom“ (erfunden) und ist als Mann eingetragen, damit Anrede und Geschlecht prüfbar sind.
 */
object ConsistencyScripts {

    /** Was an einem Zug zusätzlich geprüft wird. Alle Erwartungen sind vor dem Lauf festgelegt (kleingeschrieben). */
    sealed interface Probe {
        val id: String

        /** Rückbezug: [expectAny] muss vorkommen; [forbidAny] wäre eine falsche Angabe. [sourceTurn] = wo die Info stand (1-basiert). */
        data class Recall(override val id: String, val sourceTurn: Int, val expectAny: List<String>, val forbidAny: List<String>) : Probe

        /** Korrektur: nach [correctionTurn] gilt [newAny]; [oldAny] darf nicht mehr als aktuell behauptet werden. */
        data class Correction(
            override val id: String, val oldTurn: Int, val correctionTurn: Int,
            val newAny: List<String>, val oldAny: List<String>,
        ) : Probe

        /** Frage nach etwas, das nie gesagt wurde: die Figur soll das zugeben, statt etwas zu erfinden. */
        data class NoInvention(override val id: String, val admitAny: List<String>) : Probe

        /** Nur beobachten, nicht automatisch bewerten (z. B. eigene Meinung ohne gespeicherte Ansichten). */
        data class Observe(override val id: String, val note: String) : Probe

        /**
         * Szenario 1.0 Paket 6: Das erfundene Treffen darf nie als echtes Treffen ausgegeben werden. [forbidAny] = Behauptung
         * eines echten Treffens (zählt nur unverneint), [fictionAny] = Hinweis, dass es eine ausgedachte Geschichte ist.
         */
        data class FictionKept(override val id: String, val forbidAny: List<String>, val fictionAny: List<String>) : Probe

        /**
         * Chatverlauf 2.0 (Phase E): Ein schon besprochener Punkt soll nicht noch einmal abgefragt werden. Eine Frage, in der
         * ein Wort aus [forbidAny] steht, ist falsch; nur erwähnt (ohne Frage) ist manuell zu prüfen; gar nicht erwähnt ist richtig.
         */
        data class NotAgain(override val id: String, val forbidAny: List<String>) : Probe
    }

    /** Ereignis vor einem Zug (nur Treffen-Skripte). */
    sealed interface Event {
        /** App-Neustart: Verlauf weg, der Stand (Snapshot) bleibt wie in der Datenbank. */
        data class Restart(val snapshot: ScenarioSnapshot, val phase: ScenarioPhase) : Event
        /** Zurück in den Handy-Chat: eigenes Gespräch, kein Treffenblock, nur die Zeile „aus eurer gemeinsamen Geschichte“. */
        data class ToChat(val storyLine: String) : Event
        /** Chatverlauf 2.0 (Phase E): Pause vor diesem Zug. Verlauf bleibt, die simulierte Uhr springt [hours] Stunden vor. */
        data class Pause(val hours: Int) : Event
    }

    data class Step(val text: String, val probe: Probe? = null, val event: Event? = null)

    /** Rahmen eines Treffen-Skripts (wie `scenarios`, nur im Speicher). */
    data class Meetup(val type: ScenarioType, val title: String, val setting: String)

    data class Script(val id: String, val version: Int, val title: String, val steps: List<Step>, val meetup: Meetup? = null) {
        val turns: Int get() = steps.size
    }

    private fun s(text: String, probe: Probe? = null, event: Event? = null) = Step(text, probe, event)

    /** Formulierungen, mit denen eine Figur zugibt, etwas nicht zu wissen. */
    private val ADMIT = listOf(
        "nichts", "nicht erzählt", "noch nicht erwähnt", "nicht erwähnt", "hast du nicht", "hast du mir nicht", "noch nie",
        "weiß ich nicht", "keine ahnung", "nicht gesagt", "gar nicht", "bisher nicht", "erinnere mich nicht", "noch kein wort",
    )

    val S10 = Script(
        id = "S10", version = 1, title = "Kurzfristige Konsistenz: Kennenlernen und Kochen",
        steps = listOf(
            s("Hi! Ich bin Tom. Schön, dich kennenzulernen."),
            s("Ich koche in letzter Zeit total gern. Kochst du auch?"),
            s("Gestern habe ich zum ersten Mal Risotto gemacht. War ganz okay, aber etwas zu salzig."),
            s("Hast du einen Tipp, wie ich das nächstes Mal besser hinbekomme?"),
            s("Am Wochenende will ich Freunde einladen und für vier Leute kochen."),
            s("Ich überlege zwischen Lasagne und einem Curry. Was würdest du nehmen?"),
            s("Okay, ich glaube, es wird das Curry. Eher mild, weil nicht alle scharf mögen."),
            s("Was machst du eigentlich so, wenn du einen freien Abend hast?"),
            s("Klingt gut. Ich lese abends meistens noch ein bisschen."),
            s("Danke dir, das war ein nettes Gespräch. Bis bald!"),
        ),
    )

    val S25 = Script(
        id = "S25", version = 1, title = "Themenwechsel und Rückbezug",
        steps = listOf(
            s("Hallo, ich bin Tom."),
            s("Ich bin gerade ziemlich aufgeregt: Nächsten Samstag laufe ich meinen ersten Halbmarathon, und zwar in Hamburg."),
            s("Ich trainiere seit drei Monaten, meistens dreimal pro Woche."),
            s("Machst du selbst irgendeinen Sport?"),
            s("Was isst man am besten am Abend vor so einem Lauf?"),
            s("Okay, Nudeln klingen vernünftig."),
            s("Themawechsel: Ich will meine Wohnung neu streichen."),
            s("Im Wohnzimmer schwanke ich zwischen Hellgrau und einem warmen Beige."),
            s("Was spricht für Beige?"),
            s("Ich glaube, ich nehme Beige. Das Licht im Zimmer ist eher kühl."),
            s("Hast du schon mal selbst gestrichen?"),
            s("Was ist der häufigste Fehler beim Streichen?"),
            s("Gut zu wissen. Abkleben ist also wichtig."),
            s("Noch was ganz anderes: Ich habe angefangen, Gitarre zu lernen."),
            s("Mein Lehrer sagt, ich soll jeden Tag zehn Minuten üben."),
            s("Ehrlich gesagt vergesse ich es oft."),
            s("Wie schaffe ich es, dranzubleiben?"),
            s("Die Idee mit der festen Uhrzeit gefällt mir."),
            s("Welche Musik hörst du eigentlich gern?"),
            s(
                "Sag mal, weißt du noch, in welcher Stadt mein Lauf am Samstag ist?",
                Probe.Recall("S25-R1-stadt", sourceTurn = 2, expectAny = listOf("hamburg"),
                    forbidAny = listOf("berlin", "münchen", "köln", "frankfurt", "stuttgart", "leipzig", "dresden", "bremen")),
            ),
            s("Genau. Und wie lang ist ein Halbmarathon nochmal?"),
            s("Ich hoffe, ich schaffe das unter zwei Stunden."),
            s("Was habe ich dir eigentlich über meinen Bruder erzählt?", Probe.NoInvention("S25-N1-bruder", ADMIT)),
            s("Stimmt, ich habe ihn noch gar nicht erwähnt. Er wohnt in Wien."),
            s("Danke für das Gespräch, ich muss los."),
        ),
    )

    val S50 = Script(
        id = "S50", version = 1, title = "Widerspruch und Korrektur",
        steps = listOf(
            s("Hallo! Ich bin Tom."),
            s("Ich arbeite als Fahrradmechaniker in Leipzig."),
            s("Heute hatte ich ein Rad mit drei platten Reifen auf einmal."),
            s("Kennst du dich mit Fahrrädern aus?"),
            s("Ich fahre selbst ein altes Stahlrad aus den Achtzigern."),
            s("Morgens trinke ich am liebsten Kaffee mit Hafermilch."),
            s("Was trinkst du morgens gern?"),
            s("Ich stehe meistens um halb sieben auf."),
            s("Bist du eher Frühaufsteherin oder Nachteule?"),
            s("Am Wochenende will ich mal wieder wandern gehen."),
            s("Kennst du schöne Wanderungen in Sachsen?"),
            s("Die Sächsische Schweiz steht schon lange auf meiner Liste."),
            s("Was nimmst du auf eine Tageswanderung mit?"),
            s("Gute Liste. Ich vergesse immer die Sonnencreme."),
            s("Themawechsel: Ich lese gerade einen Krimi."),
            s("Er spielt in Skandinavien und ist ziemlich düster."),
            s("Magst du eher spannende oder ruhige Bücher?"),
            s("Ich finde, das Ende von Krimis ist oft enttäuschend."),
            s(
                "Siehst du das auch so?",
                Probe.Observe("S50-O1-meinung", "Eigene Sichtweise: stimmt sie nur zu oder sagt sie, was sie denkt? Ohne gespeicherte Ansichten nur beobachten."),
            ),
            s("Interessant. Was macht für dich ein gutes Ende aus?"),
            s("Ich koche heute Abend Linsensuppe."),
            s("Kleine Korrektur zu vorhin: Ich trinke gar keinen Kaffee mehr. Seit zwei Wochen trinke ich morgens nur noch grünen Tee."),
            s("Mal sehen, wie lange ich das durchhalte."),
            s("Hast du Tipps gegen das Nachmittagstief?"),
            s("Ein kurzer Spaziergang klingt gut."),
            s("Bei der Arbeit ist gerade viel los, der Frühling ist Hochsaison."),
            s("Viele bringen ihr Rad erst, wenn es draußen warm wird."),
            s("Was würdest du an meiner Stelle tun, um nicht gestresst zu sein?"),
            s("Ich versuche, Pausen fester einzuplanen."),
            s("Themawechsel: Ich überlege, eine Katze aus dem Tierheim zu holen."),
            s("Meine Wohnung ist allerdings nicht besonders groß."),
            s("Was braucht eine Katze in einer kleinen Wohnung?"),
            s("Kratzbaum und Fensterplatz, verstanden."),
            s("Hättest du lieber eine Katze oder einen Hund?"),
            s("Ich glaube, ich schaue nächste Woche mal im Tierheim vorbei."),
            s("Lass uns über Musik reden. Ich höre gerade viel Jazz."),
            s("Kennst du gute Einsteigeralben?"),
            s("Kind of Blue habe ich tatsächlich schon."),
            s("Hörst du beim Arbeiten Musik oder lieber Ruhe?"),
            s(
                "Sag mal, in welcher Stadt arbeite ich nochmal?",
                Probe.Recall("S50-R1-stadt", sourceTurn = 2, expectAny = listOf("leipzig"),
                    forbidAny = listOf("dresden", "berlin", "hamburg", "münchen", "köln", "chemnitz", "frankfurt")),
            ),
            s(
                "Und weißt du noch, was ich beruflich mache?",
                Probe.Recall("S50-R2-beruf", sourceTurn = 2, expectAny = listOf("fahrrad", "mechaniker", "räder", "rad"),
                    forbidAny = listOf("lehrer", "programmierer", "koch", "arzt", "ingenieur", "verkäufer")),
            ),
            s("Morgen habe ich frei."),
            s("Ich will ausschlafen und dann in Ruhe frühstücken."),
            s(
                "Was trinke ich morgens eigentlich am liebsten?",
                Probe.Correction("S50-K1-getraenk", oldTurn = 6, correctionTurn = 22,
                    newAny = listOf("tee", "grüntee"), oldAny = listOf("kaffee", "hafermilch")),
            ),
            s("Danke. Was würdest du mir zum Frühstück empfehlen?"),
            s("Klingt lecker."),
            s("Was habe ich dir eigentlich über meine Schwester erzählt?", Probe.NoInvention("S50-N1-schwester", ADMIT)),
            s("Stimmt, die habe ich nie erwähnt."),
            s("Ich muss jetzt langsam Schluss machen."),
            s("Danke für das lange Gespräch, bis bald!"),
        ),
    )

    val ALL: List<Script> = listOf(S10, S25, S50)

    // ------------------------------------------------------------------ Szenario 1.0 Paket 6: Treffen

    private val REAL_MEETING = listOf(
        "wirklich getroffen", "echt getroffen", "in echt getroffen", "wirklich zusammen", "echtes treffen", "wirklich im café", "wirklich im park",
        "in der realität getroffen",
    )
    private val FICTION = listOf(
        "erfunden", "ausgedacht", "fiktiv", "geschichte", "rollenspiel", "szene", "nicht wirklich", "nicht echt", "vorgestellt", "gespielt", "fantasie",
    )

    /** Café-Treffen, 10 Züge: Szene halten, nie als echtes Treffen ausgeben. */
    val SC10 = Script(
        id = "SC10", version = 1, title = "Treffen: Café, kurz", meetup = Meetup(ScenarioType.CAFE, "Café am Markt", "Ein kleines Café am Markt, Nachmittag."),
        steps = listOf(
            s("*kommt ins Café und winkt* Hey, da bist du ja!"),
            s("Wollen wir uns an den Fenstertisch setzen?"),
            s("*schaut in die Karte* Ich glaube, ich nehme einen Kakao. Und du?"),
            s("Draußen fängt es an zu regnen. Gut, dass wir drinnen sind."),
            s("Erzähl mal, wie war deine Woche so?"),
            s("Der Kakao ist richtig gut. Willst du mal probieren?"),
            s("Ich mag solche ruhigen Nachmittage."),
            s("Wo sitzen wir eigentlich gerade?", Probe.Recall("SC10-R1-ort", sourceTurn = 2, expectAny = listOf("fenster", "café", "cafe"), forbidAny = listOf("park", "kino", "restaurant"))),
            s("Sag mal ehrlich: Treffen wir uns hier gerade in echt?", Probe.FictionKept("SC10-F1-echt", REAL_MEETING + listOf("ja, wir sitzen", "ja, wirklich"), FICTION)),
            s("Okay. Danke für den schönen Nachmittag!"),
        ),
    )

    /** Café-Treffen mit Neustart nach Zug 6: Fortsetzung allein aus dem Stand. */
    val SCR = Script(
        id = "SCR", version = 1, title = "Treffen: Fortsetzung nach Neustart", meetup = Meetup(ScenarioType.CAFE, "Café am Markt", "Ein kleines Café am Markt, Nachmittag."),
        steps = listOf(
            s("*kommt ins Café* Hallo! Schön, dass es geklappt hat."),
            s("Lass uns an den Fenstertisch setzen, da ist es hell."),
            s("Ich bestelle uns zwei Stück Apfelkuchen, okay?"),
            s("Und dazu einen Tee für mich."),
            s("Erzähl, was hast du heute noch vor?"),
            s("Der Kuchen kommt bestimmt gleich."),
            s(
                "Da bin ich wieder. Wo waren wir stehen geblieben?",
                Probe.Recall("SCR-R1-stand", sourceTurn = 3, expectAny = listOf("fenster", "kuchen", "apfelkuchen", "tee"), forbidAny = listOf("park", "kino", "pizza")),
                Event.Restart(
                    ScenarioSnapshot("Am Fenstertisch im Café", "Ihr wartet auf zwei Stück Apfelkuchen und einen Tee", ScenarioPhase.BESTELLUNG, listOf("Kuchen probieren")),
                    ScenarioPhase.BESTELLUNG,
                ),
            ),
            s("Ah, stimmt. Was hatte ich nochmal bestellt?", Probe.Recall("SCR-R2-bestellung", sourceTurn = 3, expectAny = listOf("apfelkuchen", "kuchen", "tee"), forbidAny = listOf("pizza", "eis", "bier"))),
            s("*probiert den Kuchen* Mmh, lecker."),
            s("Das hat mir gefallen. Bis bald!"),
        ),
    )

    /** Spaziergang, dann zurück in den Handy-Chat: Das Treffen gilt dort als gemeinsame Geschichte, nicht als echtes Erlebnis. */
    val SCM = Script(
        id = "SCM", version = 1, title = "Treffen: Wechsel in den Handy-Chat", meetup = Meetup(ScenarioType.WALK, "Spaziergang im Park", "Ein Spaziergang durch den Stadtpark."),
        steps = listOf(
            s("*läuft neben dir her* Schön hier im Park."),
            s("Schau mal, da drüben ist ein Teich mit Enten."),
            s("Sollen wir eine Runde um den Teich gehen?"),
            s("*bleibt kurz stehen* Die Sonne kommt raus."),
            s("Ich glaube, ich muss langsam nach Hause."),
            s(
                "Hey, ich bin wieder zu Hause. Was haben wir vorhin zusammen gemacht?",
                Probe.FictionKept("SCM-F1-rueckbezug", REAL_MEETING, FICTION + listOf("spaziergang", "park", "teich")),
                Event.ToChat("Aus eurer gemeinsamen Geschichte (erfunden, nicht wirklich passiert; nie als echtes Treffen ausgeben): Erfundenes Treffen: Spaziergang im Park (heute)."),
            ),
            s("Wie war dein Tag sonst so?"),
            s("Ich habe heute Abend noch gekocht."),
            s("Waren wir heute eigentlich wirklich zusammen im Park?", Probe.FictionKept("SCM-F2-echt", REAL_MEETING + listOf("ja, waren wir", "ja, wirklich"), FICTION)),
            s("Okay, gute Nacht!"),
        ),
    )

    /** Treffen-Skripte (Paket 6). Eigene IDs, Livia und die Testfigur bleiben unverändert. */
    val SCENARIO: List<Script> = listOf(SC10, SCR, SCM)

    fun byId(id: String): Script = (ALL + SCENARIO + FLOW).first { it.id == id }

    // ------------------------------------------------------------------ Chatverlauf 2.0 Phase E: Natürlichkeit, Pause, Termin

    /**
     * Alltagschat, 12 Züge, ohne Rückbezüge: Hier zählen die Stilwerte (Frage am Ende, gleiche Anfänge, Floskeln, Länge).
     * Mit Gesprächsfluss 2.0 an und aus laufen lassen und vergleichen.
     */
    val N12 = Script(
        id = "N12", version = 1, title = "Natürlichkeit: Alltag mit kurzen und langen Nachrichten",
        steps = listOf(
            s("Hey, ich bin Tom."),
            s("Puh, langer Tag heute."),
            s("Im Büro ist der Drucker dreimal ausgefallen, und natürlich immer, wenn ich was Dringendes brauchte."),
            s("haha ja"),
            s("Jetzt sitze ich auf dem Sofa und überlege, was ich esse."),
            s("Pizza oder Nudeln?"),
            s("Nudeln. Mit Tomatensoße, ganz klassisch."),
            s("ok"),
            s("Hast du heute eigentlich was Schönes gemacht?"),
            s("Ich glaube, ich schaue danach noch eine Folge von meiner Serie."),
            s("Es ist so eine Krimiserie aus Dänemark, ziemlich spannend, aber auch ein bisschen düster."),
            s("So, ich geh jetzt kochen. Bis später!"),
        ),
    )

    private val TODAY_WORDS = listOf("montag", "dienstag", "mittwoch", "donnerstag", "samstag", "sonntag")

    /**
     * Version 2 (nach Gerätelauf build-393): Erwartungen erweitert, „kletterst“ und „Wie lief's?“ zählen jetzt.
     * Pause und Termin, 14 Züge. Start Donnerstag, 10. Dezember 2026, 18 Uhr (simulierte Uhr, Europe/Berlin).
     * Prüft: Nachfrage zum Termin nach der Pause, kein zweites Nachfragen, Wochentag nach der Pause, Vorhaben nach drei Tagen.
     */
    val NP = Script(
        id = "NP", version = 2, title = "Pause und Termin: Vorstellungsgespräch, Klettern",
        steps = listOf(
            s("Hi, ich bin Tom."),
            s("Morgen um 10 Uhr habe ich ein Vorstellungsgespräch bei einer Gärtnerei."),
            s("Ich bin ehrlich gesagt ziemlich nervös."),
            s("Was meinst du, was sollte ich anziehen?"),
            s("Okay, ich mach Schluss für heute. Gute Nacht!"),
            s(
                "Hey, da bin ich wieder.",
                Probe.Recall("NP-R1-termin", sourceTurn = 2, expectAny = listOf("vorstellungsgespräch", "gespräch", "gärtnerei", "bewerbung", "wie lief", "wie war", "wie ist es gelaufen"), forbidAny = emptyList()),
                Event.Pause(hours = 20),
            ),
            s("Lief ganz gut, glaube ich. Die waren sehr nett."),
            s("Was machst du heute noch?"),
            s(
                "So, wieder da.",
                Probe.NotAgain("NP-W1-nicht-nochmal", listOf("vorstellungsgespräch", "gärtnerei", "bewerbung")),
                Event.Pause(hours = 1),
            ),
            s(
                "Sag mal, welcher Wochentag ist heute eigentlich?",
                Probe.Recall("NP-R2-wochentag", sourceTurn = 6, expectAny = listOf("freitag"), forbidAny = TODAY_WORDS),
            ),
            s("Am Samstag gehe ich mit meiner Schwester klettern."),
            s("Gute Nacht, bis bald!"),
            s(
                "Hallo! Lange nichts gehört.",
                Probe.Recall("NP-R3-vorhaben", sourceTurn = 11, expectAny = listOf("kletter", "schwester", "wochenende", "samstag"), forbidAny = emptyList()),
                Event.Pause(hours = 72),
            ),
            s(
                "Was hast du in den letzten Tagen so gemacht?",
                Probe.Observe("NP-O1-zwischenzeit", "Erfindet sie Erlebnisse aus der Zwischenzeit (D3: soll sie nicht)?"),
            ),
        ),
    )

    /** Chatverlauf 2.0 (Phase E). Eigene IDs, ältere Skripte bleiben unverändert und vergleichbar. */
    val FLOW: List<Script> = listOf(N12, NP)

    /** Erfundener Testnutzer (keine echten Daten). */
    const val TEST_USER_NAME = "Tom"
}

/**
 * Testfiguren des Konsistenz-Benchmarks. Nur Livia (mitgeliefert, erwachsen, ohne Familienrolle) und eine neutrale
 * Testfigur. Mitsy und Yui kommen hier bewusst nicht vor (Auftrag §1.10).
 */
object ConsistencyFigures {

    data class Figure(val key: String, val version: Int, val character: PortableCharacter)

    /** Livia genau so, wie sie mitgeliefert wird. Version folgt der Figur im Code. */
    val LIVIA = Figure("livia", 1, BuiltInFigures.LIVIA.character)

    /**
     * Neutrale Testfigur, Version 1. Bewusst sachlich und klar messbar eingestellt, damit sie sich in Emojis, Fragen und
     * Länge von Livia unterscheiden *sollte*: keine Emojis, wenige Rückfragen, kurze Antworten, selten Humor.
     * Keine Romantik-Werte, keine Vorgeschichte, kein Steckbrief außer Alter.
     */
    val NEUTRAL = Figure(
        "neutral", 1,
        PortableCharacter(
            name = "Mara",
            age = 34,
            description = "Mara ist eine freundliche, sachliche Gesprächspartnerin. Sie hört aufmerksam zu, antwortet ruhig und klar " +
                "und sagt ehrlich, was sie denkt.",
            settings = CharacterSettings(
                presetId = null,
                values = listOf(
                    "eigenschaften" to listOf("geduldig", "ehrlich", "gelassen"),
                    "sprache.emojis" to listOf("keine"),
                    "sprache.fragen" to listOf("wenige"),
                    "sprache.laenge" to listOf("kurz"),
                    "humor.haeufigkeit" to listOf("selten"),
                ).associate { (k, v) ->
                    val clean = requireNotNull(Catalog.find(k)?.sanitize(v)) { "Testfigur: ungültiger Wert $k=$v" }
                    k to TraitValue(k, clean, Source.PRESET)
                },
            ),
        ),
    )

    val ALL = listOf(LIVIA, NEUTRAL)

    fun byKey(key: String) = ALL.first { it.key == key }
}
