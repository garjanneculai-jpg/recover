package com.gnitia.recover

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.FileObserver
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import java.io.File
import kotlin.concurrent.thread

/**
 * Copiază pozele, video-urile și mesajele vocale primite pe WhatsApp / Telegram
 * imediat ce apar în memoria telefonului. Dacă originalul e șters, copia rămâne.
 */
object MediaWatch {

    private val observers = ArrayList<FileObserver>()
    private val handler = Handler(Looper.getMainLooper())
    @Volatile private var scanning = false
    private var pending: Runnable? = null

    private fun ext() = Environment.getExternalStorageDirectory()

    /** Dosarele adăugate de utilizator au „pachetul” dir:<cale>. */
    const val DIR = "dir:"

    /** (pachet, dosar) pentru fiecare sursă, plus dosarele alese de utilizator. */
    fun roots(ctx: Context? = null): List<Pair<String, File>> {
        val e = ext()
        val custom = ctx?.let { Prefs(it).folders.map { f -> DIR + f to File(f) } } ?: emptyList()
        return custom + listOf(
            "com.whatsapp" to File(e, "Android/media/com.whatsapp/WhatsApp/Media"),
            "com.whatsapp" to File(e, "WhatsApp/Media"),
            "com.whatsapp.w4b" to File(e, "Android/media/com.whatsapp.w4b/WhatsApp Business/Media"),
            "com.whatsapp.w4b" to File(e, "WhatsApp Business/Media"),
            "org.telegram.messenger" to File(e, "Android/media/org.telegram.messenger/Telegram"),
            "org.telegram.messenger" to File(e, "Telegram"),
            "org.telegram.messenger.web" to File(e, "Android/media/org.telegram.messenger.web/Telegram"),
            "com.viber.voip" to File(e, "Android/media/com.viber.voip/Viber"),
        )
    }

    private fun wanted(p: Prefs, pkg: String) = pkg.startsWith(DIR) || pkg in p.apps

    /** Calea pe disc a unui dosar ales cu selectorul Android (content://…/tree/primary:Download → /storage/emulated/0/Download). */
    fun treeToPath(uri: android.net.Uri): String? = try {
        val id = android.provider.DocumentsContract.getTreeDocumentId(uri)
        val vol = id.substringBefore(':'); val rel = id.substringAfter(':', "")
        val base = if (vol.equals("primary", true)) ext().path else "/storage/$vol"
        if (rel.isEmpty()) base else "$base/$rel"
    } catch (_: Exception) { null }

    fun watches(pkg: String) = roots().any { it.first == pkg }

    fun hasAccess(ctx: Context): Boolean = if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
    else ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    private val skipDirs = setOf("Sent", "Private", ".trash", ".Thumbs", "WhatsApp Stickers", "WallPaper",
        "WhatsApp Profile Photos", ".Links", "Backups", "Databases")

    fun kindOf(f: File, status: Boolean): String {
        if (status) return "status"
        val path = f.path.lowercase()
        return when (f.extension.lowercase()) {
            "jpg", "jpeg", "png", "webp", "gif", "heic" -> "image"
            "mp4", "3gp", "mkv", "mov", "webm" -> "video"
            "opus", "ogg", "oga", "m4a", "aac", "amr", "mp3", "wav" ->
                if (path.contains("voice")) "voice" else "audio"
            else -> "doc"
        }
    }

    // ---------------- Observare în timp real ----------------

    @Suppress("DEPRECATION")
    fun start(ctx: Context) {
        val app = ctx.applicationContext
        stop()
        val p = Prefs(app)
        if (!p.saveMedia || !hasAccess(app)) return
        val mask = FileObserver.CLOSE_WRITE or FileObserver.MOVED_TO or FileObserver.CREATE or
            FileObserver.DELETE or FileObserver.MOVED_FROM
        for ((pkg, root) in roots(app)) {
            if (!wanted(p, pkg) || !root.isDirectory) continue
            dirs(root, 2).forEach { d ->
                val o = object : FileObserver(d.path, mask) {
                    override fun onEvent(event: Int, path: String?) { scanSoon(app) }
                }
                try { o.startWatching(); observers.add(o) } catch (_: Throwable) {}
            }
        }
        scanSoon(app)
    }

