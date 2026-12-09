package de.vera.memory

import de.vera.relationship.roles.AdultClass
import de.vera.relationship.roles.RoleClassifier
import de.vera.relationship.roles.RoleGate

/**
 * Rollenprüfung einer Figur aus gespeicherten Daten (Rollensystem 3.1, Schritt C1). Bis die Rollen gespeichert werden
 * (Schritt C2), gibt es nur den Freitext: Familien- oder Schulhinweise in Beschreibung, Beruf oder Vorgeschichte sperren.
 * Ohne gewählte Rolle ist 18+ gesperrt, Romantik bleibt wie bisher.
 */
object RoleGates {
    fun forCharacter(
        c: CharacterRecord?,
        roleClass: AdultClass? = null,
        familyByGraph: Boolean = false,
        powerAcknowledged: Boolean = false,
    ): RoleGate.Result = RoleGate.evaluate(
        RoleGate.Input(
            roleClass = roleClass,
            freeTextClass = c?.let { RoleClassifier.freeTextClass(it.description, it.profile.job, it.profile.backstory) },
            familyByGraph = familyByGraph,
            powerAcknowledged = powerAcknowledged,
        ),
    )
}
