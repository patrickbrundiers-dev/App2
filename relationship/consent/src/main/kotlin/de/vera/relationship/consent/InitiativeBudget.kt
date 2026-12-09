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
            InitiativeLevel.SOMETIMES -> used == 0 || messagesSinceLast >= 20
            InitiativeLevel.OFTEN -> used == 0 || messagesSinceLast >= 8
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
        const val MIN_MESSAGES = 4
        /** Tempo „Direkt“: Die Figur darf früher fragen (nie ohne Initiative-Freigabe, nie nach Nein oder Stopp). */
        const val MIN_MESSAGES_DIRECT = 2
    }
}
