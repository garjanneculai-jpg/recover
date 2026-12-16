package com.gnitia.recover

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

object Notifier {
    const val CH = "deleted"

    fun channels(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CH, "Mesaje șterse", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Te anunță când cineva șterge un mesaj sau un fișier."
            })
    }

    private fun canPost(ctx: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun deleted(ctx: Context, m: Msg) {
        if (!canPost(ctx) || !Prefs(ctx).notifyDeleted) return
        channels(ctx)
        val app = Apps.label(ctx, m.pkg)
        val who = if (m.group && m.sender != m.convo) "${m.sender} (${m.convo})" else m.sender
        val pi = PendingIntent.getActivity(ctx, m.id.toInt(),
            ChatActivity.intent(ctx, m.pkg, m.convo).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, CH)
            .setSmallIcon(R.drawable.ic_notif)
            .setColor(G.BLUE)
            .setContentTitle("🗑 $who a șters un mesaj · $app")
            .setContentText(m.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(m.text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        try { NotificationManagerCompat.from(ctx).notify(m.id.toInt(), n) } catch (_: SecurityException) {}
    }

    fun edited(ctx: Context, m: Msg, newText: String) {
        if (!canPost(ctx) || !Prefs(ctx).notifyEdited) return
        channels(ctx)
        val who = if (m.group && m.sender != m.convo) "${m.sender} (${m.convo})" else m.sender
        val pi = PendingIntent.getActivity(ctx, 500_000 + m.id.toInt(),
            ChatActivity.intent(ctx, m.pkg, m.convo).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val body = "Înainte: ${m.text}\nAcum: $newText"
        val n = NotificationCompat.Builder(ctx, CH)
            .setSmallIcon(R.drawable.ic_notif).setColor(G.BLUE)
            .setContentTitle("✏️ $who a modificat un mesaj · ${Apps.label(ctx, m.pkg)}")
            .setContentText("Înainte: ${m.text}")
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pi).setAutoCancel(true).build()
        try { NotificationManagerCompat.from(ctx).notify(500_000 + m.id.toInt(), n) } catch (_: SecurityException) {}
    }

    fun mediaDeleted(ctx: Context, count: Int, pkg: String) {
        if (!canPost(ctx) || !Prefs(ctx).notifyDeleted) return
        channels(ctx)
        val pi = PendingIntent.getActivity(ctx, 7, Intent(ctx, MainActivity::class.java).putExtra("tab", 2)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, CH)
            .setSmallIcon(R.drawable.ic_notif).setColor(G.BLUE)
            .setContentTitle("🗑 ${if (count == 1) "Un fișier a fost șters" else "$count fișiere au fost șterse"} · ${Apps.label(ctx, pkg)}")
            .setContentText("Copia e păstrată în Gnitia Recover.")
            .setContentIntent(pi).setAutoCancel(true).build()
        try { NotificationManagerCompat.from(ctx).notify(900_000 + pkg.hashCode() % 1000, n) } catch (_: SecurityException) {}
    }
}
