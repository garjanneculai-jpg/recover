package com.gnitia.recover

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CallLog
import android.provider.Telephony
import androidx.core.content.ContextCompat
import android.webkit.MimeTypeMap
import java.io.File
import java.util.Date

/**
 * Copia SMS-urilor și a jurnalului de apeluri, în baza locală a aplicației.
 * De acolo intră în copia de siguranță (manuală sau automată, opțional criptată) și se pot exporta într-o pagină citibilă.
 */
object Phone {

    fun canSms(ctx: Context) = granted(ctx, Manifest.permission.READ_SMS)
    fun canCalls(ctx: Context) = granted(ctx, Manifest.permission.READ_CALL_LOG)
    fun canWriteCalls(ctx: Context) = granted(ctx, Manifest.permission.WRITE_CALL_LOG)

    private fun granted(ctx: Context, p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

    /** Copiază ce e nou. Întoarce (SMS noi, apeluri noi). */
    @Synchronized
    fun sync(ctx: Context): Pair<Int, Int> {
        val p = Prefs(ctx)
        if (p.termsVersion < Legal.VERSION) return 0 to 0
        var s = 0; var c = 0
        if (p.smsBackup && canSms(ctx)) {
            try { s = syncSms(ctx, p) } catch (_: Throwable) {}
            try { s += syncMms(ctx, p) } catch (_: Throwable) {}
        }
        if (p.callsBackup && canCalls(ctx)) try { c = syncCalls(ctx, p) } catch (_: Throwable) {}
        return s to c
    }

    private fun syncSms(ctx: Context, p: Prefs): Int {
        val since = if (p.lastSmsSync == 0L) 0L else p.lastSmsSync - 86_400_000L
        val out = ArrayList<Sms>()
        ctx.contentResolver.query(Telephony.Sms.CONTENT_URI,
            arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE, Telephony.Sms.TYPE),
            "${Telephony.Sms.DATE}>=?", arrayOf(since.toString()), "${Telephony.Sms.DATE} ASC")?.use { c ->
            while (c.moveToNext()) {
                val type = c.getInt(3)
                // Doar primite și trimise (nu ciorne, nu în curs de trimitere).
                if (type != Telephony.Sms.MESSAGE_TYPE_INBOX && type != Telephony.Sms.MESSAGE_TYPE_SENT) continue
                out.add(Sms(0, c.getString(0) ?: "?", c.getString(1) ?: "", c.getLong(2), type))
            }
        }
        val n = Db.get(ctx).putSms(out)
        p.lastSmsSync = System.currentTimeMillis()
        return n
    }

    private val MMS = Uri.parse("content://mms")
    private val MMS_PART = Uri.parse("content://mms/part")

