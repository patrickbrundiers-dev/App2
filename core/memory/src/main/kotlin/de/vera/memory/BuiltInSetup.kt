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
            link(aId, a, bId)
            link(bId, b, aId)
            aId to bId
        }

    private fun link(from: CharacterId, figure: BuiltInFigures.Figure, to: CharacterId) {
        roles.saveEdge(
            RoleEdge(
                edgeId = UUID.randomUUID().toString(), from = from.value, to = to.value, roleId = figure.partnerRoleId,
                label = figure.partnerLabel, status = "AKTIV", sinceText = PAIR_SINCE, contactFrequency = "TAEGLICH",
                closeness = "HOCH", trust = "HOCH", sharedHistory = PAIR_HISTORY,
            ),
        )
    }

    companion object {
        const val PAIR_SINCE = "seit sechs Jahren"
        const val PAIR_HISTORY = "wohnen zusammen in der Wohnung nebenan"
    }
}
