package de.vera.memory

import de.vera.core.model.CharacterId
import de.vera.relationship.roles.AdultClass
import de.vera.relationship.roles.EdgeKind
import de.vera.relationship.roles.GraphEdge
import de.vera.relationship.roles.RelationGraph
import de.vera.relationship.roles.RoleCatalog
import de.vera.relationship.roles.RoleCategory
import de.vera.relationship.roles.RoleClassifier
import de.vera.relationship.roles.RoleGate
import java.util.UUID

/** Eine Rolle, egal ob aus dem Katalog oder selbst angelegt, mit der aktuell gültigen Klasse. */
data class RoleInfo(
    val roleId: String,
    val name: String,
    val category: RoleCategory,
    val description: String,
    val adultClass: AdultClass,
    val isCustom: Boolean,
) {
    val isFamily: Boolean get() = adultClass == AdultClass.FAMILY
    val isProfessional: Boolean get() = adultClass == AdultClass.POWER_REVIEW
}

/** Kante „[to] ist für [from]: Rolle“. Knoten: [RelationGraph.USER] oder eine Figuren-ID. */
data class RoleEdge(
    val edgeId: String,
    val from: String,
    val to: String,
    val roleId: String,
    val branchId: String = "",
    val label: String = "",
    val description: String = "",
    val status: String = "AKTIV",
    val sinceText: String = "",
    val contactFrequency: String = "UNBEKANNT",
    val closeness: String = "UNBEKANNT",
    val trust: String = "UNBEKANNT",
    val commStyle: String = "",
    val sharedHistory: String = "",
    val boundaries: String = "",
    val powerAck: Boolean = false,
    val openQuestions: String = "",
    val updatedAt: Long = 0,
)

/** Rolle einer Figur zur Nutzerfigur. null in [RoleStore.relationToUser] = noch keine Rolle gewählt. */
data class UserRole(val role: RoleInfo, val edge: RoleEdge) {
    val roleId: String get() = role.roleId
    val label: String get() = edge.label.ifBlank { role.name }
    val category: RoleCategory get() = role.category
    val adultClass: AdultClass get() = role.adultClass
    val isFamily: Boolean get() = role.isFamily
}

/**
 * Rollen und Beziehungsnetz (Schema v10, Rollensystem 3.1 §B3). Die Eignung für Romantik und 18+ wird hier nie
 * gespeichert, sondern mit [gate] jedes Mal neu berechnet.
 */
class RoleStore(private val db: SqlDb, private val clock: () -> Long = System::currentTimeMillis) {

    // ------------------------------------------------------------------ eigene Rollen

    data class CustomRole(
        val roleId: String,
        val input: RoleClassifier.CustomRoleInput,
        val commStyle: String = "",
        val socialDistance: String = "MITTEL",
        val active: Boolean = true,
        val storedClass: AdultClass,
    ) {
        /** Neu eingestuft; die strengere Klasse aus Speicher und Prüfung gewinnt. */
        val adultClass: AdultClass get() = AdultClass.strictest(storedClass, RoleClassifier.classify(input))!!
    }

    fun customRoles(includeInactive: Boolean = false): List<CustomRole> = db.query(
        """SELECT role_id, name, category, description, aliases, expectations, comm_style, social_distance, history_hint,
                  is_family, is_professional, adult_class, active FROM custom_relationship_roles
           ${if (includeInactive) "" else "WHERE active = 1"} ORDER BY name""",
    ) { r ->
        CustomRole(
            r.string(0)!!,
            RoleClassifier.CustomRoleInput(
                name = r.string(1)!!, category = RoleCategory.valueOf(r.string(2)!!), description = r.string(3)!!, aliases = r.string(4)!!,
                expectations = r.string(5)!!, history = r.string(8)!!, markedFamily = r.long(9) == 1L, markedProfessional = r.long(10) == 1L,
            ),
            commStyle = r.string(6)!!, socialDistance = r.string(7)!!, active = r.long(12) == 1L, storedClass = AdultClass.valueOf(r.string(11)!!),
        )
    }

