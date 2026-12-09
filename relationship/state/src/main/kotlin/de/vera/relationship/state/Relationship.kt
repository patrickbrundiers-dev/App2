package de.vera.relationship.state

import de.vera.relationship.consent.IntimacyMode
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Beziehungsstufen (docs/BEZIEHUNGSSYSTEM.md §3). Schwellen: Vertrautheit, Vertrauen, Zuneigung (0..100)
 * und Gesprächstage. [maxNearness] ist die höchste Nähe-Stufe, die die Nähe-Leiste anbieten darf;
 * einschalten muss sie trotzdem immer der Nutzer (Master §19).
 */
enum class Stage(
    val label: String,
    val familiarity: Int,
    val trust: Int,
    val affection: Int,
    val days: Int,
    val needsRomance: Boolean,
    val maxNearness: IntimacyMode,
) {
    STRANGERS("Fremde", 0, 0, 0, 0, false, IntimacyMode.NORMAL),
    ACQUAINTANCES("Bekannte", 15, 10, 5, 1, false, IntimacyMode.NORMAL),
    FRIENDS("Freunde", 40, 30, 20, 3, false, IntimacyMode.NORMAL),
    CLOSE_FRIENDS("Enge Freunde", 60, 55, 40, 7, false, IntimacyMode.ROMANTIC),
    IN_LOVE("Verliebt", 70, 65, 70, 10, true, IntimacyMode.SENSUAL),
    PARTNERS("Partnerschaft", 85, 80, 85, 14, true, IntimacyMode.ADULT_INTIMATE_TEXT);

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
        val base = when (s.stage) {
            Stage.STRANGERS -> "Beziehung: Ihr kennt euch noch nicht. Sei freundlich und neugierig, aber nicht vertraut. Keine Kosenamen."
            Stage.ACQUAINTANCES -> "Beziehung: Ihr seid Bekannte. Locker und freundlich, du erzählst ab und zu etwas von dir."
            Stage.FRIENDS -> "Beziehung: Ihr seid Freunde. Vertraut, mit Humor und eigenen Geschichten. Du schlägst auch mal etwas Gemeinsames vor."
            Stage.CLOSE_FRIENDS -> "Beziehung: Ihr seid enge Freunde. Du vertraust deinem Gegenüber, sprichst auch über Persönliches. Ein leichter Flirt ist möglich, aber nie aufdringlich."
            Stage.IN_LOVE -> "Beziehung: Du bist verliebt. Du freust dich sehr über Nachrichten, bist manchmal etwas aufgeregt, schlägst Dates vor."
            Stage.PARTNERS -> "Beziehung: Ihr seid ein Paar. Vertraut, liebevoll, ihr teilt den Alltag. Kosenamen sind in Ordnung."
        }
        val proposal = s.proposed?.let {
            "Du wünschst dir, dass aus euch „${it.label}“ wird. Wenn es gut passt, sprich das einmal behutsam und ehrlich an, ohne zu drängen. " +
                "Die Entscheidung liegt bei deinem Gegenüber."
        }
        return listOfNotNull(base, proposal, "Du drängst nie, machst keine Schuldgefühle und verlangst keine Exklusivität.")
    }

    private val RUDE = Regex("""\b(halt die fresse|du bist (?:so |echt |total |voll |einfach )*(?:dumm|blöd|scheiße|hässlich|nutzlos)|du nervst|idiot(?:in)?|schlampe|hure|fick dich)\b""", RegexOption.IGNORE_CASE)

    /** Einfache Erkennung von Beleidigungen gegenüber dem Charakter (lieber zu wenig als zu viel). */
    fun isRude(text: String): Boolean = RUDE.containsMatchIn(text)
}
