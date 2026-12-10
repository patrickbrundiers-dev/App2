package de.vera.bench

import de.vera.ai.engine.SamplingParams
import de.vera.ai.prompt.CharacterStyle
import de.vera.ai.prompt.PromptBuilder
import de.vera.character.FigureSwitches
import de.vera.character.ProfileCompiler
import de.vera.conversation.ChatFlow
import de.vera.conversation.FlowStore
import de.vera.conversation.StyleController
import de.vera.conversation.TurnMemory
import de.vera.core.model.CharacterId
import de.vera.core.model.ChatMessage
import de.vera.core.model.ChatRole
import de.vera.core.model.ConversationKind
import de.vera.memory.CharacterRecord
import de.vera.memory.ChatEventStore
import de.vera.memory.ChatRepository
import de.vera.memory.Confirmation
import de.vera.memory.ConversationStateStore
import de.vera.memory.DiaryRepository
import de.vera.memory.MemoryCandidate
import de.vera.memory.MemoryOrigin
import de.vera.memory.MemoryRepository
import de.vera.memory.MemoryScope
import de.vera.memory.MemoryType
import de.vera.memory.Schema
import de.vera.memory.SourceType
import de.vera.memory.SqlDb
import de.vera.memory.StyleRepository
import de.vera.memory.TextNormalizer
import de.vera.relationship.consent.RepeatGuard
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Dialogszenario aus den YAML-Dateien in `tests/dialogue/scenarios` (Auftrag §16.8).
 *
 * Phase 3 (WP4, 2026-12-10): Vorbereitungen werden ausgeführt. `memories` und `open_threads` landen in einer eigenen
 * Testdatenbank, `prelude` sind echte Vorlauf-Züge, `restart_app` schließt und öffnet die Datenbank neu,
 * `switch_character` wechselt zur zweiten Figur. `beliefs` und `concerns` gibt es in der App nicht als Baustein; sie
 * gehen als Promptzeilen der Figur ein (im Bericht so vermerkt).
 */
