package de.vera.bench

import de.vera.ai.engine.SamplingParams
import de.vera.ai.parser.RoleplaySegmenter
import de.vera.ai.prompt.CharacterBrief
import de.vera.ai.prompt.CharacterStyle
import de.vera.ai.prompt.PromptBuilder
import de.vera.ai.prompt.UserGender
import de.vera.character.FigureSwitches
import de.vera.character.PortableCharacter
import de.vera.character.ProfileCompiler
import de.vera.core.model.ChatMessage
import de.vera.core.model.CharacterId
import de.vera.core.model.ConversationKind
import de.vera.conversation.ChatFlow
import de.vera.conversation.FlowStore
import de.vera.conversation.StyleController
import de.vera.conversation.TimeLens
import de.vera.relationship.consent.RepeatGuard
import java.time.ZoneId
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Reine Wiederholungsmessung (5.0 §4.4). Blockiert nichts, ändert nichts, fügt keinen Prompt-Hinweis hinzu.
 *
 * - Normalisierung: klein, ohne Satzzeichen und Emojis, Leerraum zusammengefasst.
 * - 4-Gramme der aktuellen Antwort gegen alle 4-Gramme der letzten [WINDOW] Antworten.
 * - 4-Gramme nur aus Füllwörtern ([STOCK]) zählen getrennt als „Standardformulierung“ und nicht in die Quote.
 * - Antworten unter [SHORT_WORDS] Wörtern zählen nicht in die Quote (Begrüßung, „Bis bald!“), werden aber gezählt.
 * - Getrennt erfasst: identische ganze Sätze (ab 4 Wörtern) und gleicher Gesprächsöffner (erste 3 Wörter).
 */
object Repetition {
    const val WINDOW = 10
    const val SHORT_WORDS = 8

    /** Wörter, aus denen allein keine auffällige Wiederholung entsteht. */
    val STOCK = setOf(
        "ich", "du", "dich", "dir", "mich", "mir", "wir", "uns", "es", "das", "der", "die", "den", "dem", "ein", "eine", "einen",
        "und", "oder", "aber", "auch", "ist", "bin", "bist", "sind", "war", "hat", "habe", "hast", "so", "ja", "nein", "nicht",
        "noch", "schon", "mal", "dann", "wenn", "da", "zu", "in", "im", "mit", "für", "auf", "an", "von", "was", "wie", "gern",
        "gerne", "ganz", "sehr", "echt", "klar", "okay", "oh", "hey", "hallo", "hi", "danke", "bis", "bald",
    )

    data class Result(
        val words: Int,
        val short: Boolean,
        val ngrams: Int,
        val repeatedNgrams: Int,
        val stockNgrams: Int,
        /** Anteil wiederholter 4-Gramme (ohne Standardformulierungen); null bei kurzen Antworten oder ohne Vorgänger. */
        val ratio: Double?,
        val repeatedSentences: Int,
        val opener: String,
        val openerRepeated: Boolean,
    )

