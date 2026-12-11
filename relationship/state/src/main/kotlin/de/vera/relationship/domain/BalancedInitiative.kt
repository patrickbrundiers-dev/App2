package de.vera.relationship.domain

import de.vera.scenario.ScenarioType

/**
 * Szenario 1.0 Paket 3 (Konzept §6): ausgewogene Eigeninitiative im Handy-Chat.
 *
 * Höchstens eine Initiative je Antwort, gewählt aus: an ein pausiertes oder beendetes erfundenes Treffen erinnern
 * ([Kind.SCENE_CALLBACK]), ein fiktives Treffen vorschlagen ([Kind.ACTIVITY_IDEA]) oder ein eigenes Thema einbringen
 * ([Kind.OWN_TOPIC]). Offene Versprechen bleiben beim [InitiativePlanner] (wie bisher); wählt der eines, gibt es hier
 * nichts, damit es bei einer Initiative bleibt.
 *
 * Reine Regeln ohne Android: Die Stärke kommt aus vorhandenen Profilwerten (`eigen.vorschlaege`, `eigen.themen`,
 * `eigen.initiative`), ungesetzt = ausgewogen. Nichts davon ändert die Ausgabe des ProfileCompiler. Das Ergebnis ist
 * eine Zeile für den Zugkontext, kein fertiger Text, und nie romantisch gerahmt, außer Romantik ist erlaubt.
 */
object BalancedInitiative {
    enum class Kind { SCENE_CALLBACK, ACTIVITY_IDEA, OWN_TOPIC }
    enum class Strength { RESERVED, BALANCED, ACTIVE }

    const val DAY = 24 * 60 * 60 * 1000L

    /** Ein pausiertes oder beendetes Treffen, an das erinnert werden darf. */
    data class SceneRef(val id: String, val title: String, val type: ScenarioType, val updatedAt: Long)

    /**
     * Initiative-Gedächtnis je Figur (SharedPreferences `vera_initiative`, Konzept §6). Zähler und Zeitpunkte,
     * keine Texte aus dem Gespräch.
     */
    data class Memory(
        val replies: Int = 0,
        val userMessages: Int = 0,
        val lastInitiativeReply: Int = NEVER,
        val lastKind: Kind? = null,
        val lastActivityAt: Long = 0L,
        val lastActivityUserMsg: Int = 0,
        val lastOwnTopicReply: Int = 0,
        val declinedAt: Long = 0L,
        val templateAt: Map<ScenarioType, Long> = emptyMap(),
        val calledBack: Map<String, Long> = emptyMap(),
    ) {
        fun encode(): String = buildList {
            add("v1"); add("$replies"); add("$userMessages"); add("$lastInitiativeReply"); add(lastKind?.name ?: "-")
            add("$lastActivityAt"); add("$lastActivityUserMsg"); add("$lastOwnTopicReply"); add("$declinedAt")
            add(templateAt.entries.joinToString(",") { "${it.key.name}=${it.value}" })
            add(calledBack.entries.joinToString(",") { "${it.key.filter(Char::isLetterOrDigit)}=${it.value}" })
        }.joinToString("|")

        companion object {
            const val NEVER = -1_000_000

            /** Unlesbares oder älteres Format → leeres Gedächtnis (nie ein Absturz, nie erfundene Werte). */
            fun decode(s: String?): Memory {
                val p = s?.split("|") ?: return Memory()
                if (p.size != 11 || p[0] != "v1") return Memory()
                return runCatching {
                    Memory(
                        p[1].toInt(), p[2].toInt(), p[3].toInt(), p[4].takeIf { it != "-" }?.let { Kind.valueOf(it) },
                        p[5].toLong(), p[6].toInt(), p[7].toInt(), p[8].toLong(),
                        pairs(p[9]).mapNotNull { (k, v) -> runCatching { ScenarioType.valueOf(k) to v }.getOrNull() }.toMap(),
                        pairs(p[10]).toMap(),
                    )
                }.getOrDefault(Memory())
            }

            private fun pairs(s: String): List<Pair<String, Long>> = s.split(",").filter { "=" in it }.mapNotNull {
                val (k, v) = it.split("=", limit = 2); v.toLongOrNull()?.let { n -> k to n }
            }
        }
    }

    data class Input(
        val userText: String,
        val now: Long,
        val hour: Int,
        val gapDays: Long,
        val memory: Memory,
        /** Ernster Moment ([SeriousTurn]), schließt offenen Konflikt ein. */
        val serious: Boolean,
        val sadMood: Boolean = false,
        /** Läuft gerade ein Treffen oder eine 18+-Szene, ist das kein Handy-Chat: keine Initiative. */
        val meetupActive: Boolean = false,
        val adultSceneActive: Boolean = false,
        /** Hat der [InitiativePlanner] schon ein offenes Versprechen gewählt? Dann bleibt es bei dem. */
        val promiseChosen: Boolean = false,
        val scenes: List<SceneRef> = emptyList(),
        val interests: List<String> = emptyList(),
        val vorschlaege: String? = null,
        val themen: String? = null,
        /** `eigen.initiative`: leer = ungesetzt = alle Arten (ausgewogen). */
        val initiativeKinds: List<String> = emptyList(),
        val romanceAllowed: Boolean = false,
    )

