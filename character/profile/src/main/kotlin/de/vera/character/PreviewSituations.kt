package de.vera.character

/**
 * Testsituationen für die Vorschau (Charakter-Zentrale 3.0, Bereich 22): typische Nachrichten, an denen man sieht,
 * ob die Einstellungen wirken. Die Vorschau speichert nichts (kein Verlauf, kein Gedächtnis, keine Beziehung).
 */
object PreviewSituations {
    data class Situation(val label: String, val message: String, val needsRomance: Boolean = false)

    val ALL = listOf(
        Situation("Begrüßung", "Hey, na? Wie geht's dir heute?"),
        Situation("Lob", "Du bist echt toll, weißt du das?"),
        Situation("Schlechter Tag", "Mein Tag war richtig mies. Ich hab keine Lust mehr auf nichts."),
        Situation("Erfolg", "Ich hab die Prüfung bestanden!!"),
        Situation("Witz", "Warum können Geister so schlecht lügen? Weil man durch sie hindurchsieht. 😄"),
        Situation("Kritik", "Ehrlich gesagt fand ich deine letzte Antwort ziemlich daneben."),
        Situation("Missverständnis", "Moment, so hab ich das gar nicht gemeint."),
        Situation("Ihre Meinung", "Was hältst du eigentlich von Leuten, die immer zu spät kommen?"),
        Situation("Nach einer Pause", "Sorry, dass ich mich so lange nicht gemeldet habe."),
        Situation("Flirt", "Du hast heute irgendwie was Besonderes an dir.", needsRomance = true),
    )

    fun available(romanceAllowed: Boolean): List<Situation> = ALL.filter { !it.needsRomance || romanceAllowed }
}
