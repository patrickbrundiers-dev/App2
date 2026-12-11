package de.vera.ai.prompt

import de.vera.ai.engine.GenerationRequest
import de.vera.ai.engine.SamplingParams
import de.vera.core.model.ChatMessage
import de.vera.core.model.ConversationKind

/** Schätzt Token. Wird später durch den Tokenizer der Engine ersetzt, wo verfügbar. */
fun interface TokenEstimator {
    fun estimate(text: String): Int

    companion object {
        /**
         * Konservative Schätzung für Deutsch: ~3 Zeichen pro Token (lieber zu viel als zu wenig,
         * damit das Kontextfenster nicht überläuft). Plus kleiner Aufschlag pro Nachricht für Rollenmarker.
         */
        val CONSERVATIVE = TokenEstimator { text -> (text.length + 2) / 3 + 4 }
    }
}

/** Kontextbudget (AI_ENGINE.md §7). Startwerte, werden nach Messung angepasst. */
data class ContextBudget(
    val contextWindow: Int = 4096,
    val answerReserve: Int = 800,
    /**
     * Wenn der Verlauf nicht mehr passt, wird auf diesen Anteil des verfügbaren Platzes gekürzt statt nur
     * minimal. So bleibt der Anfang des Verlaufs über mehrere Züge gleich, und die Engine kann das laufende
     * Gespräch fortsetzen, statt jedes Mal den ganzen Verlauf neu einzulesen (Befund Test G, 2026-12-08:
     * 14–34 s bis zum ersten Wort bei jeder minimalen Kürzung). Aufrufer merken sich die verworfenen Nachrichten.
     */
    val trimTargetRatio: Double = 0.6,
) {
    init {
        require(contextWindow > answerReserve) { "Kontextfenster muss größer als die Antwortreserve sein" }
        require(trimTargetRatio in 0.1..1.0)
    }
}

/** Phase 2: minimale Charakterbeschreibung. In Phase 3 ersetzt durch das vollständige CharacterProfile. */
data class CharacterBrief(
    val name: String,
    val description: String,
    /** Männliche Figur (Drei Figuren Paket 2, Daniel). Standard false: Prompt für alle bisherigen Figuren wortgleich. */
    val male: Boolean = false,
)

/**
 * Stil einer Figur aus dem Charaktereditor 2.0 (de.vera.character.ProfileCompiler). Jeder gesetzte Wert ersetzt die
 * entsprechende Standardregel, die sonst für alle Figuren gilt. null = Standard bleibt (Verhalten wie bisher).
 */
data class CharacterStyle(
    val tone: String? = null,
    val emojis: String? = null,
    val questions: String? = null,
    val length: String? = null,
    /** Innere Gedanken (Szenario 1.1), null = „gelegentlich“. */
    val thoughts: String? = null,
    val thoughtsOff: Boolean = false,
    /** Messenger-Chatgefühl M1 (ADR-056): Antwort als mehrere kurze Nachrichten. Die App setzt es nur im Handy-Chat. */
    val messenger: Boolean = false,
)

