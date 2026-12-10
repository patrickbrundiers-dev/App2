package de.vera.scenario

/**
 * Szenario 1.0 Paket 4 (Konzept §5, §7): Vorlagen und Prompt-Teile für ein laufendes erfundenes Treffen.
 *
 * Alles hier ist reiner Text ohne Android. Der Szenarioblock steht im Systemprompt und ändert sich nur, wenn ein neuer
 * Snapshot gespeichert wird (Präfix-Cache). Ereignisse kommen in den Zugkontext. Beide sind gedeckelt, damit der Verlauf
 * nicht verdrängt wird (Block ≤ [MAX_BLOCK_CHARS] ≈ 160 Token, Ereignisse ≤ [MAX_EVENT_CHARS] ≈ 80 Token).
 * Nichts davon trägt Nähe, Zustimmung oder Freigaben; die Prüfungen dafür liegen im Code (ScenarioGuards, AdultPolicy).
 */
object ScenarioPrompt {
    const val MAX_BLOCK_CHARS = 480
    const val MAX_EVENT_CHARS = 240
    const val MAX_EVENTS = 3

    /** Vorlage zum Start (Konzept §5): Titel, kurze neutrale Ausgangslage, zwei bis drei kleine Umgebungsdetails. */
    data class Template(val type: ScenarioType, val title: String, val setting: String, val details: List<String>)

    val TEMPLATES: List<Template> = listOf(
        Template(ScenarioType.CAFE, "Café-Treffen", ScenarioType.CAFE.defaultSetting, listOf("Regen am Fenster", "Duft von frischem Kaffee", "leise Musik im Hintergrund")),
        Template(ScenarioType.RESTAURANT, "Abendessen", ScenarioType.RESTAURANT.defaultSetting, listOf("Kerzenlicht auf dem Tisch", "Geklapper aus der Küche")),
        Template(ScenarioType.WALK, "Spaziergang", ScenarioType.WALK.defaultSetting, listOf("Laub unter den Schuhen", "ein Hund, der vorbeiläuft", "die Sonne kommt kurz heraus")),
        Template(ScenarioType.CITY, "Stadtbummel", ScenarioType.CITY.defaultSetting, listOf("ein Straßenmusiker", "ein kleiner Laden mit bunten Schaufenstern")),
        Template(ScenarioType.TRIP, "Ausflug", ScenarioType.TRIP.defaultSetting, listOf("Wind über den Feldern", "ein Picknickplatz am Wasser")),
        Template(ScenarioType.MOVIE_GAME_NIGHT, "Film- oder Spieleabend", ScenarioType.MOVIE_GAME_NIGHT.defaultSetting, listOf("eine Schüssel Popcorn", "eine Decke auf dem Sofa")),
        Template(ScenarioType.QUIET_EVENING, "Ruhiger Abend", ScenarioType.QUIET_EVENING.defaultSetting, listOf("gedimmtes Licht", "Tee, der langsam abkühlt")),
        Template(ScenarioType.FREE, "Eigenes Erlebnis", "", emptyList()),
    )

    fun template(type: ScenarioType): Template = TEMPLATES.first { it.type == type }

    /** Hinweis beim Start: fiktiv, keine Buchung, kein realer Ort. */
    const val FICTION_NOTICE = "Das ist eine erfundene Szene im Chat: kein echtes Treffen, keine Buchung, kein realer Ort."