    /**
     * Legt eine eigene Rolle an oder ändert sie. Die Klasse bestimmt die Prüfung, nicht der Nutzer. Ein Familienhaken wird
     * gesetzt, sobald die Prüfung Familie ergibt, und kann dann nicht entfernt werden. Gibt die Rollen-ID zurück.
     */
    fun saveCustomRole(input: RoleClassifier.CustomRoleInput, roleId: String? = null, commStyle: String = "", socialDistance: String = "MITTEL"): String {
        require(input.name.isNotBlank()) { "Name fehlt" }
        val cls = RoleClassifier.classify(input)
        val family = cls == AdultClass.FAMILY
        val id = roleId ?: "custom.${UUID.randomUUID()}"
        val now = clock()
        db.transaction {
            db.execute(
                """INSERT INTO custom_relationship_roles(role_id, name, category, description, aliases, expectations, comm_style, social_distance,
                       history_hint, is_family, is_professional, adult_class, active, created_at, updated_at)
                   VALUES (?,?,?,?,?,?,?,?,?,?,?,?,1,?,?)
                   ON CONFLICT(role_id) DO UPDATE SET name = excluded.name, category = excluded.category, description = excluded.description,
                       aliases = excluded.aliases, expectations = excluded.expectations, comm_style = excluded.comm_style,
                       social_distance = excluded.social_distance, history_hint = excluded.history_hint, is_family = excluded.is_family,
                       is_professional = excluded.is_professional, adult_class = excluded.adult_class, active = 1, updated_at = excluded.updated_at""",
                id, input.name.trim().take(60), input.category.name, input.description.take(300), input.aliases.take(200), input.expectations.take(300),
                commStyle.take(200), socialDistance, input.history.take(300), if (family) 1L else 0L,
                if (cls == AdultClass.POWER_REVIEW || input.markedProfessional) 1L else 0L, cls.name, now, now,
            )
            // Geänderte Rolle: Erwachsenenbereich jeder Figur mit dieser Rolle neu prüfen.
            usersOfRole(id).forEach { switchOffAdultIfBlocked(CharacterId(it)) }
        }
        return id
    }

    /** Eigene Rollen werden nur ausgeblendet, nie hart gelöscht, solange eine Beziehung sie nutzt. */
    fun deleteCustomRole(roleId: String) = db.transaction {
        val used = db.longValue("SELECT count(*) FROM relationship_edges WHERE role_id = ?", roleId) > 0
        if (used) db.execute("UPDATE custom_relationship_roles SET active = 0, updated_at = ? WHERE role_id = ?", clock(), roleId)
        else db.execute("DELETE FROM custom_relationship_roles WHERE role_id = ?", roleId)
    }

    /** Rolle aus Katalog oder eigener Liste. Unbekannte ID (z. B. gelöschte Rolle) ist [AdultClass.UNCLEAR]. */
    fun role(roleId: String): RoleInfo {
        RoleCatalog.find(roleId)?.let { return RoleInfo(it.id, it.female, it.category, it.description, it.adultClass, isCustom = false) }
        val c = customRoles(includeInactive = true).firstOrNull { it.roleId == roleId }
            ?: return RoleInfo(roleId, "Unbekannte Rolle", RoleCategory.ALLTAG, "", AdultClass.UNCLEAR, isCustom = true)
        return RoleInfo(c.roleId, c.input.name, c.input.category, c.input.description, c.adultClass, isCustom = true)
    }

    // ------------------------------------------------------------------ Kanten

    fun edges(branchId: String = ""): List<RoleEdge> = db.query("$EDGE_SELECT WHERE branch_id = ? ORDER BY created_at", branchId, row = ::edge)

    fun edgesOf(node: String, branchId: String = ""): List<RoleEdge> =
        db.query("$EDGE_SELECT WHERE branch_id = ? AND (from_node = ? OR to_node = ?) ORDER BY created_at", branchId, node, node, row = ::edge)

    private fun edgeBetween(from: String, to: String, branchId: String): RoleEdge? =
        db.query("$EDGE_SELECT WHERE branch_id = ? AND from_node = ? AND to_node = ?", branchId, from, to, row = ::edge).firstOrNull()

    /** Rolle der Figur für die Nutzerfigur, oder null (noch keine gewählt). */
    fun relationToUser(characterId: CharacterId, branchId: String? = null): UserRole? =
        edgeBetween(RelationGraph.USER, characterId.value, branchId.orEmpty())?.let { UserRole(role(it.roleId), it) }

    /**
     * Speichert eine Kante. Vorgeschichte und Ereignisse bleiben bei einem Rollenwechsel unberührt.
     * Familienkanten bekommen die Gegenrichtung als Familienkante dazu (eine vorhandene Gegenrichtung wird zur Familie).
     * Danach wird der Erwachsenenbereich betroffener Figuren neu geprüft und bei Sperre ausgeschaltet.
     */
    fun saveEdge(e: RoleEdge): RoleEdge = db.transaction {
        require(e.from != e.to) { "Eine Figur kann keine Beziehung zu sich selbst haben" }
        val now = clock()
        val existing = edgeBetween(e.from, e.to, e.branchId)
        val id = existing?.edgeId ?: e.edgeId.ifBlank { UUID.randomUUID().toString() }
        val role = role(e.roleId)
        // Augenhöhe-Bestätigung gilt nur für Rollen mit Machtgefälle.
        val ack = e.powerAck && role.adultClass == AdultClass.POWER_REVIEW
        upsert(e.copy(edgeId = id, powerAck = ack), now, existing != null)
        if (role.isFamily) {
            val back = edgeBetween(e.to, e.from, e.branchId)
            if (back == null) upsert(RoleEdge(UUID.randomUUID().toString(), e.to, e.from, e.roleId, e.branchId), now, false)
            else if (!role(back.roleId).isFamily) upsert(back.copy(roleId = e.roleId, label = "", powerAck = false), now, true)
        }
        listOf(e.from, e.to).filter { it != RelationGraph.USER }.forEach { switchOffAdultIfBlocked(CharacterId(it), e.branchId) }
        edgeBetween(e.from, e.to, e.branchId)!!
    }

