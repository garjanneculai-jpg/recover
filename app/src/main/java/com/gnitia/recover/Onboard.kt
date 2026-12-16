package com.gnitia.recover

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.core.content.ContextCompat

/** Ghidul de la prima pornire: limbă, acces la notificări, alerte, fișiere, baterie. */
class Onboard(private val act: Base, private val done: () -> Unit) {

    companion object {
        private const val STEPS = 6

        fun openListenerSettings(act: Activity) {
            val i = if (Build.VERSION.SDK_INT >= 30)
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                    .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, ComponentName(act, Listener::class.java).flattenToString())
            else Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            try { act.startActivity(i) } catch (_: Exception) { act.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        }

        fun openAllFiles(act: Activity) {
            try {
                act.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${act.packageName}")))
            } catch (_: Exception) {
                try { act.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) } catch (_: Exception) {}
            }
        }

        private val brand get() = (Build.MANUFACTURER + " " + Build.BRAND).lowercase()

        /** Sfatul potrivit mărcii telefonului. */
        fun batteryAdvice(ctx: Context): String = ctx.getString(when {
            listOf("xiaomi", "redmi", "poco").any { brand.contains(it) } -> R.string.bat_xiaomi
            listOf("huawei", "honor").any { brand.contains(it) } -> R.string.bat_huawei
            brand.contains("samsung") -> R.string.bat_samsung
            listOf("oppo", "realme", "oneplus").any { brand.contains(it) } -> R.string.bat_oppo
            brand.contains("vivo") || brand.contains("iqoo") -> R.string.bat_vivo
            else -> R.string.bat_generic
        })

        private val autostart = listOf(
            ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"),
            ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
            ComponentName("com.oplus.safecenter", "com.oplus.safecenter.permission.startup.StartupAppListActivity"),
            ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
        )