    /**
     * Systemprompt-Teil für das laufende Treffen. [guardHit] = Alters- oder Familientreffer in den Szenariotexten: dann nur
     * Titel und Vorlage, keine Details aus dem Stand.
     */
    fun systemLines(s: Scenario, guardHit: Boolean = false): List<String> {
        val t = template(s.type)
        val lines = mutableListOf(
            "Ihr spielt gerade ein erfundenes gemeinsames Erlebnis: „${s.title}“ (${s.type.label}). " +
                "Es ist eine ausgedachte Szene im Chat, keine reale Begegnung. Sag nie, dass ihr euch wirklich trefft.",
        )
        if (!guardHit) {
            val setting = s.setting.ifBlank { s.type.defaultSetting }
            if (setting.isNotBlank()) lines += "Ausgangslage: ${setting.trim()}"
            val snap = s.snapshot
            if (snap.location.isNotBlank()) lines += "Ihr seid gerade: ${snap.location.trim()}"
            if (snap.situation.isNotBlank()) lines += "Zuletzt: ${snap.situation.trim()}"
            if (s.tone.isNotBlank()) lines += "Stimmung der Szene: ${s.tone.trim()}"
            if (snap.openPoints.isNotEmpty()) lines += "Noch offen: ${snap.openPoints.joinToString("; ")}"
        }
        if (t.details.isNotEmpty()) {
            lines += "Ab und zu, höchstens alle paar Nachrichten, ein kleines Detail der Umgebung, z. B. ${t.details.joinToString(", ")}."
        }
        lines += "Ihr seid ungefähr bei: ${s.phase.label}. Das ist ein Hinweis, kein Skript; lass die Szene natürlich weitergehen."
        return cap(lines, MAX_BLOCK_CHARS, keepFirst = 1, keepLast = 1)
    }

    /** Zugkontext: bis zu drei Ereignisse der Szene, als Fiktion markiert, unbestätigte als solche. */
    fun eventLines(events: List<Pair<String, Boolean>>): List<String> {
        val chosen = events.filter { it.first.isNotBlank() && ScenarioGuards.acceptable(it.first) }.takeLast(MAX_EVENTS)
        if (chosen.isEmpty()) return emptyList()
        val lines = listOf("Was in eurer erfundenen Szene schon passiert ist (nichts dazuerfinden):") +
            chosen.map { (text, confirmed) -> "- [FIKTION]${if (confirmed) "" else "[UNBESTÄTIGT]"} ${text.trim()}" }
        return cap(lines, MAX_EVENT_CHARS, keepFirst = 1, keepLast = 0)
    }

    const val MAX_SIDE_CHARS = 480

    /**
     * Drei Figuren Paket 3 (Konzept §4.4): eine verbundene Figur (z. B. Daniel in Maras Treffen) als Nebenfigur. Sie wird
     * von dieser Figur miterzählt, selten und kurz, und weiß nur [knows] (ihr eigenes weitergegebenes Wissen), nie die
     * privaten Nachrichten. Gedeckelt auf [MAX_SIDE_CHARS]. Leer, wenn kein Name.
     */
    fun sideCharacterLines(name: String, relation: String, short: String, knows: List<String>): List<String> {
        if (name.isBlank()) return emptyList()
        val who = listOf(relation.trim(), short.trim()).filter { it.isNotBlank() }.joinToString(", ")
        val lines = mutableListOf(
            "$name${if (who.isNotBlank()) " ($who)" else ""} kann als Nebenfigur vorkommen, nur wenn es zur Szene passt: selten, kurz, als „$name: …“. " +
                "Erfinde nicht, was $name tut, ohne dass es zur Szene passt.",
            "$name kennt eure privaten Nachrichten nicht und weiß nur, was $name in der Szene selbst sieht oder hört" +
                if (knows.isEmpty()) "." else ", dazu:",
        )
        knows.take(3).forEach { lines += "- ${it.trim()}" }
        return cap(lines, MAX_SIDE_CHARS, keepFirst = 2, keepLast = 0)
    }

    /** Snapshot-Auftrag mit den Phasen der Vorlage (damit das Modell eine passende Phase nennt). */
    fun snapshotInstruction(type: ScenarioType): String =
        SnapshotParser.INSTRUCTION.replace("(Anfang, Mittendrin oder Abschluss)", "(eins von: ${type.phases.joinToString(", ") { it.label }})")

    /**
     * Kürzt von hinten, die ersten [keepFirst] und letzten [keepLast] Zeilen bleiben (Rahmen und Phase). Reihenfolge
     * bleibt. Einzelne zu lange Zeilen werden abgeschnitten.
     */
    internal fun cap(lines: List<String>, maxChars: Int, keepFirst: Int, keepLast: Int): List<String> {
        val out = lines.map { if (it.length > maxChars / 2) it.take(maxChars / 2 - 1).trimEnd() + "…" else it }.toMutableList()
        fun total() = out.sumOf { it.length + 1 }
        while (total() > maxChars && out.size > keepFirst + keepLast) out.removeAt(out.size - 1 - keepLast)
        return out
    }
}