    fun startAsync(ctx: Context) { val app = ctx.applicationContext; thread { synchronized(observers) { start(app) } } }

    fun stop() {
        observers.forEach { try { it.stopWatching() } catch (_: Throwable) {} }
        observers.clear()
    }

    private fun dirs(root: File, depth: Int): List<File> {
        val out = arrayListOf(root)
        if (depth > 0) root.listFiles()?.filter { it.isDirectory && it.name !in skipDirs }?.forEach {
            out.addAll(dirs(it, depth - 1))
        }
        return out
    }

    fun scanSoon(ctx: Context) {
        val app = ctx.applicationContext
        pending?.let { handler.removeCallbacks(it) }
        pending = Runnable { thread { scan(app) } }.also { handler.postDelayed(it, 2500) }
    }

    // ---------------- Copiere ----------------

    @Synchronized
    fun scan(ctx: Context) {
        if (scanning) return
        scanning = true
        try { doScan(ctx) } catch (_: Throwable) {} finally { scanning = false }
    }

    private fun doScan(ctx: Context) {
        val p = Prefs(ctx)
        if (!p.enabled || !p.saveMedia || !hasAccess(ctx) || p.termsVersion < Legal.VERSION) return
        val db = Db.get(ctx)
        val now = System.currentTimeMillis()
        // Prima dată luăm ultimele 2 zile; apoi tot ce e mai nou decât ultima căutare (cu o marjă).
        val since = if (p.lastScan == 0L) now - 2 * 86_400_000L else p.lastScan - 30 * 60_000L
        val maxBytes = p.maxMediaMb * 1024L * 1024L

        for ((pkg, root) in roots(ctx)) {
            if (!wanted(p, pkg) || !root.isDirectory) continue
            walk(root, 3) { f, status ->
                if (status && !p.saveStatuses) return@walk
                val lm = f.lastModified()
                if (lm < since && !status) return@walk
                if (status && lm < now - 2 * 86_400_000L) return@walk
                val len = f.length()
                if (len <= 0 || len > maxBytes) return@walk
                if (now - lm < 1500) return@walk // încă se scrie
                if (db.mediaSize(f.path) == len) return@walk
                val dirName = if (pkg.startsWith(DIR)) "folders/" + root.name else pkg
                val dest = File(ctx.filesDir, "media/$dirName/${lm}_${f.name}").apply { parentFile?.mkdirs() }
                try {
                    f.inputStream().use { i -> dest.outputStream().use { i.copyTo(it) } }
                    db.putMedia(pkg, dest.path, f.path, f.name, kindOf(f, status), lm, len)
                } catch (_: Throwable) { dest.delete() }
            }
        }
        p.lastScan = now

        // Originale dispărute (șterse din aplicație sau de expeditor) în ultimele 30 de zile.
        val gone = db.mediaSince(now - 30 * 86_400_000L).filter { !File(it.orig).exists() && File(it.path).exists() }
        gone.forEach { db.markMediaDeleted(it.id) }
        gone.groupBy { it.pkg }.forEach { (pkg, list) -> Notifier.mediaDeleted(ctx, list.size, pkg) }
    }

    private fun walk(dir: File, depth: Int, status: Boolean = false, fn: (File, Boolean) -> Unit) {
        val list = dir.listFiles() ?: return
        for (f in list) {
            if (f.isDirectory) {
                if (depth > 0 && f.name !in skipDirs) walk(f, depth - 1, status || f.name == ".Statuses", fn)
            } else if (!f.name.startsWith(".") && f.extension.isNotEmpty()) fn(f, status)
        }
    }
}
