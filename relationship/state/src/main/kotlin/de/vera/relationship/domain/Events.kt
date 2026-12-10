package de.vera.relationship.domain

/**
 * Beziehungsereignisse (Auftrag §9, §13.3). Nur geprüfte Ereignisse verändern den Zustand.
 * [importance] 1..3; ab 2 erscheint ein Ereignis in der Timeline (§7.1).
 * [repairsConflict]: Schritt einer Versöhnung, nur bei offenem Konflikt gültig.
 * [needsConfirmation]: vom Modell vorgeschlagen, wird erst durch den Nutzer gültig (VERA erfindet keine Erlebnisse, §7).
 */
enum class EventType(
    val label: String,
    val importance: Int,
    val repairsConflict: Boolean = false,
    val needsConfirmation: Boolean = false,
) {
    PERSONAL_SHARE("Persönliches erzählt", 1),
    SHARED_EXPERIENCE("Gemeinsames Erlebnis", 3, needsConfirmation = true),
    HONEST_TALK("Ehrliches Gespräch", 2),
    PROMISE_MADE("Versprechen", 2),
    PROMISE_KEPT("Versprechen gehalten", 2),
    PROMISE_BROKEN("Versprechen nicht gehalten", 2),
    BOUNDARY_RESPECTED("Grenze respektiert", 2),
    BOUNDARY_CROSSED("Grenze überschritten", 3),
    RUDE("Verletzende Bemerkung", 2),
    MISUNDERSTANDING("Missverständnis", 2),
    APOLOGY("Entschuldigung", 1, repairsConflict = true),
    EXPLANATION("Erklärung", 1, repairsConflict = true),
    PERSPECTIVE_SHARED("Sichtweise geteilt", 1, repairsConflict = true),
    SOLUTION_FOUND("Lösung gefunden", 2, repairsConflict = true),
    DISAGREEMENT_RESPECTFUL("Andere Meinung, respektvoll", 1),
    INSIDE_JOKE("Insider", 1),
    RITUAL_CANDIDATE("Mögliches Ritual", 1, needsConfirmation = true),
    MILESTONE("Meilenstein", 3, needsConfirmation = true),
    /**
     * Szenario 1.0 (Fix R1): ein gemeinsames fiktives Erlebnis (Treffen, Rollenspiel). Zählt für die gemeinsame Geschichte,
     * wird aber nie als reales Erlebnis dargestellt („Was ihr wirklich gemeinsam hattet“).
     */
    FICTIONAL_SCENE("Gemeinsame Geschichte (fiktiv)", 2),
    /** Erwachsenenmodus 2.0 M5: Kompliment oder Flirt des Nutzers. Zählt nur bei erlaubter Romantik (RelationshipEngine). */
    FLIRT("Kompliment oder Flirt", 1),
}

enum class EventSource { RULE, MODEL, USER }

enum class ValidationStatus { ACCEPTED, PENDING_CONFIRMATION, CORRECTED, DELETED }

/** Vorschlag eines Detektors oder des Modells. Das Modell ändert nie selbst Zustand (§12.1). */
data class EventProposal(
    val type: EventType,
    /** Wörtliches Zitat aus der Nutzernachricht, das das Ereignis belegt. */
    val evidence: String,
    val source: EventSource,
    val description: String = "",
)

/** Geprüftes Ereignis mit Herkunft (Datum, Quelle, Charakter, Szene, Story-Branch, §7). */
data class RelEvent(
    val id: String,
    val characterId: String,
    val type: EventType,
    val source: EventSource,
    val sourceMessageId: String,
    val conversationId: String?,
    val sceneId: String?,
    val branchId: String?,
    val description: String,
    val importance: Int,
    val createdAt: Long,
    val status: ValidationStatus,
) {
    val isActive: Boolean get() = status == ValidationStatus.ACCEPTED
    val inTimeline: Boolean get() = isActive && importance >= 2

    /**
     * Fiktion statt realem Erlebnis. Alte Einträge (vor Szenario 1.0) trugen ein Rollenspiel als SHARED_EXPERIENCE
     * „Gemeinsames Rollenspiel“ ein; die gelten beim Lesen ebenfalls als Fiktion (Konzept E5).
     */
    val isFiction: Boolean get() = type == EventType.FICTIONAL_SCENE ||
        (type == EventType.SHARED_EXPERIENCE && description.trim() == LEGACY_ROLEPLAY_DESCRIPTION)

    companion object {
        const val LEGACY_ROLEPLAY_DESCRIPTION = "Gemeinsames Rollenspiel"
    }
}

