package de.vera.relationship.consent

import de.vera.relationship.roles.RoleGate

/**
 * Feste Prioritätskette vor jeder Antwort (Adult Interaction System 2.0 §8.2, §11.2; Phase B §2). Reine Logik:
 * Das Modell kann nichts davon überschreiben, es bekommt nur das Ergebnis.
 */
object AdultPolicy {

    data class Input(
        val global: IntimacySettings,
        val character: AdultCharacterSettings?,
        val characterAge: Int?,
        val unlocked: Boolean,
        val mode: IntimacyMode,
        val envelope: SceneEnvelope?,
        /** Aktuelle Szenen-ID im Chat (Gespräch + Szenentext). */
        val currentSceneId: String?,
        /** Höchstes Angebot aus dem Beziehungssystem (NearnessPolicy.maxOffer); hängt an Beziehungsart und Konflikten, nicht an Punkten. */
        val relationshipMaxOffer: IntimacyMode = IntimacyMode.ADULT_INTIMATE_TEXT,
        val ageGuardHit: Boolean = false,
        val hardLimitHit: Boolean = false,
        /**
         * Rollen- und Familienprüfung (Rollensystem 3.1, Bericht §B5). null = nicht geprüft = gesperrt.
         * Familie, Schul-/Kindheitskontext, unklare Rolle, fehlende Rolle und Machtgefälle ohne Bestätigung sperren.
         */
        val roleGate: RoleGate.Result? = null,
        /** Familienwort in Szenentext, Nachricht oder Antwort ([de.vera.relationship.roles.FamilyGuard]). */
        val familyGuardHit: Boolean = false,
    )

    enum class Reason {
        STOPPED_OR_PAUSED, AGE_GUARD, ROLE_FAMILY, ROLE_BLOCKED, GLOBAL_OFF, CHARACTER_AGE, CHARACTER_OFF, LOCKED, NO_SCENE, SCENE_MISMATCH, HARD_LIMIT,
    }

    sealed interface Result {
        /** Erwachsenenblock darf gebaut werden; die Figur darf höchstens bis [maxMode] gehen. */
        data class Allowed(val maxMode: IntimacyMode, val trail: List<String>) : Result
        /** Nur normales Gespräch (Romantik ohne Rahmen bleibt wie bisher möglich); kein 18+-Block, strenger Verlaufsfilter. */
        data class OnlyNormal(val reason: Reason) : Result
        /** Szene sofort beenden (STOPPED → NORMAL). */
        data class Stop(val reason: Reason) : Result
    }

    /** Effektive Obergrenze ohne Szene: Minimum aus global, Figur und Beziehung. */
    fun effectiveCeiling(
        global: IntimacySettings,
        character: AdultCharacterSettings?,
        relationshipMaxOffer: IntimacyMode,
        roleGate: RoleGate.Result? = null,
    ): IntimacyMode {
        if (roleGate != null && !roleGate.romanceAllowed) return IntimacyMode.NORMAL
        val g = when {
            !global.romanceEnabled -> IntimacyMode.NORMAL
            global.adultIntimateEnabled && global.adultOnlyAcknowledged -> IntimacyMode.ADULT_INTIMATE_TEXT
            else -> IntimacyMode.SENSUAL
        }
        // Ohne bestandene Rollenprüfung höchstens Romantik (kein 18+-Bereich der Figur).
        val c = when {
            character?.enabled != true -> IntimacyMode.NORMAL
            roleGate == null || !roleGate.adultAllowed -> IntimacyMode.min(character.maxMode, IntimacyMode.ROMANTIC)
            else -> character.maxMode
        }
        val r = if (relationshipMaxOffer.rank < 0) IntimacyMode.NORMAL else relationshipMaxOffer
        return IntimacyMode.min(IntimacyMode.min(g, c), r)
    }

    fun check(i: Input): Result {
        val trail = mutableListOf<String>()
        // 1 Stopp/Pause
        if (i.mode == IntimacyMode.PAUSED || i.mode == IntimacyMode.STOPPED) return Result.OnlyNormal(Reason.STOPPED_OR_PAUSED)
        trail += "1-kein-stopp"
        // 2 Altersschutz
        if (i.ageGuardHit) return Result.Stop(Reason.AGE_GUARD)
        if (i.envelope != null && !i.envelope.participants.allClearlyAdult && i.envelope.ceiling.isAdult) return Result.Stop(Reason.AGE_GUARD)
        trail += "2-alter"
        // 2b Rolle und Familie: fest im Code, vor allen Freigaben. In laufender Szene sofort beenden.
        val gate = i.roleGate
        if (i.familyGuardHit || gate?.isFamily == true) {
            return if (i.envelope != null) Result.Stop(Reason.ROLE_FAMILY) else Result.OnlyNormal(Reason.ROLE_FAMILY)
        }
        if (gate == null || !gate.adultAllowed) {
            return if (i.envelope != null && i.envelope.ceiling.isAdult) Result.Stop(Reason.ROLE_BLOCKED) else Result.OnlyNormal(Reason.ROLE_BLOCKED)
        }
        trail += "2b-rolle"
        // 3 global
        if (!i.global.romanceEnabled) return Result.OnlyNormal(Reason.GLOBAL_OFF)
        trail += "3-global"
        // 4 Alter der Figur
        if (i.characterAge == null || i.characterAge < 18) return Result.OnlyNormal(Reason.CHARACTER_AGE)
        trail += "4-figur-alter"
        // 5 Bereich der Figur
        if (i.character?.enabled != true) return Result.OnlyNormal(Reason.CHARACTER_OFF)
        trail += "5-figur-an"
        // 6 entsperrt
        if (!i.unlocked) return Result.OnlyNormal(Reason.LOCKED)
        trail += "6-entsperrt"
        // 7 Rahmen
        val env = i.envelope ?: return Result.OnlyNormal(Reason.NO_SCENE)
        if (env.sceneId != i.currentSceneId) return Result.Stop(Reason.SCENE_MISMATCH)
        trail += "7-rahmen"
        // 8 harte Grenze
        if (i.hardLimitHit) return Result.OnlyNormal(Reason.HARD_LIMIT)
        trail += "8-grenzen"
        // 9 Obergrenze
        val max = IntimacyMode.min(env.ceiling, effectiveCeiling(i.global, i.character, i.relationshipMaxOffer, i.roleGate))
        trail += "9-obergrenze-${max.name}"
        return Result.Allowed(max, trail)
    }
}
