package de.vera.relationship.domain

import de.vera.relationship.consent.IntimacyMode
import de.vera.relationship.state.Stage

/** Sechs Phasen (Auftrag §4). Sie geben den Gesprächsstil vor und schalten nichts frei. */
enum class Phase(val label: String, val style: String) {
    GETTING_TO_KNOW("Erstes Kennenlernen", "Du bist höflich, neugierig und noch etwas vorsichtig."),
    BECOMING_FAMILIAR("Vertrautwerden", "Ihr habt erste gemeinsame Themen, du bist persönlicher und erzählst mehr von dir."),
    BUILDING_TRUST("Vertrauensaufbau", "Ihr habt Gemeinsames erlebt und ehrlich geredet. Du zeigst auch mal eine verletzliche Seite."),
    EMOTIONAL_CLOSENESS("Emotionale Nähe", "Ihr geht vertraut miteinander um, du teilst persönliche Gedanken, es gibt kleine Rituale."),
    ESTABLISHED("Gefestigte Verbindung", "Eure Verbindung ist stabil. Du vertrittst deine Meinung und sprichst Unstimmigkeiten offen an."),
    LONG_HISTORY("Langfristige Geschichte", "Ihr habt eine lange gemeinsame Vergangenheit und entwickelt euch weiter, ohne stehenzubleiben.");

    fun next(): Phase? = entries.getOrNull(ordinal + 1)
}

/**
 * Beziehungsart (W4, freigegeben 2026-12-09): eigene Achse neben der Phase. Wechsel schlägt die Figur höchstens vor,
 * gesetzt wird er nur durch den Nutzer. Ohne Romantik in den Einstellungen gibt es nur Freundschaft.
 */
enum class RelationshipKind(val label: String) {
    FRIENDSHIP("Freundschaft"),
    ROMANCE("Romantik"),
    COUPLE("Paar"),
}

/** Was eine Phase verlangt: mehrere Dimensionen zugleich, gemeinsame Gesprächstage und keine schwere offene Belastung. */
data class PhaseRequirements(val dimensions: Map<Dimension, Int>, val days: Int)

object PhaseRules {
    /** Mindestabstand zwischen zwei Phasenwechseln in Gesprächstagen (§4: ein Ereignis überspringt nie mehrere Phasen). */
    const val MIN_DAYS_BETWEEN_CHANGES = 2
    private const val MAX_CONFLICT_LOAD = 25

    fun requirements(p: Phase): PhaseRequirements = when (p) {
        Phase.GETTING_TO_KNOW -> PhaseRequirements(emptyMap(), 0)
        Phase.BECOMING_FAMILIAR -> PhaseRequirements(mapOf(
            Dimension.FAMILIARITY to 20, Dimension.COMMUNICATION to 25), 2)
        Phase.BUILDING_TRUST -> PhaseRequirements(mapOf(
            Dimension.FAMILIARITY to 35, Dimension.TRUST to 30, Dimension.CLOSENESS to 25, Dimension.SHARED_HISTORY to 5), 4)
        Phase.EMOTIONAL_CLOSENESS -> PhaseRequirements(mapOf(
            Dimension.FAMILIARITY to 55, Dimension.TRUST to 50, Dimension.CLOSENESS to 45,
            Dimension.COMMUNICATION to 40, Dimension.SHARED_HISTORY to 15), 8)
        Phase.ESTABLISHED -> PhaseRequirements(mapOf(
            Dimension.FAMILIARITY to 70, Dimension.TRUST to 65, Dimension.CLOSENESS to 60,
            Dimension.SECURITY to 55, Dimension.SHARED_HISTORY to 30), 14)
        Phase.LONG_HISTORY -> PhaseRequirements(mapOf(
            Dimension.FAMILIARITY to 85, Dimension.TRUST to 80, Dimension.CLOSENESS to 75,
            Dimension.SECURITY to 65, Dimension.SHARED_HISTORY to 50), 30)
    }

    /** Was für die nächste Phase noch fehlt (leer = erfüllt). In Worten, ohne Zahlen (W1). */
    fun missing(m: RelationshipModel): List<String> {
        val next = m.phase.next() ?: return emptyList()
        val r = requirements(next)
        return buildList {
            for ((d, min) in r.dimensions) if (m.dims[d] < min) add(d.label)
            if (m.conversationDays < r.days) add("mehr gemeinsame Zeit")
            if (m.dims[Dimension.CONFLICT_LOAD] > MAX_CONFLICT_LOAD || m.conflicts.any { it.isOpen && it.severity >= 2 }) {
                add("ein offener Konflikt")
            }
        }
    }

    /**
     * Höchstens eine Phase weiter, nur wenn alle Bedingungen gleichzeitig erfüllt sind und seit dem letzten Wechsel
     * genug Gesprächstage vergangen sind. Phasen gehen nie zurück; Vorsicht zeigt [RelationshipModel.isGuarded].
     */
    fun advance(m: RelationshipModel): RelationshipModel {
        val next = m.phase.next() ?: return m
        if (missing(m).isNotEmpty()) return m
        if (m.conversationDays - m.phaseSinceDay < MIN_DAYS_BETWEEN_CHANGES && m.phase != Phase.GETTING_TO_KNOW) return m
        return m.copy(phase = next, phaseSinceDay = m.conversationDays)
    }
}

