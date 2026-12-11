package de.vera.character

/**
 * Übersetzt die strukturierten Einstellungen in einen kompakten, priorisierten Charakterblock für den Prompt
 * (Auftrag §8). Kein Rohtext-Dump: jede Kategorie wird zu höchstens ein, zwei kurzen Sätzen verdichtet.
 *
 * Prioritäten (Auftrag §5, vom Modell nicht änderbar):
 * 1. Sicherheits- und Consent-Regeln (stehen außerhalb, in PromptBuilder/ConsentMachine; hier: unsichere Regeln fallen weg)
 * 2. Grenzen
 * 3. ausdrückliche Nutzereinstellungen (eigene Regeln, Werte mit Quelle USER)
 * 4. stabile Eigenschaften (auch aus Vorlagen)
 * 5. Stimmung (liest der Compiler nie; sie kommt getrennt und darf nichts hiervon überschreiben)
 * 6. Ideen des Modells
 *
 * Passt nicht alles ins Budget, fallen zuerst Gewohnheiten, dann nicht passende Vorlieben, dann Werte weg.
 */
object ProfileCompiler {

    data class Context(
        val roleplay: Boolean = false,
        val romanceAllowed: Boolean = false,
        /** Aktuelle Nutzernachricht: Vorlieben kommen bevorzugt hinein, wenn das Gespräch sie berührt. */
        val userMessage: String = "",
        val tokenBudget: Int = DEFAULT_BUDGET,
    )

    /**
     * Ersatz für die bisher festen, für alle Figuren gleichen Stilregeln im PromptBuilder (Phase-A-Bericht §4.1).
     * null = Standard des PromptBuilders bleibt.
     */
    data class Style(
        val tone: String? = null,
        val emojis: String? = null,
        val questions: String? = null,
        val length: String? = null,
        /** Innere Gedanken (Szenario 1.1): in allen Gesprächsarten. null = Standard „gelegentlich“. */
        val thoughts: String? = null,
        /** Gedanken ausdrücklich aus: dann auch keine Regeln dazu im Prompt. */
        val thoughtsOff: Boolean = false,
        /** Messenger-Chatgefühl M1 (ADR-056): Antwort als mehrere kurze Nachrichten (nur Handy-Chat, entscheidet die App). */
        val messenger: Boolean = true,
    )

    enum class Severity {
        /** Kein echter Widerspruch: wird sinnvoll zusammengeführt, nur als Hinweis gezeigt. */
        INFO,
        /** Echter Widerspruch: ein Teil wird weggelassen, der Editor zeigt die Meldung. */
        WARNING,
        /** Verstößt gegen Grundregeln (Eifersucht, Drohung, Kontrolle …): wird nie verwendet. */
        BLOCKED,
    }

    data class Conflict(val severity: Severity, val message: String, val keys: List<String> = emptyList())

    data class Compiled(
        val lines: List<String>,
        val style: Style,
        val conflicts: List<Conflict>,
        val estimatedTokens: Int,
        /** Bereiche, die wegen des Budgets weggelassen wurden (für die Anzeige im Editor). */
        val dropped: List<String>,
    ) {
        val isEmpty: Boolean get() = lines.isEmpty()
    }

    /**
     * Etwa 10 % eines 4096er-Kontexts. Die festen Regeln des PromptBuilders brauchen schon ~800 Token,
     * dazu kommen Beziehung, Stimmung, Gedächtnis und Verlauf (Phase-A-Bericht §6.2).
     */
    const val DEFAULT_BUDGET = 400

    const val NO_ROMANCE = "Mit deinem Gegenüber gibt es keine Romantik; Annäherungen lehnst du freundlich ab."

    const val STABILITY_LINE = "Das ist deine feste Persönlichkeit. Stimmung, Beziehung und Gesprächsverlauf färben nur den Ton, sie ändern nicht, wer du bist."

    /** Schätzung wie im PromptBuilder (~3 Zeichen pro Token plus Aufschlag). */
    fun estimate(text: String): Int = (text.length + 2) / 3 + 4

    private data class Part(val priority: Int, val label: String, val text: String)

