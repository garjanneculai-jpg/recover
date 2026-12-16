package com.gnitia.recover

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationCompat
import java.io.File
import java.io.FileOutputStream

/**
 * Inima aplicației: Android îi trimite fiecare notificare. Pentru aplicațiile bifate,
 * salvăm mesajele și observăm când unul e înlocuit cu „Acest mesaj a fost șters”.
 */
class Listener : NotificationListenerService() {

    private data class Seen(val ts: Long, val sender: String)

    /** Ultimele mesaje văzute în fiecare notificare (ca să observăm ce dispare). */
    private val lastSeen = HashMap<String, List<Seen>>()

    companion object {
        @Volatile var connected = false

        fun hasAccess(ctx: Context): Boolean {
            val flat = Settings.Secure.getString(ctx.contentResolver, "enabled_notification_listeners") ?: return false
            return flat.split(':').any { ComponentName.unflattenFromString(it)?.packageName == ctx.packageName }
        }

        fun rebind(ctx: Context) {
            try { requestRebind(ComponentName(ctx, Listener::class.java)) } catch (_: Throwable) {}
        }

        private const val DAY = 86_400_000L
    }

    override fun onListenerConnected() {
        connected = true
        Prefs(this).healthPending = 0
        Health.cancel(this)
        MediaWatch.startAsync(this)
        Work.schedule(this)
    }

    override fun onListenerDisconnected() {
        connected = false
        MediaWatch.stop()
        rebind(this)
    }

    /** Un seul fil de travail, dans l'ordre d'arrivée: l'écran n'est jamais bloqué. */
    private val worker = java.util.concurrent.Executors.newSingleThreadExecutor()

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        worker.execute {
            try { handle(sbn) } catch (e: Throwable) { Log.w("Recover", "notif", e) }
            // Notificările aplicațiilor alese de utilizator sunt ascunse (după ce au fost salvate).
            try {
                val p = Prefs(this)
                if (p.termsVersion >= Legal.VERSION && sbn.packageName in p.blocked && sbn.isClearable) cancelNotification(sbn.key)
            } catch (_: Throwable) {}
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        worker.execute { Replies.removed(sbn.key) }
    }

    /** Istoricul tuturor notificărilor (doar dacă utilizatorul l-a pornit). */
    private fun logAll(sbn: StatusBarNotification, n: Notification) {
        val ex = n.extras
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString()?.trim().orEmpty()
        if (title.isEmpty() && text.isEmpty()) return
        Db.get(this).putNotif(sbn.packageName, title, text, sbn.postTime)
    }

    private fun handle(sbn: StatusBarNotification) {
        val prefs = Prefs(this)
        val pkg = sbn.packageName
        if (prefs.termsVersion < Legal.VERSION) return // nimic fără acordul utilizatorului
        if (!prefs.enabled || pkg == packageName) return
        val n = sbn.notification
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (n.flags and Notification.FLAG_ONGOING_EVENT != 0) return
        if (prefs.allNotifs) logAll(sbn, n)
        if (pkg !in prefs.apps) return
        if (n.category in setOf(Notification.CATEGORY_CALL, Notification.CATEGORY_PROGRESS,
                Notification.CATEGORY_SERVICE, Notification.CATEGORY_TRANSPORT, Notification.CATEGORY_MISSED_CALL)) return

        if (MediaWatch.watches(pkg)) MediaWatch.scanSoon(this)

        val db = Db.get(this)
        val ex = n.extras
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val style = try { NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n) } catch (_: Throwable) { null }