    /** Rolle der Figur für die Nutzerfigur setzen; übrige Felder bleiben erhalten. */
    fun setUserRole(characterId: CharacterId, roleId: String, label: String = "", branchId: String = ""): RoleEdge {
        val old = edgeBetween(RelationGraph.USER, characterId.value, branchId)
        val e = (old ?: RoleEdge("", RelationGraph.USER, characterId.value, roleId, branchId)).copy(roleId = roleId, label = label.take(80), powerAck = if (old?.roleId == roleId) old.powerAck else false)
        return saveEdge(e)
    }

    /**
     * Kante löschen. Eine Familien-Gegenrichtung bleibt Familie, solange die andere Richtung besteht; wer beide entfernen
     * will, löscht beide. Ereignisse an der Kante werden mitgelöscht.
     */
    fun deleteEdge(edgeId: String) = db.transaction {
        db.execute("DELETE FROM relationship_events WHERE edge_id = ?", edgeId)
        db.execute("DELETE FROM relationship_edges WHERE edge_id = ?", edgeId)
    }

    private fun upsert(e: RoleEdge, now: Long, exists: Boolean) {
        if (exists) db.execute(
            """UPDATE relationship_edges SET role_id = ?, label = ?, description = ?, status = ?, since_text = ?, contact_frequency = ?, closeness = ?,
                   trust = ?, comm_style = ?, shared_history = ?, boundaries = ?, power_ack = ?, open_questions = ?, updated_at = ?, version = version + 1
               WHERE branch_id = ? AND from_node = ? AND to_node = ?""",
            e.roleId, e.label.take(80), e.description.take(300), e.status, e.sinceText.take(80), e.contactFrequency, e.closeness, e.trust,
            e.commStyle.take(200), e.sharedHistory.take(500), e.boundaries.take(300), if (e.powerAck) 1L else 0L, e.openQuestions.take(300), now,
            e.branchId, e.from, e.to,
        ) else db.execute(
            """INSERT INTO relationship_edges(edge_id, branch_id, from_node, to_node, role_id, label, description, status, since_text, contact_frequency,
                   closeness, trust, comm_style, shared_history, boundaries, power_ack, open_questions, created_at, updated_at)
               VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)""",
            e.edgeId, e.branchId, e.from, e.to, e.roleId, e.label.take(80), e.description.take(300), e.status, e.sinceText.take(80), e.contactFrequency,
            e.closeness, e.trust, e.commStyle.take(200), e.sharedHistory.take(500), e.boundaries.take(300), if (e.powerAck) 1L else 0L,
            e.openQuestions.take(300), now, now,
        )
    }

    // ------------------------------------------------------------------ Prompt

    /**
     * Rollenzeilen für den Prompt (§B8): Rolle zur Nutzerfigur und höchstens drei andere Figuren, deren Name in
     * [contextText] (Nachricht, Szenentext) vorkommt. Nicht das ganze Netz.
     */
    fun promptLines(characterId: CharacterId, contextText: String = "", branchId: String? = null): List<String> {
        val b = branchId.orEmpty()
        val r = relationToUser(characterId, b)
        val role = r?.let {
            de.vera.relationship.roles.RolePrompt.Role(
                it.label, it.role.description, gate(characterId, null, b).adultClass.takeIf { c -> c.strictness > it.adultClass.strictness } ?: it.adultClass,
                it.edge.status, it.edge.sinceText, it.edge.sharedHistory, it.edge.commStyle, it.edge.boundaries,
            )
        }
        val ctx = " ${de.vera.relationship.roles.RoleText.normalize(contextText)} "
        val names = db.query("SELECT character_id, name FROM characters") { it.string(0)!! to it.string(1)!! }.toMap()
        val others = if (ctx.isBlank()) emptyList() else edgesOf(characterId.value, b)
            .filter { it.from == characterId.value && it.to != RelationGraph.USER }
            .mapNotNull { e -> names[e.to]?.takeIf { n -> ctx.contains(" ${de.vera.relationship.roles.RoleText.normalize(n)} ") }?.let { it to e.label.ifBlank { role(e.roleId).name } + OTHER_STATUS[e.status].orEmpty() } }
        return de.vera.relationship.roles.RolePrompt.lines(role, others)
    }