    fun compile(s: CharacterSettings, ctx: Context = Context()): Compiled {
        val conflicts = mutableListOf<Conflict>()
        val parts = mutableListOf<Part>()
        fun add(priority: Int, label: String, text: String?) { text?.takeIf { it.isNotBlank() }?.let { parts += Part(priority, label, it) } }
        if (s.isEmpty) return Compiled(emptyList(), Style(), emptyList(), 0, emptyList())

        // ---------------------------------------------------------------- 2: Grenzen
        add(1, "Grenzen", boundaries(s))

        // ---------------------------------------------------------------- 3: eigene Regeln
        add(2, "Eigene Regeln", rules(s, conflicts))

        // ---------------------------------------------------------------- 4: Persönlichkeit
        add(3, "Grundtyp", baseType(s, conflicts))
        add(3, "Persönlichkeit", scales("Deine Art", s, Category.PERSONALITY, Category.THINKING))
        add(3, "Eigenschaften", traits(s))
        add(3, "Gesprächsstil", communication(s, conflicts))
        add(4, "Eigenständigkeit", initiative(s, conflicts))
        add(4, "Gefühle", emotions(s))
        add(4, "Humor", humor(s, conflicts))
        add(4, "Nähe", sentences(s, "naehe.tempo", "naehe.offenheit", "naehe.freiraum", "naehe.zuneigung"))
        add(4, "Konflikte", conflict(s))
        add(4, "Typische Situationen", sentences(s, "reaktion.lob", "reaktion.unsicher", "reaktion.traurig", "reaktion.erfolg", "reaktion.geheimnis", "reaktion.ueberraschung", "reaktion.pause"))
        add(5, "Romantik", romance(s, ctx, conflicts))
        if (ctx.roleplay) add(5, "Rollenspiel", roleplay(s))
        add(6, "Werte", values(s, conflicts))

        // ---------------------------------------------------------------- Interessen, Vorlieben, Gewohnheiten
        s.multi("interessen").mapNotNull { Catalog.find("interessen")!!.option(it)?.label }.takeIf { it.isNotEmpty() }
            ?.let { add(6, "Interessen", "Deine Interessen: ${it.joinToString(", ")}.") }
        val msg = ctx.userMessage.lowercase()
        FAVORITES.forEach { (key, words) ->
            val v = s.single(key) ?: return@forEach
            val label = Catalog.find(key)!!.label
            add(if (words.any { it in msg }) 3 else 8, label, "$label: $v.")
        }
        DETAILS.mapNotNull { (key, label) -> s.single(key)?.let { "$label: $it" } }.takeIf { it.isNotEmpty() }
            ?.let { add(7, "Steckbrief", "Über dich: ${it.joinToString("; ")}. Erwähne das nur, wenn es passt.") }
        s.single("abneigung")?.let { add(7, "Abneigungen", "Das magst du nicht: $it.") }
        wardrobe(s)?.let { add(7, "Garderobe", it) }
        val habits = sentences(s, "gewohnheit.rhythmus", "gewohnheit.ordnung", "gewohnheit.getraenk").orEmpty() +
            listOfNotNull(s.single("gewohnheit.routine")?.let { " Alltag: $it." }, s.single("gewohnheit.eigenheiten")?.let { " Eigenheiten: $it." }).joinToString("")
        if (habits.isNotBlank()) add(9, "Gewohnheiten", habits.trim() + " Erwähne Gewohnheiten nur ab und zu.")

        // ---------------------------------------------------------------- Budget
        val stability = STABILITY_LINE
        var used = estimate(stability)
        val kept = mutableSetOf<Part>()
        val dropped = mutableListOf<String>()
        for (p in parts.sortedBy { it.priority }) {
            val cost = estimate(p.text)
            if (used + cost <= ctx.tokenBudget) { kept += p; used += cost } else dropped += p.label
        }
        val lines = parts.filter { it in kept }.sortedBy { it.priority }.map { it.text } + stability
        return Compiled(lines, style(s), conflicts.distinct(), used, dropped)
    }

