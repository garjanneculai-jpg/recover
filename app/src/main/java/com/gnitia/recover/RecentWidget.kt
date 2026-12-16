package com.gnitia.recover

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** Widget pe ecranul principal: ultimele mesaje șterse. Conversațiile blocate nu apar niciodată. */
class RecentWidget : AppWidgetProvider() {

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) = draw(ctx, mgr, ids)

    companion object {
        fun update(ctx: Context) {
            try {
                val mgr = AppWidgetManager.getInstance(ctx) ?: return
                val ids = mgr.getAppWidgetIds(ComponentName(ctx, RecentWidget::class.java))
                if (ids.isNotEmpty()) draw(ctx, mgr, ids)
            } catch (_: Exception) {}
        }

        private fun draw(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
            val c = Lang.wrap(ctx)
            val p = Prefs(ctx)
            Fmt.setup(c)
            // Dacă aplicația are cod sau amprentă, textul nu apare pe ecranul principal.
            val hide = p.widgetPrivate || p.pin.isNotEmpty() || p.bio
            val list = if (p.termsVersion >= Legal.VERSION)
                Db.get(ctx).deleted(40).filter { !p.isLocked(it.pkg, it.convo) }.take(3) else emptyList()
            val v = RemoteViews(ctx.packageName, R.layout.widget_recent)
            v.setTextViewText(R.id.w_title, c.getString(R.string.widget_title))
            val lines = intArrayOf(R.id.w1, R.id.w2, R.id.w3)
            lines.forEachIndexed { i, id ->
                val m = list.getOrNull(i)
                val s = when {
                    m == null && i == 0 -> c.getString(R.string.widget_empty)
                    m == null -> ""
                    hide -> "🗑 ${Show.who(c, m)} · ${Apps.label(ctx, m.pkg)} · ${Fmt.time(m.deletedAt)}"
                    else -> "🗑 ${Show.who(c, m)}: ${Show.text(c, m.text)}"
                }
                v.setTextViewText(id, s)
            }
            val pi = PendingIntent.getActivity(ctx, 21, Intent(ctx, MainActivity::class.java).putExtra("tab", 0)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            v.setOnClickPendingIntent(R.id.w_root, pi)
            mgr.updateAppWidget(ids, v)
        }
    }
}