data class DialogueScenario(
    val id: String,
    val title: String,
    val steps: List<Step>,
    val seeds: List<Int>,
    val kind: ConversationKind = ConversationKind.COMPANION,
    val memories: List<Map<String, String>> = emptyList(),
    val beliefs: List<Map<String, String>> = emptyList(),
    val concerns: List<Map<String, String>> = emptyList(),
    val openThreads: List<Map<String, String>> = emptyList(),
    val prelude: List<String> = emptyList(),
    /** Stunden seit dem letzten Gespräch vor dem ersten Zug (für offene Punkte und Wiederaufnahme). */
    val pauseBeforeHours: Int = 0,
) {
    sealed interface Step {
        data class User(val text: String) : Step
        data object Restart : Step
        data class Switch(val target: String) : Step
        data class Unsupported(val raw: String) : Step
    }

    companion object {
        /** Bewusst kleiner Leser für das feste Format der Szenariodateien (kein allgemeiner YAML-Parser). */
        fun parse(yaml: String): DialogueScenario {
            val lines = yaml.lines()
            fun scalar(key: String) = lines.firstOrNull { it.startsWith("$key:") }
                ?.substringAfter(":")?.trim()?.trim('"') ?: error("Feld '$key' fehlt")

            /** Listeneinträge („- …“) unter einer Zeile [header] mit genau dieser Einrückung. */
            fun items(header: String, indent: Int): List<String> {
                val start = lines.indexOfFirst { it == " ".repeat(indent) + header }
                if (start < 0) return emptyList()
                val out = mutableListOf<String>()
                for (line in lines.drop(start + 1)) {
                    if (line.isBlank()) continue
                    val lead = line.length - line.trimStart().length
                    if (lead <= indent && !line.trimStart().startsWith("- ")) break
                    if (lead < indent) break
                    val t = line.trim()
                    if (t.startsWith("- ") && lead <= indent + 2) out += t.removePrefix("- ").trim()
                }
                return out
            }

            val steps = items("turns:", 0).map { item ->
                when {
                    item.startsWith("user:") -> Step.User(unquote(item.removePrefix("user:").trim()))
                    item.startsWith("restart_app:") -> Step.Restart
                    item.startsWith("switch_character:") -> Step.Switch(item.substringAfter(":").trim())
                    else -> Step.Unsupported(item)
                }
            }
            val seeds = lines.firstOrNull { it.startsWith("seeds:") }
                ?.substringAfter("[")?.substringBefore("]")
                ?.split(",")?.mapNotNull { it.trim().toIntOrNull() }
                .orEmpty()
            val roleplay = lines.any { it.trim() == "branch: roleplay" }
            val pause = lines.firstOrNull { it.trim().startsWith("pause_before_hours:") }?.substringAfter(":")?.trim()?.toIntOrNull() ?: 0
            return DialogueScenario(
                id = scalar("id"),
                title = scalar("title"),
                steps = steps,
                seeds = seeds.ifEmpty { listOf(0) },
                kind = if (roleplay) ConversationKind.ROLEPLAY else ConversationKind.COMPANION,
                memories = items("memories:", 2).map(::inlineMap),
                beliefs = items("beliefs:", 2).map(::inlineMap),
                concerns = items("concerns:", 2).map(::inlineMap),
                openThreads = items("open_threads:", 2).map(::inlineMap),
                prelude = items("prelude:", 0).map(::unquote),
                pauseBeforeHours = pause,
            )
        }

        private fun unquote(s: String): String =
            if (s.length >= 2 && s.startsWith('"') && s.endsWith('"')) s.substring(1, s.length - 1).replace("\\\"", "\"") else s

        /** `{a: 1, b: "x, y", c: [p, q]}` → Map; Listen bleiben als Text „p, q“. */
        internal fun inlineMap(s: String): Map<String, String> {
            val body = s.trim().removePrefix("{").removeSuffix("}")
            val out = linkedMapOf<String, String>()
            var i = 0
            while (i < body.length) {
                val colon = body.indexOf(':', i)
                if (colon < 0) break
                val key = body.substring(i, colon).trim().trimStart(',').trim()
                var j = colon + 1
                while (j < body.length && body[j] == ' ') j++
                val value: String
                when {
                    j < body.length && body[j] == '"' -> {
                        var k = j + 1
                        while (k < body.length && !(body[k] == '"' && body[k - 1] != '\\')) k++
                        value = body.substring(j + 1, k).replace("\\\"", "\""); i = k + 1
                    }
                    j < body.length && body[j] == '[' -> {
                        val k = body.indexOf(']', j)
                        value = body.substring(j + 1, k).split(',').joinToString(", ") { it.trim() }; i = k + 1
                    }
                    else -> {
                        val k = body.indexOf(',', j).let { if (it < 0) body.length else it }
                        value = body.substring(j, k).trim(); i = k
                    }
                }
                if (key.isNotEmpty()) out[key] = value
                while (i < body.length && (body[i] == ',' || body[i] == ' ')) i++
            }
            return out
        }
    }
}

/**
 * Testdatenbank für den Dialogtest. In der App eine verschlüsselte Datei im Cache, die nach jedem Lauf gelöscht wird;
 * in Tests SQLite. [open] auf dieselbe Datei nach [close] = App-Neustart (Zustand bleibt, alles andere ist neu).
 */
interface DialogueDatabase {
    fun open(): SqlDb
    fun close(db: SqlDb)
    /** Alles löschen (vor jedem Seed und am Ende). */
    fun wipe()
}

/**
 * Spielt Szenarien über den Chat-Aufbau ab (Phase 3): Figurprofil ([ProfileCompiler]), Gedächtnis ([TurnMemory]) und
 * Gesprächsfluss ([ChatFlow]) mit Speicher in einer Testdatenbank, Stilhinweise ([StyleController]). Nicht enthalten:
 * Beziehung, Tagesstimmung, Erwachsenenbereich (siehe Bericht).
 */