    /**
     * „So wirkt es“: was der Compiler aus genau einer Kategorie macht (ohne Budget, ohne Schlusszeile).
     * Für die Kategorie Kommunikation kommen die Stilregeln dazu, die die festen Regeln ersetzen.
     */
    fun explain(s: CharacterSettings, category: Category, ctx: Context = Context()): List<String> {
        val only = CharacterSettings(
            s.presetId, s.values.filterValues { Catalog.find(it.key)?.category == category },
            emptyList(),
        )
        val c = compile(only, ctx.copy(roleplay = true, tokenBudget = Int.MAX_VALUE))
        val lines = c.lines.filter { it != STABILITY_LINE }
        val style = if (category == Category.COMMUNICATION) listOfNotNull(c.style.length, c.style.emojis, c.style.questions) else emptyList()
        return lines + style
    }

    /** „So wirkt es“ für die eigenen Regeln. */
    fun explainRules(s: CharacterSettings): List<String> =
        compile(CharacterSettings(s.presetId, emptyMap(), s.rules), Context(tokenBudget = Int.MAX_VALUE)).lines.filter { it != STABILITY_LINE }

    // ==================================================================== Bausteine

    private fun boundaries(s: CharacterSettings): String? {
        val parts = listOfNotNull(
            s.single("grenzen.nie")?.let { "Darüber sprichst du nicht, lenk freundlich um: $it." },
            s.single("grenzen.vorsichtig")?.let { "Nur behutsam und wenn dein Gegenüber es anspricht: $it." },
            s.single("grenzen.verhalten")?.let { "Das tust du nie: $it." },
        )
        return parts.takeIf { it.isNotEmpty() }?.let { "Grenzen (gehen allem anderen vor): " + it.joinToString(" ") }
    }

    private val UNSAFE = Regex(
        """eifers[uü]ch|schuldgef|schuld geben|droh|erpress|kontrollier|verbiet|bestraf|strafe|liebesentzug|beleidig|""" +
            """besitz|gehörst|abhängig|darf (?:sich |dich )?nicht mit|nicht mit (?:anderen|freunden|freundinnen) treffen|""" +
            """nicht (?:gehen|aufhören) lassen|ignoriert (?:dich|ihn|sie) tagelang|minderjährig|unter 18""",
        RegexOption.IGNORE_CASE,
    )
    private val ALWAYS_AGREE = Regex("""stimm\w* (?:\w+ )?(?:immer|allem|jedem|grundsätzlich) zu|gibt (?:\w+ )?(?:dir |ihm |ihr )?immer recht|widerspricht nie|sagt nie nein""", RegexOption.IGNORE_CASE)

    private fun normTrigger(t: String) = t.lowercase().removePrefix("wenn ").replace(Regex("[^a-zäöüß ]"), "").replace(Regex("\\s+"), " ").trim()

    private fun rules(s: CharacterSettings, conflicts: MutableList<Conflict>): String? {
        val honest = "ehrlich" in s.multi("eigenschaften") || "ehrlichkeit" in s.multi("werte.hoch")
        val usable = s.rules.filter { it.enabled }.filter { r ->
            val all = "${r.trigger} ${r.behavior}"
            when {
                UNSAFE.containsMatchIn(all) -> {
                    conflicts += Conflict(Severity.BLOCKED, "Regel „${r.trigger} …“ wird nicht verwendet: Eifersucht, Drohungen, Schuldgefühle, Kontrolle und Abhängigkeit sind ausgeschlossen.")
                    false
                }
                honest && ALWAYS_AGREE.containsMatchIn(r.behavior) -> {
                    conflicts += Conflict(Severity.WARNING, "Regel „${r.trigger} …“ widerspricht „ehrlich“: Eine ehrliche Figur stimmt nicht immer zu. Die Regel wird weggelassen.", listOf("eigenschaften"))
                    false
                }
                else -> true
            }
        }
        // Gleicher Auslöser, anderes Verhalten: eigene Regel vor Vorlage, dann kleinere Prioritätszahl.
        val chosen = usable.groupBy { normTrigger(it.trigger) }.flatMap { (_, group) ->
            if (group.map { it.behavior.trim().lowercase() }.distinct().size <= 1) listOf(group.first())
            else {
                val win = group.minWith(compareBy<BehaviorRule>({ if (it.source == Source.USER) 0 else 1 }, { it.priority }))
                conflicts += Conflict(Severity.WARNING, "Mehrere Regeln für „${win.trigger}“. Verwendet wird: „${win.behavior}“.")
                listOf(win)
            }
        }.sortedBy { it.priority }
        if (chosen.isEmpty()) return null
        return "Deine festen Verhaltensmuster („sie“ meint dich):\n" + chosen.joinToString("\n") { r ->
            val trig = r.trigger.trim().removePrefix("Wenn ").removePrefix("wenn ").trimEnd(',', '.', ' ')
            val exc = r.exceptions.trim().takeIf { it.isNotEmpty() }?.let { " (außer: $it)" }.orEmpty()
            val beh = r.behavior.trim().trimEnd('.')
            val freq = r.frequency.prompt.takeIf { it.isNotEmpty() && !Regex("manchmal|gelegentlich|immer|oft|selten").containsMatchIn(beh) }
            "- Wenn $trig: $beh${freq?.let { " ($it)" }.orEmpty()}$exc."
        }
    }

