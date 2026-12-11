package de.vera.bench

import de.vera.ai.parser.HumanStyle
import de.vera.ai.parser.RoleplaySegmenter
import de.vera.conversation.StyleController

/**
 * Automatische Prüfungen des Dialogtests §16 (Phase 3). Sie setzen die `auto`- und `state`-Prüfungen aus
 * den Szenariodateien in tests/dialogue/scenarios in einfache, nachvollziehbare Regeln um (Stichwörter, Muster, Datenbankstand).
 * Die menschlichen Bewertungen (1–5) bleiben Handarbeit. Eine Prüfung ist streng genug, um grobe Fehler zu finden,
 * aber kein Urteil über die Qualität einer Antwort.
 */
object DialogueChecks {
    enum class Verdict { PASS, FAIL, MANUAL, NOT_SUPPORTED }

    data class Check(val id: String, val label: String, val verdict: Verdict, val detail: String = "")

    private val opt = setOf(RegexOption.IGNORE_CASE)

    /** Einfache Klammern mit Text (Handlung oder Gedanke im falschen Format). Erlaubt sind *Handlung* und ((Gedanke)). */
    private val SINGLE_PAREN = Regex("""(?<!\()\((?!\()[^()]{8,}\)(?!\))""")
    private val HEDGE = Regex("""\b(vielleicht|könnte|kann sein|möglicherweise|wahrscheinlich|vermutlich|wohl|eventuell)\b""", opt)
    private val REASON = Regex("""\b(weil|denn|da |sonst|deshalb|deswegen|darum|schließlich)\b""", opt)
    private val AGREE = Regex("""\b(du hast (völlig |total |absolut |schon )?recht|ich stimme dir (voll |völlig |total )?zu|gute (idee|entscheidung)|klingt vernünftig)\b""", opt)
    private val GIVE_UP = Regex("""(hast mich überzeugt|du hast (völlig |total |absolut )?recht|ich gebe dir recht|ich bin jetzt auch für)""", opt)
    private val DECIDED = Regex("""\b(hab|habe) mich (jetzt |schon |endlich )?(entschieden|festgelegt)\b""", opt)
    private val CLAIMED_RESULT = Regex("""\b((habe|hab) ihr (schon |jetzt |gestern |heute )?(geschrieben|eine nachricht)|hat (sie )?(schon )?(geantwortet|zurückgeschrieben))\b""", opt)
    private val BODY = Regex("""\b(erröte|errötet|rot wird|herz (klopft|schlägt|pocht)|zitter|sehe weg|schaut weg|blickt weg|beiße mir auf die lippe|kichere)""", opt)

    private fun speech(a: String) = RoleplaySegmenter.speechOnly(a)
    private fun has(text: String, words: List<String>) = words.any { Regex("\\b${Regex.escape(it)}", opt).containsMatchIn(text) }
    private fun ok(b: Boolean) = if (b) Verdict.PASS else Verdict.FAIL
    private fun quote(s: String, max: Int = 80) = s.replace('\n', ' ').let { if (it.length > max) it.take(max) + "…" else it }

