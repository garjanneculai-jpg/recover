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
    const val CH_KEYWORD = "keywords"
    const val CH_HEALTH = "health"
    const val CH_SERVICE = "service"

    fun channels(ctx: Context) {
        val c = Lang.wrap(ctx)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, c.getString(R.string.ch_deleted), NotificationManager.IMPORTANCE_HIGH)
            .apply { description = c.getString(R.string.ch_deleted_desc) })
        nm.createNotificationChannel(NotificationChannel(CH_KEYWORD, c.getString(R.string.ch_keywords), NotificationManager.IMPORTANCE_HIGH))
        nm.createNotificationChannel(NotificationChannel(CH_HEALTH, c.getString(R.string.ch_health), NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(CH_SERVICE, c.getString(R.string.ch_service), NotificationManager.IMPORTANCE_MIN)
            .apply { setShowBadge(false) })
    }

    private fun canPost(ctx: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun chat(ctx: Context, m: Msg, code: Int) = PendingIntent.getActivity(ctx, code,
        ChatActivity.intent(ctx, m.pkg, m.convo).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun post(ctx: Context, id: Int, b: NotificationCompat.Builder) {
        try { NotificationManagerCompat.from(ctx).notify(id, b.build()) } catch (_: SecurityException) {}
    }

    private fun base(ctx: Context, ch: String) = NotificationCompat.Builder(ctx, ch)
        .setSmallIcon(R.drawable.ic_notif).setColor(G.BLUE).setAutoCancel(true)

    /** Textul unei conversații blocate nu apare nici în notificări. */
    private fun body(ctx: Context, c: Context, m: Msg, text: String) =
        if (Prefs(ctx).isLocked(m.pkg, m.convo)) "🔒 " + c.getString(R.string.hidden_text) else Show.text(c, text)

    fun deleted(ctx: Context, m: Msg) {
        if (!canPost(ctx) || !Prefs(ctx).notifyDeleted) return
        channels(ctx)
        val c = Lang.wrap(ctx)
        val text = body(ctx, c, m, m.text)
        post(ctx, m.id.toInt(), base(ctx, CH)
            .setContentTitle("🗑 " + c.getString(R.string.n_deleted_title, Show.who(c, m), Apps.label(ctx, m.pkg)))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(chat(ctx, m, m.id.toInt()))
            .setPriority(NotificationCompat.PRIORITY_HIGH))
    }

    fun edited(ctx: Context, m: Msg, newText: String) {
        if (!canPost(ctx) || !Prefs(ctx).notifyEdited) return
        channels(ctx)
        val c = Lang.wrap(ctx)
        val before = c.getString(R.string.n_before, body(ctx, c, m, m.text))
        val now = c.getString(R.string.n_now, body(ctx, c, m, newText))
        post(ctx, 500_000 + m.id.toInt(), base(ctx, CH)
            .setContentTitle("✏️ " + c.getString(R.string.n_edited_title, Show.who(c, m), Apps.label(ctx, m.pkg)))
            .setContentText(before)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$before\n$now"))
            .setContentIntent(chat(ctx, m, 500_000 + m.id.toInt())))
    }

    /** Un mesaj nou conține unul dintre cuvintele urmărite. */
    fun keyword(ctx: Context, p: Prefs, m: Msg) {
        val words = p.keywords
        if (words.isEmpty() || !canPost(ctx)) return
        val low = m.text.lowercase()
        val hit = words.firstOrNull { it.isNotBlank() && low.contains(it.lowercase()) } ?: return
        channels(ctx)
        val c = Lang.wrap(ctx)
        val text = body(ctx, c, m, m.text)
        post(ctx, 300_000 + m.id.toInt(), base(ctx, CH_KEYWORD)
            .setContentTitle("🔔 " + c.getString(R.string.n_keyword_title, hit, Show.who(c, m)))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(chat(ctx, m, 300_000 + m.id.toInt())))
    }

    fun mediaDeleted(ctx: Context, count: Int, pkg: String) {
        if (!canPost(ctx) || !Prefs(ctx).notifyDeleted) return
        channels(ctx)
        val c = Lang.wrap(ctx)
        val pi = PendingIntent.getActivity(ctx, 7, Intent(ctx, MainActivity::class.java).putExtra("tab", 2)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        post(ctx, 900_000 + Math.floorMod(pkg.hashCode(), 1000), base(ctx, CH)
            .setContentTitle("🗑 " + c.resources.getQuantityString(R.plurals.n_files_deleted, count, count) + " · " + Apps.label(ctx, pkg))
            .setContentText(c.getString(R.string.n_files_kept))
            .setContentIntent(pi))
    }

    /** Serviciul s-a oprit sau accesul la notificări a fost retras. */
    fun health(ctx: Context, access: Boolean) {
        if (!canPost(ctx)) return
        channels(ctx)
        val c = Lang.wrap(ctx)
        val pi = PendingIntent.getActivity(ctx, 9, Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val text = c.getString(if (access) R.string.n_health_stopped else R.string.n_health_access)
        post(ctx, Health.NOTIF_ID, base(ctx, CH_HEALTH)
            .setContentTitle("⚠ " + c.getString(R.string.n_health_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pi))
    }
}