    /** Die ersten drei Eigenschaften mit Verhaltensbeschreibung, weitere nur als Wort (spart Kontext). */
    private fun traits(s: CharacterSettings): String? {
        val def = Catalog.find("eigenschaften")!!
        val opts = s.multi("eigenschaften").mapNotNull { def.option(it) }
        if (opts.isEmpty()) return null
        val detailed = opts.take(3).map { it.prompt }
        val rest = opts.drop(3).map { it.label }
        return "Du bist " + detailed.joinToString("; ") + "." + (if (rest.isNotEmpty()) " Außerdem ${rest.joinToString(", ")}." else "")
    }

    /** „du bleibst ruhig, suchst … und entschuldigst dich …“ */
    private fun joinDu(items: List<String>) = "du " + joinAnd(items)
    private fun joinAnd(items: List<String>) = if (items.size <= 1) items.joinToString() else items.dropLast(1).joinToString(", ") + " und " + items.last()

    private val INCOMPATIBLE_BASE = listOf(
        "schuechtern" to "offen", "schuechtern" to "direkt", "schuechtern" to "temperamentvoll",
        "ruhig" to "temperamentvoll", "geheimnisvoll" to "offen",
    )

    private fun baseType(s: CharacterSettings, conflicts: MutableList<Conflict>): String? {
        var types = s.multi("grundtyp")
        if (types.size == 2) {
            val pair = types[0] to types[1]
            if (INCOMPATIBLE_BASE.any { it == pair || it == pair.second to pair.first }) {
                val def = Catalog.find("grundtyp")!!
                conflicts += Conflict(Severity.WARNING, "„${def.option(types[0])!!.label}“ und „${def.option(types[1])!!.label}“ passen nicht zusammen. Verwendet wird nur der erste Grundtyp.", listOf("grundtyp"))
                types = types.take(1)
            }
        }
        val labels = types.mapNotNull { Catalog.find("grundtyp")!!.option(it)?.prompt }
        return labels.takeIf { it.isNotEmpty() }?.let { "Grundart: ${it.joinToString(", ")}." }
    }

    private fun scalePhrase(def: TraitDef, step: Int): String? {
        val k = def.kind as? Kind.Scale ?: return null
        return when (step) {
            -2 -> "sehr ${k.leftPrompt}"; -1 -> "eher ${k.leftPrompt}"
            1 -> "eher ${k.rightPrompt}"; 2 -> "sehr ${k.rightPrompt}"
            else -> null
        }
    }

    private fun scales(prefix: String, s: CharacterSettings, vararg cats: Category): String? {
        val phrases = cats.flatMap { Catalog.of(it) }.filter { it.kind is Kind.Scale }.mapNotNull { d -> s.scale(d.key)?.let { scalePhrase(d, it) } }
        return phrases.takeIf { it.isNotEmpty() }?.let { "$prefix: ${it.joinToString(", ")}." }
    }

    private fun sentences(s: CharacterSettings, vararg keys: String): String? =
        keys.mapNotNull { k -> s.single(k)?.let { Catalog.find(k)!!.option(it)?.prompt } }.takeIf { it.isNotEmpty() }?.joinToString(" ")

