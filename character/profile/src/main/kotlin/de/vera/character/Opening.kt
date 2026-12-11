package de.vera.character

/**
 * Chat-Einstieg je Figur (Opening Message System 1.0, docs/CHAT_EINSTIEG.md): Intro (nur Profilseite), Startszene
 * (Erzähltext) und erste Nachricht. Reine Logik ohne Android, damit sie getestet werden kann.
 *
 * Grundsätze: Der Einstieg ist nie intim und löst nie den Erwachsenenbereich aus; er wird nicht als Erinnerung
 * gespeichert; er erscheint nur in einem leeren Gespräch (Startlogik in der App, Nachrichten-IDs mit [ID_PREFIX]).
 */
object Opening {
    /** Präfix der Nachrichten-IDs des Einstiegs. Daran erkennt die App, dass der Einstieg schon im Gespräch steht. */
    const val ID_PREFIX = "opening-"
    const val SCENE_PREFIX = "opening-scene-"
    const val MESSAGE_PREFIX = "opening-msg-"

    enum class Mode { FIXED, GENERATED }

    data class Plan(
        /** Startszene als Erzähltext (schon in *Sternchen*), oder null. */
        val scene: String?,
        /** Feste erste Nachricht (Platzhalter aufgelöst), oder null. */
        val message: String?,
        val sceneFirst: Boolean,
        val mode: Mode,
        /** Stil für den KI-Einstieg als Prompttext. */
        val style: String?,
        /** Nur beim allerersten Gespräch zeigen. */
        val onlyFirst: Boolean,
        /** Welche Variante (1–3); wird gemerkt, damit „zufällig“ nicht zweimal dieselbe nimmt. */
        val variant: Int = 1,
    ) {
        /** Wird überhaupt etwas eingefügt? */
        val isEmpty: Boolean get() = scene == null && message == null && mode == Mode.FIXED
        /** Soll eine erste Nachricht kommen (fest oder vom Modell)? */
        val wantsMessage: Boolean get() = message != null || mode == Mode.GENERATED
    }

    data class Intro(val title: String?, val text: String)

    fun intro(s: CharacterSettings, characterName: String, userName: String?): Intro? =
        s.single("einstieg.intro")?.let { Intro(s.single("einstieg.intro_titel")?.let { t -> resolve(t, characterName, userName) }, resolve(it, characterName, userName)) }

    /** Eine Einstiegsvariante (1 = Grundeinstieg, 2 und 3 = weitere). */
    data class Variant(val number: Int, val title: String?, val scene: String?, val message: String?)

    /** Aktive Varianten mit Inhalt. Variante 1 ist immer dabei, wenn sie Inhalt hat. */
    fun variants(s: CharacterSettings): List<Variant> = buildList {
        add(Variant(1, s.single("einstieg.titel"), s.single("einstieg.szene"), s.single("einstieg.nachricht")))
        for (n in 2..3) if (s.single("einstieg.v$n.aktiv") != "aus") add(Variant(n, s.single("einstieg.v$n.titel"), s.single("einstieg.v$n.szene"), s.single("einstieg.v$n.nachricht")))
    }.filter { it.scene != null || it.message != null }

    /**
     * Welche Variante diesmal kommt: „immer dieser“ = Variante 1 (sonst die erste mit Inhalt); „zufällig“ = nie dieselbe wie
     * [last], wenn es mehrere gibt. [random] liefert eine Zahl in 0 until n.
     */
    fun choose(s: CharacterSettings, last: Int?, random: (Int) -> Int): Variant? {
        val all = variants(s)
        if (all.isEmpty()) return null
        if (s.single("einstieg.auswahl") != "zufall" || all.size == 1) return all.first()
        val pool = all.filter { it.number != last }.ifEmpty { all }
        return pool[random(pool.size).coerceIn(0, pool.size - 1)]
    }

