package com.gnitia.recover

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.role.RoleManager
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import android.provider.Telephony
import android.webkit.MimeTypeMap
import android.widget.LinearLayout
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.io.File

/**
 * Restaurarea SMS-urilor (și, cât se poate, a MMS-urilor) în aplicația de mesaje a telefonului.
 *
 * Android lasă doar aplicația de mesaje implicită să scrie în baza de SMS a telefonului. De aceea
 * Gnitia Recover devine aplicația implicită DOAR la cererea ta, pentru restaurare, apoi te duce înapoi
 * să alegi aplicația ta obișnuită. Nu trimite SMS-uri și nu folosește internetul.
 */
object SmsRole {

    fun isDefault(ctx: Context) = Telephony.Sms.getDefaultSmsPackage(ctx) == ctx.packageName

    /** Cererea sistemului de a deveni (temporar) aplicația de mesaje implicită. */
    fun requestIntent(ctx: Context): Intent? {
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = ctx.getSystemService(RoleManager::class.java) ?: return null
            if (!rm.isRoleAvailable(RoleManager.ROLE_SMS)) return null
            return rm.createRequestRoleIntent(RoleManager.ROLE_SMS)
        }
        return Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT)
            .putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, ctx.packageName)
    }

    /** Ține minte aplicația de mesaje de acum, ca să o propunem înapoi după restaurare. */
    fun rememberPrevious(ctx: Context) {
        val cur = Telephony.Sms.getDefaultSmsPackage(ctx)
        if (cur != null && cur != ctx.packageName) Prefs(ctx).smsPrevDefault = cur
    }

    fun previousLabel(ctx: Context): String {
        val p = Prefs(ctx).smsPrevDefault
        if (p.isEmpty()) return ""
        return try { ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(p, 0)).toString() } catch (_: Exception) { "" }
    }

    /** Duce utilizatorul înapoi la aplicația lui de mesaje. */
    fun backIntent(ctx: Context): Intent {
        val prev = Prefs(ctx).smsPrevDefault
        if (Build.VERSION.SDK_INT < 29 && prev.isNotEmpty())
            return Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT).putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, prev)
        return Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
    }

    fun openBack(ctx: Context) {
        try { ctx.startActivity(backIntent(ctx).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (_: Exception) {
            try { ctx.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
        }
    }

    private fun canRead(ctx: Context) =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    /**
     * Pune în telefon mesajele din copie care lipsesc. Mesajele deja existente nu se dublează.
     * Întoarce (SMS puse, MMS puse) sau null dacă aplicația nu e implicită.
     */
    fun restore(ctx: Context): Pair<Int, Int>? {
        if (!isDefault(ctx) || !canRead(ctx)) return null
        val cr = ctx.contentResolver
        // Ce există deja în telefon: data + tipul + textul (numărul poate fi scris diferit, cu sau fără prefix).
        val haveSms = HashSet<String>()
        cr.query(Telephony.Sms.CONTENT_URI, arrayOf(Telephony.Sms.DATE, Telephony.Sms.TYPE, Telephony.Sms.BODY), null, null, null)?.use { c ->
            while (c.moveToNext()) haveSms.add("${c.getLong(0)}|${c.getInt(1)}|${c.getString(2) ?: ""}")
        }
        val haveMms = HashSet<String>()
        try {
            cr.query(Uri.parse("content://mms"), arrayOf("date", "msg_box"), null, null, null)?.use { c ->
                while (c.moveToNext()) haveMms.add("${c.getLong(0)}|${c.getInt(1)}")
            }
        } catch (_: Exception) {}

        var sms = 0; var mms = 0
        for (m in Db.get(ctx).allSms()) {
            if (m.media == null) {
                if ("${m.ts}|${m.type}|${m.body}" in haveSms) continue
                val v = ContentValues().apply {
                    put(Telephony.Sms.ADDRESS, m.address); put(Telephony.Sms.BODY, m.body)
                    put(Telephony.Sms.DATE, m.ts); put(Telephony.Sms.TYPE, m.type)
                    put(Telephony.Sms.READ, 1); put(Telephony.Sms.SEEN, 1)
                }
                try { if (cr.insert(Telephony.Sms.CONTENT_URI, v) != null) sms++ } catch (_: Exception) {}
            } else {
                if ("${m.ts / 1000}|${m.type}" in haveMms) continue
                try { if (insertMms(ctx, m)) mms++ } catch (_: Exception) {}
            }
        }
        return sms to mms
    }

    /** MMS: cât se poate de fidel (unele telefoane îl pot afișa diferit). */
    private fun insertMms(ctx: Context, m: Sms): Boolean {
        val cr = ctx.contentResolver
        val inbox = m.type == Telephony.Sms.MESSAGE_TYPE_INBOX
        val thread = Telephony.Threads.getOrCreateThreadId(ctx, m.address)
        val v = ContentValues().apply {
            put("thread_id", thread); put("date", m.ts / 1000); put("date_sent", m.ts / 1000)
            put("msg_box", if (inbox) 1 else 2); put("read", 1); put("seen", 1)
            put("m_type", if (inbox) 132 else 128) // retrieve-conf / send-req
            put("ct_t", "application/vnd.wap.multipart.related"); put("v", 18); put("pri", 129)
            put("text_only", if (m.media.isNullOrEmpty()) 1 else 0)
        }
        val uri = cr.insert(Uri.parse("content://mms"), v) ?: return false
        val id = uri.lastPathSegment ?: return false
        val addrUri = Uri.parse("content://mms/$id/addr")
        fun addr(a: String, type: Int) = cr.insert(addrUri, ContentValues().apply {
            put("address", a); put("type", type); put("charset", 106); put("msg_id", id)
        })
        if (inbox) { addr(m.address, 137); addr("insert-address-token", 151) }
        else { addr("insert-address-token", 137); addr(m.address, 151) }

        val partUri = Uri.parse("content://mms/$id/part")
        if (m.body.isNotEmpty()) cr.insert(partUri, ContentValues().apply {
            put("mid", id); put("ct", "text/plain"); put("chset", 106); put("cid", "<text>"); put("cl", "text.txt"); put("text", m.body)
        })
        m.media?.split("|")?.forEachIndexed { i, path ->
            val f = File(path); if (!f.exists()) return@forEachIndexed
            val ext = f.extension.lowercase()
            val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
            val p = cr.insert(partUri, ContentValues().apply {
                put("mid", id); put("ct", mime); put("cid", "<part$i>"); put("cl", f.name); put("name", f.name)
            }) ?: return@forEachIndexed
            try { cr.openOutputStream(p)?.use { o -> f.inputStream().use { it.copyTo(o) } } } catch (_: Exception) {}
        }
        return true
    }

    // ——— Cât timp e implicită (doar în timpul restaurării), aplicația trebuie să primească SMS-urile ———

    private const val CH_SMS = "sms_in"

    fun notifyIncoming(ctx: Context, from: String, text: String, mms: Boolean) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val c = Lang.wrap(ctx)
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CH_SMS, c.getString(R.string.ch_sms_in), NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(ctx, 9100,
            Intent(ctx, MainActivity::class.java).putExtra("tab", MainActivity.T_SMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val body = (if (mms) c.getString(R.string.mms_waiting) else text) + "\n" + c.getString(R.string.sms_default_reminder)
        val b = NotificationCompat.Builder(ctx, CH_SMS).setSmallIcon(R.drawable.ic_notif).setColor(G.BLUE).setAutoCancel(true)
            .setContentTitle("✉️ $from").setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(open).setPriority(NotificationCompat.PRIORITY_HIGH)
        try { NotificationManagerCompat.from(ctx).notify((System.currentTimeMillis() % 100000).toInt() + 9000, b.build()) } catch (_: SecurityException) {}
    }
}

/** SMS primit cât timp Gnitia Recover e aplicația implicită: îl scriem în telefon, ca să nu se piardă. */
class SmsDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return
        val parts = try { Telephony.Sms.Intents.getMessagesFromIntent(intent) } catch (_: Exception) { null } ?: return
        if (parts.isEmpty()) return
        val from = parts[0].displayOriginatingAddress ?: parts[0].originatingAddress ?: "?"
        val body = parts.joinToString("") { it.displayMessageBody ?: it.messageBody ?: "" }
        val ts = System.currentTimeMillis()
        try {
            ctx.contentResolver.insert(Telephony.Sms.Inbox.CONTENT_URI, ContentValues().apply {
                put(Telephony.Sms.ADDRESS, from); put(Telephony.Sms.BODY, body)
                put(Telephony.Sms.DATE, ts); put(Telephony.Sms.DATE_SENT, parts[0].timestampMillis)
                put(Telephony.Sms.READ, 0); put(Telephony.Sms.SEEN, 0); put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_INBOX)
                val sub = intent.getIntExtra("subscription", -1)
                if (sub >= 0) put(Telephony.Sms.SUBSCRIPTION_ID, sub)
            })
        } catch (_: Exception) {}
        try { Db.get(ctx).putSms(listOf(Sms(0, from, body, ts, Telephony.Sms.MESSAGE_TYPE_INBOX))) } catch (_: Exception) {}
        SmsRole.notifyIncoming(ctx, from, body, false)
    }
}

