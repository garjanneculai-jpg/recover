package com.gnitia.recover

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable

/** Numele și pictogramele aplicațiilor instalate. */
object Apps {
    data class App(val pkg: String, val label: String)

    private val labels = HashMap<String, String>()
    private val icons = HashMap<String, Drawable?>()

    fun label(ctx: Context, pkg: String): String = labels.getOrPut(pkg) {
        try {
            val pm = ctx.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (_: Exception) { Known.apps[pkg] ?: pkg }
    }

    fun icon(ctx: Context, pkg: String): Drawable? = icons.getOrPut(pkg) {
        try { ctx.packageManager.getApplicationIcon(pkg) } catch (_: Exception) { null }
    }

    fun installed(ctx: Context, pkg: String) = try {
        ctx.packageManager.getApplicationInfo(pkg, 0); true
    } catch (_: PackageManager.NameNotFoundException) { false }

    /** Toate aplicațiile cu pictogramă pe ecran, fără aplicația noastră. */
    fun launchable(ctx: Context): List<App> {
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