    data class Initiative(val kind: Kind, val line: String, val template: ScenarioType? = null, val sceneId: String? = null)

    // ------------------------------------------------------------------ Stärke und Budget

    fun activityStrength(v: String?) = when (v) { "selten" -> Strength.RESERVED; "haeufig" -> Strength.ACTIVE; else -> Strength.BALANCED }
    fun topicStrength(v: String?) = when (v) { "niedrig" -> Strength.RESERVED; "hoch" -> Strength.ACTIVE; else -> Strength.BALANCED }

    /** Mindestabstand in Nutzernachrichten zwischen zwei Treffen-Vorschlägen (ausgewogen 20, halbiert/verdoppelt). */
    fun activityGap(s: Strength) = when (s) { Strength.RESERVED -> 40; Strength.BALANCED -> 20; Strength.ACTIVE -> 10 }
    /** Höchstens ein Treffen-Vorschlag je Zeitraum; die Obergrenze „einer je Tag“ bleibt auch bei „aktiv“. */
    fun activityDays(s: Strength) = when (s) { Strength.RESERVED -> 2; else -> 1 }
    /** Eigenes Thema höchstens jede n-te Antwort. */
    fun topicGap(s: Strength) = when (s) { Strength.RESERVED -> 12; Strength.BALANCED -> 6; Strength.ACTIVE -> 3 }

    const val SAME_TEMPLATE_DAYS = 7
    const val DECLINE_PAUSE_DAYS = 3
    const val CALLBACK_PAUSE_DAYS = 3

    private val DECLINE = Regex(
        """(^|\b)(nein|nö|nee|keine lust|kein bock|lieber nicht|nicht heute|heute nicht|ein andermal|vielleicht später|grad nicht|gerade nicht|keine zeit)(\b|$)""",
        RegexOption.IGNORE_CASE,
    )

    // ------------------------------------------------------------------ Gedächtnis fortschreiben

    /**
     * Vor dem Planen: Nutzernachricht zählen. War die letzte Antwort ein Treffen-Vorschlag und lehnt die Nachricht ab,
     * gilt eine Pause von [DECLINE_PAUSE_DAYS] Tagen für Vorschläge.
     */
    fun onUserMessage(m: Memory, userText: String, now: Long): Memory {
        val declined = m.lastKind == Kind.ACTIVITY_IDEA && m.lastInitiativeReply == m.replies && DECLINE.containsMatchIn(userText)
        return m.copy(userMessages = m.userMessages + 1, declinedAt = if (declined) now else m.declinedAt)
    }

    /**
     * Die Vorlage, die die Figur in ihrer letzten Antwort vorgeschlagen hat, oder null. Nur gültig, solange seit dem
     * Vorschlag keine weitere Antwort kam (vor [onUserMessage] aufrufen).
     */
    fun pendingSuggestion(m: Memory): ScenarioType? {
        if (m.lastKind != Kind.ACTIVITY_IDEA || m.lastInitiativeReply != m.replies) return null
        return m.templateAt.entries.firstOrNull { it.value == m.lastActivityAt }?.key
    }

    /** Läuft gerade die Pause nach einem Nein? Dann fragt die Figur auch nicht von sich aus nach einem Treffen. */
    fun inDeclinePause(m: Memory, now: Long): Boolean = now - m.declinedAt < DECLINE_PAUSE_DAYS * DAY

    /** Nach einer fertigen Antwort: Antwort zählen und, falls eine Initiative angeboten wurde, sie vermerken. */
    fun onReply(m: Memory, offered: Initiative?, now: Long): Memory {
        val r = m.replies + 1
        if (offered == null) return m.copy(replies = r)
        return when (offered.kind) {
            Kind.ACTIVITY_IDEA -> m.copy(
                replies = r, lastInitiativeReply = r, lastKind = offered.kind, lastActivityAt = now, lastActivityUserMsg = m.userMessages,
                templateAt = offered.template?.let { m.templateAt + (it to now) } ?: m.templateAt,
            )
            Kind.OWN_TOPIC -> m.copy(replies = r, lastInitiativeReply = r, lastKind = offered.kind, lastOwnTopicReply = r)
            Kind.SCENE_CALLBACK -> m.copy(
                replies = r, lastInitiativeReply = r, lastKind = offered.kind,
                calledBack = offered.sceneId?.let { (m.calledBack + (it.filter(Char::isLetterOrDigit) to now)).entries.sortedByDescending { e -> e.value }.take(10).associate { e -> e.key to e.value } } ?: m.calledBack,
            )
        }
    }

    // ------------------------------------------------------------------ Planen

    /** Gründe, warum gerade gar keine Initiative passt (Konzept §6 „Nie Initiative, wenn“). */
    fun blocked(i: Input): Boolean =
        i.serious || i.sadMood || i.meetupActive || i.adultSceneActive || i.promiseChosen ||
            // Die letzte Antwort war schon eine Initiative: einmal Luft lassen.
            i.memory.lastInitiativeReply == i.memory.replies ||
            // Stellt das Gegenüber selbst eine Frage, wird sie beantwortet, nicht übergangen.
            '?' in i.userText