    /**
     * MMS-urile (SMS-uri cu poze): textul intră ca un SMS obișnuit, iar pozele / video / audio se copiază
     * în dosarul privat al aplicației (media/mms), cu aceeași limită de mărime ca restul fișierelor.
     */
    private fun syncMms(ctx: Context, p: Prefs): Int {
        // În baza MMS data e în secunde, nu în milisecunde.
        val since = if (p.lastMmsSync == 0L) 0L else (p.lastMmsSync - 86_400_000L) / 1000
        val cr = ctx.contentResolver
        val dir = File(ctx.filesDir, "media/mms").apply { mkdirs() }
        val maxBytes = p.maxMediaMb * 1024L * 1024L
        val out = ArrayList<Sms>()
        cr.query(MMS, arrayOf("_id", "date", "msg_box"), "date>=?", arrayOf(since.toString()), "date ASC")?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0); val box = c.getInt(2)
                if (box != 1 && box != 2) continue // doar primite / trimise
                val address = mmsAddress(ctx, id, box) ?: continue
                val text = StringBuilder(); val files = ArrayList<String>()
                cr.query(MMS_PART, arrayOf("_id", "ct", "text"), "mid=?", arrayOf(id.toString()), null)?.use { pc ->
                    while (pc.moveToNext()) {
                        val partId = pc.getLong(0); val ct = (pc.getString(1) ?: "").lowercase()
                        when {
                            ct == "text/plain" -> pc.getString(2)?.takeIf { it.isNotBlank() }?.let { if (text.isNotEmpty()) text.append('\n'); text.append(it) }
                            ct.startsWith("image/") || ct.startsWith("video/") || ct.startsWith("audio/") -> {
                                val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(ct) ?: ct.substringAfter('/')
                                val f = File(dir, "${id}_$partId.$ext")
                                if (!f.exists()) try {
                                    cr.openInputStream(Uri.parse("content://mms/part/$partId"))?.use { inp ->
                                        f.outputStream().use { o ->
                                            val buf = ByteArray(64 * 1024); var total = 0L
                                            while (true) {
                                                val r = inp.read(buf); if (r < 0) break
                                                total += r; if (total > maxBytes) error("too big")
                                                o.write(buf, 0, r)
                                            }
                                        }
                                    }
                                } catch (_: Throwable) { f.delete() }
                                if (f.exists()) files.add(f.absolutePath)
                            }
                        }
                    }
                }
                if (text.isEmpty() && files.isEmpty()) continue
                out.add(Sms(0, address, text.toString(), c.getLong(1) * 1000, box, files.joinToString("|").ifEmpty { null }))
            }
        }
        val n = Db.get(ctx).putSms(out)
        p.lastMmsSync = System.currentTimeMillis()
        return n
    }

    /** Expeditorul (137) unui MMS primit sau destinatarul (151) unui MMS trimis. */
    private fun mmsAddress(ctx: Context, id: Long, box: Int): String? {
        val want = if (box == 1) 137 else 151
        ctx.contentResolver.query(Uri.parse("content://mms/$id/addr"), arrayOf("address", "type"), null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val a = c.getString(0) ?: continue
                if (c.getInt(1) == want && a != "insert-address-token") return a
            }
        }
        return null
    }

    private fun syncCalls(ctx: Context, p: Prefs): Int {
        val since = if (p.lastCallSync == 0L) 0L else p.lastCallSync - 86_400_000L
        val out = ArrayList<Call>()
        ctx.contentResolver.query(CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.CACHED_NAME, CallLog.Calls.DATE, CallLog.Calls.DURATION, CallLog.Calls.TYPE),
            "${CallLog.Calls.DATE}>=?", arrayOf(since.toString()), "${CallLog.Calls.DATE} ASC")?.use { c ->
            while (c.moveToNext()) {
                out.add(Call(0, c.getString(0) ?: "", c.getString(1) ?: "", c.getLong(2), c.getLong(3), c.getInt(4)))
            }
        }
        val n = Db.get(ctx).putCalls(out)
        p.lastCallSync = System.currentTimeMillis()
        return n
    }

    /** Pune înapoi în jurnalul telefonului apelurile din copie care lipsesc (de ex. pe un telefon nou). */
    fun restoreCalls(ctx: Context): Int {
        if (!canWriteCalls(ctx) || !canCalls(ctx)) return -1
        val cr = ctx.contentResolver
        val existing = HashSet<String>()
        cr.query(CallLog.Calls.CONTENT_URI, arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.DATE), null, null, null)?.use { c ->
            while (c.moveToNext()) existing.add("${c.getString(0)}|${c.getLong(1)}")
        }
        var n = 0
        Db.get(ctx).calls(limit = 100_000).forEach { call ->
            if ("${call.number}|${call.ts}" in existing) return@forEach
            val v = ContentValues().apply {
                put(CallLog.Calls.NUMBER, call.number); put(CallLog.Calls.DATE, call.ts)
                put(CallLog.Calls.DURATION, call.duration); put(CallLog.Calls.TYPE, call.type)
                put(CallLog.Calls.CACHED_NAME, call.name); put(CallLog.Calls.NEW, 0)
            }
            try { if (cr.insert(CallLog.Calls.CONTENT_URI, v) != null) n++ } catch (_: Exception) {}
        }
        return n
    }

    fun typeIcon(type: Int) = when (type) {
        CallLog.Calls.INCOMING_TYPE -> "↙️"
        CallLog.Calls.OUTGOING_TYPE -> "↗️"
        CallLog.Calls.MISSED_TYPE -> "❌"
        CallLog.Calls.REJECTED_TYPE, CallLog.Calls.BLOCKED_TYPE -> "⛔"
        else -> "📞"
    }

    fun typeLabel(ctx: Context, type: Int) = ctx.getString(when (type) {
        CallLog.Calls.INCOMING_TYPE -> R.string.call_in
        CallLog.Calls.OUTGOING_TYPE -> R.string.call_out
        CallLog.Calls.MISSED_TYPE -> R.string.call_missed
        CallLog.Calls.REJECTED_TYPE, CallLog.Calls.BLOCKED_TYPE -> R.string.call_rejected
        else -> R.string.call_other
    })

    fun duration(sec: Long) = if (sec >= 3600) "%d:%02d:%02d".format(sec / 3600, sec / 60 % 60, sec % 60) else "%d:%02d".format(sec / 60, sec % 60)

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    /** O singură pagină HTML, citibilă pe orice calculator sau telefon: toate apelurile și SMS-urile. */
    fun exportHtml(ctx: Context, to: Uri): Int {
        val db = Db.get(ctx)
        val f = Fmt.pattern("ddMMyyyyHHmm")
        val dir = if (Lang.rtl(ctx)) "rtl" else "ltr"
        var n = 0
        val out = ctx.contentResolver.openOutputStream(to) ?: error(ctx.getString(R.string.err_write))
        out.bufferedWriter().use { w ->
            w.write("<!DOCTYPE html><html dir=\"$dir\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width\">")
            w.write("<title>Gnitia Recover — SMS</title><style>body{font-family:sans-serif;background:#F2F3F5;color:#0F1A33;margin:0;padding:16px}")
            w.write("h1{font-size:22px}h2{font-size:17px;margin:26px 0 8px}table{border-collapse:collapse;width:100%;background:#fff}")
            w.write("td,th{border-bottom:1px solid #E3E6EB;padding:6px 8px;font-size:13px;text-align:start}")
            w.write(".m{max-width:80%;margin:6px 0;padding:8px 12px;border-radius:14px;background:#fff;border:1px solid #E3E6EB}")
            w.write(".me{margin-inline-start:auto;background:#E3EFFF;border-color:#E3EFFF}.row{display:flex}.t{font-size:11px;color:#5B6B84;text-align:end}")
            w.write(".foot{color:#5B6B84;font-size:11px;margin-top:24px}</style></head><body>")
            w.write("<h1>Gnitia Recover — ${esc(ctx.getString(R.string.phone_backup))}</h1><p>${esc(f.format(Date()))}</p>")
            val calls = db.calls(limit = 100_000)
            if (calls.isNotEmpty()) {
                w.write("<h2>📞 ${esc(ctx.getString(R.string.calls))} (${calls.size})</h2><table><tr><th></th><th>${esc(ctx.getString(R.string.contact))}</th>")
                w.write("<th>${esc(ctx.getString(R.string.date))}</th><th>${esc(ctx.getString(R.string.duration))}</th></tr>")
                calls.forEach { c ->
                    w.write("<tr><td>${typeIcon(c.type)} ${esc(typeLabel(ctx, c.type))}</td><td>${esc(c.name.ifEmpty { c.number })}" +
                        (if (c.name.isNotEmpty()) "<br><small>${esc(c.number)}</small>" else "") +
                        "</td><td>${esc(f.format(Date(c.ts)))}</td><td>${duration(c.duration)}</td></tr>")
                    n++
                }
                w.write("</table>")
            }
            db.smsThreads().forEach { t ->
                w.write("<h2>✉️ ${esc(t.name.ifEmpty { t.address })}" + (if (t.name.isNotEmpty()) " · ${esc(t.address)}" else "") + "</h2>")
                db.smsAsMsgs(t.address, 100_000).forEach { m ->
                    val att = m.image?.split("|")?.size ?: 0
                    w.write("<div class=\"row\"><div class=\"m${if (m.mine) " me" else ""}\">" + (if (att > 0) "📷 ×$att<br>" else "") +
                        esc(m.text).replace("\n", "<br>") +
                        "<div class=\"t\">${esc(f.format(Date(m.ts)))}</div></div></div>")
                    n++
                }
            }
            w.write("<div class=\"foot\">${esc(ctx.getString(R.string.export_footer))}</div></body></html>")
        }
        return n
    }
}
