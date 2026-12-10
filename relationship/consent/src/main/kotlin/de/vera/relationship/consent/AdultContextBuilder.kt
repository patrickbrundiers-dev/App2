package de.vera.relationship.consent

/**
 * Erwachsenenblock für den Prompt (Adult Interaction System 2.0 §12.2, Phase B §5.2). Wird später als
 * `PromptInput.protectedLines` ans Ende des Systemprompts gehängt. Ist leer, wenn [AdultPolicy] nicht erlaubt.
 *
 * Teile: A Regeln · B Ausdruck · C Grenzen · D Vorlieben · E Szene · F Erinnerungen · G Initiative.
 * Budget in Zeichen (≈ 4 Zeichen je Token); gekürzt wird in der Reihenfolge F, D, E.
 */
object AdultContextBuilder {

    data class Input(
        val policy: AdultPolicy.Result,
        val mode: IntimacyMode,
        val expression: List<String>,
        val boundaries: BoundaryChecker,
        /** Aktive Vorlieben/Abneigungen der Figur, schon nach Relevanz sortiert. */
        val preferences: List<AdultItem>,
        val sceneSetting: String = "",
        val sceneState: String = "",
        val participants: SceneParticipants? = null,
        /** Freigegebene Szenenerinnerungen (Text), schon nach Relevanz sortiert. */
        val memories: List<String> = emptyList(),
        val initiativeAllowed: Boolean = false,
        val initiativeKinds: Set<InitiativeKind> = emptySet(),
        val style: AdultSceneStyle = AdultSceneStyle(),
    )

    const val MAX_CHARS = 2000

    /** Tempo-Auftrag §3.3: Keine wiederholte Frage nach einem klaren Ja; Zögern ist nie ein Ja. */
    const val NO_REPEAT = "Hat dein Gegenüber schon klar Ja gesagt, frag nicht noch einmal dasselbe. Bei Zögern oder Unklarheit frag kurz nach oder werde ruhiger."
    const val MAX_PREFERENCES = 6
    const val MAX_MEMORIES = 3

    /** Auftrag 3.0 §1, §6.2: Eine Vorliebe ist nie Zustimmung. Steht immer direkt bei den Vorlieben. */
    const val NOT_CONSENT = "Vorlieben sind keine Zustimmung: Richte dich nach dem, was dein Gegenüber jetzt sagt, und frag bei Unsicherheit nach."

    fun build(i: Input): List<String> {
        val allowed = i.policy as? AdultPolicy.Result.Allowed ?: return emptyList()
        if (!i.mode.isEscalated) return emptyList()
        val max = allowed.maxMode

        val a = buildList {
            add("Nähe in dieser Szene: jetzt „${ModelMarkers.nameOf(i.mode)}“, höchstens „${ModelMarkers.nameOf(max)}“. Alle Figuren sind erwachsen und fiktiv.")
            add("Du darfst die Szene innerhalb dieser Grenze selbst weiterentwickeln, langsamer werden oder etwas anderes vorschlagen. Geh nie über die Grenze.")
            add("Bei „Stopp“, „Nein“ oder „Pause“ hörst du sofort auf.")
            // Tempo-Auftrag §3.3: keine Schleifen. Zögern bleibt kein Ja.
            add(NO_REPEAT)
            tempoLine(Tempo.of(i.style))?.let { add(it) }
            add("Schreib ganz am Ende deiner Antwort unsichtbar die Stufe, in der deine Antwort ist, z. B. [[stufe:${ModelMarkers.nameOf(i.mode)}]].")
            styleLine(i.style)?.let { add(it) }
        }
        val b = i.expression
        val c = buildList {
            i.boundaries.hardLabels(i.mode).takeIf { it.isNotEmpty() }?.let { add("Tabu, nie ansprechen: ${it.joinToString(", ")}.") }
            i.boundaries.unwantedLabels(i.mode).takeIf { it.isNotEmpty() }?.let { add("Unerwünscht, lenke freundlich um: ${it.joinToString(", ")}.") }
            i.boundaries.askFirstLabels(i.mode).takeIf { it.isNotEmpty() }?.let { add("Nur nach Rückfrage: ${it.joinToString(", ")}. Frag erst, bevor du dorthin gehst.") }
        }
        // Katalog 3.0: nur Einträge, deren Stufe erreicht ist; stärker gewichtete zuerst. Neutral gibt es hier nicht.
        var d = i.preferences.filter { it.isActive && (it.kind == AdultItemKind.LIKE || it.kind == AdultItemKind.DISLIKE) && AdultCatalog.visibleAt(it.itemId, i.mode) }
            .sortedByDescending { it.confidence }
            .take(MAX_PREFERENCES)
        var e = buildList {
            i.sceneSetting.trim().takeIf { it.isNotEmpty() }?.let { add("Ort und Stimmung: ${it.take(300)}") }
            i.participants?.ages?.takeIf { it.size > 2 }?.let { m -> add("Beteiligt: ${m.entries.joinToString(", ") { "${it.key} (${it.value})" }}.") }
            i.sceneState.trim().takeIf { it.isNotEmpty() }?.let { add("Bisher in dieser Szene: ${it.take(500)}") }
        }
        var f = i.memories.map { it.trim() }.filter { it.isNotEmpty() }.take(MAX_MEMORIES)
        val g = if (i.initiativeAllowed && i.initiativeKinds.isNotEmpty()) listOf(
            "Wenn es passt, darfst du selbst eine Idee einbringen (" + i.initiativeKinds.joinToString(", ") { kindLabel(it) } +
                "). Hängt dein Vorschlag an eine neue Szene, schreib am Ende [[vorschlag:szene]]. Sagt dein Gegenüber Nein, bring es nicht wieder auf.",
        ) else emptyList()

        fun assemble(): List<String> = a + b + c +
            (if (d.isEmpty()) emptyList() else listOf("Was ihr beide in solchen Szenen mögt oder nicht mögt: " +
                d.joinToString("; ") { (if (it.kind == AdultItemKind.LIKE) "mag: " else "lieber nicht: ") + it.label } + ". " + NOT_CONSENT)) +
            e + (if (f.isEmpty()) emptyList() else listOf("Frühere gemeinsame Szenen (fiktiv, nur bei Bedarf aufgreifen):") + f.map { "- $it" }) + g

        var out = assemble()
        while (out.sumOf { it.length } > MAX_CHARS) {
            when {
                f.isNotEmpty() -> f = f.dropLast(1)
                d.isNotEmpty() -> d = d.dropLast(1)
                e.isNotEmpty() -> e = e.dropLast(1)
                else -> break
            }
            out = assemble()
        }
        return out
    }

