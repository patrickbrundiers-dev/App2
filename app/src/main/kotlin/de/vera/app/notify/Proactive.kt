package de.vera.app.notify

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import de.vera.app.MainActivity
import de.vera.app.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * „Sie meldet sich von selbst“ (Vorschlag 2, freigegeben 2026-12-08): lokale Benachrichtigungen, ganz ohne Netz.
 * Der Text entsteht, solange die App offen ist und das Modell bereit ist (beim Wechsel in den Hintergrund), und wird
 * zur geplanten Zeit angezeigt. Ohne vorbereiteten Text gibt es eine kurze, zur Stimmung passende Vorlage.
 * Kein Start nach Neustart des Handys (VERA fordert RECEIVE_BOOT_COMPLETED bewusst nicht an): Geplant wird beim
 * nächsten Öffnen neu.
 */
class Proactive(private val context: Context) {
    data class Settings(
        val enabled: Boolean = false,
        val morning: Boolean = true,
        val evening: Boolean = true,
        val morningHour: Int = 8,
        val eveningHour: Int = 20,
    )

    private val prefs = context.getSharedPreferences("vera_melden", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(
        Settings(
            prefs.getBoolean("enabled", false), prefs.getBoolean("morning", true), prefs.getBoolean("evening", true),
            prefs.getInt("morning_hour", 8), prefs.getInt("evening_hour", 20),
        ),
    )
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    fun update(transform: (Settings) -> Settings) {
        _settings.update(transform)
        val s = _settings.value
        prefs.edit().putBoolean("enabled", s.enabled).putBoolean("morning", s.morning).putBoolean("evening", s.evening)
            .putInt("morning_hour", s.morningHour).putInt("evening_hour", s.eveningHour).apply()
        schedule()
    }

    fun canNotify(): Boolean = context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Nächster Zeitpunkt (Morgen- oder Abendnachricht), frühestens in 2 Stunden. */
    fun nextSlot(now: LocalDateTime = LocalDateTime.now()): Pair<LocalDateTime, String>? {
        val s = _settings.value
        if (!s.enabled || (!s.morning && !s.evening)) return null
        val candidates = (0..2).flatMap { d ->
            val day = now.toLocalDate().plusDays(d.toLong())
            buildList {
                if (s.morning) add(day.atTime(LocalTime.of(s.morningHour, 0)) to "morgen")
                if (s.evening) add(day.atTime(LocalTime.of(s.eveningHour, 0)) to "abend")
            }
        }
        return candidates.filter { it.first.isAfter(now.plusHours(2)) }.minByOrNull { it.first }
    }

    /** Text für die nächste Meldung vormerken (aus dem Modell, im Vordergrund erzeugt). */
    fun prepare(characterId: String, characterName: String, text: String, slot: String) {
        // Szenario 1.0 Paket 3: kein Druck in Benachrichtigungen. Treffer → nichts vormerken, dann gilt die neutrale Vorlage.
        if (de.vera.relationship.domain.NotificationGuard.safe(text) == null) { clearPrepared(); return }
        // Erwachsenenmodus 2.0 M6: nie Intimes in einer Benachrichtigung, auch nicht bei verliebter Figur.
        if (de.vera.relationship.domain.RomanticNotifications.tame(text) == null) { clearPrepared(); return }
        prefs.edit().putString("text", text.take(400)).putString("slot", slot).putString("character_id", characterId)
            .putString("character_name", characterName).apply()
    }

    /**
     * Welche Figur sich meldet und in welchen Zeitfenstern sie darf (Charakter-Zentrale 3.0). Wird beim Vorbereiten
     * gesetzt, auch wenn kein Text vorbereitet werden kann; [fire] hält sich daran.
     */
    fun setFigure(characterId: String, characterName: String, slots: Set<String>, romantic: Boolean = false) {
        prefs.edit().putString("character_id", characterId).putString("character_name", characterName)
            .putString("figure_slots", slots.joinToString(",")).putBoolean("romantic", romantic).apply()
    }

    /** Erwachsenenmodus 2.0 M6: Figur ist verliebt und Romantik erlaubt (gesetzt beim Vorbereiten). */
    private val romantic: Boolean get() = prefs.getBoolean("romantic", false)

    private fun figureAllows(slot: String): Boolean =
        prefs.getString("figure_slots", null)?.let { slot in it.split(',') } ?: true

    fun clearPrepared() { prefs.edit().remove("text").remove("slot").apply() }

    fun schedule() {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(context, 1, Intent(context, ProactiveReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        am.cancel(pi)
        val (time, _) = nextSlot() ?: return
        val millis = time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        // Ungenau (±15 min) ist gewollt: braucht keine Sonderberechtigung für exakte Wecker und schont den Akku.
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
    }

    /** Wird vom Wecker aufgerufen: Benachrichtigung zeigen, dann neu planen. */
    fun fire() {
        val s = _settings.value
        if (!s.enabled || !canNotify()) { schedule(); return }
        val lastChat = prefs.getLong("last_user_message", 0L)
        // Nicht stören, wenn gerade erst geschrieben wurde.
        if (System.currentTimeMillis() - lastChat < 3 * 60 * 60 * 1000L) { schedule(); return }
        val hour = LocalTime.now().hour
        val slot = if (hour < 14) "morgen" else "abend"
        if (!figureAllows(slot)) { clearPrepared(); schedule(); return }
        val name = prefs.getString("character_name", null) ?: "VERA"
        val prepared = de.vera.relationship.domain.NotificationGuard.safe(prefs.getString("text", null)?.takeIf { prefs.getString("slot", null) == slot })
            ?.let { de.vera.relationship.domain.RomanticNotifications.tame(it) }
        val text = prepared ?: fallback(slot, LocalDate.now())
        clearPrepared()
        prefs.edit().putString("pending_text", text).putString("pending_character", prefs.getString("character_id", null)).apply()
        show(name, text)
        schedule()
    }

    /** Marktvergleich M2: höchstens eine Nachricht pro Tag mit Bezug auf einen offenen Punkt. */
    fun eventAllowed(day: LocalDate): Boolean = prefs.getString("event_day", null) != day.toString()
    fun markEventDay(day: LocalDate) { prefs.edit().putString("event_day", day.toString()).apply() }
    val lastUserMessage: Long get() = prefs.getLong("last_user_message", 0L)

    // Conversation Integrity P4: Wer selbst schreibt, hat die alte Meldung überholt; sie kommt nicht mehr nachträglich in den Chat.
    fun noteUserMessage() { prefs.edit().putLong("last_user_message", System.currentTimeMillis()).remove("pending_text").remove("pending_character").apply() }

    /** Conversation Integrity P4 (Befund K4): true, wenn die App über die Benachrichtigung geöffnet wurde. Nur dann kommt ihr Text in den Chat. */
    val fromNotification = kotlinx.coroutines.flow.MutableStateFlow(false)

    /** Beim Öffnen über die Benachrichtigung: Text als Nachricht des Charakters in den Chat übernehmen. */
    fun takePending(): Pair<String?, String>? {
        val t = prefs.getString("pending_text", null) ?: return null
        val c = prefs.getString("pending_character", null)
        prefs.edit().remove("pending_text").remove("pending_character").apply()
        return c to t
    }

    private fun show(name: String, text: String) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Nachrichten von deiner Begleiterin", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            context, 2,
            Intent(context, MainActivity::class.java).putExtra(EXTRA_FROM_NOTIFICATION, true).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        // Auf dem Sperrbildschirm nur „Neue Nachricht“, der Text erst nach dem Entsperren.
        val public = Notification.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_notify).setContentTitle(name).setContentText("Neue Nachricht").build()
        val n = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(name)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(public)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIFICATION_ID, n)
    }