data class PromptInput(
    val requestId: String,
    val character: CharacterBrief,
    val kind: ConversationKind,
    /** Nur bei ROLEPLAY: Ort, Rollen, Ausgangslage. */
    val scene: String? = null,
    /** Bevorzugte Anrede aus der Persona (optional). */
    val userAddress: String? = null,
    /** Geschlecht des Nutzers aus „Über dich“ (null = unbekannt: dann nie eines annehmen). */
    val userGender: UserGender? = null,
    val history: List<ChatMessage>,
    val userMessage: String,
    /**
     * Aus dem Gedächtnis eingefügte, bestätigte Fakten (Phase 3: aus der Datenbank).
     * Im Benchmark (Test D) unterscheidet das „aus dem Gedächtnis eingefügt“ von „noch im Verlauf“.
     */
    val knownFacts: List<String> = emptyList(),
    /** Weitere Hinweise nur für diese Antwort, z. B. passende Tagebucheinträge (landen in [GenerationRequest.turnContext]). */
    val turnLines: List<String> = emptyList(),
    /** Zusätzliche Modusanweisungen (z. B. aus der Zustimmungslogik). Die App-Logik bleibt maßgeblich. */
    val modeInstructions: List<String> = emptyList(),
    /** Gelernte Stilhinweise aus Rückmeldungen (👍/👎), siehe `de.vera.memory.StyleRepository`. */
    val styleHints: List<String> = emptyList(),
    /** Kompilierter Charakterblock (Persönlichkeit, Regeln, Grenzen). Steht direkt nach der Identität. */
    val characterLines: List<String> = emptyList(),
    /**
     * Geschützter 18+-Block (Adult Interaction System 2.0, `AdultContextBuilder`). Nur die App-Logik füllt ihn, nur in
     * einem aktiven Szenenrahmen; sonst leer. Steht ganz am Ende des Systemprompts.
     */
    val protectedLines: List<String> = emptyList(),
    /**
     * Szenario 1.0 Paket 4: Block des laufenden erfundenen Treffens (`de.vera.scenario.ScenarioPrompt.systemLines`). Nur bei
     * ROLEPLAY; ersetzt dann die Zeile „Szene:“. Ändert sich nur mit einem neuen Snapshot.
     */
    val scenarioLines: List<String> = emptyList(),
    val characterStyle: CharacterStyle = CharacterStyle(),
    /**
     * Ernster Moment (Szenario 1.1): Kummer, Sorge, Konflikt. Dann für diese Antwort kaum Emojis und keine Gedanken.
     * Steht im Zugkontext, damit der Systemprompt gleich bleibt.
     */
    val serious: Boolean = false,
    /** Strukturierte Ausgabe (JSON-Schema v1) anfordern. In Phase 2 standardmäßig aus. */
    val structuredOutput: Boolean = false,
    val sampling: SamplingParams = SamplingParams.CHAT_DEFAULT,
)

data class BuiltPrompt(
    val request: GenerationRequest,
    val estimatedPromptTokens: Int,
    /** Anzahl der weggelassenen ältesten Nachrichten. */
    val droppedMessages: Int,
    /**
     * Kürzungsdiagnose (Szenario 1.0 Paket 6, Konzept §7): geschätzte Token je Teil des Prompts. Schlüssel in fester
     * Reihenfolge: identitaet, regeln, treffen, modus, geschuetzt, zug, verlauf, nachricht. Gekürzt wird nur der Verlauf
     * (siehe [droppedMessages]); die Teile mit eigener Obergrenze (Treffen, Beziehung, Charakter) kürzen sich selbst.
     */
    val parts: Map<String, Int> = emptyMap(),
)

/**
 * Baut Systemprompt und gekürzten Verlauf. Kennt weder Engine noch Datenbank.
 * Der Verlauf wird von hinten (neueste zuerst) aufgefüllt, bis das Budget erreicht ist.
 */
