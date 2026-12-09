package de.vera.memory

import de.vera.core.model.CharacterId
import de.vera.relationship.state.RelationshipEvent
import de.vera.relationship.state.RelationshipRules
import de.vera.relationship.state.RelationshipState
import de.vera.relationship.state.Stage
import java.time.LocalDate

/** Speichert den Beziehungsstand je Charakter; die Regeln liegen in [RelationshipRules]. */
class RelationshipRepository(private val db: SqlDb, private val clock: () -> Long = System::currentTimeMillis) {

    /** Beziehungssystem 2.0 (ADR-042): Gesprächssteuerung mit Ereignissen. Dieses Repository bleibt die Anzeige-Projektion. */
    val engine: RelationshipEngine by lazy { RelationshipEngine(db, this, clock) }

    fun get(characterId: CharacterId): RelationshipState =
        db.query(
            "SELECT stage, familiarity, trust, affection, conversation_days, last_day, gained_today, proposed, quiet_until FROM relationship_state WHERE character_id = ?",
            characterId.value,
        ) {
            RelationshipState(
                stage = Stage.valueOf(it.string(0)!!),
                familiarity = it.long(1)!!.toInt(), trust = it.long(2)!!.toInt(), affection = it.long(3)!!.toInt(),
                conversationDays = it.long(4)!!.toInt(),
                lastDay = it.string(5)?.let(LocalDate::parse),
                gainedToday = it.long(6)!!.toInt(),
                proposed = it.string(7)?.let(Stage::valueOf),
                quietUntil = it.string(8)?.let(LocalDate::parse),
            )
        }.firstOrNull() ?: RelationshipState()

    fun save(characterId: CharacterId, s: RelationshipState) {
        db.execute(
            """INSERT INTO relationship_state(character_id, stage, familiarity, trust, affection, conversation_days, last_day, gained_today, proposed, quiet_until, updated_at)
               VALUES (?,?,?,?,?,?,?,?,?,?,?)
               ON CONFLICT(character_id) DO UPDATE SET stage = excluded.stage, familiarity = excluded.familiarity, trust = excluded.trust,
                 affection = excluded.affection, conversation_days = excluded.conversation_days, last_day = excluded.last_day,
                 gained_today = excluded.gained_today, proposed = excluded.proposed, quiet_until = excluded.quiet_until, updated_at = excluded.updated_at""",
            characterId.value, s.stage.name, s.familiarity.toLong(), s.trust.toLong(), s.affection.toLong(), s.conversationDays.toLong(),
            s.lastDay?.toString(), s.gainedToday.toLong(), s.proposed?.name, s.quietUntil?.toString(), clock(),
        )
    }

    fun record(characterId: CharacterId, events: List<RelationshipEvent>, romanceAllowed: Boolean): RelationshipState = db.transaction {
        var s = RelationshipRules.respectSettings(get(characterId), romanceAllowed)
        events.forEach { s = RelationshipRules.apply(s, it, romanceAllowed) }
        save(characterId, s)
        s
    }

    fun update(characterId: CharacterId, transform: (RelationshipState) -> RelationshipState): RelationshipState = db.transaction {
        transform(get(characterId)).also { save(characterId, it) }
    }

    fun reset(characterId: CharacterId) = db.execute("DELETE FROM relationship_state WHERE character_id = ?", characterId.value)
}