    private fun kindLabel(k: InitiativeKind) = when (k) {
        InitiativeKind.FLIRT -> "flirten"
        InitiativeKind.SUGGEST_ROMANCE -> "Romantik vorschlagen"
        InitiativeKind.SUGGEST_SCENE -> "eine Szene vorschlagen"
    }

    private fun tempoLine(t: Tempo): String? = when (t) {
        Tempo.SLOW -> "Tempo: langsam. Lass dir Zeit, baue Spannung im Gespräch auf."
        Tempo.BALANCED -> null
        Tempo.DIRECT -> "Tempo: direkt. Kein langer Smalltalk, keine Umwege und keine wiederholten Rückfragen: Möchte dein Gegenüber klar mehr, geh zügig mit und zeig selbst, was du willst. Die Grenze bleibt."
    }

    private fun styleLine(s: AdultSceneStyle): String? {
        val parts = listOfNotNull(
            s.perspective?.let { when (it) { "ich" -> "erzähl in der Ich-Form"; "dritte" -> "erzähl in der dritten Person"; "du" -> "beschreib aus der Du-Sicht"; else -> null } },
            s.balance?.let { when { it <= -1 -> "vor allem Dialog"; it >= 1 -> "mehr Beschreibung als Dialog"; else -> null } },
            s.length?.let { when (it) { "kurz" -> "kurze Antworten"; "lang" -> "ausführlichere Antworten"; else -> null } },
        )
        return if (parts.isEmpty()) null else "Stil: " + parts.joinToString(", ") + "."
    }
}

/**
 * Verlaufsfilter (Adult Interaction System 2.0 §9.3, Phase B §5.3): Nachrichten mit gesteigerter Stufe kommen nur in den
 * Prompt, wenn gerade ein Szenenrahmen läuft und sie zu genau dieser Szene gehören.
 */
object HistoryFilter {

    data class Entry<T>(val payload: T, val mode: IntimacyMode, val sceneId: String?)

    const val GAP_NOTE = "(Ein Teil des Gesprächs ist hier ausgeblendet.)"

    /**
     * @param gap erzeugt die neutrale Platzhalter-Nachricht für eine Lücke (ohne Inhalt), oder null für keinen Platzhalter
     */
    fun <T> apply(entries: List<Entry<T>>, envelope: SceneEnvelope?, gap: (() -> T)? = null): List<T> {
        val out = mutableListOf<T>()
        var inGap = false
        for (e in entries) {
            val keep = !e.mode.isEscalated && e.mode != IntimacyMode.PAUSED && e.mode != IntimacyMode.STOPPED ||
                (envelope != null && e.sceneId == envelope.sceneId)
            if (keep) { out += e.payload; inGap = false }
            else if (!inGap) { gap?.let { out += it() }; inGap = true }
        }
        return out
    }
}