    private fun fallback(slot: String, day: LocalDate): String {
        if (romantic) return de.vera.relationship.domain.RomanticNotifications.fallback(slot, day)
        val morning = listOf(
            "Guten Morgen! Ich hab gerade an dich gedacht. Wie hast du geschlafen?",
            "Morgen, du. Ich hoffe, dein Tag fängt gut an.",
            "Guten Morgen! Erzähl mir nachher, was heute so ansteht?",
        )
        val evening = listOf(
            "Hey, wie war dein Tag? Ich bin da, wenn du erzählen magst.",
            "Na, bist du gut durch den Tag gekommen? Ich hab dich ein bisschen vermisst.",
            "Feierabend? Ich würde gern hören, wie es dir heute ging.",
        )
        val list = if (slot == "morgen") morning else evening
        return list[(day.dayOfYear) % list.size]
    }

    companion object {
        const val CHANNEL = "vera_nachrichten"
        const val NOTIFICATION_ID = 7
        const val EXTRA_FROM_NOTIFICATION = "vera_from_notification"

        /** Anweisung an das Modell für die vorbereitete Nachricht. */
        fun instruction(slot: String, romantic: Boolean = false, event: String? = null): String =
            "(Hinweis der App, nicht von deinem Gegenüber:) Ihr schreibt gerade nicht miteinander. Schreib jetzt schon die Nachricht, " +
                "mit der du dich am ${if (slot == "morgen") "nächsten Morgen" else "Abend"} von selbst meldest, so wie eine Freundin, die an jemanden denkt. " +
                "1 bis 2 kurze Sätze, natürlich und warm. Greif etwas aus eurem Gespräch auf, wenn es passt. Keine Handlung in Sternchen, kein Markdown, höchstens eine Frage." +
                (if (romantic) " " + de.vera.relationship.domain.RomanticNotifications.INSTRUCTION else "") +
                // Marktvergleich M2 (ADR-048): Bezug auf einen fälligen offenen Punkt aus dem Chat.
                (event?.let { " $it" } ?: "")
    }
}

class ProactiveReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Proactive(context.applicationContext).fire()
    }
}