    /** Was beim Start eines leeren Gesprächs eingefügt wird. null = kein Einstieg eingerichtet. */
    fun plan(s: CharacterSettings, characterName: String, userName: String?, variant: Variant? = variants(s).firstOrNull()): Plan? {
        val sceneOn = s.single("einstieg.szene_an") != "aus"
        val messageOn = s.single("einstieg.nachricht_an") != "aus"
        val scene = variant?.scene?.takeIf { sceneOn }?.let { narration(resolve(it, characterName, userName)) }?.takeIf { it.isNotBlank() }
        val message = variant?.message?.takeIf { messageOn }?.let { resolve(it, characterName, userName) }?.takeIf { it.isNotBlank() }
        val mode = if (messageOn && s.single("einstieg.modus") == "ki") Mode.GENERATED else Mode.FIXED
        val style = s.single("einstieg.stil")?.let { Catalog.find("einstieg.stil")!!.option(it)?.prompt }
        val plan = Plan(scene, message, s.single("einstieg.szene_position") != "nach", mode, style, s.single("einstieg.wiederholen") == "einmal", variant?.number ?: 1)
        return plan.takeIf { !it.isEmpty }
    }

    private val PLACEHOLDER = Regex("""\{\{\s*([A-Za-zÄÖÜäöü_]+)\s*\}\}""")

    /**
     * Platzhalter auflösen: {{user}}/{{nutzer}} = Anrede des Nutzers (fehlt sie, „du“), {{character}}/{{char}}/{{figur}} = Name.
     * Unbekannte Platzhalter verschwinden, damit nie „{{…}}“ im Chat steht. Nichts wird ausgeführt.
     */
    fun resolve(text: String, characterName: String, userName: String?): String =
        PLACEHOLDER.replace(text) { m ->
            when (m.groupValues[1].lowercase()) {
                "user", "nutzer", "name" -> userName?.trim()?.takeIf { it.isNotEmpty() }
                    ?: if (text.substring(0, m.range.first).trimEnd().let { it.isEmpty() || it.last() in ".!?…\n*" }) "Du" else "du"
                "character", "char", "figur" -> characterName
                else -> ""
            }
        }.replace(Regex("[ \\t]{2,}"), " ").replace(Regex(" ([,.!?…])"), "$1").trim()

    /** Unbekannte Platzhalter im Text (für den Hinweis im Editor). */
    fun unknownPlaceholders(text: String): List<String> =
        PLACEHOLDER.findAll(text).map { it.groupValues[1] }.filter { it.lowercase() !in KNOWN }.distinct().toList()

    private val KNOWN = setOf("user", "nutzer", "name", "character", "char", "figur")

    /** Startszene als Erzähltext: jeder Absatz in *…* (VERA-Format für Handlung/Erzählung, ADR-023). */
    fun narration(text: String): String =
        text.split(Regex("\\n\\s*\\n")).map { p -> p.replace("*", "").replace(Regex("\\s*\\n\\s*"), " ").trim() }
            .filter { it.isNotEmpty() }.joinToString("\n\n") { "*$it*" }

    /** Prompt für den KI-Einstieg (lokales Modell). Szene und Stil geben den Rahmen vor; Erfundenes ist verboten. */
    /**
     * Rolle der Figur zum Nutzer aus dem Rollensystem. [label] = gewählte Rolle (null = keine gewählt, dann kein Rahmen);
     * [romanceBlocked] = Rolle, Freitext oder Familiengraph sperren Romantik (Familie, Schule/Kindheit).
     */
    data class RoleFrame(val label: String?, val romanceBlocked: Boolean)

