package de.vera.conversation

/**
 * Lernen aus Korrekturen (Auftrag §10, Phase 3): nur Zähler je Figur, keine Texte. Eine einzelne Reaktion ändert nie
 * etwas; erst wiederholte, gleichgerichtete Fälle werden zur Vorliebe. Jederzeit löschbar (Übersicht „Gemeinsame Erlebnisse“).
 *
 * - Startest du direkt gestartete Treffen mehrmals gleich wieder ab (beenden/pausieren nach höchstens [QUICK_MESSAGES]
 *   eigenen Nachrichten), fragt VERA künftig lieber erst nach ([Bias.PREFER_ASK]).
 * - Sagst du auf Vorschläge und Rückfragen fast immer Ja, steigt VERA bei „Ich hätte Lust auf …“ direkt ein
 *   ([Bias.PREFER_DIRECT]).
 *
 * Die Schwellen sind Startwerte ([MIN_CASES], [QUICK_RATIO], [YES_RATIO]) und werden mit den Gerätedaten überprüft.
 */
object IntentLearning {

    enum class Bias { NONE, PREFER_ASK, PREFER_DIRECT }

    data class Memory(
        val autoStarts: Int = 0,
        val quickEnds: Int = 0,
        val yes: Int = 0,
        val no: Int = 0,
        /** Zuletzt direkt gestartetes Treffen (nur die ID), um ein schnelles Beenden zu erkennen. */
        val lastAutoId: String? = null,
    ) {
        fun encode(): String = listOf("v1", "$autoStarts", "$quickEnds", "$yes", "$no", lastAutoId?.filter { it.isLetterOrDigit() || it == '-' } ?: "-").joinToString("|")

        companion object {
            /** Unlesbar oder unbekanntes Format → leer (nie ein Absturz, nie erfundene Werte). */
            fun decode(s: String?): Memory {
                val p = s?.split("|") ?: return Memory()
                if (p.size != 6 || p[0] != "v1") return Memory()
                return runCatching { Memory(p[1].toInt(), p[2].toInt(), p[3].toInt(), p[4].toInt(), p[5].takeIf { it != "-" }) }.getOrDefault(Memory())
            }
        }
    }

    const val MIN_CASES = 3
    const val QUICK_RATIO = 0.5
    const val YES_RATIO = 0.75
    const val QUICK_MESSAGES = 2
    /** Zähler werden gedeckelt, damit alte Gewohnheiten neue Reaktionen nicht für immer überstimmen. */
    const val CAP = 20

    private fun cap(n: Int) = n.coerceAtMost(CAP)

    fun onAutoStart(m: Memory, meetupId: String) = m.copy(autoStarts = cap(m.autoStarts + 1), lastAutoId = meetupId)

    /** Treffen verlassen: zählt als schnelles Beenden, wenn es direkt gestartet war und du kaum geschrieben hast. */
    fun onMeetupLeft(m: Memory, meetupId: String, userMessages: Int): Memory {
        if (m.lastAutoId != meetupId) return m
        return m.copy(quickEnds = if (userMessages <= QUICK_MESSAGES) cap(m.quickEnds + 1) else m.quickEnds, lastAutoId = null)
    }

    fun onSuggestionAnswered(m: Memory, yes: Boolean) = if (yes) m.copy(yes = cap(m.yes + 1)) else m.copy(no = cap(m.no + 1))

    fun bias(m: Memory): Bias {
        if (m.autoStarts >= MIN_CASES && m.quickEnds >= MIN_CASES && m.quickEnds.toDouble() / m.autoStarts >= QUICK_RATIO) return Bias.PREFER_ASK
        val answered = m.yes + m.no
        if (m.yes >= MIN_CASES && answered > 0 && m.yes.toDouble() / answered >= YES_RATIO) return Bias.PREFER_DIRECT
        return Bias.NONE
    }

    /** Kurztext für die Übersicht, oder null, solange nichts gelernt ist. */
    fun describe(m: Memory): String? = when (bias(m)) {
        Bias.PREFER_ASK -> "Gelernt: Bei Erlebnis-Wünschen erst kurz nachfragen (du hast direkt gestartete Treffen mehrmals gleich beendet)."
        Bias.PREFER_DIRECT -> "Gelernt: Bei „Ich hätte Lust auf …“ direkt einsteigen (du sagst zu Vorschlägen fast immer Ja)."
        Bias.NONE -> null
    }
}
