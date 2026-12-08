package de.vera.memory

import de.vera.core.model.CharacterId

/**
 * Regelbasierte Erkennung von Erinnerungskandidaten aus Nachrichten des Gegenübers (Detailplan §5.1):
 * ausdrückliche Angaben, Vorlieben, Korrekturen, „merk dir“, „vergiss“. Kein Sprachmodell.
 * Im Zweifel wird nichts gespeichert: Fragen, Konjunktive und Verneinungen werden übersprungen.
 *
 * Nur für Alltag und Begleitung. Im Rollenspiel sagt das Gegenüber Dinge über seine Rolle, nicht über
 * sich selbst; daraus werden nie reale Angaben (Phase A §5, CHECK USER_REAL).
 */
object FactExtractor {

    data class Result(val candidates: List<MemoryCandidate>, val forget: List<String>)

    private const val V = """([\p{L}\p{N}][\p{L}\p{N} .'\-]{0,58}?)"""
    private const val END = """\s*(?:$|[.!,;]|\s+(?:und|aber|weil|denn|doch|oder)\s)"""
    private val opt = setOf(RegexOption.IGNORE_CASE)

    private data class Rule(val regex: Regex, val build: (MatchResult) -> Triple<String, String, MemoryType>?, val importance: Double = 0.6)

    private val CORRECTION = Regex("""^\s*(nein|falsch|stimmt nicht|das stimmt nicht|nicht ganz|eigentlich|korrektur)\b""", opt)
    private val HYPOTHETICAL = Regex("""\b(wenn|falls|würde|wäre|hätte|vielleicht|angenommen|stell dir vor)\b""", opt)
    private val SENTENCE_SPLIT = Regex("""(?<=[.!?])\s+|\n+""")

    private fun clean(v: String): String = v.trim().trimEnd('.', '!', ',', ';').replace(Regex("\\s+"), " ")

    private val RULES = listOf(
        Rule(Regex("""\b(?:ich hei(?:ß|ss)e|mein name ist|nenn mich)\s+$V$END""", opt), { m ->
            val name = clean(m.groupValues[1]).split(' ').take(2).joinToString(" ").replaceFirstChar { it.uppercase() }
            Triple("user.name", "Dein Gegenüber heißt $name.", MemoryType.FACT)
        }, importance = 0.95),
        Rule(Regex("""\bmeine?\s+lieblings(\p{L}{3,20})\s+(?:ist|sind|war)\s+(?:eindeutig\s+|definitiv\s+|übrigens\s+)?$V$END""", opt), { m ->
            val what = m.groupValues[1].lowercase()
            Triple("user.liebling.${TextNormalizer.key(what)}", "Lieblings$what deines Gegenübers: ${clean(m.groupValues[2])}.", MemoryType.PREFERENCE)
        }, importance = 0.7),
        Rule(Regex("""\bich (?:wohne|lebe)\s+(?:jetzt\s+|seit .{1,20}\s+)?(in|bei|im|am)\s+$V$END""", opt), { m ->
            Triple("user.wohnort", "Dein Gegenüber wohnt ${m.groupValues[1].lowercase()} ${clean(m.groupValues[2])}.", MemoryType.FACT)
        }, importance = 0.75),
        Rule(Regex("""\bich (?:arbeite als|bin von beruf|bin beruflich)\s+$V$END""", opt), { m ->
            Triple("user.beruf", "Beruf deines Gegenübers: ${clean(m.groupValues[1])}.", MemoryType.FACT)
        }, importance = 0.7),
        Rule(Regex("""\bich bin\s+(\d{2})(?:\s+jahre(?:\s+alt)?)?$END""", opt), { m ->
            val age = m.groupValues[1].toInt()
            if (age in 18..110) Triple("user.alter", "Dein Gegenüber ist $age Jahre alt.", MemoryType.FACT) else null
        }, importance = 0.6),
        Rule(Regex("""\bich habe (?:einen|eine|ein)\s+(hund|katze|kater|hasen|vogel|pferd)\s+(?:namens|der|die|das)\s+(?:hei(?:ß|ss)t\s+)?(\p{Lu}\p{L}{1,20})""", opt), { m ->
            Triple("user.haustier.${TextNormalizer.key(m.groupValues[2])}", "Dein Gegenüber hat ${articleFor(m.groupValues[1])} ${m.groupValues[1].lowercase()} namens ${m.groupValues[2]}.", MemoryType.FACT)
        }, importance = 0.7),
        Rule(Regex("""\bich (?:mag|liebe)\s+(?:kein(?:e|en)?)\s+$V$END""", opt), { m ->
            val v = clean(m.groupValues[1])
            Triple("user.mag_nicht.${TextNormalizer.key(v)}", "Dein Gegenüber mag kein(e) $v.", MemoryType.PREFERENCE)
        }),
        Rule(Regex("""\bich hasse\s+$V$END""", opt), { m ->
            val v = clean(m.groupValues[1])
            Triple("user.mag_nicht.${TextNormalizer.key(v)}", "Dein Gegenüber mag $v nicht.", MemoryType.PREFERENCE)
        }),
        Rule(Regex("""\bich (?:mag|liebe)\s+(?!dich\b|es\b|das\b|kein)$V$END""", opt), { m ->
            val v = clean(m.groupValues[1])
            if (v.split(' ').size > 5) null else Triple("user.mag.${TextNormalizer.key(v)}", "Dein Gegenüber mag $v.", MemoryType.PREFERENCE)
        }),
        Rule(Regex("""\bmerk(?:e)? dir[,:]?\s+(?:bitte[,:]?\s+)?(?:dass\s+)?(.{3,200})$""", opt), { m ->
            val v = clean(m.groupValues[1])
            Triple("user.notiz.${TextNormalizer.key(v).take(60)}", v.replaceFirstChar { it.uppercase() } + ".", MemoryType.FACT)
        }, importance = 0.8),
    )

