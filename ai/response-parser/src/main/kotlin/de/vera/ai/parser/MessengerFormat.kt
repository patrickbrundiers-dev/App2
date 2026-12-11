package de.vera.ai.parser

/**
 * Messenger-Chatgefühl (docs/MESSENGER_GEFUEHL_PHASE1.md, ADR-056). Reine Anzeige-Logik: Gespeichert bleibt pro Zug eine
 * Nachricht; hier wird sie für die Anzeige in kurze Blasen geteilt (M1), Satzanfänge werden beim Register „Chat“
 * kleingeschrieben (M4), und die Emoji-Reaktion auf deine Nachricht wird aus ihrer Antwort abgeleitet (M3).
 * Kein Modellaufruf, kein Speicher, deterministisch.
 */
object MessengerFormat {

    /** Höchstens so viele Blasen; was darüber hinausgeht, kommt in die letzte. */
    const val MAX_BUBBLES = 4
    /** Ab so vielen Wörtern teilt das Netz eine Antwort ohne Leerzeile an Satzgrenzen. */
    const val SPLIT_WORDS = 25

    private val BLANK_LINE = Regex("""\n[ \t]*\n+""")
    private val EMOJI = Regex(HumanStyle.EMOJI_UNIT)

    /**
     * Teilt eine Antwort in Blasen. Zuerst an Leerzeilen (so schreibt das Modell im Messenger-Format). Steht keine
     * Leerzeile drin, die Antwort ist aber lang, teilt [fallback] an Satzgrenzen in Blasen zu höchstens zwei Sätzen.
     * Während des Streamens ([streaming]) nur an Leerzeilen, damit Sätze nicht zwischen Blasen springen.
     */
    fun bubbles(text: String, streaming: Boolean = false): List<String> {
        val t = text.trim()
        if (t.isEmpty()) return listOf(text)
        val parts = t.split(BLANK_LINE).map { it.trim() }.filter { it.isNotEmpty() }
        val split = if (parts.size == 1 && !streaming) fallback(parts[0]) else parts
        return cap(split)
    }

    private fun cap(parts: List<String>): List<String> =
        if (parts.size <= MAX_BUBBLES) parts
        else parts.take(MAX_BUBBLES - 1) + parts.drop(MAX_BUBBLES - 1).joinToString(" ")

    /** Abkürzungen, nach denen kein Satz endet. */
    private val ABBREV = setOf("z", "b", "bzw", "ca", "usw", "evtl", "ggf", "d", "h", "u", "a", "vgl", "dr", "nr", "str", "etc", "inkl", "max", "min", "mind")

    /**
     * Netz für Antworten ohne Leerzeile: an Satzgrenzen teilen, je Blase höchstens zwei Sätze. Emojis hinter dem
     * Satzzeichen bleiben beim Satz. Handlungen in *Sternchen* und Gedanken in ((Klammern)) werden nie geteilt
     * (dann bleibt die Antwort eine Blase, außer an Leerzeilen).
     */
    fun fallback(text: String): List<String> {
        if (words(text) <= SPLIT_WORDS || '*' in text || "((" in text) return listOf(text)
        val sentences = sentences(text)
        if (sentences.size < 3) return listOf(text)
        return sentences.chunked(2).map { it.joinToString(" ") }
    }

    /** Sätze mit ihren Satzzeichen und nachfolgenden Emojis. */
    fun sentences(text: String): List<String> {
        val out = mutableListOf<String>()
        val end = Regex("""[.!?…]+(?:[ \t]*${HumanStyle.EMOJI_UNIT})*(?=\s+\S|\s*$)""")
        var start = 0
        for (m in end.findAll(text)) {
            val before = text.substring(start, m.range.first)
            val lastWord = before.trimEnd().substringAfterLast(' ').lowercase().trimEnd('.')
            // „z. B.“, „ca.“, Zahlen wie „3.“: kein Satzende.
            if (m.value.startsWith(".") && (lastWord in ABBREV || lastWord.all { it.isDigit() } && lastWord.isNotEmpty())) continue
            val s = text.substring(start, m.range.last + 1).trim()
            if (s.isNotEmpty()) out += s
            start = m.range.last + 1
        }
        text.substring(start).trim().takeIf { it.isNotEmpty() }?.let { out += it }
        return out
    }

    private fun words(text: String) = text.split(Regex("\\s+")).count { w -> w.any(Char::isLetterOrDigit) }

