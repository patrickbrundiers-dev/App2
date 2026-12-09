package de.vera.memory

import de.vera.core.model.CharacterId
import de.vera.relationship.state.RelationshipRules
import de.vera.relationship.state.Stage
import kotlin.test.Test
import kotlin.test.assertEquals

class StageStorageTest {
    @Test fun everyStageCanBeStoredAndOldRowsSurviveV6() {
        val db = JdbcDb()
        Schema.migrateTo(db, 5)
        val chat = ChatRepository(db)
        chat.upsertCharacter(CharacterRecord(CharacterId("v"), "VERA", "x", null, null, 27, 0))
        db.execute(
            "INSERT INTO relationship_state(character_id, stage, familiarity, trust, affection, conversation_days, updated_at) VALUES ('v','FRIENDS',41,31,21,6,1)",
        )
        Schema.migrate(db)
        val repo = RelationshipRepository(db)
        val id = CharacterId("v")
        assertEquals(Stage.FRIENDS, repo.get(id).stage)
        assertEquals(41, repo.get(id).familiarity)
        for (st in Stage.entries) {
            repo.update(id) { RelationshipRules.startAt(st, romanceAllowed = true).copy(proposed = st.next()) }
            assertEquals(st, repo.get(id).stage)
            assertEquals(st.next(), repo.get(id).proposed)
        }
        db.close()
    }
}
