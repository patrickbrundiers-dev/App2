package de.vera.memory

import de.vera.core.model.CharacterId

/**
 * Stil lernen aus Rückmeldungen (Wunsch Patrick 2026-12-08: menschlich, einfühlsam, dazulernen).
 * Kein Nachtrainieren des Modells: Die Rückmeldungen werden zu kurzen Hinweisen und, bei 👍, zu einem
 * Beispiel im eigenen Ton, die in den Prompt kommen. Alles pro Charakter, alles löschbar.
 *
 * Intime Antworten werden nie als Beispiel gespeichert (nur die Bewertung ohne Text).
 */
class StyleRepository(private val db: SqlDb, private val clock: () -> Long = System::currentTimeMillis) {

    enum class Reason(val label: String) {
        GOOD("Gefällt mir"),
        MACHINE("Klingt nach Maschine"),
        COLD("Zu kühl, zu wenig Gefühl"),
        TOO_LONG("Zu lang"),
        TOO_SHORT("Zu kurz"),
        TOO_MANY_QUESTIONS("Zu viele Fragen"),
        OTHER("Passt nicht"),
    }

    /** Speichert oder ersetzt die Rückmeldung zu einer Antwort. [excerpt] nur bei normalen (nicht intimen) Antworten. */
    fun rate(characterId: CharacterId, messageId: String, reason: Reason, excerpt: String?) {
        val rating = if (reason == Reason.GOOD) 1 else -1
        db.execute(
            """INSERT INTO style_feedback(character_id, message_id, rating, reason, excerpt, created_at) VALUES (?,?,?,?,?,?)
               ON CONFLICT(message_id) DO UPDATE SET rating = excluded.rating, reason = excluded.reason, excerpt = excluded.excerpt, created_at = excluded.created_at""",
            characterId.value, messageId, rating.toLong(), reason.name, excerpt?.take(400)?.takeIf { rating > 0 }, clock(),
        )
    }

    fun ratingOf(messageId: String): Reason? =
        db.query("SELECT reason FROM style_feedback WHERE message_id = ?", messageId) { Reason.valueOf(it.string(0)!!) }.firstOrNull()

    fun clear(characterId: CharacterId) = db.execute("DELETE FROM style_feedback WHERE character_id = ?", characterId.value)

    fun count(characterId: CharacterId): Int = db.longValue("SELECT count(*) FROM style_feedback WHERE character_id = ?", characterId.value).toInt()

    /**
     * Hinweise für den Prompt aus den letzten [window] Rückmeldungen. Ein Hinweis erscheint erst, wenn
     * ein Grund mindestens [minCount]-mal genannt wurde, damit ein einzelner Ausreißer den Stil nicht kippt.
     */
    fun hints(characterId: CharacterId, window: Int = 30, minCount: Int = 2): List<String> {
        val recent = db.query(
            "SELECT reason, excerpt FROM style_feedback WHERE character_id = ? ORDER BY created_at DESC, id DESC LIMIT ?",
            characterId.value, window.toLong(),
        ) { Reason.valueOf(it.string(0)!!) to it.string(1) }
        val counts = recent.groupingBy { it.first }.eachCount()
        val out = mutableListOf<String>()
        fun has(r: Reason) = (counts[r] ?: 0) >= minCount
        if (has(Reason.MACHINE)) out += "Manche Antworten klangen nach Maschine. Schreib persönlicher und spontaner, wie in einer echten Nachricht."
        if (has(Reason.COLD)) out += "Manche Antworten waren zu kühl. Zeig mehr Gefühl und Anteilnahme, geh auf die Stimmung ein."
        if (has(Reason.TOO_LONG) && (counts[Reason.TOO_LONG] ?: 0) > (counts[Reason.TOO_SHORT] ?: 0)) out += "Deine Antworten waren oft zu lang. Fass dich kürzer."
        if (has(Reason.TOO_SHORT) && (counts[Reason.TOO_SHORT] ?: 0) > (counts[Reason.TOO_LONG] ?: 0)) out += "Deine Antworten waren oft zu knapp. Erzähl ruhig etwas mehr."
        if (has(Reason.TOO_MANY_QUESTIONS)) out += "Du hast zu viele Fragen gestellt. Erzähl mehr von dir und frag seltener."
        recent.firstOrNull { it.first == Reason.GOOD && !it.second.isNullOrBlank() }?.second?.let {
            out += "So eine Antwort mochte dein Gegenüber (nur als Beispiel für den Ton, nicht wiederholen): »${it.replace("\n", " ").take(300)}«"
        }
        return out
    }
}
