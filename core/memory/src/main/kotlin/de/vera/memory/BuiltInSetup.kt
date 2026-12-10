package de.vera.memory

import de.vera.character.BuiltInFigures
import de.vera.core.model.CharacterId
import java.util.UUID

/**
 * Anlegen mitgelieferter Figuren (Drei Figuren Paket 2). Bisher lag das nur in der App (`Characters.addBuiltIn`); hier ist
 * es JVM-testbar und kann ein Paar (Mara ↔ Daniel) samt Kanten im Rollennetz anlegen. Jede Figur wird neu angelegt,
 * bestehende Figuren bleiben unverändert. Freigaben werden nie gesetzt: Romantik und 18+ laufen über Rolle und Prüfung wie
 * bei jeder Figur.
 */
class BuiltInSetup(
    private val db: SqlDb,
    private val chat: ChatRepository,
    private val settings: CharacterSettingsRepository,
    private val roles: RoleStore,
) {
    /** Eine Figur anlegen; Rolle zur Nutzerfigur wie in [BuiltInFigures.Figure.roleId]. */
    fun install(figure: BuiltInFigures.Figure, newId: CharacterId, sortOrder: Int): CharacterId {
        settings.create(newId, figure.character, sortOrder, chat)
        figure.roleId?.let { runCatching { roles.setUserRole(newId, it, figure.roleLabel) } }
        return newId
    }

    /**
     * Paar anlegen: beide Figuren neu, dazu die Kanten in beide Richtungen (Partnerschaft, aktiv). Die Kante beschreibt
     * nur die Beziehung der beiden zueinander; die Beziehung jeder Figur zum Nutzer bleibt eigenständig.
     */
    fun installPair(a: BuiltInFigures.Figure, aId: CharacterId, b: BuiltInFigures.Figure, bId: CharacterId, sortOrder: Int): Pair<CharacterId, CharacterId> =
        db.transaction {
            require(a.partnerKey == b.key && b.partnerKey == a.key) { "Keine Paar-Figuren" }
            install(a, aId, sortOrder)
            install(b, bId, sortOrder + 1)
            // Kante von → nach trägt, was „nach“ für „von“ ist (wie bei der Nutzerrolle): Mara → Daniel = „Partner“.
            link(aId, bId, b)
            link(bId, aId, a)
            aId to bId
        }

    private fun link(from: CharacterId, to: CharacterId, toFigure: BuiltInFigures.Figure) {
        roles.saveEdge(
            RoleEdge(
                edgeId = UUID.randomUUID().toString(), from = from.value, to = to.value, roleId = toFigure.partnerRoleId,
                label = toFigure.partnerLabel, status = "AKTIV", sinceText = PAIR_SINCE, contactFrequency = "TAEGLICH",
                closeness = "HOCH", trust = "HOCH", sharedHistory = PAIR_HISTORY,
            ),
        )
    }

    companion object {
        /**
         * build-305 schrieb an die Paar-Kanten die eigene statt der Partner-Beschriftung (Mara → Daniel „Partnerin“).
         * Tauscht genau diese Fälle (role.partnerin, Beschriftung = eigene Partnerbeschriftung der Figur). Idempotent.
         */
        fun repairPairLabels(db: SqlDb): Int = db.transaction {
            var n = 0
            BuiltInFigures.PAIRS.forEach { (a, b) ->
                listOf(a to b, b to a).forEach { (from, to) ->
                    val ids = db.query(
                        """SELECT e.edge_id FROM relationship_edges e
                           JOIN characters f ON f.character_id = e.from_node JOIN characters t ON t.character_id = e.to_node
                           WHERE e.role_id = ? AND e.label = ? AND f.name = ? AND t.name = ?""",
                        from.partnerRoleId, from.partnerLabel, from.character.name, to.character.name,
                    ) { it.string(0)!! }
                    ids.forEach { db.execute("UPDATE relationship_edges SET label = ? WHERE edge_id = ?", to.partnerLabel, it); n++ }
                }
            }
            n
        }

        const val PAIR_SINCE = "seit sechs Jahren"
        const val PAIR_HISTORY = "wohnen zusammen in der Wohnung nebenan"
    }
}
