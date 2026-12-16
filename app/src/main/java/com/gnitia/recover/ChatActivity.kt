package com.gnitia.recover

import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** O conversație salvată, cu mesajele șterse marcate cu roșu. */
class ChatActivity : ComponentActivity() {

    companion object {
        fun intent(ctx: Context, pkg: String, convo: String) =
            Intent(ctx, ChatActivity::class.java).putExtra("pkg", pkg).putExtra("convo", convo)
    }

    private lateinit var ui: Ui
    private lateinit var pkg: String
    private lateinit var convo: String
    private lateinit var list: LinearLayout
    private lateinit var scroll: ScrollView
    private var onlyDeleted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ui = Ui(this)
        pkg = intent.getStringExtra("pkg") ?: run { finish(); return }
        convo = intent.getStringExtra("convo") ?: run { finish(); return }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true; isAppearanceLightNavigationBars = true
        }
        val root = ui.col().apply { setBackgroundColor(G.BG) }

        // Antet
        root.addView(ui.row().apply {
            setPadding(ui.dp(8), ui.dp(10), ui.dp(14), ui.dp(10))
            setBackgroundColor(Color.WHITE)
            addView(ui.text("‹", 30f, 600, G.BLUE).apply {
                setPadding(ui.dp(10), 0, ui.dp(12), ui.dp(4)); setOnClickListener { finish() }
            })
            addView(ImageView(this@ChatActivity).apply {
                Apps.icon(this@ChatActivity, pkg)?.let { setImageDrawable(it) } ?: setImageResource(R.mipmap.ic_launcher)
                layoutParams = LinearLayout.LayoutParams(ui.dp(36), ui.dp(36)).apply { marginEnd = ui.dp(12) }
            })
            addView(ui.col().apply {
                layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
                addView(ui.text(convo, 17f, 800).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
                addView(ui.text(Apps.label(this@ChatActivity, pkg), 12f, 600, G.MUTE))
            })
            addView(ui.pill("Șterse", G.RED, G.RED_SOFT) { onlyDeleted = !onlyDeleted; fill() }.apply {
                layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginEnd = ui.dp(6) }
            })
            addView(ui.pill("⋯", G.INK, G.SOFT) { menu() })
        })
        root.addView(View(this).apply { setBackgroundColor(G.LINE); layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, ui.dp(1)) })

        list = ui.col().apply { setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(24)) }
        scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f); addView(list)
        }
        root.addView(scroll)
        setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(b.left, b.top, b.right, b.bottom); WindowInsetsCompat.CONSUMED
        }
        Lock.require(this, ui) { fill() }
    }

    override fun onPause() {
        super.onPause()
        Player.stop()
        Lock.touch()
    }

    private fun menu() {
        AlertDialog.Builder(this).setTitle(convo)
            .setItems(arrayOf("⤴  Exportă conversația", "🚫  Nu mai salva această conversație", "🗑  Șterge conversația din Gnitia Recover")) { _, w ->
                when (w) {
                    0 -> export()
                    1 -> AlertDialog.Builder(this)
                        .setMessage("Mesajele noi din „$convo” nu vor mai fi salvate. Poți anula oricând din Setări → Conversații excluse.")
                        .setPositiveButton("Exclude și șterge tot") { _, _ ->
                            Prefs(this).let { it.excluded = it.excluded + Prefs.key(pkg, convo) }
                            Db.get(this).deleteConvo(pkg, convo); finish()
                        }
                        .setNeutralButton("Doar exclude") { _, _ ->
                            Prefs(this).let { it.excluded = it.excluded + Prefs.key(pkg, convo) }
                            Toast.makeText(this, "Conversația nu mai e salvată.", Toast.LENGTH_SHORT).show()
                        }
                        .setNegativeButton("Anulează", null).show()
                    2 -> AlertDialog.Builder(this).setMessage("Ștergi conversația „$convo” din Gnitia Recover?")
                        .setPositiveButton("Șterge") { _, _ -> Db.get(this).deleteConvo(pkg, convo); finish() }
                        .setNegativeButton("Anulează", null).show()
                }
            }.show()
    }

    private val voiceRx = Regex("(🎤|voice message|mesaj vocal|message vocal|audio|🎙)", RegexOption.IGNORE_CASE)
    private val playViews = HashMap<String, android.widget.TextView>()

    private val day = SimpleDateFormat("EEEE, d MMMM yyyy", Locale("ro"))

    private fun fill() {
        list.removeAllViews()
        playViews.clear()
        Player.onTick = { path, pos, dur, playing ->
            playViews[path]?.text = (if (playing) "⏸  " else "▶  ") + if (dur > 0) "${Player.fmt(pos)} / ${Player.fmt(dur)}" else "Ascultă"
        }
        val msgs = Db.get(this).messages(pkg, convo).filter { !onlyDeleted || it.deleted }
        if (msgs.isEmpty()) list.addView(ui.text(if (onlyDeleted) "Niciun mesaj șters în această conversație." else "Conversație goală.",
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
    }

    private fun bubble(m: Msg): View {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = if (m.mine) Gravity.END else Gravity.START
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = ui.dp(4) }
        }
        val maxW = (resources.displayMetrics.widthPixels * 0.8).toInt()
        val b = ui.col().apply {
            background = ui.round(when { m.deleted -> G.RED_SOFT; m.mine -> G.BLUE_SOFT; else -> Color.WHITE }, 18,
                if (m.deleted) G.RED else if (!m.mine) G.LINE else null)
            setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(6))
            layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT)
        }
        if (m.group && !m.mine) b.addView(ui.text(m.sender, 12f, 800, G.BLUE))
        if (m.image != null && File(m.image).exists()) b.addView(ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP; adjustViewBounds = true
            layoutParams = LinearLayout.LayoutParams(ui.dp(220), ui.dp(220)).apply { bottomMargin = ui.dp(4) }
            clipToOutline = true; background = ui.round(G.SOFT, 12)
            Thumbs.load(this@ChatActivity, m.image, false, this)
            setOnClickListener { Files.open(this@ChatActivity, m.image, "image") }
        })
        b.addView(ui.text(m.text, 15f, 500, if (m.text == Db.UNKNOWN) G.MUTE else G.INK).apply { maxWidth = maxW })
        // Mesaj vocal: îl legăm de fișierul salvat în același moment.
        if (m.text.length < 40 && voiceRx.containsMatchIn(m.text)) {
            Db.get(this).voiceNear(pkg, m.ts)?.takeIf { File(it.path).exists() }?.let { v ->
                val btn = ui.pill(if (Player.isPlaying(v.path)) "⏸  Ascultă" else "▶  Ascultă") { Player.toggle(this, v.path) }
                    .apply { layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = ui.dp(6) } }
                b.addView(btn)
                playViews[v.path] = btn
            }
        }
        val label = (if (m.deleted) "🗑 ȘTERS · " else "") + (if (m.edited) "✏️ modificat · " else "") + Fmt.hour(m.ts)
        b.addView(ui.text(label, 11f, 700, if (m.deleted) G.RED else if (m.edited) G.BLUE else G.MUTE).apply {
            gravity = Gravity.END; setPadding(0, ui.dp(2), 0, 0)
        })
        if (m.edited) b.setOnClickListener { history(m) }
        b.setOnLongClickListener {
            AlertDialog.Builder(this).setItems(arrayOf("Copiază textul", "Șterge din Gnitia Recover")) { _, w ->
                if (w == 0) {
                    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("mesaj", m.text))
                    Toast.makeText(this, "Copiat", Toast.LENGTH_SHORT).show()
                } else { Db.get(this).deleteMsg(m.id); fill() }
            }.show()
            true
        }
        wrap.addView(b)
        return wrap
    }

    private fun history(m: Msg) {
        val f = SimpleDateFormat("d MMM, HH:mm", Locale("ro"))
        val edits = Db.get(this).edits(m.id)
        val txt = buildString {
            edits.forEachIndexed { i, e -> append("${i + 1}. ${e.text}\n    (înlocuit ${f.format(Date(e.at))})\n\n") }
            append("Acum: ${m.text}")
        }
        AlertDialog.Builder(this).setTitle("✏️ Istoricul mesajului").setMessage(txt)
            .setPositiveButton("OK", null).show()
    }

    private fun export() {
        val f = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("ro"))
        val txt = buildString {
            append("$convo — ${Apps.label(this@ChatActivity, pkg)}\n\n")
            Db.get(this@ChatActivity).messages(pkg, convo, 100_000).forEach {
                append("[${f.format(Date(it.ts))}] ${it.sender}: ${it.text}")
                if (it.deleted) append("  (ȘTERS)")
                if (it.edited) append("  (MODIFICAT)")
                append('\n')
            }
        }
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, convo).putExtra(Intent.EXTRA_TEXT, txt), "Exportă conversația"))
    }
}