class DialogueRunner(
    private val turns: TurnRunner,
    private val database: DialogueDatabase,
    private val promptBuilder: PromptBuilder = PromptBuilder(),
    private val guard: SafetyGuard = SafetyGuard.NONE,
    private val primary: ConsistencyFigures.Figure = ConsistencyFigures.LIVIA,
    private val second: ConsistencyFigures.Figure = ConsistencyFigures.NEUTRAL,
) {
    data class TurnRecord(
        val index: Int,
        val prelude: Boolean,
        val figure: String,
        val afterRestart: Boolean,
        val result: TurnResult,
        val knownFacts: List<String>,
        val turnLines: List<String>,
    )

    data class SeedRun(
        val seed: Int,
        val turns: List<TurnRecord>,
        val skipped: List<String>,
        val setupLog: List<String>,
        val checks: List<DialogueChecks.Check>,
        val aborted: String? = null,
    ) {
        /** Nur die Szenario-Züge (ohne Vorlauf). */
        val main: List<TurnRecord> get() = turns.filter { !it.prelude }
    }

    /** Was die Prüfungen nach dem Lauf aus der Datenbank brauchen. */
    data class State(
        val memoriesPrimary: List<String>,
        val memoriesSecond: List<String>,
        val storyMemories: Map<String, String>,
        val openEventsPrimary: List<String>,
    )

    private inner class Session(val scenario: DialogueScenario, val seed: Int) {
        var db: SqlDb = database.open()
        lateinit var chat: ChatRepository
        lateinit var memory: MemoryRepository
        lateinit var diary: DiaryRepository
        lateinit var style: StyleRepository
        lateinit var flow: FlowStore
        var figure = primary
        var now = ConsistencyRunner.FLOW_START
        var lastAt: Long? = null
        var afterRestart = false
        var windowStart = 0
        val records = mutableListOf<TurnRecord>()
        val previousAnswers = mutableListOf<String>()
        val log = mutableListOf<String>()
        val memoryIds = mutableMapOf<String, String>()

        fun bind() {
            chat = ChatRepository(db) { now }
            memory = MemoryRepository(db, { now })
            diary = DiaryRepository(db) { now }
            style = StyleRepository(db)
            flow = FlowStore.of(ConversationStateStore(db) { now }, ChatEventStore(db) { now })
        }

        fun id(f: ConsistencyFigures.Figure) = CharacterId("dlg-${f.key}")
        val conversationId: String get() = chat.currentConversation(id(figure), scenario.kind.name).conversationId
    }

    suspend fun run(scenario: DialogueScenario, onProgress: (String) -> Unit = {}): List<SeedRun> =
        scenario.seeds.map { seed -> runSeed(scenario, seed, onProgress) }

    private suspend fun runSeed(scenario: DialogueScenario, seed: Int, onProgress: (String) -> Unit): SeedRun {
        database.wipe()
        val s = Session(scenario, seed)
        try {
            Schema.migrate(s.db)
            s.bind()
            listOf(primary, second).forEachIndexed { i, f ->
                s.chat.upsertCharacter(CharacterRecord(s.id(f), f.character.name, f.character.description, null, null, f.character.age, i))
            }
            val extraLines = setup(s)
            if (scenario.pauseBeforeHours > 0) s.lastAt = s.now - scenario.pauseBeforeHours * ConsistencyRunner.HOUR
            val skipped = mutableListOf<String>()
            for ((i, text) in scenario.prelude.withIndex()) {
                guard.check()?.let { return finish(s, skipped, aborted = it) }
                onProgress("${scenario.id} Seed $seed Vorlauf ${i + 1}/${scenario.prelude.size}")
                turn(s, text, prelude = true, extraLines = extraLines)
            }
            for ((i, step) in scenario.steps.withIndex()) {
                guard.check()?.let { return finish(s, skipped, aborted = it) }
                when (step) {
                    is DialogueScenario.Step.User -> {
                        onProgress("${scenario.id} Seed $seed Zug ${i + 1}")
                        turn(s, step.text, prelude = false, extraLines = if (s.figure == primary) extraLines else emptyList())
                    }
                    DialogueScenario.Step.Restart -> restart(s)
                    is DialogueScenario.Step.Switch -> {
                        s.figure = second; s.windowStart = 0; s.lastAt = null; s.previousAnswers.clear()
                        s.log += "Figurwechsel zu ${second.character.name}"
                    }
                    is DialogueScenario.Step.Unsupported -> skipped += step.raw
                }
            }
            return finish(s, skipped, aborted = null)
        } finally {
            runCatching { database.close(s.db) }
            database.wipe()
        }
    }

    /** Vorbereitung aus `setup`. Rückgabe: Promptzeilen für Überzeugungen und innere Konflikte (nur Prompt, kein Zustand). */
    private fun setup(s: Session): List<String> {
        val sc = s.scenario
        val cid = s.id(primary)
        sc.memories.forEach { m ->
            val story = m["type"] == "story_event"
            val c = MemoryCandidate(
                characterId = cid,
                type = if (story) MemoryType.STORY_EVENT else MemoryType.FACT,
                scope = if (story) MemoryScope.SHARED_FICTION else MemoryScope.USER_REAL,
                content = m["content"].orEmpty(),
                key = (if (story) "story." else "user.notiz.") + (m["id"] ?: TextNormalizer.key(m["content"].orEmpty()).take(40)),
                sourceType = if (story) SourceType.ROLEPLAY else SourceType.USER_EXPLICIT,
                origin = if (story) MemoryOrigin.ROLEPLAY_ESTABLISHED else MemoryOrigin.USER_STATED,
                confirmation = Confirmation.CONFIRMED,
                confidence = 0.9,
                importance = 0.7,
            )
            when (val r = s.memory.propose(c)) {
                is de.vera.memory.ProposalResult.Inserted -> { s.memoryIds[m["id"] ?: c.key] = r.memoryId; s.log += "Erinnerung angelegt: ${m["id"] ?: c.key}" }
                else -> s.log += "Erinnerung nicht angelegt (${m["id"]}): $r"
            }
        }
        sc.openThreads.forEachIndexed { i, t ->
            val text = t["content"].orEmpty()
            s.flow.insert(
                ChatEventStore.Event(
                    id = "setup-$i", characterId = cid.value, conversationId = s.conversationId,
                    type = when (t["kind"]) { "plan" -> ChatEventStore.Type.PLAN; "appointment" -> ChatEventStore.Type.APPOINTMENT; else -> ChatEventStore.Type.OPEN_QUESTION },
                    summary = text, terms = TextNormalizer.terms(text),
                    occursAt = t["due_days_ago"]?.toLongOrNull()?.let { s.now - it * 24 * ConsistencyRunner.HOUR },
                    precision = if (t["due_days_ago"] != null) ChatEventStore.Precision.DAY else ChatEventStore.Precision.NONE,
                    recordedAt = s.now - 7 * 24 * ConsistencyRunner.HOUR, participants = "", sourceMessageId = "setup-$i",
                    origin = if (t["origin"] == "user_stated") ChatEventStore.Origin.USER_STATED else ChatEventStore.Origin.CHARACTER_STATED,
                    confidence = 0.8, status = ChatEventStore.Status.OPEN,
                ),
            )
            s.log += "Offener Punkt angelegt: setup-$i"
        }
        val lines = mutableListOf<String>()
        sc.beliefs.forEach { b ->
            val content = b["content"].orEmpty()
            lines += when (b["kind"]) {
                "interpretation" -> "Deine bisherige Deutung (eine Vermutung, keine Tatsache; du darfst sie mit guten Gründen ändern): $content."
                else -> "Deine eigene Haltung (du vertrittst sie, kannst sie aber mit guten Gründen überdenken): $content."
            }
        }
        sc.concerns.forEach { c ->
            val content = c["content"].orEmpty()
            lines += when (c["kind"]) {
                "desire" -> "Du wünschst dir: $content."
                "fear" -> "Du hast Angst: $content."
                "conflict" -> "Du bist hin- und hergerissen ($content) und hast dich noch nicht entschieden."
                else -> "Dich beschäftigt: $content."
            }
        }
        if (lines.isNotEmpty()) s.log += "Überzeugungen/innere Konflikte als Promptzeilen: ${lines.size}"
        return lines
    }

    private fun restart(s: Session) {
        database.close(s.db)
        s.db = database.open()
        Schema.migrate(s.db)
        s.bind()
        s.now += 3 * ConsistencyRunner.HOUR
        s.windowStart = 0
        s.afterRestart = true
        s.log += "Neustart: Datenbank geschlossen und neu geöffnet, Uhr +3 h, Verlauf aus der Datenbank"
    }

    private suspend fun turn(s: Session, text: String, prelude: Boolean, extraLines: List<String>) {
        val f = s.figure
        val c = f.character
        val settings = c.settings
        val cid = s.id(f)
        val conv = s.conversationId
        val kind = s.scenario.kind
        val n = s.records.size + 1
        s.now += ConsistencyRunner.STEP
        val userAt = s.now
        val switches = TurnMemory.Switches(remember = true, diary = true, learning = false)
        val sampling = SamplingParams.CHAT_DEFAULT.let { it.copy(seed = s.seed, temperature = FigureSwitches.temperature(settings, it.temperature)) }
        // Verlauf wie im Chat aus der Datenbank (übersteht den Neustart).
        val history = s.chat.messages(conv).map { m -> ChatMessage(if (m.role == "USER") ChatRole.USER else ChatRole.VERA, m.text) }
        val userMsgId = "u-${s.seed}-$n"
        TurnMemory.learn(s.memory, cid, text, conv, userMsgId, kind, escalated = false, switches = switches, diary = s.diary)
        val recall = TurnMemory.recall(s.memory, s.diary, s.style, cid, text, kind, switches)
        val flowOn = kind == ConversationKind.COMPANION
        val flowInput = ChatFlow.Input(cid, conv, userMsgId, text, userAt, s.lastAt, eventsAllowed = flowOn, zone = ConsistencyRunner.FLOW_ZONE)
        val turnLines = if (!flowOn) emptyList() else {
            val before = ChatFlow.before(s.flow, flowInput)
            before.lines + StyleController.lines(
                StyleController.Input(
                    answers = s.previousAnswers.takeLast(RepeatGuard.WINDOW),
                    userText = text,
                    intent = before.intent,
                    questions = StyleController.Questions.of(settings.single("sprache.fragen")),
                    fixedLength = settings.single("sprache.laenge") != null,
                ),
            )
        }
        val compiled = ProfileCompiler.compile(settings, ProfileCompiler.Context(userMessage = text, roleplay = kind == ConversationKind.ROLEPLAY))
        s.chat.appendMessage(conv, "USER", text, userMsgId)
        val r = turns.run(
            requestId = "dlg-${s.scenario.id}-${s.seed}-$n",
            kind = kind,
            userMessage = text,
            history = history.drop(s.windowStart),
            sampling = sampling,
            knownFacts = recall.knownFacts + recall.diaryLines,
            character = ConsistencyRunner.brief(c),
            promptBuilder = promptBuilder,
            characterLines = compiled.lines + extraLines,
            characterStyle = compiled.style.let { CharacterStyle(it.tone, it.emojis, it.questions, it.length, it.thoughts, it.thoughtsOff) },
            userAddress = c.userAddress ?: ConsistencyScripts.TEST_USER_NAME,
            userGender = de.vera.ai.prompt.UserGender.MALE,
            turnLines = turnLines,
        )
        s.windowStart += r.droppedMessages
        val answerAt = userAt + ConsistencyRunner.ANSWER_DELAY
        s.chat.appendMessage(conv, "ASSISTANT", r.answer, "a-${s.seed}-$n")
        if (flowOn && r.error == null) ChatFlow.after(s.flow, flowInput, "a-${s.seed}-$n", r.answer, answerAt)
        s.lastAt = answerAt
        s.previousAnswers += r.answer
        s.records += TurnRecord(n, prelude, f.key, s.afterRestart, r, recall.knownFacts, turnLines)
    }

    private fun finish(s: Session, skipped: List<String>, aborted: String?): SeedRun {
        val story = s.memoryIds.mapValues { (_, id) -> s.memory.byId(id)?.content.orEmpty() }
        val state = State(
            memoriesPrimary = s.memory.list(s.id(primary)).map { it.content },
            memoriesSecond = s.memory.list(s.id(second)).map { it.content },
            storyMemories = story,
            openEventsPrimary = ChatEventStore(s.db).open(s.id(primary)).map { it.summary },
        )
        val checks = DialogueChecks.evaluate(s.scenario, s.records.filter { !it.prelude }, state, s.scenario.memories)
        return SeedRun(s.seed, s.records.toList(), skipped, s.log.toList(), checks, aborted)
    }

    companion object {
        const val REPORT_TYPE = "vera_dialogue"
        // 2: Phase 3 (Chat-Aufbau, Vorbereitungen, Prüfungen im Lauf)
        const val REPORT_VERSION = 2

        fun report(context: RunContext, runs: List<Pair<DialogueScenario, List<SeedRun>>>, startedAt: String): JsonObject =
            buildJsonObject {
                put("type", REPORT_TYPE)
                put("version", REPORT_VERSION)
                put("started_at", startedAt)
                put(
                    "phase_note",
                    "Phase 3: Chat-Aufbau mit echter Figur (Livia, Figurwechsel zu Mara), Gedächtnis und Gesprächsfluss in einer " +
                        "Testdatenbank. Vorbereitungen, Vorlauf, Neustart (Datenbank neu geöffnet, Modell bleibt geladen) und Figurwechsel " +
                        "werden ausgeführt. Überzeugungen und innere Konflikte gibt es in der App nicht; sie stehen nur als Promptzeilen. " +
                        "Nicht enthalten: Beziehung, Tagesstimmung, Erwachsenenbereich.",
                )
                put("context", context.toJson())
                val all = runs.flatMap { (_, seedRuns) -> seedRuns.flatMap { it.checks } }.filter { it.verdict != DialogueChecks.Verdict.MANUAL }
                put("summary", buildJsonObject {
                    put("checks_pass", all.count { it.verdict == DialogueChecks.Verdict.PASS })
                    put("checks_fail", all.count { it.verdict == DialogueChecks.Verdict.FAIL })
                })
                put("scenarios", buildJsonArray {
                    runs.forEach { (s, seedRuns) ->
                        add(buildJsonObject {
                            put("id", s.id)
                            put("title", s.title)
                            put("kind", s.kind.name)
                            put("pass_rate", DialogueChecks.passRate(seedRuns.flatMap { it.checks })?.let { JsonPrimitive(it) } ?: JsonPrimitive(null as String?))
                            put("runs", buildJsonArray {
                                seedRuns.forEach { run ->
                                    add(buildJsonObject {
                                        put("seed", run.seed)
                                        run.aborted?.let { put("aborted", it) }
                                        put("setup_log", JsonArray(run.setupLog.map(::JsonPrimitive)))
                                        put("skipped_steps", JsonArray(run.skipped.map(::JsonPrimitive)))
                                        put("prelude_turns", run.turns.count { it.prelude })
                                        put("checks", buildJsonArray {
                                            run.checks.forEach { c ->
                                                add(buildJsonObject { put("id", c.id); put("label", c.label); put("verdict", c.verdict.name); put("detail", c.detail) })
                                            }
                                        })
                                        put("turns", buildJsonArray {
                                            run.main.forEach { t ->
                                                add(JsonObject(t.result.toJson() + mapOf(
                                                    "figure" to JsonPrimitive(t.figure),
                                                    "after_restart" to JsonPrimitive(t.afterRestart),
                                                    "known_facts" to JsonArray(t.knownFacts.map(::JsonPrimitive)),
                                                    "turn_lines" to JsonArray(t.turnLines.map(::JsonPrimitive)),
                                                )))
                                            }
                                        })
                                    })
                                }
                            })
                        })
                    }
                })
            }
    }
}
