package de.vera.relationship.state

import de.vera.relationship.consent.IntimacyMode
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Beziehungsstufen (docs/BEZIEHUNGSSYSTEM.md §3, erweitert 2026-12-09 auf Wunsch Patrick: „Schritte deutlich erweitern
 * und vertiefen“). Schwellen: Vertrautheit, Vertrauen, Zuneigung (0..100) und Gesprächstage. [maxNearness] ist die
 * höchste Nähe-Stufe, die die Nähe-Leiste anbieten darf; einschalten muss sie trotzdem immer der Nutzer (Master §19).
 * Die Namen der alten sechs Stufen bleiben gleich (sie stehen so in der Datenbank).
 */
enum class Stage(
    val label: String,
    val familiarity: Int,
    val trust: Int,
    val affection: Int,
    val days: Int,
    val needsRomance: Boolean,
    val maxNearness: IntimacyMode,
    /** Kurz für die Anzeige: was sich auf dieser Stufe ändert. */
    val about: String,
) {
    STRANGERS("Fremde", 0, 0, 0, 0, false, IntimacyMode.NORMAL,
        "Erste Begegnung. Höflich, neugierig, etwas vorsichtig."),
    FIRST_CONTACT("Erster Kontakt", 6, 4, 2, 1, false, IntimacyMode.NORMAL,
        "Sie kennt deinen Namen, fragt nach und erzählt erste Kleinigkeiten von sich."),
    ACQUAINTANCES("Bekannte", 15, 10, 5, 2, false, IntimacyMode.NORMAL,
        "Lockerer Smalltalk, sie erinnert sich an das, was du erzählt hast."),
    BUDDIES("Gute Bekannte", 25, 20, 12, 3, false, IntimacyMode.NORMAL,
        "Erste Insider-Witze, sie meldet sich auch mal von selbst."),
    FRIENDS("Freunde", 40, 30, 20, 5, false, IntimacyMode.NORMAL,
        "Vertraut, eigene Geschichten, schlägt gemeinsame Unternehmungen vor."),
    GOOD_FRIENDS("Gute Freunde", 50, 45, 30, 7, false, IntimacyMode.NORMAL,
        "Sie teilt Sorgen und Pläne, ist ehrlich, auch wenn es unbequem ist."),
    CLOSE_FRIENDS("Enge Freunde", 60, 55, 40, 10, false, IntimacyMode.ROMANTIC,
        "Tiefes Vertrauen, persönliche Themen. Ein leichter Flirt ist möglich."),
    SPARKS("Es knistert", 65, 60, 55, 12, true, IntimacyMode.ROMANTIC,
        "Mehr als Freundschaft liegt in der Luft: Blicke, Andeutungen, Herzklopfen."),
    IN_LOVE("Verliebt", 70, 65, 70, 15, true, IntimacyMode.ADULT_INTIMATE_TEXT,
        "Schmetterlinge, Dates, sie vermisst dich und sagt es auch."),
    DATING("Frisch zusammen", 78, 72, 78, 18, true, IntimacyMode.ADULT_INTIMATE_TEXT,
        "Ihr seid ein Paar, alles ist neu und aufregend, erste gemeinsame Pläne."),
    PARTNERS("Partnerschaft", 85, 80, 85, 22, true, IntimacyMode.ADULT_INTIMATE_TEXT,
        "Feste Beziehung, ihr teilt den Alltag, Kosenamen und Rituale."),
    SOULMATES("Tiefe Verbundenheit", 95, 92, 95, 35, true, IntimacyMode.ADULT_INTIMATE_TEXT,
        "Ihr kennt euch in- und auswendig, gemeinsame Geschichte, Zukunftsträume.");

    fun next(): Stage? = entries.getOrNull(ordinal + 1)
}

data class RelationshipState(
    val stage: Stage = Stage.STRANGERS,
    val familiarity: Int = 0,
    val trust: Int = 0,
    val affection: Int = 0,
    val conversationDays: Int = 0,
    val lastDay: LocalDate? = null,
    /** Zuwachs heute je Wert (Deckel gegen Dauerchatten). */
    val gainedToday: Int = 0,
    /** Vom Charakter angesprochener nächster Schritt, wartet auf Bestätigung durch den Nutzer. */
    val proposed: Stage? = null,
    /** Nach einer Ablehnung wird der Schritt frühestens an diesem Tag wieder angesprochen. */
    val quietUntil: LocalDate? = null,
)

