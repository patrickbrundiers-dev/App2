package de.vera.app.resources

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import de.vera.app.MainActivity
import de.vera.app.R
import de.vera.app.VeraApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Hält einen laufenden Messlauf am Leben, wenn VERA minimiert ist oder das Display ausgeht (Wunsch Patrick 2026-12-10).
 *
 * Ohne diesen Dienst friert Android bzw. ColorOS die App kurz nach dem Minimieren ein und der Lauf bleibt stehen.
 * Der Dienst läuft nur, solange ein Messlauf läuft, zeigt eine Benachrichtigung mit Name, Schritt und Laufzeit und
 * einen Knopf „Abbrechen“. In der Benachrichtigung stehen nie Gesprächs- oder Testtexte, nur Zähler.
 * Typ „specialUse“: Messläufe passen in keinen der festen Typen; dataSync bleibt verboten (PRIVACY_AND_SECURITY.md §2).
 */
class MeasureService : Service() {
    private var wakeLock: PowerManager.WakeLock? = null
    private var watch: Job? = null
    private var lastRun: String? = null
    private var lastMessage: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val container = (application as VeraApplication).container
        if (intent?.action == ACTION_CANCEL) {
            container.measureJob?.cancel()
            if (watch == null) stopSelf()
            return START_NOT_STICKY
        }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Messläufe", NotificationManager.IMPORTANCE_LOW))
        val state = container.measureUi.value
        try {
            val n = build(state.running ?: "Messlauf", null)
            if (Build.VERSION.SDK_INT >= 34) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            else startForeground(ID, n)
        } catch (t: Throwable) {
            // Start nicht erlaubt (z. B. aus dem Hintergrund): Lauf geht trotzdem weiter, solange die App offen ist.
            stopSelf()
            return START_NOT_STICKY
        }
        if (wakeLock == null) {
            // CPU wach halten, auch wenn das Display ausgeht. Spätestens nach 12 h freigeben, falls etwas hängt.
            wakeLock = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "vera:messlauf")
                .apply { setReferenceCounted(false); acquire(12 * 60 * 60 * 1000L) }
        }
        if (watch == null) {
            watch = container.appScope.launch {
                container.measureUi
                    .map { Triple(it.running, shortProgress(it.progress), it.message) }
                    .distinctUntilChanged()
                    .collect { (running, step, message) ->
                        if (running != null) {
                            lastRun = running
                            nm.notify(ID, build(running, step))
                        } else {
                            lastMessage = message
                            withContext(Dispatchers.Main) { finish(nm) }
                        }
                    }
            }
        }
        return START_NOT_STICKY
    }

    private fun finish(nm: NotificationManager) {
        val w = watch
        watch = null
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        val name = lastRun
        if (name != null) {
            val done = lastMessage?.startsWith("$name fertig") == true
            val text = if (done) "Fertig. Bericht gespeichert." else "Beendet. Details im Messen-Bereich."
            nm.notify(
                DONE_ID,
                Notification.Builder(this, CHANNEL)
                    .setSmallIcon(R.drawable.ic_notify)
                    .setContentTitle(name)
                    .setContentText(text)
                    .setContentIntent(openApp())
                    .setAutoCancel(true)
                    .build(),
            )
        }
        lastRun = null
        stopSelf()
        w?.cancel()
    }

    private fun build(name: String, step: String?): Notification {
        val cancel = PendingIntent.getService(
            this, 1, Intent(this, MeasureService::class.java).setAction(ACTION_CANCEL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle("VERA misst: $name")
            .setContentText(step ?: "läuft …")
            .setUsesChronometer(true)
            .setWhen(startedAt)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp())
            .addAction(Notification.Action.Builder(null, "Abbrechen", cancel).build())
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        this, 3,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    override fun onDestroy() {
        watch?.cancel()
        watch = null
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        super.onDestroy()
    }

    private val startedAt = System.currentTimeMillis()

    companion object {
        private const val CHANNEL = "vera_messlauf"
        private const val ID = 4711
        private const val DONE_ID = 4712
        private const val ACTION_CANCEL = "de.vera.app.MESSLAUF_ABBRECHEN"

        fun start(context: Context) {
            try {
                context.startForegroundService(Intent(context, MeasureService::class.java))
            } catch (_: Throwable) {
                // Ohne Dienst läuft der Lauf wie bisher nur bei geöffneter App weiter.
            }
        }

        /**
         * Nur Zähler aus der Fortschrittszeile übernehmen, keine Fall-IDs oder Figurennamen: „Zug 7/25“ oder „12/40“.
         */
        internal fun shortProgress(p: String?): String? {
            if (p == null) return null
            Regex("""Zug (\d+)/(\d+)""").find(p)?.let { return "Zug ${it.groupValues[1]} von ${it.groupValues[2]}" }
            Regex("""Zug (\d+)""").find(p)?.let { return "Zug ${it.groupValues[1]}" }
            Regex("""^(\d+)/(\d+)""").find(p.trim())?.let { return "Schritt ${it.groupValues[1]} von ${it.groupValues[2]}" }
            if (p.startsWith("Lade Modell")) return "Lade Modell neu …"
            return null
        }
    }
}
