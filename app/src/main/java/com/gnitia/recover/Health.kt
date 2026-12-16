package com.gnitia.recover

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

/** Verifică dacă serviciul de citire a notificărilor încă merge și anunță dacă s-a oprit. */
object Health {
    private const val ID = 4242

    /** Apelat de lucrul periodic (la ~15 minute). */
    fun check(ctx: Context) {
        val p = Prefs(ctx)
        if (!p.enabled || p.termsVersion < Legal.VERSION || p.apps.isEmpty()) return
        val access = Listener.hasAccess(ctx)
        if (access && Listener.connected) { p.healthPending = 0; cancel(ctx); return }
        if (access) Listener.rebind(ctx)
        val now = System.currentTimeMillis()
        // Prima dată doar încercăm să-l repornim; dacă tot e oprit la verificarea următoare, anunțăm.
        if (p.healthPending == 0L) { p.healthPending = now; if (access) return }
        if (p.healthAlerts) Notifier.health(ctx, access)
    }

    fun cancel(ctx: Context) = NotificationManagerCompat.from(ctx).cancel(ID)

    const val NOTIF_ID = ID

    fun keepAlive(ctx: Context) {
        val p = Prefs(ctx)
        val i = Intent(ctx, KeepAlive::class.java)
        try {
            if (p.keepAlive && p.termsVersion >= Legal.VERSION) ctx.startForegroundService(i) else ctx.stopService(i)
        } catch (_: Exception) {}
    }
}

/** Opțional: o notificare discretă, permanentă, care ține aplicația pornită pe telefoanele care o opresc. */
class KeepAlive : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Notifier.channels(this)
        val c = Lang.wrap(this)
        val pi = PendingIntent.getActivity(this, 11, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(this, Notifier.CH_SERVICE)
            .setSmallIcon(R.drawable.ic_notif).setColor(G.BLUE)
            .setContentTitle(c.getString(R.string.keepalive_title))
            .setContentText(c.getString(R.string.keepalive_text))
            .setContentIntent(pi).setOngoing(true).setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(Notification.CATEGORY_SERVICE).build()
        try {
            if (Build.VERSION.SDK_INT >= 34) startForeground(77, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            else startForeground(77, n)
        } catch (_: Exception) { stopSelf() }
        if (!Prefs(this).keepAlive) stopSelf()
        return START_STICKY
    }
}

/** După repornirea telefonului: programăm verificările și, dacă e cerut, serviciul permanent. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        if (Prefs(ctx).termsVersion < Legal.VERSION) return
        Work.schedule(ctx)
        Health.keepAlive(ctx)
        RecentWidget.update(ctx)
    }
}
