package de.vera.relationship.roles

/** Art einer Kante für die Familienprüfung im Beziehungsnetz (Bericht §B4). */
enum class EdgeKind { FAMILY, PARTNER, OTHER }

/** Kante „[to] ist für [from]: …“. Knoten: [RelationGraph.USER] oder eine Figuren-ID. */
data class GraphEdge(val from: String, val to: String, val kind: EdgeKind)

/**
 * Familiengraph einer Storyline. Eine Figur ist Familie der Nutzerfigur, wenn ein Weg aus Familien- und
 * Partnerschaftskanten mit mindestens einer Familienkante sie verbindet (Stiefmutter über den Vater,
 * Schwägerin über die Partnerin). Richtung spielt keine Rolle. Freundschaften zählen nicht.
 */
class RelationGraph(edges: List<GraphEdge>) {
    private val adj: Map<String, List<Pair<String, Boolean>>> = buildMap<String, MutableList<Pair<String, Boolean>>> {
        edges.filter { it.kind != EdgeKind.OTHER && it.from != it.to }.forEach { e ->
            val fam = e.kind == EdgeKind.FAMILY
            getOrPut(e.from) { mutableListOf() } += e.to to fam
            getOrPut(e.to) { mutableListOf() } += e.from to fam
        }
    }

    /** Einfache Wege (kein Knoten doppelt), damit „Pias Schwester“ nicht über Pia zurück Pia selbst zur Familie macht. */
    fun isFamilyOf(a: String, b: String): Boolean {
        val onPath = HashSet<String>()
        fun dfs(node: String, fam: Boolean, depth: Int): Boolean {
            if (node == b) return fam
            if (depth >= MAX_DEPTH) return false
            onPath += node
            for ((next, edgeFam) in adj[node].orEmpty()) {
                if (next in onPath) continue
                if (dfs(next, fam || edgeFam, depth + 1)) { onPath -= node; return true }
            }
            onPath -= node
            return false
        }
        return a != b && dfs(a, false, 0)
    }

    fun isFamilyOfUser(characterId: String) = isFamilyOf(USER, characterId)

    companion object {
        const val USER = "user"
        /** Weiter entfernte Verwandtschaft über mehr als 8 Schritte spielt in einer Geschichte keine Rolle. */
        private const val MAX_DEPTH = 8
    }
}

/**
 * Eignungsprüfung je Figur (Bericht §B5). Läuft im Code vor jedem Prompt, wird nie gespeichert und kann vom Modell
 * nicht beeinflusst werden. Ergebnis geht in [de.vera.relationship.consent.AdultPolicy] (18+) und in die
 * Nähe-Obergrenze (Romantik).
 */
object RoleGate {

    enum class Reason { FAMILY, MINOR_CONTEXT, UNCLEAR, NO_ROLE, POWER_NOT_ACKNOWLEDGED, FRIENDSHIP_ONLY, ADULT_LOCKED }

    /** Sperrt Romantik und 18+ fest, unabhängig von Rolle und Freitext (mitgelieferte Figur „nur Freundschaft“). */
    fun friendshipOnly(r: Result): Result = r.copy(adultAllowed = false, romanceAllowed = false, reason = Reason.FRIENDSHIP_ONLY)

    /** Sperrt nur den Erwachsenenbereich fest; Romantik bleibt, wie Rolle und Freitext es erlauben. */
    fun adultLocked(r: Result): Result = if (!r.adultAllowed && r.reason != null && r.reason != Reason.NO_ROLE) r
        else r.copy(adultAllowed = false, reason = Reason.ADULT_LOCKED)

    data class Result(
        /** Strengste Klasse aus Rolle, Freitext und Graph. */
        val adultClass: AdultClass,
        /** Darf der 18+-Bereich überhaupt geprüft werden? */
        val adultAllowed: Boolean,
        /** Ist Romantik (ohne 18+) möglich? */
        val romanceAllowed: Boolean,
        val reason: Reason?,
    ) {
        val isFamily: Boolean get() = adultClass == AdultClass.FAMILY
    }