        fun ignoringBattery(ctx: Context) = ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)

        /** Întâi „fără restricții de baterie”, apoi ecranul de pornire automată al producătorului, dacă există. */
        fun openBattery(act: Activity) {
            if (!ignoringBattery(act)) {
                try {
                    act.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${act.packageName}")))
                    return
                } catch (_: Exception) {}
            }
            for (c in autostart) {
                try { act.startActivity(Intent().setComponent(c)); return } catch (_: Exception) {}
            }
            try { act.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${act.packageName}"))) } catch (_: Exception) {}
        }
    }

    private val ui = act.ui
    private val p = Prefs(act)
    private fun t(id: Int, vararg a: Any) = act.getString(id, *a)

    private fun notifGranted() = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(act, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun go(step: Int) {
        p.onboardStep = step.coerceIn(0, STEPS - 1)
        act.show(view())
    }

    fun view(): View {
        var step = p.onboardStep
        if (step == 2 && Build.VERSION.SDK_INT < 33) step = 3
        val root = ui.col().apply { setPadding(ui.dp(18), ui.dp(22), ui.dp(18), ui.dp(28)); setBackgroundColor(G.BG) }
        root.addView(ui.row().apply {
            addView(ImageView(act).apply {
                setImageResource(R.drawable.logo_full)
                layoutParams = LinearLayout.LayoutParams(ui.dp(46), ui.dp(46)).apply { marginEnd = ui.dp(12) }
            })
            addView(ui.col().apply {
                layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
                addView(ui.title(t(R.string.guide)))
                addView(ui.text(t(R.string.step_x_of_y, step + 1, STEPS), 13f, 700, G.MUTE))
            })
            if (step < STEPS - 1) addView(ui.link(t(R.string.skip_guide)) { done() })
        })
        // Bara de progres
        root.addView(ui.row().apply {
            setPadding(0, ui.dp(14), 0, ui.dp(14))
            repeat(STEPS) { i ->
                addView(View(act).apply {
                    background = ui.round(if (i <= step) G.BLUE else G.LINE, 3)
                    layoutParams = LinearLayout.LayoutParams(0, ui.dp(6), 1f).apply { if (i > 0) marginStart = ui.dp(4) }
                })
            }
        })

        val card = ui.card().apply { setPadding(ui.dp(20), ui.dp(20), ui.dp(20), ui.dp(18)) }
        fun head(icon: String, title: Int, text: String) {
            card.addView(ui.text(icon, 40f).apply { gravity = Gravity.CENTER })
            card.addView(ui.text(t(title), 19f, 800).apply { gravity = Gravity.CENTER; setPadding(0, ui.dp(8), 0, ui.dp(6)) })
            card.addView(ui.text(text, 14f, 500, G.MUTE).apply { gravity = Gravity.CENTER })
        }
        fun status(ok: Boolean, label: Int) = card.addView(ui.text((if (ok) "✅  " else "⏳  ") + t(label), 14f, 700,
            if (ok) G.GREEN else G.MUTE).apply { gravity = Gravity.CENTER; setPadding(0, ui.dp(14), 0, 0) })

        when (step) {
            0 -> {
                head("🌐", R.string.g_lang, t(R.string.g_lang_sub))
                val cur = Lang.current(act)
                Lang.codes.forEach { c ->
                    card.addView(ui.button((if (c == cur) "✓  " else "") + Lang.name(act, c), primary = c == cur) {
                        if (c != cur) Lang.set(act, c) else go(1)
                    })
                }
            }
            1 -> {
                val ok = Listener.hasAccess(act)
                head("🔔", R.string.g_access, t(R.string.g_access_sub))
                status(ok, if (ok) R.string.g_granted else R.string.g_needed)
                if (!ok) card.addView(ui.button(t(R.string.allow_notif_access)) { openListenerSettings(act) })
                if (!ok && Build.VERSION.SDK_INT >= 33) card.addView(ui.text(t(R.string.restricted_hint), 12f, 500, G.MUTE)
                    .apply { setPadding(0, ui.dp(10), 0, 0) })
            }
            2 -> {
                val ok = notifGranted()
                head("📣", R.string.g_alerts, t(R.string.g_alerts_sub))
                status(ok, if (ok) R.string.g_granted else R.string.g_optional)
                if (!ok) card.addView(ui.button(t(R.string.allow)) {
                    act.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 3)
                })
            }
            3 -> {
                val ok = MediaWatch.hasAccess(act)
                head("📁", R.string.g_files, t(R.string.g_files_sub))
                status(ok, if (ok) R.string.g_granted else R.string.g_optional)
                if (!ok) card.addView(ui.button(t(R.string.allow)) {
                    if (Build.VERSION.SDK_INT >= 30) openAllFiles(act)
                    else act.requestPermissions(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE), 4)
                })
            }
            4 -> {
                val ok = ignoringBattery(act)
                head("🔋", R.string.g_battery, batteryAdvice(act))
                status(ok, if (ok) R.string.g_granted else R.string.g_recommended)
                card.addView(ui.button(t(R.string.battery_unrestricted), primary = !ok) { openBattery(act) })
            }
            else -> {
                head("🎉", R.string.g_done, t(R.string.g_done_sub))
                card.addView(ui.button(t(R.string.start)) { p.onboardStep = 0; done() })
            }
        }
        root.addView(card)

        if (step in 1 until STEPS - 1) root.addView(ui.row().apply {
            setPadding(0, ui.dp(6), 0, 0)
            addView(ui.button(t(R.string.back), primary = false) { go(if (step == 3 && Build.VERSION.SDK_INT < 33) 1 else step - 1) }.apply {
                layoutParams = LinearLayout.LayoutParams(0, ui.dp(52), 1f).apply { topMargin = ui.dp(10); marginEnd = ui.dp(8) }
            })
            addView(ui.button(t(R.string.next)) { go(step + 1) }.apply {
                layoutParams = LinearLayout.LayoutParams(0, ui.dp(52), 1f).apply { topMargin = ui.dp(10) }
            })
        })
        if (step == 0) root.addView(ui.button(t(R.string.next)) { go(1) })
        return ScrollView(act).apply {
            setBackgroundColor(G.BG); isFillViewport = true
            addView(root, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
    }
}