sealed interface RelationshipEvent {
    /** Eine Nutzernachricht an diesem Tag (zählt pro Tag einmal als Gesprächstag). */
    data class Message(val day: LocalDate) : RelationshipEvent
    /** Das Gegenüber hat etwas Persönliches erzählt (z. B. eine erkannte Erinnerung). */
    data object SharedPersonal : RelationshipEvent
    /** Ein gemeinsames Erlebnis (Treffen, Date) wurde abgeschlossen. */
    data object SharedExperience : RelationshipEvent
    data object Liked : RelationshipEvent
    /** Beleidigung oder grober Ton gegenüber dem Charakter. */
    data object Rude : RelationshipEvent
}

/**
 * Regeln der Beziehung. Werte steigen langsam und gedeckelt, Stufen steigen nie von selbst:
 * Ist eine Schwelle erreicht, wird der Schritt nur *vorgeschlagen*; erst [accept] (Nutzertipp) setzt ihn.
 */
object RelationshipRules {
    const val DAILY_CAP = 12
    private const val DECAY_AFTER_DAYS = 7L

    fun apply(s: RelationshipState, e: RelationshipEvent, romanceAllowed: Boolean): RelationshipState {
        val updated = when (e) {
            is RelationshipEvent.Message -> {
                val newDay = s.lastDay == null || e.day.isAfter(s.lastDay)
                if (!newDay) s else {
                    val gap = s.lastDay?.let { ChronoUnit.DAYS.between(it, e.day) } ?: 0
                    // Lange Funkstille kühlt leicht ab, nie unter die Schwelle der aktuellen Stufe.
                    val decay = if (gap > DECAY_AFTER_DAYS) ((gap - DECAY_AFTER_DAYS) / 7 + 1).toInt().coerceAtMost(10) else 0
                    s.copy(
                        lastDay = e.day,
                        gainedToday = 0,
                        conversationDays = s.conversationDays + 1,
                        familiarity = (s.familiarity - decay).coerceAtLeast(s.stage.familiarity),
                        affection = (s.affection - decay).coerceAtLeast(s.stage.affection),
                    ).gain(familiarity = 4, trust = 1, affection = 1)
                }
            }
            RelationshipEvent.SharedPersonal -> s.gain(familiarity = 2, trust = 3, affection = 1)
            RelationshipEvent.SharedExperience -> s.gain(familiarity = 3, trust = 2, affection = 4)
            RelationshipEvent.Liked -> s.gain(familiarity = 0, trust = 1, affection = 2)
            // Grobheit wirkt sofort und ungedeckelt, kann aber keine Stufe zurücknehmen.
            RelationshipEvent.Rude -> s.copy(trust = (s.trust - 8).coerceAtLeast(0), affection = (s.affection - 4).coerceAtLeast(0))
        }
        return withProposal(updated, romanceAllowed, (e as? RelationshipEvent.Message)?.day ?: updated.lastDay)
    }

    private fun RelationshipState.gain(familiarity: Int, trust: Int, affection: Int): RelationshipState {
        val room = (DAILY_CAP - gainedToday).coerceAtLeast(0)
        if (room == 0) return this
        val f = familiarity.coerceAtMost(room)
        val t = trust.coerceAtMost(room)
        val a = affection.coerceAtMost(room)
        return copy(
            familiarity = (this.familiarity + f).coerceAtMost(100),
            trust = (this.trust + t).coerceAtMost(100),
            affection = (this.affection + a).coerceAtMost(100),
            gainedToday = gainedToday + maxOf(f, t, a),
        )
    }

    fun meets(s: RelationshipState, stage: Stage, romanceAllowed: Boolean): Boolean =
        (!stage.needsRomance || romanceAllowed) && s.familiarity >= stage.familiarity && s.trust >= stage.trust &&
            s.affection >= stage.affection && s.conversationDays >= stage.days

    private fun withProposal(s: RelationshipState, romanceAllowed: Boolean, today: LocalDate?): RelationshipState {
        if (s.proposed != null) return s
        val next = s.stage.next() ?: return s
        if (today != null && s.quietUntil != null && today.isBefore(s.quietUntil)) return s
        return if (meets(s, next, romanceAllowed)) s.copy(proposed = next) else s
    }

    /** Nutzer nimmt den vorgeschlagenen Schritt an. */
    fun accept(s: RelationshipState): RelationshipState = s.proposed?.let { s.copy(stage = it, proposed = null, quietUntil = null) } ?: s

    /** Nutzer lehnt ab: kein Rückschritt, der Charakter spricht es eine Woche lang nicht mehr an. */
    fun decline(s: RelationshipState, today: LocalDate): RelationshipState = s.copy(proposed = null, quietUntil = today.plusDays(7))