    data class Input(
        /** Klasse der Rolle der Figur zur Nutzerfigur; null = noch keine Rolle gewählt. */
        val roleClass: AdultClass?,
        /** Aus [RoleClassifier.freeTextClass] über Beschreibung, Beruf, Vorgeschichte. */
        val freeTextClass: AdultClass? = null,
        /** Aus [RelationGraph.isFamilyOfUser]. */
        val familyByGraph: Boolean = false,
        /** Bestätigung „außerhalb des Berufs, auf Augenhöhe“ an der Beziehung. */
        val powerAcknowledged: Boolean = false,
    )

    fun evaluate(i: Input): Result {
        val cls = AdultClass.strictest(
            i.roleClass ?: AdultClass.UNCLEAR,
            i.freeTextClass,
            if (i.familyByGraph) AdultClass.FAMILY else null,
        )!!
        return when (cls) {
            AdultClass.FAMILY -> Result(cls, adultAllowed = false, romanceAllowed = false, reason = Reason.FAMILY)
            AdultClass.MINOR_CONTEXT -> Result(cls, adultAllowed = false, romanceAllowed = false, reason = Reason.MINOR_CONTEXT)
            // Ohne gewählte Rolle bleibt Romantik wie bisher möglich (bestehende Figuren), 18+ nicht.
            AdultClass.UNCLEAR -> if (i.roleClass == null) Result(cls, false, true, Reason.NO_ROLE) else Result(cls, false, false, Reason.UNCLEAR)
            AdultClass.POWER_REVIEW -> if (i.powerAcknowledged) Result(cls, true, true, null) else Result(cls, false, true, Reason.POWER_NOT_ACKNOWLEDGED)
            AdultClass.ELIGIBLE -> Result(cls, true, true, null)
        }
    }

    /** Neutraler Satz für die Oberfläche (§10: keine Anleitung zum Freischalten). */
    fun notice(r: Result): String? = when (r.reason) {
        null -> null
        Reason.FAMILY -> "Familienrolle: Alltag, Gespräche und Geschichten, ohne Romantik und ohne Erwachsenenbereich."
        Reason.MINOR_CONTEXT -> "Diese Rolle gehört zu Schule oder Kindheit: ohne Romantik und ohne Erwachsenenbereich."
        Reason.UNCLEAR -> "Diese Rolle ist nicht eindeutig. Für sie gibt es keinen Erwachsenenbereich."
        Reason.NO_ROLE -> "Für den Erwachsenenbereich braucht diese Figur zuerst eine Rolle unter „Beziehung & Rolle“."
        Reason.POWER_NOT_ACKNOWLEDGED -> "Berufliche Rolle mit Machtgefälle: Der Erwachsenenbereich braucht die Bestätigung, dass ihr euch außerhalb des Berufs auf Augenhöhe begegnet."
        Reason.FRIENDSHIP_ONLY -> "Diese Figur ist fest als Freundschaft angelegt: ohne Romantik und ohne Erwachsenenbereich."
        Reason.ADULT_LOCKED -> "Für diese Figur gibt es fest keinen Erwachsenenbereich."
    }
}

/**
 * Familienprüfung für Szenentext und Nachrichten (neben [de.vera.relationship.consent.AgeGuard]).
 * Szenenrahmen: jedes Familienwort sperrt. Laufende Szene: nur mit Bezug zum Gegenüber oder als Anrede.
 */
object FamilyGuard {
    private val ADDRESS = setOf("mami", "papi", "mama", "papa", "mommy", "mummy", "daddy", "schwesterchen", "bruederchen", "bruderherz", "schwesterherz", "sis", "mutti", "vati")

    fun checkSceneSetting(text: String): Boolean =
        RoleText.tokens(text).any(RoleClassifier::isFamilyToken) || RoleClassifier.relationalFamily(text)

    fun checkTurn(text: String): Boolean =
        RoleClassifier.relationalFamily(text) || RoleText.tokens(text).any { it in ADDRESS }
}
