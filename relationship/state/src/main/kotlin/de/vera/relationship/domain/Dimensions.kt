package de.vera.relationship.domain

/**
 * Beziehungsdimensionen (Beziehungssystem 2.0, Auftrag §3.1). Interne Zustände der fiktiven Figur, keine Messung
 * echter Gefühle. Werte 0..100 nur in Schritten zu [Dimensions.STEP] (keine scheinpräzisen Dezimalwerte, §13.2).
 * [words] beschreibt niedrig / mittel / hoch, damit Kontext und Übersicht ohne Zahlen auskommen (W1).
 */
enum class Dimension(val label: String, val words: Triple<String, String, String>, val start: Int) {
    FAMILIARITY("Vertrautheit", Triple("ihr kennt euch kaum", "ihr kennt euch inzwischen", "ihr kennt euch gut"), 0),
    TRUST("Vertrauen", Triple("noch vorsichtig", "wachsendes Vertrauen", "stabiles Vertrauen"), 10),
    CLOSENESS("Emotionale Nähe", Triple("eher reserviert", "warm", "sehr offen"), 0),
    AFFECTION("Zuneigung", Triple("zurückhaltend", "deutlich", "gefestigt"), 0),
    RESPECT("Respekt", Triple("belastet", "stabil", "gewachsen"), 50),
    SECURITY("Geborgenheit", Triple("angespannt", "entspannt", "geborgen"), 40),
    PLAYFULNESS("Verspieltheit", Triple("ruhig", "gelegentlich neckisch", "lebhaft"), 20),
    CONFLICT_LOAD("Konfliktbelastung", Triple("keine", "leicht", "deutlich"), 0),
    COMMUNICATION("Kommunikationskomfort", Triple("Offenheit fällt schwer", "zunehmend leicht", "offen"), 20),
    SHARED_HISTORY("Gemeinsame Geschichte", Triple("wenig Gemeinsames", "einige gemeinsame Erlebnisse", "viel gemeinsame Geschichte"), 0),
    /**
     * Erwachsenenmodus 2.0 M5: wie sehr es zwischen euch knistert. Wächst nur durch Flirt und Komplimente bei erlaubter
     * Romantik. Reine Anzeige und Stimmung: hebt keine Grenze an, ist keine Zustimmung und kein Phasenkriterium.
     */
    ATTRACTION("Anziehung", Triple("kaum", "spürbar", "stark"), 0);

    companion object {
        /**
         * Startwert der Anziehung je Beziehungsart (beim Wählen einer Startstufe). [feelings] = Profilwert
         * „romantik.gefuehle“; offen oder heimlich verliebt startet höher. Nur bei erlaubter Romantik übergeben.
         */
        fun attractionStart(kind: RelationshipKind, feelings: String? = null): Int {
            val base = when (kind) {
                RelationshipKind.FRIENDSHIP -> 0
                RelationshipKind.ROMANCE -> 50
                RelationshipKind.COUPLE -> 60
            }
            val inLove = feelings == "offen" || feelings == "heimlich"
            return if (!inLove) base else maxOf(base + 15, 35).coerceAtMost(100)
        }
    }

    fun describe(value: Int): String = when {
        value < 35 -> words.first
        value < 70 -> words.second
        else -> words.third
    }
}

enum class Confidence { LOW, MEDIUM, HIGH }

/** Ein Wert mit Herkunft: das auslösende Ereignis (§13.2 change_reason_event_id) und wie sicher er ist. */
data class DimensionValue(
    val value: Int,
    val confidence: Confidence = Confidence.LOW,
    val reasonEventId: String? = null,
    val changedAt: Long? = null,
)

data class Dimensions(val values: Map<Dimension, DimensionValue>) {
    operator fun get(d: Dimension): Int = values[d]?.value ?: d.start

    fun change(d: Dimension, steps: Int, eventId: String, at: Long): Dimensions {
        if (steps == 0) return this
        val old = values[d] ?: DimensionValue(d.start)
        val v = clamp(old.value + steps * STEP)
        // Mehr Belege → sicherer; die Sicherheit steigt mit jeder bestätigten Änderung, sinkt nie.
        val conf = when (old.confidence) { Confidence.LOW -> Confidence.MEDIUM; else -> Confidence.HIGH }
        return copy(values = values + (d to DimensionValue(v, conf, eventId, at)))
    }

    companion object {
        const val STEP = 5
        fun clamp(v: Int): Int = (v.coerceIn(0, 100) / STEP) * STEP
        fun initial(): Dimensions = Dimensions(Dimension.entries.associateWith { DimensionValue(it.start) })

        /** Übernahme alter Werte (relationship_state: Vertrautheit, Vertrauen, Zuneigung), gerundet auf 5er-Schritte. */
        fun fromLegacy(familiarity: Int, trust: Int, affection: Int, phase: Phase): Dimensions {
            val base = initial().values.toMutableMap()
            base[Dimension.FAMILIARITY] = DimensionValue(clamp(familiarity), Confidence.MEDIUM)
            base[Dimension.TRUST] = DimensionValue(clamp(trust), Confidence.MEDIUM)
            base[Dimension.AFFECTION] = DimensionValue(clamp(affection), Confidence.MEDIUM)
            // Die übrigen Werte starten an der Untergrenze der Phase, damit die Phase nach der Übernahme stimmig ist.
            for ((d, min) in PhaseRules.requirements(phase).dimensions) {
                if (d !in setOf(Dimension.FAMILIARITY, Dimension.TRUST, Dimension.AFFECTION) && (base[d]?.value ?: 0) < min) {
                    base[d] = DimensionValue(clamp(min), Confidence.LOW)
                }
            }
            return Dimensions(base)
        }
    }
}