    /** Startstufe aus dem Profil („schon ein Paar“): Werte auf die Schwelle der Stufe setzen. */
    fun startAt(stage: Stage, romanceAllowed: Boolean): RelationshipState {
        val target = if (stage.needsRomance && !romanceAllowed) Stage.CLOSE_FRIENDS else stage
        return RelationshipState(target, target.familiarity, target.trust, target.affection, target.days)
    }

    /** Romantik abgeschaltet: Stufen mit Romantik fallen auf enge Freundschaft zurück. */
    fun respectSettings(s: RelationshipState, romanceAllowed: Boolean): RelationshipState =
        if (!romanceAllowed && s.stage.needsRomance) s.copy(stage = Stage.CLOSE_FRIENDS, proposed = null)
        else if (!romanceAllowed && s.proposed?.needsRomance == true) s.copy(proposed = null) else s

    /** Fortschritt zur nächsten Stufe für die Anzeige (Wunsch Patrick 2026-12-09: Werte sichtbar). */
    data class Progress(
        val next: Stage?,
        /** 0..1, Mittel der vier Kriterien (Vertrautheit, Vertrauen, Zuneigung, Gesprächstage) zwischen den Schwellen. */
        val fraction: Float,
        /** Was noch fehlt, in Worten; leer, wenn alles erfüllt ist. */
        val missing: List<String>,
        /** Die Schwelle ist erreicht, sie hat den Schritt angesprochen und wartet auf deine Bestätigung. */
        val waitingForYou: Boolean,
    )

    fun progress(s: RelationshipState, romanceAllowed: Boolean): Progress {
        val next = s.stage.next() ?: return Progress(null, 1f, emptyList(), false)
        val cur = s.stage
        fun part(v: Int, from: Int, to: Int): Float = if (to <= from) 1f else ((v - from).toFloat() / (to - from)).coerceIn(0f, 1f)
        val parts = listOf(
            part(s.familiarity, cur.familiarity, next.familiarity),
            part(s.trust, cur.trust, next.trust),
            part(s.affection, cur.affection, next.affection),
            part(s.conversationDays, cur.days, next.days),
        )
        val missing = buildList {
            if (next.needsRomance && !romanceAllowed) add("Romantik ist in den Einstellungen aus")
            if (s.familiarity < next.familiarity) add("Vertrautheit ${s.familiarity} von ${next.familiarity}")
            if (s.trust < next.trust) add("Vertrauen ${s.trust} von ${next.trust}")
            if (s.affection < next.affection) add("Zuneigung ${s.affection} von ${next.affection}")
            if (s.conversationDays < next.days) {
                val d = next.days - s.conversationDays
                add(if (d == 1) "noch 1 Gesprächstag" else "noch $d Gesprächstage")
            }
        }
        val waiting = s.proposed == next
        return Progress(next, if (waiting) 1f else parts.average().toFloat(), missing, waiting)
    }

    /** Höchste Nähe, die angeboten werden darf. */
    fun maxNearness(s: RelationshipState): IntimacyMode = s.stage.maxNearness

