package de.vera.ai.parser

/**
 * Innere Gedanken der Figur (Szenario 1.1 §15.2): `((…))` im Antworttext. Das sind fiktive Gedanken der Figur, nie
 * Überlegungen des Modells (die entfernt schon der ThinkingFilter der Engine). Diese Prüfung im Code entfernt Gedanken,
 * die zu lang sind, zu viele, nach Modell-Überlegungen klingen oder in einem ernsten Moment stehen.
 * Ein Gedanke ist nie die einzige Antwort: bleibt sonst nichts übrig, bleibt der Text unverändert.
 */
object ThoughtGuard {
    const val MAX_CHARS = 200
    const val MAX_PER_ANSWER = 2

    private val THOUGHT = Regex("""\(\((.*?)\)\)""", RegexOption.DOT_MATCHES_ALL)
    private val META = Regex(
        """anweisung|\bregeln?\b|system ?prompt|\bprompt|sprachmodell|\bmodell\b|\bki\b|künstliche intelligenz|richtlinie|sicherheitsprüf|""" +
            """\btoken|meine antwort|ich sollte antworten|ich muss antworten|der nutzer|die nutzerin|\buser\b|assistent""",
        RegexOption.IGNORE_CASE,
    )

    /** Gedanke ist erlaubt (Länge, Inhalt). */
    fun acceptable(thought: String): Boolean {
        val t = thought.trim()
        return t.isNotEmpty() && t.length <= MAX_CHARS && !META.containsMatchIn(t)
    }

    /** Gibt den Text mit höchstens [MAX_PER_ANSWER] zulässigen Gedanken zurück; [allowThoughts] = false entfernt alle. */
    fun clean(text: String, allowThoughts: Boolean = true): String {
        if (!text.contains("((")) return text
        var kept = 0
        val out = THOUGHT.replace(text) { m ->
            if (allowThoughts && kept < MAX_PER_ANSWER && acceptable(m.groupValues[1])) { kept++; m.value } else ""
        }
        val tidy = out.replace(Regex("[ \\t]{2,}"), " ").replace(Regex("\\n{3,}"), "\n\n").trim()
        val rest = THOUGHT.replace(tidy, "").trim()
        return if (rest.isEmpty()) text else tidy
    }
}