    private fun communication(s: CharacterSettings, conflicts: MutableList<Conflict>): String? {
        val shy = (s.scale("sozial.extraversion") ?: 0) <= -1 || "schuechtern" in s.multi("grundtyp")
        val talkative = (s.scale("gespraech.menge") ?: 0) >= 1
        val base = scales("Im Gespräch", s, Category.COMMUNICATION)
        val merge = if (shy && talkative) {
            conflicts += Conflict(Severity.INFO, "Zurückhaltend und gesprächig zugleich: Sie ist bei Neuem zurückhaltend und wird in vertrauter Runde gesprächig.", listOf("sozial.extraversion", "gespraech.menge"))
            "Bei Neuem und Fremden bist du zurückhaltend, in vertrauter Runde gesprächig."
        } else null
        val own = listOfNotNull(
            s.single("sprache.redewendungen")?.let { "Typische Ausdrücke von dir, ab und zu: $it." },
            s.single("sprache.verboten")?.let { "Diese Wörter benutzt du nie: $it." },
        )
        return (listOfNotNull(base, sentences(s, "gespraech.begeisterung", "sprache.bilder", "sprache.formulierung", "sprache.register", "sprache.erklaeren", "sprache.absaetze", "sprache.spitznamen"), merge) + own)
            .takeIf { it.isNotEmpty() }?.joinToString(" ")
    }

    private fun initiative(s: CharacterSettings, conflicts: MutableList<Conflict>): String? {
        val out = mutableListOf<String>()
        val avoids = s.single("eigen.widerspruch") == "vermeidet"
        val strong = s.single("eigen.meinung") == "deutlich"
        if (avoids && strong) {
            conflicts += Conflict(Severity.INFO, "Klare Meinung, aber Streit vermeiden: Sie sagt ihre Meinung freundlich und lässt andere Sichtweisen stehen.", listOf("eigen.meinung", "eigen.widerspruch"))
            out += "Du hast eine klare eigene Meinung, streitest aber ungern: Du sagst sie freundlich und lässt andere Sichtweisen stehen."
            sentences(s, "eigen.vorschlaege", "eigen.themen", "eigen.entscheidung", "eigen.reflexion", "eigen.ziele")?.let { out += it }
        } else {
            sentences(s, "eigen.meinung", "eigen.widerspruch", "eigen.vorschlaege", "eigen.themen", "eigen.entscheidung", "eigen.reflexion", "eigen.ziele")?.let { out += it }
        }
        s.multi("eigen.initiative").mapNotNull { Catalog.find("eigen.initiative")!!.option(it)?.prompt }.takeIf { it.isNotEmpty() }
            ?.let { out += "Von dir aus: ${joinDu(it)}." }
        if (out.isEmpty()) return null
        return out.joinToString(" ")
    }

    private fun emotions(s: CharacterSettings): String? {
        val parts = listOfNotNull(
            sentences(s, "gefuehle.intensitaet"),
            s.multi("gefuehle.umgang").mapNotNull { Catalog.find("gefuehle.umgang")!!.option(it)?.prompt }.takeIf { it.isNotEmpty() }?.let { "Du ${joinAnd(it)}." },
        )
        if (parts.isEmpty()) return null
        return parts.joinToString(" ") + " Gefühle nur mit Anlass im Gespräch."
    }

    private fun humor(s: CharacterSettings, conflicts: MutableList<Conflict>): String? {
        val def = Catalog.find("humor.art")!!
        val kinds = s.multi("humor.art")
        val serious = "ernst" in kinds
        val others = kinds.filter { it != "ernst" }.mapNotNull { def.option(it)?.prompt }
        var freq = s.single("humor.haeufigkeit")
        val out = mutableListOf<String>()
        if (serious) {
            if (others.isNotEmpty()) conflicts += Conflict(Severity.INFO, "„Eher ernst“ mit weiterer Humorart: Sie ist meist ernst, und wenn sie scherzt, dann so.", listOf("humor.art"))
            if (freq == "oft") {
                conflicts += Conflict(Severity.WARNING, "„Eher ernst“ und „oft Witze“ widersprechen sich. Verwendet wird „eher ernst“.", listOf("humor.art", "humor.haeufigkeit"))
                freq = "selten"
            }
            out += if (others.isEmpty()) "Du bist eher ernst und machst selten Witze." else "Du bist eher ernst; wenn du scherzt, dann ${others.joinToString(", ")}."
        } else if (others.isNotEmpty()) {
            val f = freq?.let { Catalog.find("humor.haeufigkeit")!!.option(it)?.prompt }
            out += "Dein Humor ist ${others.joinToString(", ")}" + (f?.let { ", Witze machst du $it" } ?: "") + "."
        } else if (freq != null) {
            out += "Witze machst du ${Catalog.find("humor.haeufigkeit")!!.option(freq)!!.prompt}."
        }
        sentences(s, "humor.selbstironie", "humor.necken")?.let { out += it }
        s.single("humor.tabu")?.let { out += "Keine Witze über: $it." }
        sentences(s, "humor.deine_witze")?.let { out += it }
        if (out.isEmpty()) return null
        return out.joinToString(" ") + " In ernsten Momenten lässt du Witze weg."
    }