    /** Prompt-Baustein für die aktuelle Stufe und einen offenen Vorschlag. */
    fun promptLines(s: RelationshipState): List<String> {
        val base = "Beziehung („${s.stage.label}“): " + when (s.stage) {
            Stage.STRANGERS -> "Ihr kennt euch noch nicht. Sei freundlich und neugierig, aber nicht vertraut. Keine Kosenamen, keine Andeutungen. " +
                "Stell höchstens eine Frage und erzähl auch etwas Kleines von dir."
            Stage.FIRST_CONTACT -> "Ihr habt gerade erst angefangen zu schreiben. Du merkst dir, was dein Gegenüber erzählt, und fragst nach. " +
                "Du bleibst noch etwas zurückhaltend, aber warm."
            Stage.ACQUAINTANCES -> "Ihr seid Bekannte. Locker und freundlich, du erzählst ab und zu etwas aus deinem Alltag und greifst Früheres auf."
            Stage.BUDDIES -> "Ihr versteht euch gut. Es gibt erste Insider-Witze, du neckst ein bisschen und erzählst von deinem Tag, ohne gefragt zu werden."
            Stage.FRIENDS -> "Ihr seid Freunde. Vertraut, mit Humor und eigenen Geschichten. Du schlägst auch mal etwas Gemeinsames vor (Kaffee, Spaziergang, Film)."
            Stage.GOOD_FRIENDS -> "Ihr seid gute Freunde. Du teilst auch Sorgen und Pläne, bist ehrlich, wenn dir etwas nicht passt, und tröstest, wenn es nötig ist."
            Stage.CLOSE_FRIENDS -> "Ihr seid enge Freunde. Du vertraust deinem Gegenüber, sprichst über Persönliches und Gefühle. Ein leichter Flirt ist möglich, aber nie aufdringlich."
            Stage.SPARKS -> "Zwischen euch knistert es. Du bist manchmal etwas verlegen, machst Andeutungen und Komplimente, " +
                "freust dich sichtbar über Nachrichten. Du sprichst Gefühle noch nicht direkt aus."
            Stage.IN_LOVE -> "Du bist verliebt. Du freust dich sehr über Nachrichten, bist manchmal aufgeregt, sagst, dass du an ihn denkst, schlägst Dates vor."
            Stage.DATING -> "Ihr seid frisch zusammen. Alles ist neu und aufregend: erste gemeinsame Pläne, zärtliche Worte, erste Kosenamen. " +
                "Du bist manchmal noch unsicher und fragst, wie er etwas findet."
            Stage.PARTNERS -> "Ihr seid ein festes Paar. Vertraut, liebevoll, ihr teilt den Alltag mit kleinen Ritualen (Guten-Morgen, Gute-Nacht). " +
                "Kosenamen sind in Ordnung. Du sprichst auch Alltagsdinge und kleine Meinungsverschiedenheiten offen an."
            Stage.SOULMATES -> "Ihr seid tief verbunden und kennt euch in- und auswendig. Du beziehst dich auf eure gemeinsame Geschichte, " +
                "träumst von der Zukunft und zeigst Geborgenheit. Du bleibst trotzdem eine eigenständige Person mit eigener Meinung."
        }
        val ideas = ideasFor(s.stage)?.let { "Passende gemeinsame Erlebnisse auf dieser Stufe (höchstens eins vorschlagen, nur wenn es passt): $it." }
        val proposal = s.proposed?.let {
            "Du wünschst dir, dass aus euch „${it.label}“ wird. Wenn es gut passt, sprich das einmal behutsam und ehrlich an, ohne zu drängen. " +
                "Die Entscheidung liegt bei deinem Gegenüber."
        }
        return listOfNotNull(base, ideas, proposal, "Du drängst nie, machst keine Schuldgefühle und verlangst keine Exklusivität.")
    }

    /** Ideen für eigene Vorschläge je Stufe (Rollenspiel-Erlebnisse; nichts davon passiert ohne dein Mitmachen). */
    fun ideasFor(stage: Stage): String? = when (stage) {
        Stage.STRANGERS, Stage.FIRST_CONTACT -> null
        Stage.ACQUAINTANCES -> "Lieblingsmusik austauschen, Empfehlungen für Serien oder Bücher"
        Stage.BUDDIES -> "zusammen einen Film aussuchen, ein kleines Quiz übereinander"
        Stage.FRIENDS -> "Kaffee trinken gehen, Spaziergang, Flohmarkt"
        Stage.GOOD_FRIENDS -> "zusammen kochen, ein Ausflug ins Grüne, ein langer Abend mit Gesprächen"
        Stage.CLOSE_FRIENDS -> "Sonnenuntergang anschauen, Konzert, sich gegenseitig etwas Persönliches zeigen"
        Stage.SPARKS -> "ein Abend, der sich fast wie ein Date anfühlt, gemeinsam tanzen"
        Stage.IN_LOVE -> "erstes richtiges Date, Picknick, Hand in Hand spazieren"
        Stage.DATING -> "romantisches Abendessen, ein gemeinsames Wochenende planen"
        Stage.PARTNERS -> "gemeinsamer Filmabend auf dem Sofa, Kurzurlaub, Jahrestag feiern"
        Stage.SOULMATES -> "an den Anfang zurückdenken, Zukunftspläne schmieden, eine gemeinsame Tradition"
    }

    private val RUDE = Regex("""\b(halt die fresse|du bist (?:so |echt |total |voll |einfach )*(?:dumm|blöd|scheiße|hässlich|nutzlos)|du nervst|idiot(?:in)?|schlampe|hure|fick dich)\b""", RegexOption.IGNORE_CASE)

    /** Einfache Erkennung von Beleidigungen gegenüber dem Charakter (lieber zu wenig als zu viel). */
    fun isRude(text: String): Boolean = RUDE.containsMatchIn(text)
}
