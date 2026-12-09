package de.vera.relationship.domain

/**
 * Ernster Moment (Szenario 1.1 §15.1/§15.2, Konzept §6/§13): Kummer, Sorge, Verlust, Krankheit, Streit oder ein offener
 * Konflikt. Dann gibt es für diese Antwort kaum Emojis, keine inneren Gedanken und (Paket 3) keine Eigeninitiative.
 * Absichtlich großzügig: lieber einmal zu ruhig als unpassend verspielt.
 */
object SeriousTurn {
    private val STEMS = listOf(
        "traurig", "weinen", "geweint", "heule", "gestorben", "verstorben", "beerdigung", "trauer", "tod ", "tot.",
        "krank", "krankenhaus", "diagnose", "operation", "angst", "panik", "depress", "einsam", "verzweifel", "hoffnungslos",
        "sorgen", "mache mir sorgen", "gekündigt", "kündigung", "arbeitslos", "getrennt", "trennung", "schluss gemacht",
        "verlassen", "streit", "unfall", "schmerzen", "überfordert", "kann nicht mehr", "nicht mehr leben", "suizid",
        "umbringen", "selbstverletz", "schlimmer tag", "mies", "beschissen", "geht mir schlecht", "gehts mir schlecht",
    )

    fun detect(userText: String, openConflict: Boolean = false): Boolean {
        if (openConflict) return true
        val t = " " + userText.lowercase().replace(Regex("\\s+"), " ") + " "
        return STEMS.any { it in t }
    }
}
