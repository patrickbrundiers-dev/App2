package de.vera.conversation

import de.vera.ai.parser.HumanStyle
import de.vera.ai.parser.ThoughtGuard
import de.vera.memory.AdultSession
import de.vera.relationship.consent.ConsentMachine
import de.vera.relationship.consent.IntimacySettings

/**
 * Anzeige-Regeln für die Modellantwort (Audit 2026-12, T01/T15; ADR-047).
 * Wortgleich aus `ChatViewModel.send()` herausgelöst; nur Text, kein Zustand außer dem, den
 * [AdultSession.streamBlocked] / [AdultSession.afterModel] ohnehin hatten.
 */
object TurnFinisher {

    /** Anzeige, solange eine Antwort wegen eines Schutz-Treffers zurückgehalten wird (T15). */
    const val HELD_TEXT = "(Antwort wird geprüft …)"

    /** Ersatz, wenn eine zurückgehaltene Antwort abgebrochen wurde, bevor die Endprüfung lief. */
    const val HIDDEN_AFTER_HOLD_TEXT = "(Antwort ausgeblendet: Sie verletzte eine Schutzregel.)"

    const val HIDDEN_TOPIC_TEXT = "(Antwort ausgeblendet: Sie berührte ein Thema, das du ausgeschlossen hast.)"

    /**
     * Während des Streams: true = ab jetzt zurückhalten. Mit Erwachsenenbereich dessen Prüfungen,
     * zusätzlich (wie bei der Endprüfung) ausgeschlossene Themen in gesteigertem Modus.
     */
    fun holdWhileStreaming(raw: String, shown: String, adult: AdultSession?, consent: ConsentMachine, global: IntimacySettings, escalatedBefore: Boolean): Boolean =
        adult?.streamBlocked(raw, consent, global) == true ||
            ((escalatedBefore || consent.mode.isEscalated) && consent.blockedTopicsIn(shown).isNotEmpty())

    /**
     * Endgültiger Text der Antwort.
     * @param post Ergebnis von [AdultSession.afterModel], null ohne Erwachsenenbereich.
     * @param escalated Modus vor der Nachricht oder der Antwort war gesteigert.
     */
    fun finalText(raw: String, post: AdultSession.Post?, serious: Boolean, escalated: Boolean, consent: ConsentMachine): String {
        if (post?.hidden == true) return post.text
        // Netz unter dem Prompt: Markdown und Service-Schlusssätze entfernen (menschlicher Ton).
        // Szenario 1.1: Gedanken prüfen (Länge, Anzahl, keine Modell-Überlegungen, keine im ernsten Moment).
        val text = ThoughtGuard.clean(HumanStyle.polish(post?.text ?: raw), allowThoughts = !serious)
        return if (escalated && consent.blockedTopicsIn(text).isNotEmpty()) HIDDEN_TOPIC_TEXT else text
    }
}
