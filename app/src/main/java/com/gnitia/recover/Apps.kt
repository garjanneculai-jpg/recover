package com.gnitia.recover

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.core.graphics.drawable.toBitmap

/** Numele și pictogramele aplicațiilor instalate. */
object Apps {
    data class App(val pkg: String, val label: String)

    private val labels = HashMap<String, String>()
    private val icons = HashMap<String, Drawable?>()

    fun label(ctx: Context, pkg: String): String = if (pkg.startsWith(MediaWatch.DIR)) "📁 " + pkg.substringAfterLast('/')
    else if (pkg == Db.SMS) "SMS"
    else synchronized(labels) { labels.getOrPut(pkg) {
        try {
            val pm = ctx.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (_: Exception) { Known.apps[pkg] ?: pkg }
    } }

    /** Pictogramă mică (96 px), păstrată în memorie: se desenează instant. */
    fun icon(ctx: Context, pkg: String): Drawable? = if (pkg.startsWith(MediaWatch.DIR)) null else synchronized(icons) {
        icons.getOrPut(pkg) {
            try {
                val px = (40 * ctx.resources.displayMetrics.density).toInt().coerceIn(48, 128)
                BitmapDrawable(ctx.resources, ctx.packageManager.getApplicationIcon(pkg).toBitmap(px, px))
            } catch (_: Exception) { null }
        }
    }

    @Volatile private var allCache: List<App>? = null

    fun installed(ctx: Context, pkg: String) = try {
        ctx.packageManager.getApplicationInfo(pkg, 0); true
    } catch (_: PackageManager.NameNotFoundException) { false }

    /** Toate aplicațiile cu pictogramă pe ecran, fără aplicația noastră. */
    fun launchable(ctx: Context): List<App> = allCache ?: loadLaunchable(ctx).also { allCache = it }

    private fun loadLaunchable(ctx: Context): List<App> {
        val pm = ctx.packageManager
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(i, 0).map { it.activityInfo.packageName }.distinct()
            .filter { it != ctx.packageName }
            .map { App(it, label(ctx, it)) }
            .sortedBy { it.label.lowercase() }
    }

    /** Mesageriile cunoscute instalate pe telefon. */
    fun knownInstalled(ctx: Context) = Known.apps.keys.filter { installed(ctx, it) }

    /** Bifează automat mesageriile cunoscute nou apărute pe telefon. */
    fun autoSelect(ctx: Context) {
        val p = Prefs(ctx)
        val found = knownInstalled(ctx).toSet()
        val fresh = found - p.seenKnown
        if (fresh.isNotEmpty()) {
            p.apps = p.apps + fresh
            p.seenKnown = p.seenKnown + fresh
        }
    }
}