    private fun articleFor(animal: String) = when (animal.lowercase()) { "katze" -> "eine"; "pferd" -> "ein"; else -> "einen" }

    private val FORGET = Regex("""\b(?:vergiss|lösch|lösche)\s+(?:bitte\s+)?(?:das\s+mit\s+|dass\s+|was ich über\s+)?(.{3,120}?)(?:\s+gesagt habe)?\s*(?:$|[.!])""", opt)
    private val FORGET_SELF = Regex("""\b(vergiss|lösch|lösche)\s+(bitte\s+)?(das|es|alles)\s*(?:$|[.!])""", opt)

    fun extract(
        characterId: CharacterId,
        text: String,
        sourceConversationId: String? = null,
        sourceMessageId: String? = null,
    ): Result {
        val candidates = mutableListOf<MemoryCandidate>()
        val forget = mutableListOf<String>()
        val isCorrection = CORRECTION.containsMatchIn(text)
        for (sentence in SENTENCE_SPLIT.split(text).map { it.trim() }.filter { it.isNotEmpty() }) {
            if (sentence.endsWith("?")) continue
            FORGET.find(sentence)?.let { m ->
                if (!FORGET_SELF.containsMatchIn(sentence)) forget += m.groupValues[1].trim()
                continue
            }
            if (HYPOTHETICAL.containsMatchIn(sentence)) continue
            for (rule in RULES) {
                val m = rule.regex.find(sentence) ?: continue
                // Verneinung direkt vor dem Verb („ich mag nicht …“ ist keine Vorliebe für etwas).
                val before = sentence.substring(0, m.range.first).lowercase()
                if (before.trimEnd().endsWith("nicht") || before.trimEnd().endsWith("nie")) continue
                val (key, content, type) = rule.build(m) ?: continue
                if (candidates.any { it.key == key }) continue
                candidates += MemoryCandidate(
                    characterId = characterId,
                    type = type,
                    scope = MemoryScope.USER_REAL,
                    content = content,
                    key = key,
                    sourceType = if (isCorrection) SourceType.USER_CORRECTION else SourceType.USER_EXPLICIT,
                    origin = MemoryOrigin.USER_STATED,
                    // Das Gegenüber hat es selbst gesagt; die Ansicht im Gedächtnis zeigt es trotzdem zur Prüfung.
                    confirmation = Confirmation.CONFIRMED,
                    confidence = if (isCorrection) 0.95 else 0.85,
                    importance = rule.importance,
                    sourceConversationId = sourceConversationId,
                    sourceMessageId = sourceMessageId,
                )
                break
            }
        }
        return Result(candidates, forget)
    }
}
