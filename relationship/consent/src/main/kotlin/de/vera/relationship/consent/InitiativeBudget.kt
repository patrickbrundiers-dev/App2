package de.vera.relationship.consent

/**
 * Wie oft die Figur selbst Nähe anregen darf (Adult Interaction System 2.0 §7, Phase B §6). Je Gespräch, nur im Speicher.
 * Nach einer Ablehnung (Nein, Stopp, Themenwechsel, kein Tipp) ist das Kontingent für dieses Gespräch aufgebraucht.
 */
class InitiativeBudget(private val level: InitiativeLevel, private val minMessages: Int = MIN_MESSAGES) {
    private var messagesSinceLast = 0
    private var totalMessages = 0
    private var used = 0
    private var declined = false
    private var lastWasSuggestion = false

    /** Eine Nachricht (Nutzer oder Figur) ist im Gespräch dazugekommen. */
    fun onMessage() { messagesSinceLast++; totalMessages++ }

    fun mayInitiateNow(): Boolean {
        if (declined || lastWasSuggestion || totalMessages < minMessages) return false
        return when (level) {
            InitiativeLevel.OFF -> false
            InitiativeLevel.RARE -> used == 0
            InitiativeLevel.SOMETIMES -> used == 0 || messagesSinceLast >= SOMETIMES_EVERY
            InitiativeLevel.OFTEN -> used == 0 || messagesSinceLast >= OFTEN_EVERY
        }
    }

    /** Die Figur hat einen Vorschlag gemacht. */
    fun onSuggestion() { used++; messagesSinceLast = 0; lastWasSuggestion = true }

    /** Nächste Antwort ohne Vorschlag. */
    fun onPlainAnswer() { lastWasSuggestion = false }

    /** Vorschlag abgelehnt oder Stopp: in diesem Gespräch nicht mehr. */
    fun onDeclined() { declined = true }

    val isDeclined: Boolean get() = declined

    companion object {
        /** Tempo „langsam“: erst nach ein paar Nachrichten. */
        const val MIN_MESSAGES = 4
        /**
         * Tempo „ausgewogen“ und „Direkt“ (Erwachsenenmodus 2.0 M4, Patrick 2026-12-10: keine künstlichen Wartezeiten):
         * Die Figur darf ab der ersten Antwort fragen. Nie ohne Initiative-Freigabe, nie nach Nein oder Stopp, nie zweimal hintereinander.
         */
        const val MIN_MESSAGES_DIRECT = 0
        const val MIN_MESSAGES_BALANCED = 0
        /** Abstand in Nachrichten zwischen zwei Vorschlägen (M4: vorher 20 und 8). */
        const val SOMETIMES_EVERY = 12
        const val OFTEN_EVERY = 4
    }
}