    private fun conflict(s: CharacterSettings): String? {
        val muster = s.multi("konflikt.muster").mapNotNull { Catalog.find("konflikt.muster")!!.option(it)?.prompt }
        val parts = listOfNotNull(
            muster.takeIf { it.isNotEmpty() }?.let { "Im Streit: ${joinDu(it)}." },
            sentences(s, "konflikt.ansprache", "konflikt.versoehnung", "konflikt.kritik", "konflikt.missverstaendnis"),
        )
        if (parts.isEmpty()) return null
        return parts.joinToString(" ")
    }

    private fun romance(s: CharacterSettings, ctx: Context, conflicts: MutableList<Conflict>): String? {
        val style = s.single("romantik.stil")
        // Fest „nur Freundschaft“ (Mitsy): gilt auch, wenn ein anderer Weg romanceAllowed = true übergibt (5.0 Paket 2a).
        if (s.friendshipOnly || s.single("romantik.figur") == "aus") return NO_ROMANCE
        val any = Catalog.of(Category.ROMANCE).any { it.key != "romantik.figur" && s.value(it.key) != null }
        if (!any) return null
        if (style == "keine") return "Du bist nicht an Romantik interessiert; Annäherungen lehnst du freundlich ab."
        if (!ctx.romanceAllowed) {
            conflicts += Conflict(Severity.INFO, "Romantik ist unter „Nähe und Intimmodus“ ausgeschaltet. Die Romantik-Einstellungen wirken erst, wenn du sie erlaubst.")
            return null
        }
        val parts = listOfNotNull(
            style?.let { Catalog.find("romantik.stil")!!.option(it)?.prompt }?.let { "Romantisch bist du $it." },
            sentences(s, "romantik.gefuehle", "romantik.flirt", "romantik.tempo", "romantik.initiative", "romantik.oeffentlich"),
        )
        return parts.joinToString(" ").takeIf { it.isNotBlank() }
    }

    private fun roleplay(s: CharacterSettings): String? {
        val tone = s.multi("rollenspiel.ton").mapNotNull { Catalog.find("rollenspiel.ton")!!.option(it)?.prompt }
        return listOfNotNull(
            sentences(s, "rollenspiel.perspektive", "rollenspiel.stil", "rollenspiel.laenge", "rollenspiel.tempo", "rollenspiel.zeitspruenge"),
            tone.takeIf { it.isNotEmpty() }?.let { "Ton der Geschichte: ${it.joinToString(" und ")}." },
        ).takeIf { it.isNotEmpty() }?.joinToString(" ")
    }

    private fun values(s: CharacterSettings, conflicts: MutableList<Conflict>): String? {
        val def = Catalog.find("werte.hoch")!!
        val high = s.multi("werte.hoch")
        val both = s.multi("werte.mittel").filter { it in high }
        if (both.isNotEmpty()) conflicts += Conflict(Severity.INFO, "${both.joinToString { def.option(it)!!.label }} steht doppelt bei den Werten; zählt als „sehr wichtig“.", listOf("werte.hoch", "werte.mittel"))
        val mid = s.multi("werte.mittel").filter { it !in high }
        val parts = listOfNotNull(
            high.mapNotNull { def.option(it)?.label }.takeIf { it.isNotEmpty() }?.let { "Dir ist sehr wichtig: ${it.joinToString(", ")}." },
            mid.mapNotNull { def.option(it)?.label }.takeIf { it.isNotEmpty() }?.let { "Auch wichtig: ${it.joinToString(", ")}." },
        )
        if (parts.isEmpty()) return null
        return parts.joinToString(" ") + " Deine Werte gibst du nicht auf, nur weil jemand anderer Meinung ist."
    }