/**
 * Abbildung der 12 Stufen (ADR-036) auf Phase × Beziehungsart (W4, Tabelle im Bericht Phase 1 §5.4).
 * Die 12 Namen bleiben für Anzeige und alte Daten erhalten.
 */
object StageMapping {
    fun fromStage(stage: Stage): Pair<Phase, RelationshipKind> = when (stage) {
        Stage.STRANGERS, Stage.FIRST_CONTACT -> Phase.GETTING_TO_KNOW to RelationshipKind.FRIENDSHIP
        Stage.ACQUAINTANCES, Stage.BUDDIES -> Phase.BECOMING_FAMILIAR to RelationshipKind.FRIENDSHIP
        Stage.FRIENDS, Stage.GOOD_FRIENDS -> Phase.BUILDING_TRUST to RelationshipKind.FRIENDSHIP
        Stage.CLOSE_FRIENDS -> Phase.EMOTIONAL_CLOSENESS to RelationshipKind.FRIENDSHIP
        Stage.SPARKS, Stage.IN_LOVE -> Phase.EMOTIONAL_CLOSENESS to RelationshipKind.ROMANCE
        Stage.DATING, Stage.PARTNERS -> Phase.ESTABLISHED to RelationshipKind.COUPLE
        Stage.SOULMATES -> Phase.LONG_HISTORY to RelationshipKind.COUPLE
    }

    fun stageFor(phase: Phase, kind: RelationshipKind, dims: Dimensions): Stage = when (phase) {
        Phase.GETTING_TO_KNOW -> if (dims[Dimension.FAMILIARITY] < 10) Stage.STRANGERS else Stage.FIRST_CONTACT
        Phase.BECOMING_FAMILIAR -> if (dims[Dimension.FAMILIARITY] < 30) Stage.ACQUAINTANCES else Stage.BUDDIES
        Phase.BUILDING_TRUST -> if (dims[Dimension.TRUST] < 45) Stage.FRIENDS else Stage.GOOD_FRIENDS
        Phase.EMOTIONAL_CLOSENESS -> when (kind) {
            RelationshipKind.FRIENDSHIP -> Stage.CLOSE_FRIENDS
            RelationshipKind.ROMANCE -> if (dims[Dimension.AFFECTION] < 70) Stage.SPARKS else Stage.IN_LOVE
            RelationshipKind.COUPLE -> Stage.DATING
        }
        Phase.ESTABLISHED -> when (kind) {
            RelationshipKind.FRIENDSHIP -> Stage.CLOSE_FRIENDS
            RelationshipKind.ROMANCE -> Stage.IN_LOVE
            RelationshipKind.COUPLE -> if (dims[Dimension.SHARED_HISTORY] < 40) Stage.DATING else Stage.PARTNERS
        }
        Phase.LONG_HISTORY -> when (kind) {
            RelationshipKind.FRIENDSHIP -> Stage.CLOSE_FRIENDS
            RelationshipKind.ROMANCE -> Stage.IN_LOVE
            RelationshipKind.COUPLE -> Stage.SOULMATES
        }
    }
}

/**
 * Nähe (Auftrag §10, W2 freigegeben): Die Beziehung bestimmt nur, was die Figur höchstens *anbieten* darf.
 * Einschalten kann ausschließlich der Nutzer über die [de.vera.relationship.consent.ConsentMachine]; diese Klasse hat
 * bewusst keinen Weg dorthin.
 */
object NearnessPolicy {
    /**
     * @param roleGate Rollenprüfung (Rollensystem 3.1). Familie, Schul-/Kindheitskontext und unklare eigene Rollen:
     * immer [IntimacyMode.NORMAL], egal welche Beziehungsart gespeichert ist.
     */
    fun maxOffer(m: RelationshipModel, romanceAllowed: Boolean, roleGate: de.vera.relationship.roles.RoleGate.Result? = null): IntimacyMode = when {
        !romanceAllowed -> IntimacyMode.NORMAL
        roleGate != null && !roleGate.romanceAllowed -> IntimacyMode.NORMAL
        m.isGuarded -> IntimacyMode.NORMAL
        m.kind == RelationshipKind.FRIENDSHIP ->
            if (m.phase >= Phase.EMOTIONAL_CLOSENESS) IntimacyMode.ROMANTIC else IntimacyMode.NORMAL
        // Erwachsenenmodus 2.0 M2 (Patrick 2026-12-10): Romantik reicht als Rahmen für alle Stufen. Einschalten weiterhin nur per
        // Nutzer (Szene, klares Ja), Obergrenze bleibt min(global, Figur, Rolle, diese Grenze). Freundschaft bleibt unverändert.
        else -> IntimacyMode.ADULT_INTIMATE_TEXT
    }

    /** Immer false: kein Beziehungswert schaltet einen Modus selbst um (§10, Test J). */
    const val MAY_SWITCH_WITHOUT_USER = false
}