/** Alles, was die Prüfung über die aktuelle Nachricht und den Zustand wissen muss. */
data class TurnContext(
    val characterId: String,
    val messageId: String,
    val userMessage: String,
    val now: Long,
    val conversationId: String? = null,
    val sceneId: String? = null,
    val branchId: String? = null,
    /** Läuft gerade eine Szene mit Nähe (ROMANTIC und höher)? Dann werden keine Inhalte gespeichert (§19.5). */
    val intimateScene: Boolean = false,
)

sealed interface Validation {
    data class Accepted(val event: RelEvent) : Validation
    data class Rejected(val proposal: EventProposal, val reason: String) : Validation
}

/**
 * Deterministische Prüfung (Auftrag §12.1, Phase 2). Ein Vorschlag wird nur angenommen, wenn
 * - das Zitat wörtlich in der Nutzernachricht steht (Groß-/Kleinschreibung und Leerraum egal),
 * - die Vorbedingungen des Typs erfüllt sind (Versöhnung nur bei offenem Konflikt, gehaltenes Versprechen nur bei
 *   offenem Versprechen),
 * - der Typ in dieser Nachricht noch nicht vorkam,
 * - in einer Szene mit Nähe nur Grenz- und Konfliktereignisse entstehen, ohne Inhalt.
 * Vom Modell vorgeschlagene Erlebnisse, Rituale und Meilensteine warten auf Bestätigung durch den Nutzer.
 */
object EventValidator {
    const val MAX_PER_MESSAGE = 3
    private const val MIN_EVIDENCE = 3
    private val ALLOWED_IN_INTIMATE = setOf(
        EventType.BOUNDARY_RESPECTED, EventType.BOUNDARY_CROSSED, EventType.RUDE,
        EventType.APOLOGY, EventType.EXPLANATION, EventType.PERSPECTIVE_SHARED, EventType.SOLUTION_FOUND,
    )

    fun validate(proposals: List<EventProposal>, ctx: TurnContext, model: RelationshipModel): List<Validation> {
        val seen = mutableSetOf<EventType>()
        var accepted = 0
        return proposals.map { p ->
            val reason = rejectReason(p, ctx, model, seen, accepted)
            if (reason != null) Validation.Rejected(p, reason) else {
                seen += p.type
                accepted++
                val pending = p.type.needsConfirmation && p.source == EventSource.MODEL
                Validation.Accepted(
                    RelEvent(
                        id = "${ctx.messageId}:${p.type.name}",
                        characterId = ctx.characterId,
                        type = p.type,
                        source = p.source,
                        sourceMessageId = ctx.messageId,
                        conversationId = ctx.conversationId,
                        sceneId = ctx.sceneId,
                        branchId = ctx.branchId,
                        description = if (ctx.intimateScene) "" else p.description.take(200),
                        importance = p.type.importance,
                        createdAt = ctx.now,
                        status = if (pending) ValidationStatus.PENDING_CONFIRMATION else ValidationStatus.ACCEPTED,
                    ),
                )
            }
        }
    }

    private fun rejectReason(p: EventProposal, ctx: TurnContext, m: RelationshipModel, seen: Set<EventType>, accepted: Int): String? = when {
        accepted >= MAX_PER_MESSAGE -> "zu viele Ereignisse in einer Nachricht"
        p.type in seen -> "Typ schon in dieser Nachricht"
        p.source != EventSource.USER && !quoted(p.evidence, ctx.userMessage) -> "Beleg steht nicht in der Nachricht"
        ctx.intimateScene && p.type !in ALLOWED_IN_INTIMATE -> "in einer Szene mit Nähe nicht gespeichert"
        p.type.repairsConflict && m.conflicts.none { it.isOpen } -> "kein offener Konflikt"
        (p.type == EventType.PROMISE_KEPT || p.type == EventType.PROMISE_BROKEN) && m.threads.none { it.isOpen && it.kind == ThreadKind.PROMISE } ->
            "kein offenes Versprechen"
        else -> null
    }

    fun quoted(evidence: String, message: String): Boolean {
        val e = normalize(evidence)
        return e.length >= MIN_EVIDENCE && e in normalize(message)
    }

    private fun normalize(s: String) = s.lowercase().replace(Regex("\\s+"), " ").trim()
}