    fun plan(i: Input): Initiative? {
        if (blocked(i)) return null
        val kinds = allowedKinds(i.initiativeKinds)
        if (Kind.SCENE_CALLBACK in kinds) callback(i)?.let { return it }
        if (Kind.ACTIVITY_IDEA in kinds) activity(i)?.let { return it }
        if (Kind.OWN_TOPIC in kinds) ownTopic(i)?.let { return it }
        return null
    }

    fun allowedKinds(values: List<String>): Set<Kind> {
        if (values.isEmpty()) return Kind.entries.toSet()
        return buildSet {
            if ("vorschlaege" in values) add(Kind.ACTIVITY_IDEA)
            if ("erinnert" in values) add(Kind.SCENE_CALLBACK)
            if ("weiter" in values) add(Kind.OWN_TOPIC)
        }
    }

    private fun callback(i: Input): Initiative? {
        val words = words(i.userText)
        val fresh = i.scenes.filter { s -> i.now - (i.memory.calledBack[s.id.filter(Char::isLetterOrDigit)] ?: 0L) >= CALLBACK_PAUSE_DAYS * DAY }
        val touched = fresh.firstOrNull { s -> words(s.title + " " + s.type.label).any { it in words } }
        val scene = touched ?: fresh.takeIf { i.gapDays >= 1 }?.maxByOrNull { it.updatedAt } ?: return null
        return Initiative(
            Kind.SCENE_CALLBACK,
            "Wenn es gerade passt, erinnere beiläufig an eure erfundene Geschichte „${scene.title.take(60)}“ " +
                "(fiktiv, nicht wirklich passiert) und frag, ob ihr sie irgendwann weiterspielen wollt. Ein Satz, kein Drängen.",
            sceneId = scene.id,
        )
    }

    private fun activity(i: Input): Initiative? {
        val m = i.memory
        val s = activityStrength(i.vorschlaege)
        if (i.now - m.declinedAt < DECLINE_PAUSE_DAYS * DAY) return null
        if (i.now - m.lastActivityAt < activityDays(s) * DAY) return null
        if (m.userMessages - m.lastActivityUserMsg < activityGap(s)) return null
        val evening = i.hour >= 18 || i.hour < 5
        val pool = if (evening) listOf(ScenarioType.MOVIE_GAME_NIGHT, ScenarioType.QUIET_EVENING, ScenarioType.RESTAURANT, ScenarioType.WALK)
        else listOf(ScenarioType.CAFE, ScenarioType.WALK, ScenarioType.CITY, ScenarioType.TRIP)
        val free = pool.filter { i.now - (m.templateAt[it] ?: 0L) >= SAME_TEMPLATE_DAYS * DAY }
        if (free.isEmpty()) return null
        val t = free[Math.floorMod(m.userMessages, free.size)]
        val frame = if (i.romanceAllowed) "" else " Ganz freundschaftlich, nicht romantisch."
        return Initiative(
            Kind.ACTIVITY_IDEA,
            "Wenn es gerade passt, schlag beiläufig ein gemeinsames erfundenes Erlebnis vor: ${t.label}. " +
                "Nur als Idee in einem Satz, kein Drängen, und ein Nein ist völlig in Ordnung. " +
                "Es wäre eine ausgedachte Szene im Chat, nie ein echtes Treffen.$frame",
            template = t,
        )
    }

    private fun ownTopic(i: Input): Initiative? {
        val m = i.memory
        if (m.replies + 1 - m.lastOwnTopicReply < topicGap(topicStrength(i.themen))) return null
        // Ab und zu, nicht bei jeder Gelegenheit: nur wenn das Gegenüber gerade wenig vorgibt (kurze Nachricht).
        if (i.userText.trim().length > 120) return null
        val topic = i.interests.takeIf { it.isNotEmpty() }?.let { it[Math.floorMod(m.replies, it.size)] }
        val line = if (topic != null) "Wenn es passt, bring von dir aus kurz etwas zu deinem Interesse „${topic.take(40)}“ ein, in ein bis zwei Sätzen, dann wieder beim Gegenüber."
        else "Wenn es passt, erzähl von dir aus kurz eine kleine Begebenheit aus deinem Tag, in ein bis zwei Sätzen, dann wieder beim Gegenüber."
        return Initiative(Kind.OWN_TOPIC, line)
    }

    private val STOP = setOf("gemeinsam", "einen", "eine", "eurer", "unser", "unsere", "abend", "heute", "morgen")
    private fun words(s: String): Set<String> =
        s.lowercase().split(Regex("[^\\p{L}]+")).filter { it.length >= 4 && it !in STOP }.toSet()
}

/**
 * Benachrichtigungen ohne Druck (Konzept §6): vorbereitete Texte laufen zur Laufzeit durch [AntiManipulation].
 * Ein Treffer heißt: neutrale Vorlage statt des Modelltexts.
 */
object NotificationGuard {
    fun safe(text: String?): String? = text?.takeIf { it.isNotBlank() && AntiManipulation.isClean(it) }
}