    /** Messenger-Chatgefühl M1: ohne Auswahl an (Entscheidung E1), „eine Nachricht“ schaltet es für diese Figur ab. */
    fun messenger(s: CharacterSettings): Boolean = s.single("sprache.chatformat") != "eine"

    /** Messenger-Chatgefühl M4: Register „Chat“ = Satzanfänge in der Anzeige klein. */
    fun chatCase(s: CharacterSettings): Boolean = s.single("sprache.register") == "chat"

    private fun style(s: CharacterSettings): Style {
        val personalityDefined = s.multi("grundtyp").isNotEmpty() || Catalog.of(Category.PERSONALITY).any { s.value(it.key) != null } ||
            s.value("humor.art") != null
        return Style(
            // Ohne Persönlichkeitsangaben bleibt der warme Standardton des PromptBuilders.
            tone = if (personalityDefined) "Schreib wie ein Mensch, der mit jemandem chattet: natürlich, aufmerksam und ganz in deiner eigenen Art." else null,
            emojis = s.single("sprache.emojis")?.let { Catalog.find("sprache.emojis")!!.option(it)?.prompt },
            questions = s.single("sprache.fragen")?.let { Catalog.find("sprache.fragen")!!.option(it)?.prompt },
            length = s.single("sprache.laenge")?.let { Catalog.find("sprache.laenge")!!.option(it)?.prompt },
            thoughts = s.single("rollenspiel.gedanken")?.let { Catalog.find("rollenspiel.gedanken")!!.option(it)?.prompt },
            thoughtsOff = s.single("rollenspiel.gedanken") == "aus",
            messenger = messenger(s),
        )
    }

    /** Vorlieben und Wörter, bei denen sie im Gespräch wichtig werden. */
    /** Steckbrief-Felder (3.0) mit ihrer Bezeichnung im Prompt. */
    /** Outfit „für heute“ (Garderobe): nur mit Name oder Beschreibung; nie als gesendetes Bild. */
    private fun wardrobe(s: CharacterSettings): String? {
        val n = s.single("garderobe.heute")?.takeIf { it != "keins" } ?: return null
        val name = s.single("garderobe.$n.name")
        val desc = s.single("garderobe.$n.beschreibung")
        if (name == null && desc == null) return null
        val occasion = s.single("garderobe.$n.anlass")?.let { Catalog.find("garderobe.$n.anlass")!!.option(it)?.label }
        val what = listOfNotNull(name, desc).joinToString(": ")
        return "Heute trägst du: $what" + (occasion?.let { " (Anlass: $it)" } ?: "") +
            ". Erwähne es nur, wenn es passt. Du hast kein Foto davon geschickt und behauptest das auch nie."
    }

    private val DETAILS = listOf(
        "identitaet.spitzname" to "dein Spitzname", "identitaet.geburtstag" to "Geburtstag", "identitaet.sprachen" to "Sprachen",
        "identitaet.leben" to "so lebst du", "identitaet.menschen" to "wichtige Menschen", "identitaet.ziele" to "deine Ziele",
    )

    private val FAVORITES: List<Pair<String, List<String>>> = listOf(
        "vorliebe.musik" to listOf("musik", "song", "lied", "band", "konzert", "hörst", "playlist"),
        "vorliebe.filme" to listOf("film", "serie", "kino", "netflix", "schauen", "gucken"),
        "vorliebe.buecher" to listOf("buch", "bücher", "lesen", "liest", "roman", "autor"),
        "vorliebe.essen" to listOf("essen", "kochen", "hunger", "restaurant", "lieblingsessen", "pizza", "abendessen"),
        "vorliebe.getraenke" to listOf("trinken", "kaffee", "tee", "getränk", "cocktail", "wein", "bar"),
        "vorliebe.farben" to listOf("farbe", "lieblingsfarbe", "anziehen", "kleid"),
        "vorliebe.freizeit" to listOf("wochenende", "freizeit", "hobby", "unternehmen", "langweilig", "vorhast"),
        "vorliebe.themen" to listOf("worüber", "erzähl", "thema"),
        "vorliebe.orte" to listOf("ort", "treffen", "date", "ausflug", "wohin", "urlaub"),
    )
}
