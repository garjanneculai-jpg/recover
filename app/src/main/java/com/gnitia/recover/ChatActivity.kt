package com.gnitia.recover

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.EditorInfo
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import java.io.File
import java.util.Date

/** O conversație salvată, cu mesajele șterse marcate cu roșu. */
class ChatActivity : Base() {

    companion object {
        fun intent(ctx: Context, pkg: String, convo: String) =
            Intent(ctx, ChatActivity::class.java).putExtra("pkg", pkg).putExtra("convo", convo)
    }

    private lateinit var pkg: String
    private lateinit var convo: String
    private lateinit var list: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var replyBar: LinearLayout
    private var onlyDeleted = false
    /** Conversație SMS copiată din telefon (nu din notificări). */
    private val sms get() = pkg == Db.SMS

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pkg = intent.getStringExtra("pkg") ?: run { finish(); return }
        convo = intent.getStringExtra("convo") ?: run { finish(); return }
        val root = ui.col().apply { setBackgroundColor(G.BG) }

        // Antet
        root.addView(ui.row().apply {
            setPadding(ui.dp(8), ui.dp(10), ui.dp(14), ui.dp(10))
            setBackgroundColor(G.CARD)
            addView(ui.text(if (Lang.rtl(this@ChatActivity)) "›" else "‹", 30f, 600, G.BLUE).apply {
                setPadding(ui.dp(10), 0, ui.dp(12), ui.dp(4)); setOnClickListener { finish() }
                contentDescription = t(R.string.back)
            })
            if (sms) addView(ui.badge("✉️", G.BLUE_SOFT, 36))
            else addView(ImageView(this@ChatActivity).apply {
                Apps.icon(this@ChatActivity, pkg)?.let { setImageDrawable(it) } ?: setImageResource(R.mipmap.ic_launcher)
                layoutParams = LinearLayout.LayoutParams(ui.dp(36), ui.dp(36)).apply { marginEnd = ui.dp(12) }
            })
            addView(ui.col().apply {
                layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
                val name = if (sms) Db.get(this@ChatActivity).nameOf(convo) else ""
                addView(ui.text(name.ifEmpty { convo }, 17f, 800).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                addView(ui.text(Apps.label(this@ChatActivity, pkg) + if (name.isNotEmpty()) " · $convo" else "", 12f, 600, G.MUTE))
            })
            if (!sms) addView(ui.pill("🗑", G.RED, G.RED_SOFT) { onlyDeleted = !onlyDeleted; fill() }.apply {
                contentDescription = t(R.string.only_deleted)
                layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginEnd = ui.dp(6) }
            })
            addView(ui.pill("⋯", G.INK, G.SOFT) { menu() }.apply { contentDescription = t(R.string.more) })
        })
        root.addView(View(this).apply { setBackgroundColor(G.LINE); layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, ui.dp(1)) })

        list = ui.col().apply { setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(24)) }
        scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f); addView(list)
        }
        root.addView(scroll)
        replyBar = ui.col()
        root.addView(replyBar)
        show(root)
        val p = Prefs(this)
        // O conversație blocată cere amprenta sau codul de fiecare dată.
        Lock.require(this, ui, always = p.isLocked(pkg, convo)) { fill() }
    }

    override fun onPause() {
        super.onPause()
        Player.stop()
        Lock.touch()
    }

    private fun menu() {
        val p = Prefs(this)
        val k = Prefs.key(pkg, convo)
        val items = listOf(
            "⤴  " + t(R.string.export_text) to { exportText() },
            "🌐  " + t(R.string.export_html) to { Export.shareHtml(this, pkg, convo) },
            "🖨  " + t(R.string.export_pdf) to { Export.pdf(this, pkg, convo) },
            "📌  " + t(if (k in p.pinned) R.string.unpin else R.string.pin_chat) to {
                p.pinned = if (k in p.pinned) p.pinned - k else p.pinned + k
            },
            "🔒  " + t(if (k in p.locked) R.string.unlock_chat else R.string.lock_chat) to {
                toggleLock(this, pkg, convo) { toast(t(if (k in p.locked) R.string.chat_locked else R.string.chat_unlocked)) }
            },
            "🚫  " + t(R.string.exclude_chat) to { exclude() },
            "🗑  " + t(R.string.delete_chat) to {
                confirm(t(R.string.delete_chat_q, convo), t(R.string.delete)) {
                    if (sms) Db.get(this).deleteSmsThread(convo) else Db.get(this).deleteConvo(pkg, convo); finish()
                }
            },
        ).filter { !sms || !it.first.startsWith("🚫") }
        dlg().setTitle(convo).setItems(items.map { it.first }.toTypedArray()) { _, w -> items[w].second() }.show()
    }

    private fun exclude() {
        val add = { Prefs(this).let { it.excluded = it.excluded + Prefs.key(pkg, convo) } }
        dlg().setMessage(t(R.string.exclude_q, convo))
            .setPositiveButton(t(R.string.exclude_delete)) { _, _ -> add(); Db.get(this).deleteConvo(pkg, convo); finish() }
            .setNeutralButton(t(R.string.exclude_only)) { _, _ -> add(); Toast.makeText(this, t(R.string.excluded_ok), Toast.LENGTH_SHORT).show() }
            .setNegativeButton(t(R.string.cancel), null).show()
    }

    private val voiceRx = Regex("(🎤|🎙|voice message|mesaj vocal|message vocal|messaggio vocale|sprachnachricht|mensaje de voz|" +
        "голосовое сообщение|رسالة صوتية|audio)", RegexOption.IGNORE_CASE)
    private val photoRx = Regex("^(📷|🖼|photo|fotografie|foto|imagine|image|bild|фото|صورة)", RegexOption.IGNORE_CASE)
    private val playViews = HashMap<String, android.widget.TextView>()

    private fun fill() {
        list.removeAllViews()
        playViews.clear()
        Player.onTick = { path, pos, dur, playing ->
            playViews[path]?.text = (if (playing) "⏸  " else "▶  ") + if (dur > 0) "${Player.fmt(pos)} / ${Player.fmt(dur)}" else t(R.string.listen)
        }
        val day = Fmt.pattern("EEEEdMMMMyyyy")
        val msgs = Db.get(this).chat(pkg, convo, if (sms) 3000 else 600).filter { !onlyDeleted || it.deleted }
        if (msgs.isEmpty()) list.addView(ui.text(t(if (onlyDeleted) R.string.no_deleted_here else R.string.empty_chat),
            14f, 500, G.MUTE).apply { gravity = Gravity.CENTER; setPadding(0, ui.dp(40), 0, 0) })
        var lastDay = ""
        msgs.forEach { m ->
            val d = day.format(Date(m.ts))
            if (d != lastDay) {
                lastDay = d
                list.addView(ui.text(d.replaceFirstChar { it.uppercase() }, 12f, 700, G.MUTE).apply {
                    gravity = Gravity.CENTER; setPadding(0, ui.dp(12), 0, ui.dp(6))
                })
            }
            list.addView(bubble(m))
        }
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
        fillReply()
    }

    /** Câmpul de răspuns apare doar cât timp notificarea aplicației (cu butonul „Răspunde”) e încă afișată. */
    private fun fillReply() {
        replyBar.removeAllViews()
        if (!Replies.can(pkg, convo)) return
        replyBar.addView(View(this).apply { setBackgroundColor(G.LINE); layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, ui.dp(1)) })
        val f = ui.field(t(R.string.reply_hint)).apply {
            imeOptions = EditorInfo.IME_ACTION_SEND
            layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = ui.dp(8) }
        }
        fun send() {
            val s = f.text.toString().trim()
            if (s.isEmpty()) return
            if (Replies.send(this, pkg, convo, s)) { f.setText(""); fill() }
            else { toast(t(R.string.reply_expired)); fillReply() }
        }
        f.setOnEditorActionListener { _, a, _ -> if (a == EditorInfo.IME_ACTION_SEND) { send(); true } else false }
        replyBar.addView(ui.row().apply {
            setBackgroundColor(G.CARD)
            setPadding(ui.dp(12), 0, ui.dp(12), ui.dp(10))
            addView(f)
            addView(ui.pill("➤", Color.WHITE, G.BLUE) { send() }.apply {
                contentDescription = t(R.string.send)
                layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = ui.dp(12) }
            })
        })
        replyBar.addView(ui.text(t(R.string.reply_note, Apps.label(this, pkg)), 11f, 500, G.MUTE).apply {
            setBackgroundColor(G.CARD); setPadding(ui.dp(16), 0, ui.dp(16), ui.dp(8))
        })
    }

    private fun image(path: String, kind: String = "image") = ImageView(this).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP; adjustViewBounds = true
        layoutParams = LinearLayout.LayoutParams(ui.dp(220), ui.dp(220)).apply { bottomMargin = ui.dp(4) }
        clipToOutline = true; background = ui.round(G.SOFT, 12)
        Thumbs.load(this@ChatActivity, path, kind == "video", this)
        setOnClickListener { Files.open(this@ChatActivity, path, kind) }
    }

    private fun bubble(m: Msg): View {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = if (m.mine) Gravity.END else Gravity.START
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = ui.dp(4) }
        }
        val maxW = (resources.displayMetrics.widthPixels * 0.8).toInt()
        val b = ui.col().apply {
            background = ui.round(when { m.deleted -> G.RED_SOFT; m.mine -> G.BLUE_SOFT; else -> G.CARD }, 18,
                if (m.deleted) G.RED else if (!m.mine) G.LINE else null)
            setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(6))
            layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT)
        }
        if (m.group && !m.mine) b.addView(ui.text(m.sender, 12f, 800, G.BLUE))
        val db = Db.get(this)
        val files = m.image?.split("|")?.filter { File(it).exists() }.orEmpty()
        if (files.isNotEmpty()) files.forEach { f ->
            // MMS: poate fi și video sau audio
            val kind = when (f.substringAfterLast('.').lowercase()) {
                "mp4", "3gp", "3gpp", "webm", "mkv" -> "video"
                "mp3", "amr", "aac", "m4a", "ogg", "opus", "wav" -> "audio"
                else -> "image"
            }
            if (kind == "audio") b.addView(ui.pill("▶  " + t(R.string.listen)) { Player.toggle(this, f) })
            else b.addView(image(f, kind))
        }
        else if (m.text.length < 40 && photoRx.containsMatchIn(m.text)) {
            // Poza primită în același moment, salvată din dosarul aplicației.
            db.near(pkg, m.ts, "image")?.takeIf { File(it.path).exists() }?.let { b.addView(image(it.path)) }
        }
        if (m.text.isNotEmpty() || files.isEmpty()) b.addView(ui.text(Show.text(this, m.text), 15f, 500, if (m.text == Db.UNKNOWN) G.MUTE else G.INK).apply { maxWidth = maxW })
        // Mesaj vocal: îl legăm de fișierul salvat în același moment.
        if (m.text.length < 40 && voiceRx.containsMatchIn(m.text)) {
            db.near(pkg, m.ts, "voice")?.takeIf { File(it.path).exists() }?.let { v ->
                val btn = ui.pill((if (Player.isPlaying(v.path)) "⏸  " else "▶  ") + t(R.string.listen)) { Player.toggle(this, v.path) }
                    .apply { layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = ui.dp(6) } }
                b.addView(btn)
                playViews[v.path] = btn
            }
        }
        val label = (if (m.deleted) "🗑 " + t(R.string.tag_deleted) + " · " else "") +
            (if (m.edited) "✏️ " + t(R.string.tag_edited) + " · " else "") + Fmt.hour(m.ts)
        b.addView(ui.text(label, 11f, 700, if (m.deleted) G.RED else if (m.edited) G.BLUE else G.MUTE).apply {
            gravity = Gravity.END; setPadding(0, ui.dp(2), 0, 0)
        })
        if (m.edited) b.setOnClickListener { history(m) }
        b.setOnLongClickListener {
            dlg().setItems(arrayOf(t(R.string.copy_text), t(R.string.delete_from_app))) { _, w ->
                if (w == 0) {
                    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("text", m.text))
                    Toast.makeText(this, t(R.string.copied), Toast.LENGTH_SHORT).show()
                } else { if (sms) Db.get(this).deleteSms(m.id) else Db.get(this).deleteMsg(m.id); fill() }
            }.show()
            true
        }
        wrap.addView(b)
        return wrap
    }

    private fun history(m: Msg) {
        val edits = Db.get(this).edits(m.id)
        val txt = buildString {
            edits.forEachIndexed { i, e -> append("${i + 1}. ${e.text}\n    (${t(R.string.replaced_x, Fmt.time(e.at))})\n\n") }
            append(t(R.string.n_now, m.text))
        }
        dlg().setTitle("✏️ " + t(R.string.edit_history)).setMessage(txt).setPositiveButton(t(R.string.ok), null).show()
    }

    private fun exportText() {
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, convo).putExtra(Intent.EXTRA_TEXT, Export.text(this, pkg, convo)), t(R.string.export_chat)))
    }
}
