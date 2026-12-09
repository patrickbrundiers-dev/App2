package de.vera.memory

import de.vera.core.model.CharacterId
import de.vera.relationship.state.DayMood
import de.vera.relationship.state.MoodState
import java.time.LocalDate

/** Speichert die eigene Stimmung je Charakter; die Regeln liegen in [de.vera.relationship.state.MoodRules]. */
class MoodRepository(private val db: SqlDb, private val clock: () -> Long = System::currentTimeMillis) {
    fun get(characterId: CharacterId): MoodState =
        db.query("SELECT mood, base, day, until FROM character_mood WHERE character_id = ?", characterId.value) {
            MoodState(
                mood = runCatching { DayMood.valueOf(it.string(0)!!) }.getOrDefault(DayMood.CALM),
                base = runCatching { DayMood.valueOf(it.string(1)!!) }.getOrDefault(DayMood.CALM),
                day = it.string(2)?.let(LocalDate::parse),
                until = it.long(3),
            )
        }.firstOrNull() ?: MoodState()

    fun save(characterId: CharacterId, s: MoodState) {
        db.execute(
            """INSERT INTO character_mood(character_id, mood, base, day, until, updated_at) VALUES (?,?,?,?,?,?)
               ON CONFLICT(character_id) DO UPDATE SET mood = excluded.mood, base = excluded.base, day = excluded.day,
                 until = excluded.until, updated_at = excluded.updated_at""",
            characterId.value, s.mood.name, s.base.name, s.day?.toString(), s.until, clock(),
        )
    }

    fun update(characterId: CharacterId, transform: (MoodState) -> MoodState): MoodState = db.transaction {
        transform(get(characterId)).also { save(characterId, it) }
    }
}