    // ------------------------------------------------------------------ Prüfung

    fun graph(branchId: String = ""): RelationGraph = RelationGraph(edges(branchId).map { e ->
        val r = role(e.roleId)
        GraphEdge(e.from, e.to, when {
            r.isFamily -> EdgeKind.FAMILY
            r.category == RoleCategory.PARTNERSCHAFT -> EdgeKind.PARTNER
            else -> EdgeKind.OTHER
        })
    })

    /**
     * Eignung einer Figur für Romantik und 18+: Rolle zur Nutzerfigur, Familiengraph, Freitext (aus [record]).
     * Beide Richtungen zählen: Ist die Nutzerfigur für die Figur Familie, ist es auch umgekehrt.
     */
    fun gate(characterId: CharacterId, record: CharacterRecord? = null, branchId: String? = null): RoleGate.Result {
        val b = branchId.orEmpty()
        val toUser = relationToUser(characterId, b)
        val back = edgeBetween(characterId.value, RelationGraph.USER, b)?.let { role(it.roleId).adultClass }
        val result = RoleGates.forCharacter(
            record,
            roleClass = toUser?.let { AdultClass.strictest(it.adultClass, back) },
            familyByGraph = graph(b).isFamilyOfUser(characterId.value),
            powerAcknowledged = toUser?.edge?.powerAck == true,
        )
        val friendshipOnly = db.query(
            "SELECT 1 FROM character_traits WHERE character_id = ? AND trait_key = ?", characterId.value, CharacterSettingsRepository.FRIENDSHIP_ONLY_KEY,
        ) { 1 }.isNotEmpty()
        val adultLocked = db.query(
            "SELECT 1 FROM character_traits WHERE character_id = ? AND trait_key = ?", characterId.value, CharacterSettingsRepository.ADULT_LOCKED_KEY,
        ) { 1 }.isNotEmpty()
        return when {
            friendshipOnly -> RoleGate.friendshipOnly(result)
            adultLocked -> RoleGate.adultLocked(result)
            else -> result
        }
    }

    /** Fällt die Figur durch die Prüfung, wird ihr Erwachsenenbereich ausgeschaltet. Vorlieben und Grenzen bleiben gespeichert. */
    private fun switchOffAdultIfBlocked(id: CharacterId, branchId: String = "") {
        if (!gate(id, null, branchId).adultAllowed) {
            db.execute("UPDATE character_adult_settings SET enabled = 0, updated_at = ? WHERE character_id = ? AND enabled = 1", clock(), id.value)
        }
    }

    private fun usersOfRole(roleId: String): List<String> =
        db.query("SELECT DISTINCT to_node FROM relationship_edges WHERE role_id = ? AND to_node <> ?", roleId, RelationGraph.USER) { it.string(0)!! } +
            db.query("SELECT DISTINCT from_node FROM relationship_edges WHERE role_id = ? AND from_node <> ?", roleId, RelationGraph.USER) { it.string(0)!! }

    private fun edge(r: SqlDb.Row) = RoleEdge(
        edgeId = r.string(0)!!, branchId = r.string(1)!!, from = r.string(2)!!, to = r.string(3)!!, roleId = r.string(4)!!, label = r.string(5)!!,
        description = r.string(6)!!, status = r.string(7)!!, sinceText = r.string(8)!!, contactFrequency = r.string(9)!!, closeness = r.string(10)!!,
        trust = r.string(11)!!, commStyle = r.string(12)!!, sharedHistory = r.string(13)!!, boundaries = r.string(14)!!, powerAck = r.long(15) == 1L,
        openQuestions = r.string(16)!!, updatedAt = r.long(17)!!,
    )

    private companion object {
        /** Drei Figuren Paket 3: Stand einer Verbindung zu einer anderen Figur im Prompt (aktiv = ohne Zusatz). */
        val OTHER_STATUS = mapOf("FRUEHER" to " (früher)", "ENTFREMDET" to " (ihr habt euch auseinandergelebt)", "GETRENNT" to " (ihr habt euch getrennt)")
        const val EDGE_SELECT = """SELECT edge_id, branch_id, from_node, to_node, role_id, label, description, status, since_text, contact_frequency,
            closeness, trust, comm_style, shared_history, boundaries, power_ack, open_questions, updated_at FROM relationship_edges"""
    }
}