    fun instruction(plan: Plan, knownBefore: Boolean, role: RoleFrame? = null): String = buildString {
        append("(Hinweis der App, nicht vom Gegenüber: Das Gespräch beginnt gerade. Schreib deine erste Nachricht an dein Gegenüber. ")
        plan.scene?.let { append("Ausgangssituation, bleib genau darin: ${it.replace("*", "")} ") }
        plan.style?.let { append("Stil: $it. ") }
        role?.label?.takeIf { it.isNotBlank() }?.let { append("Deine Rolle für dein Gegenüber: $it. Bleib in dieser Rolle. ") }
        if (role?.romanceBlocked == true) append("Diese Beziehung ist nicht romantisch: kein Flirt, keine Kosenamen, nichts Romantisches. ")
        append(if (knownBefore) "Ihr kennt euch schon; erfinde trotzdem keine konkreten gemeinsamen Erlebnisse. " else "Ihr kennt euch noch nicht; tu nicht so, als hättet ihr eine gemeinsame Vergangenheit. ")
        append("Ein bis drei Sätze, freundlich und nie intim, mit einem Anlass, auf den man antworten kann.)")
    }

    // ------------------------------------------------------------------ Hinweise im Editor

    enum class Level { INFO, WARNING }
    data class Hint(val level: Level, val text: String)

    private val INTIMATE = Regex("""\b(nackt|sex\w*|erot\w*|intim\w*|stöhn\w*|bett\s+mit|ausziehen|zieht\s+sich\s+aus)""", RegexOption.IGNORE_CASE)
    private val ROMANTIC = Regex("""\b(kuss|küss\w*|schatz|liebling|date|verliebt|flirt\w*)""", RegexOption.IGNORE_CASE)
    private val SHARED_PAST = Regex("""\b(wie immer|seit jahren|letztes mal|weißt du noch|wie früher|unser(e|em|en)? (erstes|letzter|letztes))""", RegexOption.IGNORE_CASE)

    /**
     * Erkennbare Widersprüche zwischen Einstieg und bestätigten Daten. Bestätigte Daten gehen vor; das ist nur ein
     * Hinweis. [romanceAllowed] = für diese Figur und global erlaubt; [knownBefore] = ihr kennt euch laut Beziehung/Steckbrief.
     */
    fun hints(s: CharacterSettings, romanceAllowed: Boolean, knownBefore: Boolean, role: RoleFrame? = null): List<Hint> {
        val texts = (listOfNotNull(s.single("einstieg.intro")) + variants(s).flatMap { listOfNotNull(it.scene, it.message) }).joinToString("\n")
        if (texts.isBlank()) return emptyList()
        return buildList {
            if (INTIMATE.containsMatchIn(texts)) add(Hint(Level.WARNING, "Der Einstieg klingt intim. Er bleibt immer im normalen Gespräch und schaltet nichts frei; Intimes gehört in den Erwachsenenbereich."))
            if (role?.romanceBlocked == true && ROMANTIC.containsMatchIn(texts)) add(Hint(Level.WARNING,
                "Der Einstieg ist romantisch, aber ihre Rolle" + (role.label?.let { " („$it“)" } ?: "") + " schließt Romantik aus. Sie bleibt in der Rolle und weicht aus."))
            else if (!romanceAllowed && ROMANTIC.containsMatchIn(texts)) add(Hint(Level.WARNING, "Der Einstieg ist romantisch, aber Romantik ist für sie aus. Sie wird darauf freundlich ausweichen."))
            if (!knownBefore && SHARED_PAST.containsMatchIn(texts)) add(Hint(Level.INFO, "Der Einstieg setzt eine gemeinsame Vergangenheit voraus. Unter „Beziehung“ steht noch nicht, dass ihr euch kennt."))
            unknownPlaceholders(texts).takeIf { it.isNotEmpty() }?.let { add(Hint(Level.INFO, "Unbekannte Platzhalter werden weggelassen: ${it.joinToString { p -> "{{$p}}" }}. Möglich sind {{user}} und {{character}}.")) }
            if (s.single("einstieg.modus") == "ki" && s.single("einstieg.nachricht") == null) add(Hint(Level.INFO, "Ohne eigenen Text gibt es keinen Ersatz, falls das Modell nicht geladen ist. Dann erscheint nur die Startszene."))
        }
    }
}