        if (style != null && style.messages.isNotEmpty()) {
            val convo = Known.cleanTitle(style.conversationTitle?.toString() ?: title).ifEmpty { Apps.label(this, pkg) }
            val group = style.isGroupConversation
            Replies.seen(pkg, convo, sbn.key, n)
            val current = ArrayList<Seen>()
            for (m in style.messages) {
                val text = m.text?.toString()?.trim().orEmpty()
                val mine = m.person == null
                val sender = if (mine) Show.ME else m.person?.name?.toString()?.trim().takeUnless { it.isNullOrEmpty() } ?: convo
                current.add(Seen(m.timestamp, sender))
                if (text.isEmpty() && m.dataUri == null) continue
                save(db, prefs, pkg, convo, sender, text.ifEmpty { Show.PHOTO }, m.timestamp, group, mine, m.dataUri, null, styled = true)
            }
            // Un mesaj care dispare din notificare (dar nu dintre cele vechi tăiate) = șters.
            val prev = lastSeen[sbn.key]
            if (prev != null && current.isNotEmpty()) {
                val minTs = current.minOf { it.ts }
                for (p in prev) {
                    if (p.ts >= minTs && current.none { it.ts == p.ts && it.sender == p.sender }) {
                        db.byTs(pkg, convo, p.ts).filter { !it.deleted && it.sender == p.sender }
                            .forEach { deletedFound(db, prefs, it) }
                    }
                }
            }
            lastSeen[sbn.key] = current
            if (lastSeen.size > 300) lastSeen.keys.take(100).forEach { lastSeen.remove(it) }
        } else {
            val text = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT))
                ?.toString()?.trim().orEmpty()
            if (title.isEmpty() || text.isEmpty()) return
            val convo = Known.cleanTitle(title)
            Replies.seen(pkg, convo, sbn.key, n)
            val ts = if (n.`when` > 0) n.`when` else sbn.postTime
            @Suppress("DEPRECATION")
            val pic = ex.getParcelable<Bitmap>(Notification.EXTRA_PICTURE)
            // Fără „MessagingStyle” aceeași notificare poate reveni de mai multe ori.
            if (!Known.isDeletedNotice(text) && db.exists(pkg, convo, convo, text, ts - 10 * 60_000)) return
            save(db, prefs, pkg, convo, convo, text, ts, false, false, null, pic)
        }
    }

    private fun save(db: Db, prefs: Prefs, pkg: String, convo: String, sender: String, text: String, ts: Long,
                     group: Boolean, mine: Boolean, uri: Uri?, pic: Bitmap?, styled: Boolean = false) {
        if (Known.isNoise(text)) return
        if (prefs.ignoreGroups && group) return
        if (prefs.isExcluded(pkg, convo)) return
        if (Known.isDeletedNotice(text)) {
            // Același moment, alt text → acesta e mesajul care tocmai a fost șters.
            val same = db.byTs(pkg, convo, ts).filter { !it.deleted && !Known.isDeletedNotice(it.text) }
            val target = same.firstOrNull { it.sender == sender } ?: same.firstOrNull()
                ?: db.lastFrom(pkg, convo, sender, ts - DAY)?.takeIf { it.sender != convo || !it.group }
            if (target != null) deletedFound(db, prefs, target)
            else {
                val id = db.insert(pkg, convo, sender, Db.UNKNOWN, ts, group, mine, deleted = true)
                if (id > 0) Notifier.deleted(this, Msg(id, pkg, convo, sender, Db.UNKNOWN, ts, true, ts, null, group, mine))
                RecentWidget.update(this)
            }
            return
        }
        // Același mesaj (aceeași oră exactă, același expeditor) cu alt text = mesaj modificat.
        if (styled && uri == null && ts > 0) {
            val old = db.byTs(pkg, convo, ts).firstOrNull {
                it.sender == sender && !it.deleted && it.text != text && it.text != Db.UNKNOWN
            }
            if (old != null) {
                db.edit(old.id, old.text, text)
                if (prefs.notifyEdited && !old.mine) Notifier.edited(this, old, text)
                return
            }
        }
        val id = db.insert(pkg, convo, sender, text, ts, group, mine)
        if (id <= 0) return
        if (!mine) Notifier.keyword(this, prefs, Msg(id, pkg, convo, sender, text, ts, false, 0, null, group, false))
        val path = when {
            uri != null -> copyUri(uri, id)
            pic != null -> saveBitmap(pic, id)
            else -> null
        }
        if (path != null) db.setImage(id, path)
    }

    private fun deletedFound(db: Db, prefs: Prefs, m: Msg) {
        db.markDeleted(m.id)
        if (prefs.notifyDeleted && !m.mine) Notifier.deleted(this, m)
        RecentWidget.update(this)
    }

    private fun dir() = File(filesDir, "media/notif").apply { mkdirs() }

    private fun copyUri(uri: Uri, id: Long): String? = try {
        val f = File(dir(), "$id.jpg")
        contentResolver.openInputStream(uri)?.use { i -> FileOutputStream(f).use { i.copyTo(it) } }
        if (f.length() > 0) f.absolutePath else null
    } catch (_: Throwable) { null }

    private fun saveBitmap(b: Bitmap, id: Long): String? = try {
        val f = File(dir(), "$id.jpg")
        FileOutputStream(f).use { b.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        f.absolutePath
    } catch (_: Throwable) { null }
}