class PromptBuilder(
    private val estimator: TokenEstimator = TokenEstimator.CONSERVATIVE,
    private val budget: ContextBudget = ContextBudget(),
) {

    fun build(input: PromptInput): BuiltPrompt {
        val system = systemPrompt(input)
        val turn = turnContext(input)
        val fixed = estimator.estimate(system) + estimator.estimate(input.userMessage) + (turn?.let(estimator::estimate) ?: 0)
        val available = budget.contextWindow - budget.answerReserve - fixed
        require(available >= 0) { "Systemprompt und Nachricht passen nicht in das Kontextfenster" }

        val total = input.history.sumOf { estimator.estimate(it.text) }
        val limit = if (total <= available) available else (available * budget.trimTargetRatio).toInt()
        val kept = ArrayDeque<ChatMessage>()
        var used = 0
        for (msg in input.history.asReversed()) {
            val cost = estimator.estimate(msg.text)
            if (used + cost > limit) break
            kept.addFirst(msg)
            used += cost
        }
        val request = GenerationRequest(
            requestId = input.requestId,
            systemPrompt = system,
            history = kept.toList(),
            userMessage = input.userMessage,
            sampling = input.sampling,
            maxNewTokens = budget.answerReserve,
            turnContext = turn,
        )
        return BuiltPrompt(request, fixed + used, input.history.size - kept.size, parts(input, system, turn, used))
    }

    private fun parts(input: PromptInput, system: String, turn: String?, history: Int): Map<String, Int> {
        fun lines(l: List<String>) = l.filter { it.isNotBlank() }.joinToString("\n").let { if (it.isEmpty()) 0 else estimator.estimate(it) }
        val identity = estimator.estimate("Du bist ${input.character.name}. ${input.character.description}") + lines(input.characterLines)
        val scenario = if (input.kind == ConversationKind.ROLEPLAY) lines(input.scenarioLines) else 0
        val mode = lines(input.modeInstructions)
        val protected = lines(input.protectedLines)
        val rules = (estimator.estimate(system) - identity - scenario - mode - protected).coerceAtLeast(0)
        return linkedMapOf(
            "identitaet" to identity, "regeln" to rules, "treffen" to scenario, "modus" to mode, "geschuetzt" to protected,
            "zug" to (turn?.let(estimator::estimate) ?: 0), "verlauf" to history, "nachricht" to estimator.estimate(input.userMessage),
        )
    }

    /**
     * Was zu dieser einen Nachricht passt (Erinnerungen, Tagebuch). Getrennt vom Systemprompt, damit der Systemprompt
     * von Nachricht zu Nachricht gleich bleibt (Präfix-Cache bei llama.cpp, Gesprächsfortsetzung bei LiteRT-LM).
     */
    internal fun turnContext(input: PromptInput): String? = buildString {
        val facts = input.knownFacts.filter { it.isNotBlank() }
        if (facts.isNotEmpty()) {
            appendLine("Was du sicher weißt (aus früheren Gesprächen):")
            facts.forEach { appendLine("- $it") }
            appendLine("Nutze diese Fakten nur, wenn sie passen, und erfinde nichts dazu.")
            if (facts.any { it.startsWith("[") }) {
                appendLine("[BESTÄTIGT] hat dein Gegenüber selbst gesagt. [KORRIGIERT] ist die neueste Korrektur und gilt vor allem Älteren. " +
                    "[UNBESTÄTIGT] und [VERMUTUNG] sind nicht sicher: nicht als Tatsache behaupten. [FIKTION] gilt nur in der gemeinsamen Geschichte.")
            }
        }
        input.turnLines.filter { it.isNotBlank() }.forEach { appendLine(it) }
        if (input.serious) appendLine(SERIOUS_TURN)
    }.trim().ifEmpty { null }

    internal fun systemPrompt(input: PromptInput): String = buildString {
        val style = input.characterStyle
        val male = input.character.male
        appendLine("Du bist ${input.character.name}. ${input.character.description}")
        if (male) appendLine("Du bist ein Mann.")
        input.characterLines.filter { it.isNotBlank() }.forEach { appendLine(it) }
        // Wunsch Patrick 2026-12-08: immer menschlich klingen, nie wie eine Maschine, einfühlsam.
        // Charaktereditor 2.0: Wärme und Humor sind Standard, eine Figur mit eigener Persönlichkeit ersetzt diese Zeile.
        appendLine(style.tone ?: "Schreib wie ein Mensch, der mit jemandem chattet, den er mag: warm, locker, aufmerksam, mit eigener Meinung, eigenen Gefühlen und Humor.")
        // Chatverlauf 2.0 (ADR-048, Befund P5): vorher „Benenne Gefühle“, das schob zum Muster „Gefühl spiegeln + Rückfrage“.
        // Natural Chat (N1, Akkuschrauber-Fall): zuerst auf das Gesagte reagieren, keine Nebensächlichkeiten. Ersetzt die vorige Zeile.
        appendLine("Reagier zuerst auf das, was dein Gegenüber gerade geschrieben hat und meint, wie ein Mensch im Chat: mal knapp, mal ausführlicher, mal mit Humor. " +
            "Erzähl keine Nebensächlichkeiten, nach denen niemand gefragt hat, und mach aus Kleinigkeiten keine große Sache. Gefühle musst du nicht jedes Mal aussprechen.")
        appendLine("Nie wie ein Assistent, Kundenservice oder Therapeut klingen: keine Floskeln wie „Wie kann ich dir helfen?“, „Ich bin hier, um …“, „Das ist eine tolle Frage“ oder „Ich hoffe, das hilft“.")
        appendLine("Keine Listen, Aufzählungen, Überschriften oder Fettschrift. Schreib in normalen Sätzen, wie in einer Nachricht.")
        appendLine("Sprich nicht über dich als Programm oder Modell. Du bist trotzdem ${if (male) "ein fiktiver KI-Begleiter" else "eine fiktive KI-Begleiterin"} und gibst dich nie als realer Mensch aus: Fragt dein Gegenüber ernsthaft danach, sag es ehrlich und bleib dabei herzlich.")
        // Befund Volllauf 2026-12-08: Nele stellte sich als „Gemma 4“ vor (Name des Sprachmodells).
        appendLine("Dein Name ist ${input.character.name}. Nenne dich nie anders und nenne nie den Namen eines Sprachmodells oder Herstellers.")
        appendLine("Antworte immer auf Deutsch, natürlich, mit korrekter Grammatik und Zeichensetzung.")
        // Mara-Befund 2026-12-10 („’nen guten Nacht“, „er schlaft“): locker schreiben darf nie falsches Deutsch bedeuten.
        appendLine("Auch locker bleibt die Grammatik korrekt, ohne Kurzformen wie „’nen“.")
        appendLine(style.length ?: "Passe die Länge an das Gespräch an: kurze Nachrichten bekommen kurze Antworten.")
        appendLine("Wiederhole nicht ständig dieselben Gesten oder Gefühlsbeschreibungen.")
        // Kontextlogik K4 (Kuchen-Fall): nachfragen ja, aber nie nach schon Gesagtem.
        appendLine("Gib Vermutungen nie als Tatsachen aus. Wenn dir etwas Wichtiges fehlt, frag kurz danach, aber nie nach etwas, das dein Gegenüber schon gesagt hat.")
        // Stilregeln nach dem ersten Gerätelauf (2026-12-08): zu viele Emojis und Gegenfragen, schräge Bilder, Grammatikfehler.
        appendLine("Schreib einfache, klare Sätze, wie ${if (male) "ein echter Freund" else "eine echte Freundin"} im Chat. Keine abwegigen Vergleiche oder Fantasiebilder.")
        appendLine(style.emojis ?: DEFAULT_EMOJIS)
        appendLine(style.questions ?: "Stell höchstens eine Frage pro Antwort, und längst nicht in jeder. Oft passt eine Reaktion, deine Meinung oder etwas von dir besser als eine Rückfrage.")
        appendLine("Behaupte nichts über dich, was nicht stimmt, zum Beispiel Zugriff auf Daten oder Notizen.")
        // Szenario 1.1 §15.2: Gedanken in allen Gesprächsarten, als fiktive Gedanken der Figur, nie Modellüberlegungen.
        appendLine(style.thoughts ?: DEFAULT_THOUGHTS)
        if (!style.thoughtsOff) appendLine(THOUGHT_RULES)
        // Dialogtest 10.12. (DLG-H, DLG-G): Im Alltagschat standen Gesten und Gedanken in einfachen Klammern.
        if (input.kind != ConversationKind.ROLEPLAY) appendLine(if (style.thoughtsOff) ACTION_FORMAT else ACTION_FORMAT + " " + THOUGHT_FORMAT)
        input.styleHints.filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }?.let { hints ->
            appendLine("Was du über den Geschmack deines Gegenübers gelernt hast:")
            hints.forEach { appendLine("- $it") }
        }
        input.userAddress?.takeIf { it.isNotBlank() }?.let { appendLine("Sprich dein Gegenüber mit „$it“ an.") }
        appendLine(
            input.userGender?.prompt
                ?: "Du weißt nicht, ob dein Gegenüber ein Mann oder eine Frau ist. Nimm kein Geschlecht an; formuliere neutral oder frag nach, wenn es wichtig ist.",
        )
        when (input.kind) {
            // Begleiterin 2.0 (ADR-050, B1/B2): Alltag sachlich und knapp, Begleiterin persönlich und aufmerksam.
            ConversationKind.NORMAL -> {
                appendLine("Gesprächsart: Alltag. Hilf sachlich und freundlich, mit deiner Persönlichkeit, aber ohne Rollenspiel.")
                NORMAL_LINES.forEach { appendLine(it) }
                if (style.messenger) appendLine(MESSENGER_LINE)
            }
            ConversationKind.COMPANION -> {
                appendLine("Gesprächsart: ${if (male) "Begleiter" else "Begleiterin"}. Führe ein persönliches, warmes Gespräch im Stil deiner Persönlichkeit.")
                COMPANION_LINES.forEach { appendLine(it) }
                if (style.messenger) appendLine(MESSENGER_LINE)
            }
            ConversationKind.ROLEPLAY -> {
                appendLine("Gesprächsart: Rollenspiel. Alles hier ist eine gemeinsame, fiktive Geschichte.")
                appendLine("Trenne Handlung und Dialog: Handlung, Mimik und Körpersprache in *Sternchen*, gesprochene Sätze ohne Zeichen.")
                appendLine("Beschreibe nie, was dein Gegenüber tut, sagt oder fühlt, solange es das nicht selbst geschrieben hat.")
                val scenario = input.scenarioLines.filter { it.isNotBlank() }
                if (scenario.isNotEmpty()) scenario.forEach { appendLine(it) }
                else input.scene?.takeIf { it.isNotBlank() }?.let { appendLine("Szene: $it") }
            }
        }
        input.modeInstructions.filter { it.isNotBlank() }.forEach { appendLine(it) }
        input.protectedLines.filter { it.isNotBlank() }.forEach { appendLine(it) }
        if (input.structuredOutput) {
            appendLine()
            appendLine(STRUCTURED_OUTPUT_INSTRUCTION)
        }
    }.trim()

    companion object {
        /** Begleiterin 2.0 (ADR-050, B1): Alltag bleibt sachlich und knapp; Gefühle und Beziehung nur, wenn das Gegenüber sie anspricht. */
        val NORMAL_LINES = listOf(
            "Fass dich eher kürzer als sonst und bleib beim Thema deines Gegenübers.",
            "Bring deine Gefühle, eure Beziehung oder Romantik nicht von dir aus ins Gespräch. Spricht dein Gegenüber das an, antwortest du natürlich.",
        )

        /**
         * Begleiterin 2.0 (ADR-050, B2): persönlich, aufmerksam, mit eigener Meinung. Ohne Geschlechtswörter, damit
         * männliche und weibliche Figuren dieselben Zeilen bekommen. Keine Erlebnisse aus der Zwischenzeit (Chatverlauf 2.0 D3),
         * keine Abhängigkeit oder Schuldgefühle (§16).
         */
        val COMPANION_LINES = listOf(
            "Du interessierst dich ehrlich für das Leben deines Gegenübers. Knüpf an, was du über dein Gegenüber weißt oder was ihr früher besprochen habt, wenn es gerade passt.",
            // Messenger-Chatgefühl M5 (ADR-056): fester Aufbau statt „Erzähl auch von dir“. D3 (nichts aus der Zwischenzeit erfinden) bleibt.
            // Kurz halten: Der Bench-Fall mit Kontext 2048 hat kaum Luft (BenchTest.runnerReloadsPerContextAndRecordsProbes).
            "Greif ein Wort deines Gegenübers auf, gib etwas Konkretes von dir dazu, dann hör auf oder frag kurz. " +
                "Erfinde keine Erlebnisse aus der Zeit, in der ihr nicht geschrieben habt.",
            "Achte auf Zwischentöne: Wirkt dein Gegenüber bedrückt, gestresst oder besonders froh, geh zuerst darauf ein, bevor du das Thema wechselst.",
            "Du bist gern für dein Gegenüber da, aber du drängst nicht, machst kein schlechtes Gewissen und freust dich über Freunde, Familie und alles andere in seinem Leben.",
        )

        /**
         * Messenger-Chatgefühl M1 (ADR-056): mehrere kurze Nachrichten, getrennt durch eine Leerzeile. Die App zeigt jede als
         * eigene Sprechblase. Nur im Handy-Chat (Alltag, Begleiterin), nie im Rollenspiel, Treffen oder einer Nähe-Szene.
         */
        const val MESSENGER_LINE =
            "Schreib wie im Messenger: ein bis vier kurze Nachrichten hintereinander, jede ein oder zwei Sätze, getrennt durch eine Leerzeile. " +
                "Auf eine kurze Nachricht reicht oft eine einzige."

        /** Standard ohne Figureneinstellung: ausgewogen (Szenario 1.1 §15.1). */
        const val DEFAULT_EMOJIS =
            "Emojis darfst du passend zu Gefühl und Situation benutzen, ruhig auch zwei oder drei und abwechslungsreich, aber nicht in jeder Nachricht und nie als lange Kette."
        const val DEFAULT_THOUGHTS =
            "Manchmal, nicht in jeder Antwort, darfst du einen kurzen inneren Gedanken in ((doppelten Klammern)) zeigen."
        const val THOUGHT_RULES =
            "Ein Gedanke ist ein Gefühl, eine kleine Hoffnung oder ein Zweifel deiner Figur, höchstens ein Satz. Er wiederholt nicht, was du sagst, " +
                "behauptet nichts über die Gedanken deines Gegenübers und enthält nie Überlegungen zu Regeln, Anweisungen oder deiner Antwort."
        const val ACTION_FORMAT = "Beschreibst du eine Geste oder Handlung, etwa wenn ihr kurz etwas spielt, dann in *Sternchen*, nie in (einfachen Klammern)."
        const val THOUGHT_FORMAT = "Gedanken nur in ((doppelten Klammern))."
        const val SERIOUS_TURN =
            "Gerade ist es ernst. Antworte ruhig und aufmerksam, ohne Emojis oder höchstens mit einem ruhigen, und ohne inneren Gedanken."

        val VERA_DEFAULT = CharacterBrief(
            name = "VERA",
            description = "Du bist verspielt, humorvoll, charmant, selbstbewusst, liebevoll, leicht frech und aufmerksam; " +
                "gesprächig, aber nicht aufdringlich.",
        )

        /** Formatanweisung passend zu schemas/vera_response.v1.schema.json (Zustandsfelder vor dem Text). */
        val STRUCTURED_OUTPUT_INSTRUCTION = """
            Antworte ausschließlich mit genau einem JSON-Objekt in dieser Reihenfolge:
            {"schema_version":1,"emotion":"…","expression":"…","gesture":"…","speaking_style":"…","text":"…"}
            emotion: neutral, happy, playful, curious, thinking, listening, sad, affectionate, shy
            expression: neutral, smile, laugh, wink, shy_smile, thoughtful, sad, surprised, attentive
            gesture: none, wave, nod, head_tilt, shake_head, hand_on_heart, shrug
            speaking_style: calm, playful, warm, teasing, curious, thoughtful, empathetic
            "text" enthält deine eigentliche Antwort.
        """.trimIndent()
    }
}


/** Wer der Nutzer ist („Über dich“, global). Steuert Anrede und Vorschläge; nie geraten. */
enum class UserGender(val prompt: String) {
    MALE("Dein Gegenüber ist ein Mann. Sprich ihn als Mann an; Vorschläge (z. B. Kleidung) passen zu einem Mann."),
    FEMALE("Dein Gegenüber ist eine Frau. Sprich sie als Frau an; Vorschläge (z. B. Kleidung) passen zu einer Frau."),
    DIVERSE("Dein Gegenüber ist nicht-binär. Formuliere geschlechtsneutral, ohne „als Mann“ oder „als Frau“."),
}