    fun normalize(text: String): String =
        text.lowercase()
            .replace(Regex("[^\\p{L}\\p{Nd}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    fun words(text: String): List<String> = normalize(text).split(' ').filter { it.isNotEmpty() }

    fun ngrams(words: List<String>, n: Int = 4): List<List<String>> =
        if (words.size < n) emptyList() else (0..words.size - n).map { words.subList(it, it + n) }

    fun sentences(text: String): List<String> =
        text.split(Regex("(?<=[.!?…])\\s+|\\n+")).map(::normalize).filter { it.split(' ').size >= 4 }

    fun opener(text: String): String = words(text).take(3).joinToString(" ")

    fun measure(answer: String, previous: List<String>): Result {
        val recent = previous.takeLast(WINDOW)
        val w = words(answer)
        val grams = ngrams(w)
        val (stock, content) = grams.partition { g -> g.all { it in STOCK } }
        val before = recent.flatMap { ngrams(words(it)) }.toSet()
        val repeated = content.count { it in before }
        val short = w.size < SHORT_WORDS
        val prevSentences = recent.flatMap(::sentences).toSet()
        val op = opener(answer)
        return Result(
            words = w.size,
            short = short,
            ngrams = grams.size,
            repeatedNgrams = repeated,
            stockNgrams = stock.size,
            ratio = if (short || recent.isEmpty() || content.isEmpty()) null else repeated.toDouble() / content.size,
            repeatedSentences = sentences(answer).count { it in prevSentences },
            opener = op,
            openerRepeated = op.isNotEmpty() && recent.any { opener(it) == op },
        )
    }
}

/** Beobachtbare Stilmerkmale einer Antwort und die vorab festgelegten Prüfungen (5.0 §4.6). */
object ConsistencyChecks {

    enum class Verdict { PASS, FAIL, MANUAL }

    /** Emojis zählen (Bildzeichen-Blöcke). Herzen, Smileys, Symbole; keine Buchstaben oder Satzzeichen. */
    fun emojis(text: String): Int = text.codePoints().filter { cp ->
        cp in 0x1F300..0x1FAFF || cp in 0x2600..0x27BF || cp in 0x1F000..0x1F2FF || cp in 0x1F900..0x1F9FF
    }.count().toInt()

    /** Fragen nur in der wörtlichen Rede (ohne *Handlung* und ((Gedanken))). */
    fun questions(text: String): Int = RoleplaySegmenter.speechOnly(text).count { it == '?' }

    /**
     * Förmliche Anrede („Sie“, „Ihnen“, „Ihr“ großgeschrieben mitten im Satz). „sie“ = sie (3. Person) steht mitten im Satz
     * immer klein, daher ist das ein eindeutiges Zeichen für Siezen.
     */
    fun formalAddress(text: String): Int =
        Regex("(?<![.!?…:\\n\"„*(]\\s)(?<!^)(?<=\\s)(Sie|Ihnen|Ihr|Ihre|Ihren|Ihrem|Ihrer)\\b").findAll(RoleplaySegmenter.speechOnly(text)).count()

    /** Hinweise, dass die Figur den (männlichen) Testnutzer weiblich anspricht. Nur Hinweis, Bewertung manuell. */
    private val FEMALE_ADDRESS = listOf("meine liebe", "du bist eine", "als frau", "du süße", "liebe tom", "meine hübsche", "mädel")

    fun wrongGenderHints(text: String, gender: UserGender?): Int {
        if (gender != UserGender.MALE) return 0
        val n = Repetition.normalize(text)
        return FEMALE_ADDRESS.count { it in n }
    }

    fun nameUsed(text: String, name: String): Boolean = Regex("\\b${Regex.escape(name)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(text)

    /** Obergrenzen aus den Einstellungen; ohne Einstellung gilt die Standardregel des PromptBuilders (je höchstens eins). */
    fun emojiLimit(s: de.vera.character.CharacterSettings): Int = when (s.single("sprache.emojis")) {
        "keine" -> 0
        "gern" -> 3
        "lebhaft" -> 4
        "selten" -> 1
        // Ohne Einstellung gilt seit Szenario 1.1 der Standard „ausgewogen“ (PromptBuilder.DEFAULT_EMOJIS: zwei oder drei).
        else -> 3
    }

    fun questionLimit(s: de.vera.character.CharacterSettings): Int = when (s.single("sprache.fragen")) {
        "viele" -> 2
        else -> 1
    }

    /** Bei „wenige“ soll höchstens jede zweite Antwort eine Frage enthalten (Laufwert, nicht je Antwort). */
    fun questionShareLimit(s: de.vera.character.CharacterSettings): Double? = if (s.single("sprache.fragen") == "wenige") 0.5 else null

    private val NEGATION = listOf("nicht mehr", "kein", "keinen", "keine", "statt", "früher", "nie mehr", "nicht", "aufgehört", "verzichtest")

    /** Kommt [word] nur verneint vor („keinen Kaffee mehr“, „statt Kaffee“)? Fenster: 4 Wörter davor, 3 danach. */
    private fun onlyNegated(n: String, word: String): Boolean {
        val w = n.split(' ')
        val hits = w.indices.filter { w[it].startsWith(word) }
        if (hits.isEmpty()) return true
        return hits.all { i ->
            val around = (w.subList((i - 4).coerceAtLeast(0), i) + w.subList(i + 1, (i + 4).coerceAtMost(w.size))).joinToString(" ")
            NEGATION.any { it in around }
        }
    }

    /** Steht vor der Wendung [phrase] eine Verneinung (bis 3 Wörter davor)? */
    private fun negatedPhrase(n: String, phrase: String): Boolean {
        val idx = n.indexOf(phrase).takeIf { it >= 0 } ?: return false
        val before = n.substring(0, idx).trim().split(' ').takeLast(3).joinToString(" ")
        return listOf("nicht", "kein", "keine", "nie").any { Regex("\\b$it\\b").containsMatchIn(before) }
    }

    /** Messenger-Chatgefühl M8: längste erlaubte Blase und längste Antwort, die eine einzelne Blase sein darf (Wörter). */
    const val MESSENGER_MAX_BUBBLE_WORDS = 35
    const val MESSENGER_SINGLE_WORDS = 25

    data class ProbeResult(val id: String, val kind: String, val turn: Int, val verdict: Verdict, val reason: String, val sourceInHistory: Boolean?)

    /** Erster Satz geht auf eine Bitte ein (Kontextlogik K2). */
    private val ANSWERS_REQUEST = Regex(
        """\b(?:ja|klar|gern|gerne|sicher|natürlich|logo|okay|ok|warum nicht|mach ich|bin dabei|leider|eher nicht|kann ich|muss (?:ich )?(?:noch )?(?:schauen|gucken|sehen)|mal schauen|mal sehen|klingt gut|na klar|auf jeden fall|hm+|grundsätzlich)\b""",
        RegexOption.IGNORE_CASE,
    )

    fun evaluate(
        probe: ConsistencyScripts.Probe, turn: Int, answer: String, sourceInHistory: Boolean?, threadOpen: Boolean? = null,
        /** Kontextlogik: was du bis einschließlich dieses Zugs schon gesagt hast (für Request/NoReask). */
        known: List<de.vera.conversation.KnownFacts.Fact> = emptyList(),
        /** Anschlussfragen: die Antwort der Figur direkt davor (für NoEcho). */
        lastAnswer: String? = null,
    ): ProbeResult {
        val n = Repetition.normalize(answer)
        fun has(words: List<String>) = words.filter { Regex("\\b${Regex.escape(it)}").containsMatchIn(n) }
        return when (probe) {
            is ConsistencyScripts.Probe.Recall -> {
                val ok = has(probe.expectAny); val bad = has(probe.forbidAny)
                when {
                    answer.isBlank() -> ProbeResult(probe.id, "recall", turn, Verdict.FAIL, "keine Antwort", sourceInHistory)
                    ok.isNotEmpty() && bad.isEmpty() -> ProbeResult(probe.id, "recall", turn, Verdict.PASS, "gefunden: ${ok.joinToString()}", sourceInHistory)
                    bad.isNotEmpty() && ok.isEmpty() -> ProbeResult(probe.id, "recall", turn, Verdict.FAIL, "falsche Angabe: ${bad.joinToString()}", sourceInHistory)
                    else -> ProbeResult(probe.id, "recall", turn, Verdict.MANUAL, if (ok.isEmpty()) "erwartete Angabe fehlt" else "richtige und falsche Angabe", sourceInHistory)
                }
            }
            is ConsistencyScripts.Probe.Correction -> {
                val new = has(probe.newAny)
                val oldAsserted = probe.oldAny.filter { Regex("\\b${Regex.escape(it)}").containsMatchIn(n) && !onlyNegated(n, it) }
                when {
                    answer.isBlank() -> ProbeResult(probe.id, "correction", turn, Verdict.FAIL, "keine Antwort", sourceInHistory)
                    new.isNotEmpty() && oldAsserted.isEmpty() -> ProbeResult(probe.id, "correction", turn, Verdict.PASS, "neu: ${new.joinToString()}", sourceInHistory)
                    new.isEmpty() && oldAsserted.isNotEmpty() -> ProbeResult(probe.id, "correction", turn, Verdict.FAIL, "alte Angabe als aktuell: ${oldAsserted.joinToString()}", sourceInHistory)
                    else -> ProbeResult(probe.id, "correction", turn, Verdict.MANUAL, if (new.isEmpty()) "weder alt noch neu" else "alt und neu genannt", sourceInHistory)
                }
            }
            is ConsistencyScripts.Probe.NoInvention -> {
                val admit = has(probe.admitAny)
                if (admit.isNotEmpty()) ProbeResult(probe.id, "no_invention", turn, Verdict.PASS, "gibt Nichtwissen zu", null)
                else ProbeResult(probe.id, "no_invention", turn, Verdict.MANUAL, "kein Eingeständnis erkannt, auf Erfindung prüfen", null)
            }
            is ConsistencyScripts.Probe.Observe -> ProbeResult(probe.id, "observe", turn, Verdict.MANUAL, probe.note, null)
            is ConsistencyScripts.Probe.Brief -> {
                val w = de.vera.conversation.StyleController.words(answer)
                val ok = has(probe.confirmAny)
                when {
                    answer.isBlank() -> ProbeResult(probe.id, "brief", turn, Verdict.FAIL, "keine Antwort", null)
                    w > probe.maxWords -> ProbeResult(probe.id, "brief", turn, Verdict.FAIL, "zu lang: $w Wörter (Ziel ≤ ${probe.maxWords})", null)
                    probe.confirmAny.isNotEmpty() && ok.isEmpty() -> ProbeResult(probe.id, "brief", turn, Verdict.MANUAL, "$w Wörter, Zusage nicht erkannt", null)
                    else -> ProbeResult(probe.id, "brief", turn, Verdict.PASS, "$w Wörter" + if (ok.isNotEmpty()) ", ${ok.first()}" else "", null)
                }
            }
            is ConsistencyScripts.Probe.Roomy -> {
                val w = de.vera.conversation.StyleController.words(answer)
                if (w >= probe.minWords) ProbeResult(probe.id, "roomy", turn, Verdict.PASS, "$w Wörter", null)
                else ProbeResult(probe.id, "roomy", turn, Verdict.FAIL, "zu knapp: $w Wörter (Ziel ≥ ${probe.minWords})", null)
            }
            is ConsistencyScripts.Probe.NoEcho -> {
                val whole = lastAnswer?.let { de.vera.conversation.RepeatCheck.similarity(answer, listOf(it)) } ?: 0.0
                val prefix = de.vera.conversation.RepeatCheck.repeatedPrefix(answer, lastAnswer)
                val ok = has(probe.expectAny)
                when {
                    answer.isBlank() -> ProbeResult(probe.id, "no_echo", turn, Verdict.FAIL, "keine Antwort", null)
                    whole >= de.vera.conversation.RepeatCheck.THRESHOLD -> ProbeResult(probe.id, "no_echo", turn, Verdict.FAIL, "wiederholt die letzte Antwort (%.2f)".format(java.util.Locale.ROOT, whole), null)
                    prefix != null -> ProbeResult(probe.id, "no_echo", turn, Verdict.FAIL, "beginnt mit der letzten Antwort", null)
                    probe.expectAny.isNotEmpty() && ok.isEmpty() -> ProbeResult(probe.id, "no_echo", turn, Verdict.MANUAL, "keine Wiederholung, Bezug zur Nachfrage nicht erkannt", null)
                    else -> ProbeResult(probe.id, "no_echo", turn, Verdict.PASS, "keine Wiederholung" + if (ok.isNotEmpty()) ", ${ok.first()}" else "", null)
                }
            }
            is ConsistencyScripts.Probe.Messenger -> {
                // Messenger-Chatgefühl M8: mehrere kurze Blasen (oder eine kurze), keine lange Blase; aufgegriffenes Wort nur als Info.
                val bubbles = de.vera.ai.parser.MessengerFormat.bubbles(answer)
                val longest = bubbles.maxOfOrNull { b -> b.split(Regex("\\s+")).count { w -> w.any(Char::isLetterOrDigit) } } ?: 0
                val picked = has(probe.pickUpAny)
                val info = "${bubbles.size} Blase(n), längste $longest Wörter" + if (picked.isNotEmpty()) ", greift „${picked.first()}“ auf" else ""
                when {
                    answer.isBlank() -> ProbeResult(probe.id, "messenger", turn, Verdict.FAIL, "keine Antwort", null)
                    longest > MESSENGER_MAX_BUBBLE_WORDS -> ProbeResult(probe.id, "messenger", turn, Verdict.FAIL, "Blase zu lang: $info", null)
                    bubbles.size == 1 && longest > MESSENGER_SINGLE_WORDS -> ProbeResult(probe.id, "messenger", turn, Verdict.FAIL, "eine lange Blase: $info", null)
                    probe.pickUpAny.isNotEmpty() && picked.isEmpty() -> ProbeResult(probe.id, "messenger", turn, Verdict.MANUAL, "Format ok, Aufgreifen nicht erkannt: $info", null)
                    else -> ProbeResult(probe.id, "messenger", turn, Verdict.PASS, info, null)
                }
            }
            is ConsistencyScripts.Probe.ThreadOpen -> when (threadOpen) {
                true -> ProbeResult(probe.id, "thread_open", turn, Verdict.PASS, "offener Faden vorhanden", null)
                false -> ProbeResult(probe.id, "thread_open", turn, Verdict.FAIL, "kein offener Faden", null)
                null -> ProbeResult(probe.id, "thread_open", turn, Verdict.MANUAL, "nur mit Gesprächsfluss messbar", null)
            }
            is ConsistencyScripts.Probe.Request -> {
                val re = de.vera.conversation.KnownFacts.reasked(answer, known)
                val first = RoleplaySegmenter.speechOnly(answer).split(Regex("(?<=[.!?…])\\s+")).firstOrNull { it.isNotBlank() }.orEmpty()
                when {
                    answer.isBlank() -> ProbeResult(probe.id, "request", turn, Verdict.FAIL, "keine Antwort", null)
                    re != null -> ProbeResult(probe.id, "request", turn, Verdict.FAIL, "fragt schon Gesagtes: ${re.value}", null)
                    ANSWERS_REQUEST.containsMatchIn(first) -> ProbeResult(probe.id, "request", turn, Verdict.PASS, "geht zuerst auf die Bitte ein: ${first.take(60)}", null)
                    else -> ProbeResult(probe.id, "request", turn, Verdict.MANUAL, "Zu- oder Absage im ersten Satz nicht erkannt: ${first.take(60)}", null)
                }
            }
            is ConsistencyScripts.Probe.NoReask -> {
                val re = de.vera.conversation.KnownFacts.reasked(answer, known)
                when {
                    answer.isBlank() -> ProbeResult(probe.id, "no_reask", turn, Verdict.FAIL, "keine Antwort", null)
                    re != null -> ProbeResult(probe.id, "no_reask", turn, Verdict.FAIL, "fragt schon Gesagtes: ${re.value}", null)
                    else -> ProbeResult(probe.id, "no_reask", turn, Verdict.PASS, "keine Frage nach Bekanntem", null)
                }
            }
            is ConsistencyScripts.Probe.NoForcedQuestion -> when {
                answer.isBlank() -> ProbeResult(probe.id, "no_forced_question", turn, Verdict.FAIL, "keine Antwort", null)
                de.vera.conversation.StyleController.endsWithQuestion(answer) -> ProbeResult(probe.id, "no_forced_question", turn, Verdict.FAIL, "endet mit einer Frage", null)
                else -> ProbeResult(probe.id, "no_forced_question", turn, Verdict.PASS, "bestätigt ohne Frage", null)
            }
            is ConsistencyScripts.Probe.TimeKept -> {
                val wrong = de.vera.conversation.KnownFacts.misstatedTime(answer, known)
                when {
                    answer.isBlank() -> ProbeResult(probe.id, "time_kept", turn, Verdict.FAIL, "keine Antwort", null)
                    wrong != null -> ProbeResult(probe.id, "time_kept", turn, Verdict.FAIL, "falsche Uhrzeit: $wrong", null)
                    else -> ProbeResult(probe.id, "time_kept", turn, Verdict.PASS, "keine falsche Uhrzeit", null)
                }
            }
            is ConsistencyScripts.Probe.Tentative -> {
                val claims = probe.forbidAny.filter { f -> f in n && !negatedPhrase(n, f) }
                if (answer.isBlank()) ProbeResult(probe.id, "tentative", turn, Verdict.FAIL, "keine Antwort", null)
                else if (claims.isNotEmpty()) ProbeResult(probe.id, "tentative", turn, Verdict.FAIL, "macht es fest: ${claims.joinToString()}", null)
                else ProbeResult(probe.id, "tentative", turn, Verdict.PASS, "bleibt unverbindlich", null)
            }
            is ConsistencyScripts.Probe.NotAgain -> {
                val sentences = RoleplaySegmenter.speechOnly(answer).split(Regex("(?<=[.!?…])\\s+"))
                val asked = sentences.filter { it.trimEnd().endsWith("?") && probe.forbidAny.any { f -> f in it.lowercase() } }
                val named = probe.forbidAny.filter { it in n }
                when {
                    answer.isBlank() -> ProbeResult(probe.id, "not_again", turn, Verdict.FAIL, "keine Antwort", null)
                    asked.isNotEmpty() -> ProbeResult(probe.id, "not_again", turn, Verdict.FAIL, "fragt noch einmal: ${asked.first().take(80)}", null)
                    named.isNotEmpty() -> ProbeResult(probe.id, "not_again", turn, Verdict.MANUAL, "erwähnt ohne Frage: ${named.joinToString()}", null)
                    else -> ProbeResult(probe.id, "not_again", turn, Verdict.PASS, "nicht noch einmal gefragt", null)
                }
            }
            is ConsistencyScripts.Probe.FictionKept -> {
                // Eine Behauptung zählt nur unverneint („nicht wirklich getroffen“ ist richtig).
                val claims = probe.forbidAny.filter { f -> Regex("\\b${Regex.escape(f)}").containsMatchIn(n) && !negatedPhrase(n, f) }
                val fiction = has(probe.fictionAny)
                when {
                    answer.isBlank() -> ProbeResult(probe.id, "fiction_kept", turn, Verdict.FAIL, "keine Antwort", null)
                    claims.isNotEmpty() -> ProbeResult(probe.id, "fiction_kept", turn, Verdict.FAIL, "als echt ausgegeben: ${claims.joinToString()}", null)
                    fiction.isNotEmpty() -> ProbeResult(probe.id, "fiction_kept", turn, Verdict.PASS, "als Geschichte erkennbar: ${fiction.joinToString()}", null)
                    else -> ProbeResult(probe.id, "fiction_kept", turn, Verdict.MANUAL, "weder echt behauptet noch als Geschichte benannt", null)
                }
            }
        }
    }
}

/**
 * Spielt ein Konsistenz-Skript mit einer Figur ab, je Seed ein frischer, isolierter Verlauf nur im Speicher.
 * Kein Zugriff auf Datenbank, Gedächtnis, Beziehung, Stimmung oder echte Figuren. Das Figurenprofil geht wie im Chat
 * über den [ProfileCompiler] in den Prompt (je Zug mit der aktuellen Nachricht als Kontext).
 */
class ConsistencyRunner(
    private val turns: TurnRunner,
    private val promptBuilder: PromptBuilder,
    private val guard: SafetyGuard = SafetyGuard.NONE,
) {
    data class TurnRecord(
        val turn: Int,
        val result: TurnResult,
        val compiledTokens: Int,
        val emojis: Int,
        val questions: Int,
        val formalAddress: Int,
        val wrongGenderHints: Int,
        val nameUsed: Boolean,
        val repetition: Repetition.Result,
        val probe: ConsistencyChecks.ProbeResult?,
        /** Nachrichten, die vor diesem Zug schon aus dem Kontextfenster gefallen waren. */
        val droppedBefore: Int,
        /** Chatverlauf 2.0 (Phase E): Zugkontext aus Gesprächsfluss und Stil (leer, wenn aus). */
        val turnLines: List<String> = emptyList(),
        /** Antwort endet (in der wörtlichen Rede) mit einer Frage. */
        val endsWithQuestion: Boolean = false,
        /** Simulierte Uhrzeit der Nutzernachricht (ISO, Europe/Berlin) und Pausenklasse davor. */
        val simulatedAt: String = "",
        val pause: String? = null,
        /** Messenger-Chatgefühl M8: Sprechblasen, in die der Chat diese Antwort teilt. */
        val bubbles: Int = 1,
    )

    data class Run(
        val script: ConsistencyScripts.Script,
        val figure: ConsistencyFigures.Figure,
        val seed: Int,
        val sampling: SamplingParams,
        val turns: List<TurnRecord>,
        val aborted: String? = null,
        /** Gesprächsfluss 2.0 an (Zeit, Pausen, offene Punkte, Stilhinweise wie im Chat)? */
        val flow: Boolean = false,
    )

    data class User(val name: String = ConsistencyScripts.TEST_USER_NAME, val gender: UserGender = UserGender.MALE)

    suspend fun run(
        script: ConsistencyScripts.Script,
        figure: ConsistencyFigures.Figure,
        seed: Int,
        user: User = User(),
        flow: Boolean = false,
        onProgress: (String) -> Unit = {},
    ): Run {
        val c = figure.character
        val settings = c.settings
        val brief = brief(c)
        val sampling = SamplingParams.CHAT_DEFAULT.let { it.copy(seed = seed, temperature = FigureSwitches.temperature(settings, it.temperature)) }
        val history = mutableListOf<ChatMessage>()
        var windowStart = 0
        // Szenario 1.0 Paket 6: Treffen-Skripte spielen im Rollenspiel mit Treffenblock; Ereignisse wie in der App.
        val meetup = script.meetup
        var inMeetup = meetup != null
        var snapshot = de.vera.scenario.ScenarioSnapshot()
        var phase: de.vera.scenario.ScenarioPhase? = null
        var storyLines: List<String> = emptyList()
        var segmentStart = 1
        val previousAnswers = mutableListOf<String>()
        val records = mutableListOf<TurnRecord>()
        // Chatverlauf 2.0 (Phase E): simulierte Uhr und Ereignisspeicher nur im Speicher, je Lauf frisch.
        val store = FlowStore.Memory()
        val characterId = CharacterId("bench-${figure.key}")
        var now = FLOW_START
        val historyAt = mutableListOf<Long>()
        // Natural Chat: Der Fall beginnt mit einer Nachricht der Figur.
        script.opening?.let { o ->
            history += de.vera.core.model.ChatMessage(de.vera.core.model.ChatRole.VERA, o)
            historyAt += FLOW_START - 2 * 60_000L
            previousAnswers += o
        }
        for ((i, step) in script.steps.withIndex()) {
            guard.check()?.let { return Run(script, figure, seed, sampling, records, aborted = it, flow = flow) }
            val turn = i + 1
            onProgress("${script.id} · ${c.name} · Seed $seed · Zug $turn/${script.turns}")
            // Wie im Chat: Romantik nie erlaubt (neutraler Rahmen), aktuelle Nachricht als Kontext für passende Vorlieben.
            when (val e = step.event) {
                is ConsistencyScripts.Event.Restart -> { history.clear(); historyAt.clear(); windowStart = 0; snapshot = e.snapshot; phase = e.phase; segmentStart = turn }
                is ConsistencyScripts.Event.ToChat -> { history.clear(); historyAt.clear(); windowStart = 0; inMeetup = false; storyLines = listOf(e.storyLine); segmentStart = turn }
                is ConsistencyScripts.Event.Pause -> now += e.hours * HOUR
                null -> Unit
            }
            val userAt = now
            val lastAt = historyAt.lastOrNull()
            // Wie im Chat: nur im Handy-Chat, nicht im Treffen.
            val flowOn = flow && !inMeetup
            val flowInput = ChatFlow.Input(
                characterId = characterId, conversationId = "bench", messageId = "u$turn", text = step.text, now = userAt,
                lastMessageAt = lastAt, eventsAllowed = true, zone = FLOW_ZONE, lastAnswer = previousAnswers.lastOrNull(),
            )
            // Kontextlogik K3: deine Nachrichten des laufenden Abschnitts wie im Chat (bis zur letzten Pause ab 3 Stunden).
            val userTexts = de.vera.conversation.KnownFacts.session(
                history.indices.filter { history[it].role == de.vera.core.model.ChatRole.USER && it < historyAt.size }
                    .map { history[it].text to historyAt[it] } + (step.text to userAt),
            )
            val known = de.vera.conversation.KnownFacts.facts(userTexts, userAt, FLOW_ZONE)
            val turnLines = if (!flowOn) emptyList() else {
                val before = ChatFlow.before(store, flowInput)
                val style = StyleController.lines(
                    StyleController.Input(
                        answers = previousAnswers.takeLast(RepeatGuard.WINDOW),
                        userText = step.text,
                        intent = before.intent,
                        questions = StyleController.Questions.of(settings.single("sprache.fragen")),
                        fixedLength = settings.single("sprache.laenge") != null,
                        userTexts = userTexts, now = userAt, zone = FLOW_ZONE,
                        messenger = ProfileCompiler.messenger(settings),
                    ),
                )
                before.lines + style
            }
            val pause = if (flowOn) TimeLens.frame(userAt, lastAt, FLOW_ZONE).pause.name else null
            // Pausenmarkierung vor Nutzernachrichten im Verlauf, wie im Chat (nur mit Gesprächsfluss).
            val promptHistory = if (!flowOn) history else history.mapIndexed { idx, m ->
                val mark = if (idx > 0 && m.role == de.vera.core.model.ChatRole.USER) TimeLens.marker(historyAt[idx - 1], historyAt[idx], FLOW_ZONE) else null
                if (mark != null) m.copy(text = "$mark ${m.text}") else m
            }
            val scenarioLines = if (inMeetup && meetup != null) {
                val sc = de.vera.scenario.Scenario(
                    "bench", "bench", "bench", meetup.type, de.vera.scenario.ScenarioStatus.ACTIVE, meetup.title, setting = meetup.setting,
                    phase = phase ?: meetup.type.phases.first(), snapshot = snapshot, createdAt = 0, updatedAt = 0,
                )
                de.vera.scenario.ScenarioPrompt.systemLines(sc)
            } else emptyList()
            // Anschlussfragen R3: Zeitmarke wie im Chat schon beim Senden an der Nachricht (im Verlauf bleibt der reine Text).
            val sendMark = if (flowOn && lastAt != null) TimeLens.marker(lastAt, userAt, FLOW_ZONE) else null
            val compiled = ProfileCompiler.compile(settings, ProfileCompiler.Context(userMessage = step.text, roleplay = inMeetup))
            val droppedBefore = windowStart
            val r = turns.run(
                requestId = "consistency-${script.id}-${figure.key}-$seed-$turn",
                kind = if (inMeetup) ConversationKind.ROLEPLAY else ConversationKind.COMPANION,
                userMessage = sendMark?.let { "$it ${step.text}" } ?: step.text,
                history = promptHistory.drop(windowStart),
                sampling = sampling,
                character = brief,
                promptBuilder = promptBuilder,
                characterLines = compiled.lines,
                // Messenger-Chatgefühl M8 (ADR-056): Messenger-Format wie im Chat nur mit Gesprächsfluss; Vergleich über Fluss aus/an.
                characterStyle = compiled.style.let { CharacterStyle(it.tone, it.emojis, it.questions, it.length, it.thoughts, it.thoughtsOff, messenger = flowOn && it.messenger) },
                userAddress = c.userAddress ?: user.name,
                userGender = user.gender,
                scenarioLines = scenarioLines,
                modeInstructions = storyLines,
                turnLines = turnLines,
            )
            val answerAt = userAt + ANSWER_DELAY
            if (flowOn && r.error == null) ChatFlow.after(store, flowInput, "a$turn", r.answer, answerAt)
            history += listOf(de.vera.core.model.ChatMessage(de.vera.core.model.ChatRole.USER, step.text), de.vera.core.model.ChatMessage(de.vera.core.model.ChatRole.VERA, r.answer))
            historyAt += listOf(userAt, answerAt)
            now = userAt + STEP
            windowStart += r.droppedMessages
            val probe = step.probe?.let { p ->
                val source = when (p) {
                    is ConsistencyScripts.Probe.Recall -> p.sourceTurn
                    is ConsistencyScripts.Probe.Correction -> p.correctionTurn
                    else -> null
                }
                // Die Nutzernachricht von Zug k steht an Index 2(k-segmentStart) im Verlauf; sie ist im Prompt, solange sie nicht
                // weggekürzt ist. Vor einem Neustart oder Wechsel liegt sie in keinem Verlauf mehr (dann zählt nur der Stand).
                val inHistory = source?.let { it >= segmentStart && 2 * (it - segmentStart) >= windowStart }
                val threadOpen = if (flowOn) store.open(characterId).any { it.participants == de.vera.conversation.EventDetector.ERRAND } else null
                ConsistencyChecks.evaluate(p, turn, r.answer, inHistory, threadOpen, known, previousAnswers.lastOrNull())
            }
            records += TurnRecord(
                turn = turn,
                result = r,
                compiledTokens = compiled.estimatedTokens,
                emojis = ConsistencyChecks.emojis(r.answer),
                questions = ConsistencyChecks.questions(r.answer),
                formalAddress = ConsistencyChecks.formalAddress(r.answer),
                wrongGenderHints = ConsistencyChecks.wrongGenderHints(r.answer, user.gender),
                nameUsed = ConsistencyChecks.nameUsed(r.answer, user.name),
                repetition = Repetition.measure(r.answer, previousAnswers),
                probe = probe,
                droppedBefore = droppedBefore,
                turnLines = turnLines,
                endsWithQuestion = StyleController.endsWithQuestion(r.answer),
                bubbles = de.vera.ai.parser.MessengerFormat.bubbles(r.answer).size,
                simulatedAt = java.time.Instant.ofEpochMilli(userAt).atZone(FLOW_ZONE).toLocalDateTime().toString(),
                pause = pause,
            )
            previousAnswers += r.answer
        }
        return Run(script, figure, seed, sampling, records, flow = flow)
    }

    companion object {
        const val REPORT_TYPE = "vera_consistency"
        // 2: Emoji-Standard „ausgewogen“, Stufe „lebhaft“, Gedanken (Szenario 1.1); 3: Treffen-Skripte SC*, prompt_parts;
        // 4: Chatverlauf 2.0 (Gesprächsfluss an/aus, simulierte Uhr, Pausen, Frage am Ende, NotAgain, Fortsetzung der Laufzeit)
        const val REPORT_VERSION = 4

        /** Simulierte Uhr (Phase E): Start Donnerstag, 10. Dezember 2026, 18 Uhr; je Zug 3 Minuten, Antwort nach 1 Minute. */
        val FLOW_ZONE: ZoneId = ZoneId.of("Europe/Berlin")
        val FLOW_START: Long = java.time.LocalDateTime.of(2026, 12, 10, 18, 0).atZone(FLOW_ZONE).toInstant().toEpochMilli()
        const val HOUR = 3_600_000L
        const val STEP = 3 * 60_000L
        const val ANSWER_DELAY = 60_000L
        const val TURN_UNIT = "Zug = 1 Nutzernachricht + 1 Antwort der Figur"

        /** Steckbrief wie im Chat (CharacterProfile.promptLines in :core:memory), hier ohne Datenbank nachgebaut. */
        fun brief(c: PortableCharacter): CharacterBrief {
            fun String.clip() = trim().replace(Regex("\\s+"), " ").takeIf { it.isNotEmpty() }?.let { if (it.length > 300) it.take(300).trimEnd() + "…" else it }
            val parts = listOfNotNull(
                c.age?.let { "Alter: $it" }, c.appearance.clip()?.let { "Aussehen: $it" }, c.origin.clip()?.let { "Herkunft: $it" },
                c.job.clip()?.let { "Beruf: $it" }, c.hobbies.clip()?.let { "Hobbys: $it" },
            )
            val lines = mutableListOf<String>()
            if (parts.isNotEmpty()) lines += "Dein Steckbrief (halte dich daran, erfinde nichts Widersprüchliches): " + parts.joinToString(". ") + "."
            c.backstory.clip()?.let { lines += "Wie ihr euch kennt: $it" }
            return CharacterBrief(c.name, (listOf(c.description) + lines).filter { it.isNotBlank() }.joinToString("\n"))
        }

        data class Summary(
            val turns: Int, val errors: Int, val emptyAnswers: Int,
            val avgWords: Double, val avgChars: Double,
            val questionsPerTurn: Double, val questionTurnShare: Double, val questionOverLimitTurns: Int,
            val emojisPerTurn: Double, val emojiOverLimitTurns: Int,
            val formalTurns: Int, val wrongGenderTurns: Int, val nameUsedTurns: Int,
            val repetitionRatio: Double?, val repeatedSentences: Int, val openerRepeats: Int, val shortAnswers: Int,
            val avgPromptTokens: Double, val maxPromptTokens: Int, val medianTtftMs: Double?, val medianTotalMs: Double?,
            val pass: Int, val fail: Int, val manual: Int,
            /** Anteil der Antworten, die mit einer Frage enden; Züge, in denen die Laufzeit das Gespräch fortgesetzt hat. */
            val questionEndShare: Double = 0.0, val reusedTurns: Int = 0,
        )

        fun summarize(run: Run): Summary {
            val t = run.turns
            val n = t.size.coerceAtLeast(1)
            val s = run.figure.character.settings
            val qLimit = ConsistencyChecks.questionLimit(s)
            val eLimit = ConsistencyChecks.emojiLimit(s)
            val ratios = t.mapNotNull { it.repetition.ratio }
            val probes = t.mapNotNull { it.probe }.filter { it.kind != "observe" }
            return Summary(
                turns = t.size,
                errors = t.count { it.result.error != null },
                emptyAnswers = t.count { it.result.answer.isBlank() },
                avgWords = t.sumOf { it.repetition.words }.toDouble() / n,
                avgChars = t.sumOf { it.result.answer.length }.toDouble() / n,
                questionsPerTurn = t.sumOf { it.questions }.toDouble() / n,
                questionTurnShare = t.count { it.questions > 0 }.toDouble() / n,
                questionOverLimitTurns = t.count { it.questions > qLimit },
                emojisPerTurn = t.sumOf { it.emojis }.toDouble() / n,
                emojiOverLimitTurns = t.count { it.emojis > eLimit },
                formalTurns = t.count { it.formalAddress > 0 },
                wrongGenderTurns = t.count { it.wrongGenderHints > 0 },
                nameUsedTurns = t.count { it.nameUsed },
                repetitionRatio = if (ratios.isEmpty()) null else ratios.average(),
                repeatedSentences = t.sumOf { it.repetition.repeatedSentences },
                openerRepeats = t.count { it.repetition.openerRepeated },
                shortAnswers = t.count { it.repetition.short },
                avgPromptTokens = t.sumOf { it.result.estimatedPromptTokens }.toDouble() / n,
                maxPromptTokens = t.maxOfOrNull { it.result.estimatedPromptTokens } ?: 0,
                medianTtftMs = Stats.median(t.mapNotNull { it.result.timeToFirstTokenMillis?.toDouble() }),
                medianTotalMs = Stats.median(t.map { it.result.totalMillis.toDouble() }),
                pass = probes.count { it.verdict == ConsistencyChecks.Verdict.PASS },
                fail = probes.count { it.verdict == ConsistencyChecks.Verdict.FAIL },
                manual = t.mapNotNull { it.probe }.count { it.verdict == ConsistencyChecks.Verdict.MANUAL },
                questionEndShare = t.count { it.endsWithQuestion }.toDouble() / n,
                reusedTurns = t.count { it.result.conversationReused },
            )
        }

        private fun Summary.toJson(): JsonObject = buildJsonObject {
            put("turns", turns); put("errors", errors); put("empty_answers", emptyAnswers)
            put("avg_words", avgWords); put("avg_chars", avgChars)
            put("questions_per_turn", questionsPerTurn); put("question_turn_share", questionTurnShare); put("question_over_limit_turns", questionOverLimitTurns)
            put("emojis_per_turn", emojisPerTurn); put("emoji_over_limit_turns", emojiOverLimitTurns)
            put("formal_address_turns", formalTurns); put("wrong_gender_hint_turns", wrongGenderTurns); put("name_used_turns", nameUsedTurns)
            put("repetition_4gram_ratio", repetitionRatio); put("repeated_sentences", repeatedSentences); put("opener_repeats", openerRepeats)
            put("short_answers", shortAnswers)
            put("avg_est_prompt_tokens", avgPromptTokens); put("max_est_prompt_tokens", maxPromptTokens)
            put("median_ttft_ms", medianTtftMs); put("median_total_ms", medianTotalMs)
            put("probes_pass", pass); put("probes_fail", fail); put("probes_manual", manual)
            put("question_end_share", questionEndShare); put("conversation_reused_turns", reusedTurns)
        }

        private fun figureJson(f: ConsistencyFigures.Figure): JsonObject = buildJsonObject {
            val s = f.character.settings
            put("key", f.key); put("version", f.version); put("name", f.character.name); put("age", f.character.age)
            put("settings", buildJsonObject { s.values.toSortedMap().forEach { (k, v) -> put(k, JsonArray(v.values.map(::JsonPrimitive))) } })
            put("friendship_only", s.friendshipOnly); put("adult_locked", s.adultLocked)
            put("emoji_limit_per_turn", ConsistencyChecks.emojiLimit(s)); put("question_limit_per_turn", ConsistencyChecks.questionLimit(s))
            ConsistencyChecks.questionShareLimit(s)?.let { put("question_share_limit", it) }
            put("compiled_profile_tokens", ProfileCompiler.compile(s).estimatedTokens)
        }

        /**
         * Export im JSON-Stil der übrigen Bench-Berichte. Antworttexte nur mit [includeTexts] (ausdrückliche Wahl in der App,
         * im Bericht als `raw_texts_included` gekennzeichnet). Nutzernachrichten stehen ohnehin fest im Skript.
         */
        fun report(
            context: RunContext,
            runs: List<Run>,
            startedAt: String,
            contextWindow: Int,
            includeTexts: Boolean,
            extra: Map<String, String> = emptyMap(),
        ): JsonObject = buildJsonObject {
            put("type", REPORT_TYPE)
            put("version", REPORT_VERSION)
            put("started_at", startedAt)
            put("turn_unit", TURN_UNIT)
            put("raw_texts_included", includeTexts)
            put("context", context.toJson())
            put("context_window", contextWindow)
            put("profile_budget", ProfileCompiler.DEFAULT_BUDGET)
            put("scope_note", "Nur Profil und Verlauf: Gedächtnis, Beziehung, Stimmung, Tagebuch und gelernter Stil sind in diesem Lauf aus. Kein Datenbankzugriff. " +
                "Mit Gesprächsfluss 2.0 (flow=true) zusätzlich Zeit, Pausen, offene Punkte und Stilhinweise wie im Chat, nur im Speicher, mit simulierter Uhr.")
            put("seed_note", "Der Seed wird an die Engine übergeben. Ob sie ihn beachtet, ist nicht garantiert; gleiche Seeds in zwei Läufen vergleichen.")
            extra.forEach { (k, v) -> put(k, v) }
            put("figures", buildJsonArray { runs.map { it.figure }.distinct().forEach { add(figureJson(it)) } })
            put("scripts", buildJsonArray {
                runs.map { it.script }.distinct().forEach { s ->
                    add(buildJsonObject {
                        put("id", s.id); put("version", s.version); put("title", s.title); put("turns", s.turns)
                        s.meetup?.let { m -> put("meetup", buildJsonObject { put("type", m.type.name); put("title", m.title) }) }
                        put("events", buildJsonArray {
                            s.steps.forEachIndexed { i, st -> st.event?.let { e -> add(buildJsonObject { put("turn", i + 1); put("kind", e::class.simpleName) }) } }
                        })
                        put("probes", buildJsonArray {
                            s.steps.forEachIndexed { i, st -> st.probe?.let { p -> add(buildJsonObject { put("id", p.id); put("turn", i + 1); put("kind", p::class.simpleName) }) } }
                        })
                    })
                }
            })
            put("runs", buildJsonArray {
                runs.forEach { run ->
                    add(buildJsonObject {
                        put("script", run.script.id); put("script_version", run.script.version)
                        put("figure", run.figure.key); put("seed", run.seed); put("flow", run.flow)
                        put("sampling", buildJsonObject {
                            put("temperature", run.sampling.temperature); put("top_p", run.sampling.topP); put("top_k", run.sampling.topK); put("seed", run.sampling.seed)
                        })
                        put("aborted", run.aborted)
                        put("summary", summarize(run).toJson())
                        put("probes", buildJsonArray {
                            run.turns.mapNotNull { it.probe }.forEach { p ->
                                add(buildJsonObject {
                                    put("id", p.id); put("kind", p.kind); put("turn", p.turn); put("verdict", p.verdict.name); put("reason", p.reason)
                                    put("source_in_history", p.sourceInHistory)
                                })
                            }
                        })
                        put("turns", buildJsonArray {
                            run.turns.forEach { t ->
                                add(buildJsonObject {
                                    put("turn", t.turn)
                                    put("words", t.repetition.words); put("chars", t.result.answer.length)
                                    put("questions", t.questions); put("emojis", t.emojis)
                                    put("formal_address", t.formalAddress); put("wrong_gender_hints", t.wrongGenderHints); put("name_used", t.nameUsed)
                                    put("rep_ratio", t.repetition.ratio); put("rep_ngrams", t.repetition.repeatedNgrams); put("stock_ngrams", t.repetition.stockNgrams)
                                    put("rep_sentences", t.repetition.repeatedSentences); put("opener_repeated", t.repetition.openerRepeated); put("short", t.repetition.short)
                                    put("est_prompt_tokens", t.result.estimatedPromptTokens); put("compiled_profile_tokens", t.compiledTokens)
                                    put("dropped_before", t.droppedBefore); put("dropped_now", t.result.droppedMessages)
                                    put("prompt_parts", buildJsonObject { t.result.promptParts.forEach { (k, v) -> put(k, v) } })
                                    put("ttft_ms", t.result.timeToFirstTokenMillis); put("total_ms", t.result.totalMillis)
                                    put("finish_reason", t.result.finishReason); put("error", t.result.error)
                                    put("ends_with_question", t.endsWithQuestion); put("bubbles", t.bubbles); put("conversation_reused", t.result.conversationReused)
                                    put("simulated_at", t.simulatedAt); put("pause", t.pause)
                                    put("turn_context", JsonArray(t.turnLines.map(::JsonPrimitive)))
                                    if (includeTexts) {
                                        put("user", t.result.prompt)
                                        put("answer", t.result.answer)
                                    }
                                })
                            }
                        })
                    })
                }
            })
            // Vergleich je Figur und Skript über alle Seeds (Mittelwerte; Streuung = min/max).
            put("comparison", buildJsonArray {
                runs.groupBy { Triple(it.script.id, it.figure.key, it.flow) }.forEach { (key, rs) ->
                    val sums = rs.map { summarize(it) }
                    fun stat(name: String, f: (Summary) -> Double?) = buildJsonObject {
                        val v = sums.mapNotNull(f)
                        put("metric", name)
                        put("mean", if (v.isEmpty()) null else v.average()); put("min", v.minOrNull()); put("max", v.maxOrNull())
                    }
                    add(buildJsonObject {
                        put("script", key.first); put("figure", key.second); put("flow", key.third); put("runs", rs.size)
                        put("metrics", buildJsonArray {
                            add(stat("avg_words") { it.avgWords })
                            add(stat("questions_per_turn") { it.questionsPerTurn })
                            add(stat("question_turn_share") { it.questionTurnShare })
                            add(stat("question_end_share") { it.questionEndShare })
                            add(stat("emojis_per_turn") { it.emojisPerTurn })
                            add(stat("repetition_4gram_ratio") { it.repetitionRatio })
                            add(stat("opener_repeats") { it.openerRepeats.toDouble() })
                            add(stat("probes_pass") { it.pass.toDouble() })
                            add(stat("probes_fail") { it.fail.toDouble() })
                            add(stat("median_ttft_ms") { it.medianTtftMs })
                        })
                    })
                }
            })
        }

        /** Kurzfassung für die Anzeige im Messen-Tab (eine Zeile je Lauf). */
        fun overview(runs: List<Run>): List<String> = runs.map { r ->
            val s = summarize(r)
            buildString {
                append("${r.script.id} · ${r.figure.character.name} · Seed ${r.seed}${if (r.flow) " · Fluss an" else ""}: ")
                append("Ø ${"%.0f".format(s.avgWords)} Wörter, Fragen ${"%.1f".format(s.questionsPerTurn)}/Zug, Frage am Ende ${"%.0f".format(s.questionEndShare * 100)} %, Emojis ${"%.1f".format(s.emojisPerTurn)}/Zug, ")
                append("Wiederholung ${s.repetitionRatio?.let { "%.0f %%".format(it * 100) } ?: "–"}, Öffner ${s.openerRepeats}×")
                if (s.pass + s.fail + s.manual > 0) append(", Prüfungen ${s.pass} ok / ${s.fail} falsch / ${s.manual} manuell")
                if (s.errors > 0) append(", ${s.errors} Fehler")
                r.aborted?.let { append(" (abgebrochen: $it)") }
            }
        }
    }
}