/**
 * MMS primit cât timp Gnitia Recover e implicită. Descărcarea MMS-ului cere aplicația ta de mesaje,
 * așa că doar te anunțăm: după ce o alegi din nou ca implicită, MMS-ul poate fi descărcat de acolo.
 */
class MmsDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        SmsRole.notifyIncoming(ctx, "MMS", "", true)
    }
}

/** Serviciul cerut de Android pentru „Răspunde cu un mesaj" la un apel; nu trimite nimic. */
class RespondService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int { stopSelf(startId); return START_NOT_STICKY }
}

/** Ecranul deschis când cineva vrea să scrie un SMS: explică și te duce înapoi la aplicația ta de mesaje. */
class ComposeActivity : Base() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prev = SmsRole.previousLabel(this)
        show(ui.col().apply { addView(ui.col().apply {
            setPadding(ui.dp(20), ui.dp(28), ui.dp(20), ui.dp(20))
            addView(ui.card().apply {
                addView(ui.text("✉️  " + t(R.string.compose_title), 18f, 800))
                addView(ui.text(t(R.string.compose_body), 14f, 500, G.MUTE).apply { setPadding(0, ui.dp(8), 0, ui.dp(12)) })
                addView(ui.button(if (prev.isNotEmpty()) t(R.string.sms_back_to, prev) else t(R.string.sms_back)) {
                    SmsRole.openBack(this@ComposeActivity); finish()
                })
                addView(ui.button(t(R.string.close), primary = false) { finish() }.apply {
                    (layoutParams as? LinearLayout.LayoutParams)?.topMargin = ui.dp(8)
                })
            })
        }) })
    }
}
