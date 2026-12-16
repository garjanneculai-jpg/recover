package com.gnitia.recover

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.FileProvider
import java.io.File
import java.util.Date

/** Exportul unei conversații: text, pagină HTML sau PDF (prin „Salvează ca PDF” din Android). */
object Export {

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    fun text(ctx: Context, pkg: String, convo: String): String {
        val f = Fmt.pattern("ddMMyyyyHHmm")
        return buildString {
            append("$convo — ${Apps.label(ctx, pkg)}\n\n")
            Db.get(ctx).chat(pkg, convo, 100_000).forEach {
                append("[${f.format(Date(it.ts))}] ${Show.sender(ctx, it)}: ${Show.text(ctx, it.text)}")
                if (it.deleted) append("  (${ctx.getString(R.string.tag_deleted)})")
                if (it.edited) append("  (${ctx.getString(R.string.tag_edited)})")
                append('\n')
            }
        }
    }

    fun html(ctx: Context, pkg: String, convo: String): String {
        val f = Fmt.pattern("ddMMyyyyHHmm")
        val db = Db.get(ctx)
        val dir = if (Lang.rtl(ctx)) "rtl" else "ltr"
        return buildString {
            append("<!DOCTYPE html><html dir=\"$dir\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width\">")
            append("<title>${esc(convo)}</title><style>")
            append("body{font-family:sans-serif;background:#F2F3F5;color:#0F1A33;margin:0;padding:16px}")
            append("h1{font-size:20px;margin:0}.sub{color:#5B6B84;font-size:13px;margin:4px 0 16px}")
            append(".m{max-width:80%;margin:6px 0;padding:8px 12px;border-radius:14px;background:#fff;border:1px solid #E3E6EB;clear:both}")
            append(".me{margin-inline-start:auto;background:#E3EFFF;border-color:#E3EFFF}.row{display:flex}")
            append(".del{background:#FDECEA;border-color:#E5352B}.s{font-weight:700;color:#1A73E8;font-size:12px}")
            append(".t{font-size:11px;color:#5B6B84;text-align:end;margin-top:2px}.tag{color:#E5352B;font-weight:700}")
            append(".old{text-decoration:line-through;color:#5B6B84;font-size:13px}.foot{color:#5B6B84;font-size:11px;margin-top:20px}")
            append("</style></head><body>")
            append("<h1>${esc(convo)}</h1><div class=\"sub\">${esc(Apps.label(ctx, pkg))} · ${esc(f.format(Date()))}</div>")
            db.chat(pkg, convo, 100_000).forEach { m ->
                val cls = "m" + (if (m.mine) " me" else "") + (if (m.deleted) " del" else "")
                append("<div class=\"row\"><div class=\"$cls\">")
                if (m.group && !m.mine) append("<div class=\"s\">${esc(m.sender)}</div>")
                if (m.edited && pkg != Db.SMS) db.edits(m.id).forEach { append("<div class=\"old\">${esc(it.text)}</div>") }
                append("<div>${esc(Show.text(ctx, m.text)).replace("\n", "<br>")}</div><div class=\"t\">")
                if (m.deleted) append("<span class=\"tag\">${esc(ctx.getString(R.string.tag_deleted))}</span> · ")
                if (m.edited) append("${esc(ctx.getString(R.string.tag_edited))} · ")
                append("${esc(f.format(Date(m.ts)))}</div></div></div>")
            }
            append("<div class=\"foot\">${esc(ctx.getString(R.string.export_footer))}</div></body></html>")
        }
    }

    private fun safeName(convo: String) = convo.replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim().ifEmpty { "chat" }.take(40)

    fun shareHtml(ctx: Context, pkg: String, convo: String) {
        val dir = File(ctx.cacheDir, "export").apply { mkdirs() }
        val f = File(dir, safeName(convo) + ".html")
        f.writeText(html(ctx, pkg, convo))
        val uri = FileProvider.getUriForFile(ctx, "com.gnitia.recover.files", f)
        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/html")
            .putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_SUBJECT, convo)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), ctx.getString(R.string.export_chat)))
    }

    /** Ținem pagina în viață până termină tipărirea. */
    private var web: WebView? = null

    fun pdf(act: Activity, pkg: String, convo: String) {
        val w = WebView(act)
        web = w
        w.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String?) {
                val pm = act.getSystemService(PrintManager::class.java)
                val name = "GnitiaRecover-" + safeName(convo)
                pm.print(name, view.createPrintDocumentAdapter(name),
                    PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build())
            }
        }
        w.loadDataWithBaseURL(null, html(act, pkg, convo), "text/html", "utf-8", null)
    }
}