    /**
     * Wörter, die am Satzanfang kleingeschrieben werden dürfen (M4). Bewusst nur Funktions- und Gesprächswörter:
     * Substantive bleiben groß („Haare“, „Nacken“), weil die App sie nicht sicher erkennt.
     */
    val LOWER_WORDS: Set<String> = setOf(
        "ich", "du", "wir", "ihr", "mir", "mich", "dir", "dich", "uns", "euch", "es", "man",
        "und", "aber", "oder", "also", "denn", "doch", "dann", "weil", "wenn", "ob", "dass", "sonst", "trotzdem",
        "ok", "okay", "ja", "jaa", "nein", "nee", "nö", "naja", "na", "ha", "haha", "hehe", "hm", "hmm", "hmmm", "oh", "ohh", "ach", "ah", "och", "ups", "oops", "wow", "boah", "hey", "hi", "hallo", "huch", "pff", "tja", "aww", "oha",
        "sag", "sagt", "komm", "lass", "frag", "guck", "schau", "gib", "geb", "hab", "habe", "bin", "bist", "ist", "war", "wär", "wäre", "kann", "kannst", "will", "willst", "darf", "darfst", "muss", "musst", "soll", "sollst", "würde", "würdest", "hätte", "hättest", "mach", "mache", "macht", "weiß", "glaub", "glaube", "find", "finde", "dacht", "dachte", "stimmt", "klingt",
        "jetzt", "gerade", "grad", "eben", "erst", "schon", "noch", "nur", "auch", "so", "ganz", "echt", "klar", "gut", "mal", "ehrlich", "egal", "vielleicht", "bestimmt", "irgendwie", "eigentlich", "übrigens", "apropos", "genau", "danke", "bitte", "sorry", "nicht", "kein", "keine", "nie", "immer", "manchmal", "heute", "morgen", "gestern", "gleich", "bald", "hier", "da", "dort",
        "das", "der", "die", "dem", "den", "ein", "eine", "einen", "einem", "mein", "meine", "dein", "deine", "unser", "unsere",
        "was", "wer", "wie", "wo", "wann", "warum", "wieso", "weshalb", "woher", "wohin",
        "im", "am", "zum", "zur", "in", "mit", "bei", "nach", "von", "für", "auf", "um", "seit", "ab", "vor", "über", "ohne",
    )

    /** Satzanfang: Textbeginn, nach Satzzeichen (mit Emojis), nach einem Emoji allein („verraten's 😏 aber“), nach Handlung oder Gedanke, neue Zeile. */
    private val SENTENCE_START = Regex(
        """(^|(?:[.!?…]+(?:[ \t]*${HumanStyle.EMOJI_UNIT})*|(?:[ \t]*${HumanStyle.EMOJI_UNIT})+|\)\)|(?<=\S)\*)[ \t]+|\n[ \t]*)(\p{Lu}\p{Ll}*)(?=[^\p{L}]|$)""",
    )

    /**
     * Register „Chat“: Satzanfänge klein, aber nur bei Wörtern aus [LOWER_WORDS], die nur am Anfang großgeschrieben sind.
     * Alles in *Handlung* oder ((Gedanken)) bleibt, wie es ist. Ändert keine Wörter, nur den ersten Buchstaben.
     */
    fun lowerStarts(text: String): String {
        val protectedRanges = Regex("""\*[^*\n]*\*|\(\([^)]*\)\)""").findAll(text).map { it.range }.toList()
        return SENTENCE_START.replace(text) { m ->
            val word = m.groupValues[2]
            val at = m.groups[2]!!.range.first
            if (word.lowercase() in LOWER_WORDS && protectedRanges.none { at in it }) m.groupValues[1] + word.lowercase() else m.value
        }
    }

    /** Reaktionen, die die Figur an deine Nachricht hängen darf (M3). */
    val REACTIONS: List<String> = listOf("😏", "😂", "🤣", "😅", "🥹", "😍", "🥰", "❤️", "🙈", "👀", "😮", "😉", "😁", "😊", "🤭", "😳", "🫶", "👍", "😢", "🫂")
    /** Nur, wenn bei dieser Figur gerade Flirt erlaubt ist. */
    val FLIRT_REACTIONS: List<String> = listOf("😈", "🔥", "😘", "💋", "🥵")

    /**
     * Emoji-Reaktion der Figur auf deine Nachricht, abgeleitet aus ihrer fertigen Antwort: das erste Emoji daraus, das
     * eine Reaktion sein darf. Nicht bei jeder Nachricht (fest über [messageId], damit es nach dem Neustart gleich bleibt),
     * nie bei ernsten Themen, nie wenn die Figur keine Emojis benutzt.
     */
    fun reaction(reply: String, messageId: String, flirtAllowed: Boolean, emojisOff: Boolean, serious: Boolean): String? {
        if (emojisOff || serious || reply.isBlank()) return null
        val allowed = if (flirtAllowed) REACTIONS + FLIRT_REACTIONS else REACTIONS
        val pick = EMOJI.findAll(reply).map { it.value.normalizeEmoji() }.firstOrNull { e -> allowed.any { it.normalizeEmoji() == e } } ?: return null
        // Etwa drei von vier Antworten mit passendem Emoji bekommen eine Reaktion (nicht jede, sonst wirkt es mechanisch).
        if (Math.floorMod(messageId.hashCode(), 4) == 0) return null
        return allowed.first { it.normalizeEmoji() == pick }
    }

    private fun String.normalizeEmoji() = replace("️", "")
}
