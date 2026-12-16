package com.gnitia.recover

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/** Limba aplicației: aleasă în aplicație sau, implicit, limba telefonului. */
object Lang {
    /** "" = limba telefonului. */
    val codes = listOf("", "en", "ro", "fr", "it", "de", "es", "ar", "ru")
    val names = mapOf(
        "en" to "English", "ro" to "Română", "fr" to "Français", "it" to "Italiano", "de" to "Deutsch",
        "es" to "Español", "ar" to "العربية", "ru" to "Русский",
    )

    fun current(ctx: Context): String {
        if (Build.VERSION.SDK_INT >= 33) {
            val l = ctx.getSystemService(LocaleManager::class.java)?.applicationLocales
            return if (l == null || l.isEmpty) "" else l[0].language
        }
        return Prefs(ctx).lang
    }

    fun name(ctx: Context, code: String) = if (code.isEmpty()) ctx.getString(R.string.lang_system) else names[code] ?: code

    fun set(act: Activity, code: String) {
        Prefs(act).lang = code
        if (Build.VERSION.SDK_INT >= 33) {
            act.getSystemService(LocaleManager::class.java).applicationLocales =
                if (code.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(code)
        } else act.recreate()
    }

    /** Context în limba aleasă (pentru ecrane, notificări și widget pe Android < 13). */
    fun wrap(ctx: Context): Context {
        if (Build.VERSION.SDK_INT >= 33) return ctx
        val code = Prefs(ctx).lang
        if (code.isEmpty()) return ctx
        val conf = Configuration(ctx.resources.configuration)
        conf.setLocale(Locale.forLanguageTag(code))
        conf.setLayoutDirection(Locale.forLanguageTag(code))
        return ctx.createConfigurationContext(conf)
    }

    fun locale(ctx: Context): Locale = wrap(ctx).resources.configuration.locales[0]

    fun rtl(ctx: Context) = wrap(ctx).resources.configuration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL
}

/** Textele păstrate în bază ca semne (aceleași în orice limbă), afișate în limba aleasă. */
object Show {
    const val PHOTO = "📷 Fotografie"
    const val ME = "Tu"

    fun text(ctx: Context, t: String) = when (t) {
        Db.UNKNOWN -> ctx.getString(R.string.msg_unknown)
        PHOTO -> "📷 " + ctx.getString(R.string.photo)
        else -> t
    }

    fun sender(ctx: Context, m: Msg) = if (m.mine) ctx.getString(R.string.you) else m.sender

    /** „Nume · Grup” sau doar „Nume”. */
    fun who(ctx: Context, m: Msg) = if (m.group && m.sender != m.convo) "${sender(ctx, m)} · ${m.convo}" else sender(ctx, m)
}
