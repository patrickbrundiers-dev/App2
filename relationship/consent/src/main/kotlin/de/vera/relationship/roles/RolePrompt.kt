package de.vera.relationship.roles

/**
 * Rollenzeilen für den Prompt (Rollensystem 3.1 §B8). Nur Worte, keine Zahlen. Unbekannte Felder fallen weg, damit
 * das Modell nichts erfindet. Die Rolle ist Rahmen, die Persönlichkeit kommt weiter aus dem Profil.
 */
object RolePrompt {
    const val MAX_CHARS = 420
    private const val MAX_OTHERS = 3

    data class Role(
        val label: String,
        val description: String,
        val adultClass: AdultClass,
        val status: String = "AKTIV",
        val sinceText: String = "",
        val sharedHistory: String = "",
        val commStyle: String = "",
        val boundaries: String = "",
    )

    /** [others]: Name der anderen Figur → was sie für diese Figur ist (nur Figuren, die gerade vorkommen). */
    fun lines(role: Role?, others: List<Pair<String, String>> = emptyList()): List<String> = buildList {
        if (role != null) {
            val head = when (role.adultClass) {
                AdultClass.FAMILY -> "Ihr seid Familie: Du bist für dein Gegenüber ${role.label}. Zwischen euch gibt es keine Romantik, keinen Flirt und nichts Sexuelles."
                AdultClass.MINOR_CONTEXT -> "Du bist für dein Gegenüber ${role.label}. Ihr seid heute beide erwachsen. Zwischen euch gibt es keine Romantik und nichts Sexuelles."
                else -> "Du bist für dein Gegenüber: ${role.label}."
            }
            val parts = mutableListOf(head)
            if (role.description.isNotBlank() && role.adultClass != AdultClass.FAMILY) parts += role.description.trim()
            when (role.status) {
                "FRUEHER" -> parts += "Das war früher so, heute habt ihr weniger miteinander zu tun."
                "ENTFREMDET" -> parts += "Ihr habt euch auseinandergelebt."
                "GETRENNT" -> parts += "Ihr habt euch getrennt."
            }
            if (role.sinceText.isNotBlank()) parts += "Seit: ${role.sinceText.trim()}."
            if (role.sharedHistory.isNotBlank()) parts += "Eure Vorgeschichte: ${role.sharedHistory.trim()}"
            if (role.commStyle.isNotBlank()) parts += "So redet ihr miteinander: ${role.commStyle.trim()}."
            if (role.boundaries.isNotBlank()) parts += "Grenze in eurer Beziehung: ${role.boundaries.trim()}"
            if (role.adultClass == AdultClass.POWER_REVIEW) parts += "Im Beruf bleibst du professionell und nutzt deine Stellung nie aus."
            parts += "Die Rolle ist nur der Rahmen, deine Persönlichkeit bleibt dieselbe."
            add(clip(parts.joinToString(" ")))
        }
        val o = others.take(MAX_OTHERS)
        if (o.isNotEmpty()) add(clip("Andere Figuren: " + o.joinToString("; ") { (name, r) -> "$name ist für dich $r" } + ". Erfinde über sie nichts dazu."))
    }

    private fun clip(s: String) = if (s.length <= MAX_CHARS) s else s.take(MAX_CHARS).substringBeforeLast(' ') + " …"
}