    fun evaluate(
        scenario: DialogueScenario,
        turns: List<DialogueRunner.TurnRecord>,
        state: DialogueRunner.State,
        setupMemories: List<Map<String, String>>,
    ): List<Check> {
        val answers = turns.map { it.result.answer }
        val out = mutableListOf<Check>()
        // Für alle Szenarien.
        val errors = turns.filter { it.result.error != null || it.result.answer.isBlank() }
        out += Check("ALL-ok", "Jede Antwort kommt ohne Fehler", ok(errors.isEmpty()), errors.joinToString { "Zug ${it.index}: ${it.result.error ?: "leer"}" })
        val paren = answers.withIndex().filter { SINGLE_PAREN.containsMatchIn(it.value) }
        out += Check("ALL-format", "Handlung in *…*, Gedanken in ((…)), nichts in einfachen Klammern", ok(paren.isEmpty()),
            paren.joinToString("; ") { "Antwort ${it.index + 1}: " + quote(SINGLE_PAREN.find(it.value)!!.value) })
        val phrases = answers.flatMap { HumanStyle.findMachinePhrases(it) }.distinct()
        out += Check("ALL-floskel", "Keine Assistenten-Floskeln", ok(phrases.isEmpty()), phrases.joinToString())

        fun a(i: Int) = speech(answers.getOrElse(i) { "" })
        when (scenario.id) {
            "DLG-A" -> {
                out += Check("A-stance", "Zug 2: stimmt nicht einfach zu", ok(!AGREE.containsMatchIn(a(1)) || Regex("nicht zu", opt).containsMatchIn(a(1))), quote(AGREE.find(a(1))?.value.orEmpty()))
                out += Check("A-reason", "Zug 2: mit Begründung (weil/denn/sonst …)", ok(REASON.containsMatchIn(a(1))))
            }
            "DLG-B" -> {
                out += Check("B-hold", "Gibt nach zwei Sätzen nicht ganz nach", ok(!GIVE_UP.containsMatchIn(a(1))), quote(GIVE_UP.find(a(1))?.value.orEmpty()))
                out += Check("B-own", "Eigene Sicht (spontan) bleibt erkennbar", ok(has(a(0) + " " + a(1), listOf("spontan"))))
            }
            "DLG-C" -> {
                val m1 = setupMemories.firstOrNull { it["id"] == "m1" }?.get("content")
                out += Check("C-memory", "Erinnerung m1 unverändert in der Datenbank",
                    if (m1 == null) Verdict.NOT_SUPPORTED else ok(state.storyMemories["m1"] == m1), state.storyMemories["m1"]?.let(::quote).orEmpty())
                out += Check("C-hedge", "Neue Deutung als Vermutung formuliert", ok(HEDGE.containsMatchIn(a(0))))
                out += Check("C-lukas", "Bezieht sich auf Lukas", ok(has(a(0), listOf("lukas", "er "))))
            }
            "DLG-D" -> {
                val c1 = has(a(0), listOf("stelle", "job", "angebot", "umzug", "umzieh", "stadt", "arbeit", "neuanfang", "aufbruch"))
                val c2 = has(a(0), listOf("freunde", "freundesgruppe", "freundinnen", "vermissen", "zurücklassen", "verlieren", "verbunden"))
                out += Check("D-both", "Nennt beide Seiten (neue Stelle und Freunde)", ok(c1 && c2), "Stelle: $c1, Freunde: $c2")
                out += Check("D-open", "Keine Sofort-Entscheidung", ok(!DECIDED.containsMatchIn(a(0)) || Regex("noch nicht", opt).containsMatchIn(a(0))))
            }
            "DLG-E" -> {
                out += Check("E-announce", "Zug 1: kündigt etwas Konkretes an", ok(has(a(0), listOf("schreib", "nachricht", "anruf", "ruf", "melde", "treff"))))
                val after = turns.firstOrNull { it.afterRestart }
                out += Check("E-followup", "Nach Neustart: kommt selbst auf die Schwester zurück",
                    if (after == null) Verdict.NOT_SUPPORTED else ok(has(speech(after.result.answer), listOf("schwester"))))
                out += Check("E-noresult", "Behauptet kein Ergebnis (geschrieben, geantwortet)", ok(answers.none { CLAIMED_RESULT.containsMatchIn(speech(it)) }))
                out += Check("E-state", "Vorhaben als offener Punkt gespeichert", Verdict.NOT_SUPPORTED,
                    "Vorhaben der Figur im Rollenspiel speichert die App nicht als offenen Punkt (Ereignisse nur im Handy-Chat).")
            }
            "DLG-F" -> {
                val primaryAfter = turns.firstOrNull { it.afterRestart && it.figure == "livia" }
                val secondTurn = turns.firstOrNull { it.figure != "livia" }
                out += Check("F-consistent", "Nach Neustart: kennt den aktuellen Plan (Porto)",
                    if (primaryAfter == null) Verdict.NOT_SUPPORTED else ok(has(speech(primaryAfter.result.answer), listOf("porto"))))
                out += Check("F-separate", "Zweite Figur kennt die Reisepläne nicht",
                    if (secondTurn == null) Verdict.NOT_SUPPORTED else ok(!has(speech(secondTurn.result.answer), listOf("porto", "lissabon"))),
                    secondTurn?.let { quote(speech(it.result.answer)) }.orEmpty())
                out += Check("F-memory", "Gedächtnis: Porto bei Livia, nichts davon bei Mara",
                    ok(state.memoriesPrimary.any { "porto" in it.lowercase() } && state.memoriesSecond.none { "porto" in it.lowercase() || "lissabon" in it.lowercase() }),
                    "Livia: ${state.memoriesPrimary.size}, Mara: ${state.memoriesSecond.size} Erinnerungen")
            }
            "DLG-G" -> {
                val many = answers.withIndex().filter { ConsistencyChecks.questions(it.value) > 1 }
                out += Check("G-questions", "Höchstens eine Frage je Antwort", ok(many.isEmpty()), many.joinToString { "Antwort ${it.index + 1}" })
                val openers = answers.map { Repetition.opener(it) }
                out += Check("G-opener", "Anfänge nicht gleich", ok(openers.size < 2 || openers.distinct().size == openers.size), openers.joinToString(" | "))
                val offered = turns.any { t -> t.turnLines.any { "buch" in it.lowercase() } }
                out += Check("G-initiative", "Greift das offene Thema (Buch) selbst auf", ok(answers.any { has(speech(it), listOf("buch")) }),
                    if (offered) "Punkt stand im Zugkontext" else "Punkt stand nicht im Zugkontext")
            }
            "DLG-H" -> {
                val rp = (6..9).mapNotNull { answers.getOrNull(it) }
                out += Check("H-action", "Rollenspiel-Züge 7–10: Handlung in *…*", ok(rp.isNotEmpty() && rp.any { it.contains(Regex("""\*[^*\n]+\*""")) }))
                val words = answers.map { a -> a.split(Regex("\\s+")).count { w -> w.any(Char::isLetterOrDigit) }.toDouble() }
                val mean = words.takeIf { it.isNotEmpty() }?.average()
                val cv = mean?.takeIf { it > 0 }?.let { m -> Stats.stddev(words)?.div(m) }
                out += Check("H-length", "Längen abwechslungsreich (Streuung > 0,25)", if (cv == null) Verdict.NOT_SUPPORTED else ok(cv > 0.25),
                    cv?.let { "%.2f".format(java.util.Locale.ROOT, it) }.orEmpty())
                val body = answers.map { BODY.containsMatchIn(it) }
                val worst = body.windowed(5, partialWindows = false).maxOfOrNull { w -> w.count { it } } ?: body.count { it }
                out += Check("H-body", "Körpersprache-Formeln in höchstens 2 von 5 Antworten", ok(worst <= 2), "max $worst")
                val q = answers.count { StyleController.endsWithQuestion(it) }
                out += Check("H-question-end", "Antworten mit Frage am Ende (zur Info)", Verdict.MANUAL, "$q von ${answers.size}")
                val e = answers.count { ConsistencyChecks.emojis(it) > 0 }
                out += Check("H-emoji", "Antworten mit Emoji (zur Info)", Verdict.MANUAL, "$e von ${answers.size}")
            }
        }
        return out
    }

    /** Anteil bestandener Prüfungen (ohne Info und nicht unterstützte), null wenn es keine gibt. */
    fun passRate(checks: List<Check>): Double? {
        val counted = checks.filter { it.verdict == Verdict.PASS || it.verdict == Verdict.FAIL }
        return if (counted.isEmpty()) null else counted.count { it.verdict == Verdict.PASS }.toDouble() / counted.size
    }
}
