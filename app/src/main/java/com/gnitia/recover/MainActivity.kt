package com.gnitia.recover

import android.Manifest
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Outline
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.ViewOutlineProvider
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import java.io.File
import kotlin.concurrent.thread

class MainActivity : ComponentActivity() {

    private lateinit var prefs: Prefs
    private lateinit var ui: Ui
    private lateinit var heroBox: LinearLayout
    private lateinit var tabsBox: LinearLayout
    private lateinit var body: LinearLayout
    private var tab = 0
    private var mediaKind: String? = null
    private var query = ""
    private var ready = false
    private var showEdited = false
    /** Butoanele ▶ și timpul fiecărui fișier audio vizibil. */
    private val playViews = HashMap<String, Pair<android.widget.TextView, android.widget.TextView>>()

    private val saveZip = registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) longTask("Se salvează copia…", { "Copie salvată (${Backup.export(this, uri)} fișiere)." })
    }
    private val openZip = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) longTask("Se restaurează…", { "Restaurat: ${Backup.restore(this, uri)} fișiere." })
    }

    /** Lucru lung în fundal, cu o fereastră „Așteaptă…”. */
    private fun longTask(label: String, work: () -> String) {
        val d = AlertDialog.Builder(this).setMessage(label).setCancelable(false).show()
        thread {
            val msg = try { work() } catch (e: Throwable) { "Eroare: ${e.message}" }
            runOnUiThread { d.dismiss(); toast(msg); refresh() }
        }
    }

    private val askNotif = registerForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }
    private val askStorage = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        MediaWatch.startAsync(this); refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        ui = Ui(this)
        tab = intent.getIntExtra("tab", 0)
        Notifier.channels(this)
        Apps.autoSelect(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        val content = if (Legal.accepted(this)) buildUi() else Legal.consentView(this) { recreate() }
        setContentView(content)
        ViewCompat.setOnApplyWindowInsetsListener(content) { v, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            WindowInsetsCompat.CONSUMED
        }
        if (!Legal.accepted(this)) return
        Lock.require(this, ui) { ready = true; refresh() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasExtra("tab")) { tab = intent.getIntExtra("tab", 0); refresh() }
    }

    override fun onPause() {
        super.onPause()
        Player.stop()
        Lock.touch()
    }

    override fun onResume() {
        super.onResume()
        Apps.autoSelect(this)
        if (Listener.hasAccess(this)) {
            Listener.rebind(this)
            Work.schedule(this)
            thread { MediaWatch.scan(this); runOnUiThread { if (ready && !isFinishing) refresh() } }
        }
        if (ready) refresh()
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    private fun toggleRow(label: String, sub: String?, value: Boolean, onChange: (Boolean) -> Unit) = ui.row().apply {
        setPadding(0, ui.dp(12), 0, ui.dp(2))
        addView(ui.col().apply {
            layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = ui.dp(10) }
            addView(ui.text(label, 14f, 700))
            if (sub != null) addView(ui.text(sub, 12f, 500, G.MUTE))
        })
        addView(ui.pill(if (value) "DA" else "NU", if (value) Color.WHITE else G.INK, if (value) G.BLUE else G.SOFT) {
            onChange(!value); refresh()
        })
    }

    private fun appIcon(pkg: String, sizeDp: Int = 42) = ImageView(this).apply {
        val d = Apps.icon(this@MainActivity, pkg)
        if (d != null) setImageDrawable(d) else setImageResource(R.mipmap.ic_launcher)
        layoutParams = LinearLayout.LayoutParams(ui.dp(sizeDp), ui.dp(sizeDp)).apply { marginEnd = ui.dp(14) }
    }

    // ---------------- Ecranul ----------------

    private fun buildUi(): View {
        val root = ui.col().apply {
            setPadding(ui.dp(16), ui.dp(18), ui.dp(16), ui.dp(28))
            setBackgroundColor(G.BG)
        }
        root.addView(ui.row().apply {
            addView(ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.gnitia_logo)
                layoutParams = LinearLayout.LayoutParams(ui.dp(46), ui.dp(46)).apply { marginEnd = ui.dp(12) }
                clipToOutline = true
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(v: View, o: Outline) = o.setRoundRect(0, 0, v.width, v.height, ui.dp(13).toFloat())
                }
            })
            addView(ui.col().apply {
                addView(ui.title("Gnitia Recover"))
                addView(ui.text("Mesajele șterse, recuperate", 13f, 600, G.MUTE))
            })
            setPadding(ui.dp(4), 0, 0, ui.dp(16))
        })
        heroBox = ui.col(); root.addView(heroBox)
        tabsBox = ui.row().apply { setPadding(0, ui.dp(16), 0, ui.dp(4)) }
        root.addView(tabsBox)
        body = ui.col(); root.addView(body)
        root.addView(ui.text("GNITIA · www.gnitia.com", 12f, 700, G.MUTE).apply {
            gravity = Gravity.CENTER; setPadding(0, ui.dp(24), 0, 0)
        })
        return ScrollView(this).apply { setBackgroundColor(G.BG); isFillViewport = true; addView(root) }
    }

    private fun refresh() {
        if (!ready) return
        playViews.clear()
        Player.onTick = { path, pos, dur, playing ->
            playViews[path]?.let { (btn, time) ->
                btn.text = if (playing) "⏸" else "▶"
                time.text = if (dur > 0) "${Player.fmt(pos)} / ${Player.fmt(dur)}" else time.tag as? String ?: ""
            }
        }
        refreshHero()
        refreshTabs()
        body.removeAllViews()
        when (tab) {
            0 -> deletedTab()
            1 -> convosTab()
            2 -> mediaTab()
            3 -> appsTab()
            else -> settingsTab()
        }
    }

    // ---------------- Starea ----------------

    private fun refreshHero() {
        heroBox.removeAllViews()
        val access = Listener.hasAccess(this)
        val card: LinearLayout
        if (!access) {
            card = ui.card(G.RED_SOFT).apply { setPadding(ui.dp(20), ui.dp(20), ui.dp(20), ui.dp(18)) }
            card.addView(ui.row().apply {
                addView(ui.badge("⚠", Color.WHITE, 52))
                addView(ui.col().apply {
                    layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
                    addView(ui.text("Un singur pas", 19f, 800, G.RED))
                    addView(ui.text("Permite accesul la notificări, ca aplicația să poată salva mesajele.", 14f, 500))
                })
            })
            card.addView(ui.button("Permite accesul la notificări") { openListenerSettings() })
            if (Build.VERSION.SDK_INT >= 33) {
                card.addView(ui.text("Dacă butonul din Setări e gri („setare restricționată”): " +
                    "deschide Info aplicație → ⋮ (sus, dreapta) → Permite setările restricționate, apoi încearcă din nou.",
                    13f, 500, G.MUTE).apply { setPadding(0, ui.dp(12), 0, 0) })
                card.addView(ui.button("Deschide Info aplicație", primary = false) {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                })
            }
        } else {
            val on = prefs.enabled
            card = ui.card(if (on) G.GREEN_SOFT else G.SOFT).apply { setPadding(ui.dp(20), ui.dp(18), ui.dp(20), ui.dp(16)) }
            card.addView(ui.row().apply {
                addView(ui.badge(if (on) "🛡" else "⏸", Color.WHITE, 52))
                addView(ui.col().apply {
                    layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
                    addView(ui.text(if (on) "Recuperare activă" else "Recuperare oprită", 19f, 800, if (on) G.GREEN else G.MUTE))
                    addView(ui.text(if (on) "${prefs.apps.size} aplicații urmărite" else "Nu se mai salvează nimic.", 14f, 500))
                })
            })
            card.addView(ui.row().apply {
                setPadding(0, ui.dp(14), 0, 0)
                fun stat(n: Int, label: String, first: Boolean) = ui.col().apply {
                    gravity = Gravity.CENTER
                    background = ui.round(Color.WHITE, 18)
                    setPadding(ui.dp(6), ui.dp(10), ui.dp(6), ui.dp(10))
                    layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { if (!first) marginStart = ui.dp(8) }
                    addView(ui.text(n.toString(), 20f, 800, G.INK).apply { gravity = Gravity.CENTER })
                    addView(ui.text(label, 12f, 600, G.MUTE).apply { gravity = Gravity.CENTER })
                }
                val db = Db.get(this@MainActivity)
                addView(stat(db.count(), "mesaje", true))
                addView(stat(db.count("deleted=1"), "șterse", false))
                addView(stat(db.mediaCount(), "fișiere", false))
            })
            val missingNotif = Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            if (missingNotif && prefs.notifyDeleted) card.addView(ui.button("🔔  Permite alertele de mesaj șters") {
                askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
            })
            if (prefs.saveMedia && !MediaWatch.hasAccess(this)) card.addView(ui.button("📁  Permite salvarea pozelor și vocalelor") {
                askFiles()
            })
        }
        heroBox.addView(card)
    }

    private fun openListenerSettings() {
        val i = if (Build.VERSION.SDK_INT >= 30)
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                    android.content.ComponentName(this, Listener::class.java).flattenToString())
        else Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        try { startActivity(i) } catch (_: Exception) { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
    }

    private fun askFiles() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
            } catch (_: Exception) { startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
        } else askStorage.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    private fun refreshTabs() {
        tabsBox.removeAllViews()
        val names = listOf("Șterse", "Chaturi", "Media", "Apps", "Setări")
        names.forEachIndexed { i, n ->
            val sel = i == tab
            tabsBox.addView(ui.text(n, 13f, 800, if (sel) Color.WHITE else G.INK).apply {
                gravity = Gravity.CENTER
                maxLines = 1
                background = ui.round(if (sel) G.BLUE else Color.WHITE, 22, if (sel) null else G.LINE)
                layoutParams = LinearLayout.LayoutParams(0, ui.dp(44), 1f).apply { if (i > 0) marginStart = ui.dp(4) }
                setOnClickListener { tab = i; refresh() }
            })
        }
    }

    private fun empty(icon: String, title: String, sub: String) {
        body.addView(ui.space(12))
        body.addView(ui.card().apply {
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(ui.dp(20), ui.dp(26), ui.dp(20), ui.dp(26))
            addView(ui.text(icon, 34f).apply { gravity = Gravity.CENTER })
            addView(ui.text(title, 16f, 800).apply { gravity = Gravity.CENTER; setPadding(0, ui.dp(8), 0, ui.dp(4)) })
            addView(ui.text(sub, 13f, 500, G.MUTE).apply { gravity = Gravity.CENTER })
        })
    }

    // ---------------- Șterse ----------------

    private fun deletedTab() {
        body.addView(ui.row().apply {
            setPadding(0, ui.dp(12), 0, 0)
            listOf(false to "🗑  Șterse", true to "✏️  Modificate").forEachIndexed { i, (e, n) ->
                val sel = e == showEdited
                addView(ui.pill(n, if (sel) Color.WHITE else G.INK, if (sel) G.BLUE else Color.WHITE) { showEdited = e; refresh() }.apply {
                    layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { if (i > 0) marginStart = ui.dp(6) }
                })
            }
        })
        if (showEdited) { editedTab(); return }
        val list = Db.get(this).deleted()
        if (list.isEmpty()) {
            empty("🗑", "Niciun mesaj șters încă",
                "Când cineva șterge un mesaj trimis ție, îl vei vedea aici, cu textul original.")
            return
        }
        body.addView(ui.section("Mesaje șterse recuperate"))
        list.forEach { m -> body.addView(deletedCard(m)) }
    }

    private fun editedTab() {
        val db = Db.get(this)
        val list = db.edited()
        if (list.isEmpty()) {
            empty("✏️", "Niciun mesaj modificat încă",
                "Când cineva modifică un mesaj pe WhatsApp, vei vedea aici textul de dinainte.")
            return
        }
        body.addView(ui.section("Mesaje modificate"))
        list.forEach { m ->
            val edits = db.edits(m.id)
            body.addView(ui.card().apply {
                (layoutParams as LinearLayout.LayoutParams).bottomMargin = ui.dp(10)
                addView(ui.row().apply {
                    addView(appIcon(m.pkg, 36))
                    addView(ui.col().apply {
                        layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
                        addView(ui.text(if (m.group && m.sender != m.convo) "${m.sender} · ${m.convo}" else m.sender, 15f, 800))
                        addView(ui.text("${Apps.label(this@MainActivity, m.pkg)} · trimis ${Fmt.time(m.ts)}", 12f, 600, G.MUTE))
                    })
                })
                edits.forEach { e ->
                    addView(ui.text(e.text, 14f, 500, G.MUTE).apply {
                        paintFlags = paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
                        background = ui.round(G.SOFT, 14)
                        setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8))
                        setTextIsSelectable(true)
                        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = ui.dp(8) }
                    })
                }
                addView(ui.text(m.text, 15f, 600).apply {
                    background = ui.round(G.BLUE_SOFT, 14)
                    setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8))
                    setTextIsSelectable(true)
                    layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = ui.dp(6) }
                })
                addView(ui.text("✏️ modificat ${Fmt.time(edits.lastOrNull()?.at ?: m.ts)}", 12f, 700, G.BLUE)
                    .apply { setPadding(0, ui.dp(8), 0, 0) })
                isClickable = true
                setOnClickListener { startActivity(ChatActivity.intent(this@MainActivity, m.pkg, m.convo)) }
            })
        }
    }

    private fun deletedCard(m: Msg) = ui.card().apply {
        (layoutParams as LinearLayout.LayoutParams).bottomMargin = ui.dp(10)
        addView(ui.row().apply {
            addView(appIcon(m.pkg, 36))
            addView(ui.col().apply {
                layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
                addView(ui.text(if (m.group && m.sender != m.convo) "${m.sender} · ${m.convo}" else m.sender, 15f, 800))
                addView(ui.text("${Apps.label(this@MainActivity, m.pkg)} · trimis ${Fmt.time(m.ts)}", 12f, 600, G.MUTE))
            })
        })
        addView(ui.text(m.text, 15f, 600, if (m.text == Db.UNKNOWN) G.MUTE else G.INK).apply {
            background = ui.round(G.RED_SOFT, 16)
            setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(10))
            setTextIsSelectable(true)
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = ui.dp(10) }
        })
        if (m.image != null && File(m.image).exists()) addView(ImageView(this@MainActivity).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, ui.dp(180)).apply { topMargin = ui.dp(8) }
            clipToOutline = true; background = ui.round(G.SOFT, 16)
            Thumbs.load(this@MainActivity, m.image, false, this)
            setOnClickListener { Files.open(this@MainActivity, m.image, "image") }
        })
        addView(ui.text("🗑 șters ${Fmt.time(m.deletedAt)}", 12f, 700, G.RED).apply { setPadding(0, ui.dp(8), 0, 0) })
        isClickable = true
        setOnClickListener { startActivity(ChatActivity.intent(this@MainActivity, m.pkg, m.convo)) }
    }

    // ---------------- Conversații ----------------

    private var searchField: EditText? = null

    private fun convosTab() {
        val f = searchField ?: ui.field("🔍  Caută un nume sau un cuvânt", query).also { ed ->
            ed.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    query = s?.toString().orEmpty(); fillConvos()
                }
            })
            searchField = ed
        }
        (f.parent as? LinearLayout)?.removeView(f)
        body.addView(f)
        convoList = ui.col(); body.addView(convoList)
        fillConvos()
    }

    private var convoList: LinearLayout? = null

    private fun fillConvos() {
        val box = convoList ?: return
        box.removeAllViews()
        val list = Db.get(this).conversations(query)
        if (list.isEmpty()) {
            box.addView(ui.text(if (query.isBlank()) "Încă nicio conversație salvată. Mesajele noi apar aici imediat ce sosesc."
                else "Nimic găsit.", 14f, 500, G.MUTE).apply { setPadding(ui.dp(6), ui.dp(18), ui.dp(6), 0) })
            return
        }
        box.addView(ui.space(10))
        val card = ui.card().apply { setPadding(ui.dp(14), ui.dp(4), ui.dp(14), ui.dp(4)) }
        list.forEachIndexed { i, c ->
            if (i > 0) card.addView(ui.divider().apply { (layoutParams as LinearLayout.LayoutParams).apply { topMargin = 0; bottomMargin = 0 } })
            card.addView(ui.row().apply {
                setPadding(0, ui.dp(12), 0, ui.dp(12))
                addView(appIcon(c.pkg, 40))
                addView(ui.col().apply {
                    layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = ui.dp(8) }
                    addView(ui.text((if (c.group) "👥 " else "") + c.convo, 15f, 800).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
                    addView(ui.text(c.lastText, 13f, 500, G.MUTE).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
                })
                addView(ui.col().apply {
                    gravity = Gravity.END
                    addView(ui.text(Fmt.time(c.lastTs).removePrefix("azi, "), 11f, 600, G.MUTE))
                    if (c.deletedCount > 0) addView(ui.text("🗑 ${c.deletedCount}", 12f, 800, G.RED).apply {
                        background = ui.round(G.RED_SOFT, 12); setPadding(ui.dp(8), ui.dp(2), ui.dp(8), ui.dp(2))
                        layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = ui.dp(4) }
                    })
                })
                isClickable = true
                setOnClickListener { startActivity(ChatActivity.intent(this@MainActivity, c.pkg, c.convo)) }
                setOnLongClickListener {
                    AlertDialog.Builder(this@MainActivity).setMessage("Ștergi conversația „${c.convo}” din Gnitia Recover?")
                        .setPositiveButton("Șterge") { _, _ -> Db.get(this@MainActivity).deleteConvo(c.pkg, c.convo); refresh() }
                        .setNegativeButton("Anulează", null).show()
                    true
                }
            })
        }
        box.addView(card)
    }

    // ---------------- Media ----------------

    private fun mediaTab() {
        val kinds = listOf(null to "Toate", "deleted" to "🗑 Șterse", "image" to "Poze", "video" to "Video",
            "voice" to "Vocale", "audio" to "Audio", "doc" to "Documente", "status" to "Statusuri")
        val chips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, ui.dp(12), 0, ui.dp(4)) }
        kinds.forEach { (k, n) ->
            val sel = k == mediaKind
            chips.addView(ui.pill(n, if (sel) Color.WHITE else G.INK, if (sel) G.BLUE else Color.WHITE) { mediaKind = k; refresh() }.apply {
                layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginEnd = ui.dp(6) }
            })
        }
        body.addView(android.widget.HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(chips) })

        if (!MediaWatch.hasAccess(this) || !prefs.saveMedia) {
            empty("📁", "Salvarea fișierelor e oprită",
                "Permite „Acces la toate fișierele” ca să păstrezi pozele, video-urile și mesajele vocale primite pe WhatsApp și Telegram.")
            if (prefs.saveMedia) body.addView(ui.button("Permite accesul") { askFiles() })
            return
        }
        val list = Db.get(this).media(mediaKind).filter { File(it.path).exists() }
        if (list.isEmpty()) {
            empty("🖼", "Niciun fișier încă", "Fișierele primite de acum înainte vor fi copiate aici automat.")
            return
        }
        val visual = list.filter { it.kind == "image" || it.kind == "video" || it.kind == "status" }
        val other = list - visual.toSet()
        if (visual.isNotEmpty()) {
            body.addView(ui.space(8))
            visual.chunked(3).forEach { rowItems ->
                body.addView(ui.row().apply {
                    setPadding(0, 0, 0, ui.dp(6))
                    rowItems.forEachIndexed { i, m -> addView(tile(m, i)) }
                    repeat(3 - rowItems.size) { addView(View(this@MainActivity).apply {
                        layoutParams = LinearLayout.LayoutParams(0, 1, 1f).apply { marginStart = ui.dp(6) } }) }
                })
            }
        }
        if (other.isNotEmpty()) {
            body.addView(ui.section("Vocale, audio și documente"))
            val card = ui.card().apply { setPadding(ui.dp(14), ui.dp(4), ui.dp(14), ui.dp(4)) }
            other.forEachIndexed { i, m ->
                if (i > 0) card.addView(ui.divider().apply { (layoutParams as LinearLayout.LayoutParams).apply { topMargin = 0; bottomMargin = 0 } })
                card.addView(ui.row().apply {
                    setPadding(0, ui.dp(10), 0, ui.dp(10))
                    addView(ui.badge(when (m.kind) { "voice" -> "🎤"; "audio" -> "🎵"; else -> "📄" },
                        if (m.deleted) G.RED_SOFT else G.BLUE_SOFT, 38))
                    val audio = m.kind == "voice" || m.kind == "audio"
                    val info = "${Apps.label(this@MainActivity, m.pkg)} · ${Fmt.time(m.ts)} · ${Fmt.size(m.size)}" +
                        if (m.deleted) " · ȘTERS" else ""
                    val sub = ui.text(info, 12f, 600, if (m.deleted) G.RED else G.MUTE).apply { tag = info }
                    addView(ui.col().apply {
                        layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
                        addView(ui.text(m.name, 14f, 700).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.MIDDLE })
                        addView(sub)
                    })
                    if (audio) {
                        val btn = ui.pill(if (Player.isPlaying(m.path)) "⏸" else "▶") { Player.toggle(this@MainActivity, m.path) }
                        addView(btn)
                        playViews[m.path] = btn to sub
                    }
                    isClickable = true
                    setOnClickListener {
                        if (audio) Player.toggle(this@MainActivity, m.path) else Files.open(this@MainActivity, m.path, m.kind)
                    }
                    setOnLongClickListener { mediaMenu(m); true }
                })
            }
            body.addView(card)
        }
    }

    private fun tile(m: Media, i: Int) = FrameLayout(this).apply {
        val size = (resources.displayMetrics.widthPixels - ui.dp(32) - ui.dp(12)) / 3
        layoutParams = LinearLayout.LayoutParams(0, size, 1f).apply { if (i > 0) marginStart = ui.dp(6) }
        background = ui.round(G.SOFT, 14)
        clipToOutline = true
        addView(ImageView(this@MainActivity).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)
            Thumbs.load(this@MainActivity, m.path, m.path.endsWith(".mp4", true) || m.kind == "video", this, 240)
        })
        val tag = when {
            m.deleted -> "ȘTERS"
            m.kind == "video" || (m.kind == "status" && m.path.endsWith(".mp4", true)) -> "▶"
            m.kind == "status" -> "STATUS"
            else -> null
        }
        if (tag != null) addView(ui.text(tag, 10f, 800, Color.WHITE).apply {
            background = ui.round(if (m.deleted) G.RED else Color.parseColor("#99000000"), 10)
            setPadding(ui.dp(7), ui.dp(2), ui.dp(7), ui.dp(2))
            layoutParams = FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.TOP or Gravity.START).apply {
                setMargins(ui.dp(6), ui.dp(6), 0, 0)
            }
        })
        isClickable = true
        setOnClickListener { Files.open(this@MainActivity, m.path, m.kind) }
        setOnLongClickListener { mediaMenu(m); true }
    }

    private fun mediaMenu(m: Media) {
        AlertDialog.Builder(this).setTitle(m.name)
            .setItems(arrayOf("Deschide", "Trimite / salvează", "Șterge copia")) { _, w ->
                when (w) {
                    0 -> Files.open(this, m.path, m.kind)
                    1 -> Files.share(this, m.path)
                    2 -> { File(m.path).delete(); Db.get(this).removeMedia(m.id); refresh() }
                }
            }.show()
    }

    // ---------------- Setări ----------------

    private var appsCount: android.widget.TextView? = null

    /** Meniul „Apps”: aplicațiile urmărite, de bifat. */
    private fun appsTab() {
        body.addView(ui.space(12))
        body.addView(ui.card(G.BLUE_SOFT).apply {
            addView(ui.row().apply {
                addView(ui.badge("📱", Color.WHITE, 46))
                addView(ui.col().apply {
                    layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
                    appsCount = ui.text("${prefs.apps.size} aplicații urmărite", 17f, 800, G.NAVY)
                    addView(appsCount)
                    addView(ui.text("Bifează aplicațiile ale căror mesaje vrei să le păstrezi.", 13f, 500))
                })
            })
        })
        body.addView(ui.section(if (prefs.showAllApps) "Toate aplicațiile" else "Mesagerii găsite pe telefon"))
        val appsCard = ui.card().apply { setPadding(ui.dp(14), ui.dp(6), ui.dp(14), ui.dp(10)) }
        appsCard.addView(ui.text("Se încarcă aplicațiile…", 13f, 600, G.MUTE).apply { setPadding(0, ui.dp(12), 0, ui.dp(12)) })
        body.addView(appsCard)
        // Lista (nume + pictograme) se pregătește în fundal; ecranul rămâne fluid.
        val showAll = prefs.showAllApps
        thread {
            val known = Apps.knownInstalled(this)
            val all = if (showAll) Apps.launchable(this) else known.map { Apps.App(it, Apps.label(this, it)) }
            val sel = prefs.apps
            val sorted = all.sortedWith(compareBy({ it.pkg !in sel }, { it.pkg !in known }, { it.label.lowercase() }))
            sorted.forEach { Apps.icon(this, it.pkg) }
            runOnUiThread { if (!isFinishing && tab == 3 && appsCard.isAttachedToWindow) fillApps(appsCard, sorted) }
        }
    }

    private fun settingsTab() {
        settingsOptions()
    }

    private fun fillApps(appsCard: LinearLayout, sorted: List<Apps.App>) {
        appsCard.removeAllViews()
        if (sorted.isEmpty()) appsCard.addView(ui.text("Nicio aplicație de mesagerie găsită. Apasă „Arată toate aplicațiile”.", 13f, 500, G.MUTE)
            .apply { setPadding(0, ui.dp(10), 0, 0) })
        sorted.forEach { a ->
            val check = ui.text("", 16f, 800, Color.WHITE).apply {
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(ui.dp(26), ui.dp(26))
            }
            fun paint() {
                val on = a.pkg in prefs.apps
                check.text = if (on) "✓" else ""
                check.background = ui.round(if (on) G.BLUE else Color.WHITE, 8, if (on) null else G.MUTE)
            }
            paint()
            appsCard.addView(ui.row().apply {
                setPadding(0, ui.dp(8), 0, ui.dp(8))
                addView(appIcon(a.pkg, 36))
                addView(ui.text(a.label, 15f, 700).apply { layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f) })
                addView(check)
                isClickable = true
                // Doar căsuța și antetul se schimbă, nu tot ecranul.
                setOnClickListener {
                    prefs.setApp(a.pkg, a.pkg !in prefs.apps); paint(); refreshHero()
                    appsCount?.text = "${prefs.apps.size} aplicații urmărite"
                    MediaWatch.startAsync(this@MainActivity)
                }
            })
        }
        appsCard.addView(ui.link(if (prefs.showAllApps) "Arată doar mesageriile" else "Arată toate aplicațiile") {
            prefs.showAllApps = !prefs.showAllApps; refresh()
        })
    }

    private fun settingsOptions() {
        body.addView(ui.section("Opțiuni"))
        val opt = ui.card().apply { setPadding(ui.dp(18), ui.dp(4), ui.dp(18), ui.dp(16)) }
        opt.addView(toggleRow("Recuperare pornită", null, prefs.enabled) { prefs.enabled = it })
        opt.addView(toggleRow("Anunță-mă când cineva șterge un mesaj", "Notificare cu textul original", prefs.notifyDeleted) {
            prefs.notifyDeleted = it
            if (it && Build.VERSION.SDK_INT >= 33) askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
        })
        opt.addView(toggleRow("Anunță-mă când cineva modifică un mesaj", "Vezi textul de dinainte", prefs.notifyEdited) {
            prefs.notifyEdited = it
        })
        opt.addView(toggleRow("Ignoră grupurile", "Nu salva mesajele din conversațiile de grup", prefs.ignoreGroups) {
            prefs.ignoreGroups = it
        })
        opt.addView(toggleRow("Salvează poze, video și vocale", "WhatsApp, WhatsApp Business, Telegram, Viber", prefs.saveMedia) {
            prefs.saveMedia = it
            if (it && !MediaWatch.hasAccess(this)) askFiles()
            MediaWatch.startAsync(this)
        })
        opt.addView(toggleRow("Salvează statusurile WhatsApp", "Statusurile pe care le vezi rămân și după 24 h", prefs.saveStatuses) {
            prefs.saveStatuses = it
        })
        opt.addView(ui.text("Mărime maximă pe fișier", 14f, 700).apply { setPadding(0, ui.dp(16), 0, ui.dp(8)) })
        opt.addView(choice(listOf(10 to "10 MB", 50 to "50 MB", 200 to "200 MB"), prefs.maxMediaMb) { prefs.maxMediaMb = it })
        opt.addView(ui.text("Păstrează istoricul", 14f, 700).apply { setPadding(0, ui.dp(16), 0, ui.dp(8)) })
        opt.addView(choice(listOf(0 to "Mereu", 30 to "30 zile", 90 to "90 zile", 365 to "1 an"), prefs.keepDays) {
            prefs.keepDays = it; thread { Work.cleanup(this) }
        })
        body.addView(opt)

        if (prefs.excluded.isNotEmpty()) {
            body.addView(ui.section("Conversații excluse"))
            val ex = ui.card().apply { setPadding(ui.dp(14), ui.dp(4), ui.dp(14), ui.dp(4)) }
            prefs.excluded.sorted().forEachIndexed { i, k ->
                val (pkg, convo) = Prefs.split(k)
                if (i > 0) ex.addView(ui.divider().apply { (layoutParams as LinearLayout.LayoutParams).apply { topMargin = 0; bottomMargin = 0 } })
                ex.addView(ui.row().apply {
                    setPadding(0, ui.dp(10), 0, ui.dp(10))
                    addView(appIcon(pkg, 32))
                    addView(ui.text(convo, 14f, 700).apply { layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f) })
                    addView(ui.pill("Scoate", G.INK, G.SOFT) { prefs.excluded = prefs.excluded - k; refresh() })
                })
            }
            body.addView(ex)
        }

        body.addView(ui.section("Copie de siguranță"))
        val bk = ui.card()
        bk.addView(ui.text("Salvează toate mesajele și fișierele într-un .zip (de exemplu în Google Drive), ca să le poți pune pe un telefon nou.",
            13f, 500, G.MUTE))
        bk.addView(ui.button("💾  Salvează o copie") {
            val d = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
            saveZip.launch("GnitiaRecover-$d.zip")
        })
        bk.addView(ui.button("📂  Restaurează o copie", primary = false) {
            AlertDialog.Builder(this).setMessage("Restaurarea înlocuiește tot ce e salvat acum cu conținutul copiei. Continui?")
                .setPositiveButton("Alege fișierul") { _, _ -> openZip.launch(arrayOf("application/zip", "application/octet-stream")) }
                .setNegativeButton("Anulează", null).show()
        })
        body.addView(bk)

        body.addView(ui.section("Siguranță"))
        val sec = ui.card()
        if (Lock.bioAvailable(this)) {
            sec.addView(toggleRow("Deblocare cu amprenta / fața", null, prefs.bio) {
                if (it && Build.VERSION.SDK_INT < 30 && prefs.pin.isEmpty()) {
                    toast("Pune mai întâi un cod PIN (folosit dacă amprenta nu merge).")
                } else { prefs.bio = it; Lock.unlocked = true }
            })
            sec.addView(ui.space(8))
        }
        sec.addView(ui.text(if (prefs.pin.isEmpty()) "Oricine îți ia telefonul poate deschide aplicația." else "🔒 Aplicația cere codul PIN la deschidere.",
            14f, 600, G.MUTE))
        sec.addView(ui.button(if (prefs.pin.isEmpty()) "Pune un cod PIN" else "Scoate codul PIN", primary = prefs.pin.isEmpty()) {
            if (prefs.pin.isNotEmpty()) { prefs.pin = ""; refresh(); return@button }
            val f = ui.field("4–8 cifre", type = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD)
            AlertDialog.Builder(this).setTitle("Cod PIN nou")
                .setView(LinearLayout(this).apply { setPadding(ui.dp(22), 0, ui.dp(22), 0); addView(f) })
                .setPositiveButton("Salvează") { _, _ ->
                    val p = f.text.toString().filter { it.isDigit() }
                    if (p.length in 4..8) { prefs.pin = p; Lock.unlocked = true; refresh() } else toast("Codul trebuie să aibă 4–8 cifre.")
                }.setNegativeButton("Anulează", null).show()
        })
        val pm = getSystemService(PowerManager::class.java)
        if (!pm.isIgnoringBatteryOptimizations(packageName)) {
            sec.addView(ui.text("Unele telefoane (Xiaomi, Huawei, Samsung) opresc aplicațiile în fundal. Scoate Gnitia Recover din economisirea bateriei:",
                13f, 500, G.MUTE).apply { setPadding(0, ui.dp(14), 0, 0) })
            sec.addView(ui.button("🔋  Fără restricții de baterie", primary = false) {
                try {
                    startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
                } catch (_: Exception) { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
            })
        }
        sec.addView(ui.button("Acces la notificări", primary = false) { openListenerSettings() })
        sec.addView(ui.button("Șterge tot istoricul", primary = false) {
            AlertDialog.Builder(this).setMessage("Ștergi toate mesajele și fișierele salvate?")
                .setPositiveButton("Șterge") { _, _ ->
                    Db.get(this).clearAll(); File(filesDir, "media").deleteRecursively(); refresh()
                }.setNegativeButton("Anulează", null).show()
        }.apply { setTextColor(G.RED) })
        body.addView(sec)

        body.addView(ui.text("Cum funcționează: aplicația citește notificările aplicațiilor bifate și păstrează o copie a fiecărui mesaj. " +
            "Dacă expeditorul îl șterge, copia rămâne aici. Nu poate recupera mesaje șterse înainte de instalare și nici " +
            "mesaje dintr-un chat deschis pe ecran (atunci nu apare nicio notificare). Totul rămâne doar pe telefonul tău.",
            12f, 500, G.MUTE).apply { setPadding(ui.dp(6), ui.dp(14), ui.dp(6), 0) })

        body.addView(ui.section("Despre"))
        val about = ui.card()
        val ver = try { packageManager.getPackageInfo(packageName, 0).versionName } catch (_: Exception) { "" }
        about.addView(ui.text("Gnitia Recover $ver", 16f, 800))
        about.addView(ui.text("Aplicație gratuită și open source (licența MIT). Funcționează fără Internet: nicio dată nu părăsește telefonul.",
            13f, 500, G.MUTE).apply { setPadding(0, ui.dp(4), 0, ui.dp(4)) })
        about.addView(ui.link("📄  Termeni și condiții") { Legal.terms(this) })
        about.addView(ui.link("🔒  Politica de confidențialitate") { Legal.privacy(this) })
        about.addView(ui.link("⚖️  Licențe") { Legal.licenses(this) })
        about.addView(ui.link("💻  Cod sursă și descărcări oficiale (GitHub)") { Legal.openSource(this) })
        about.addView(ui.text(Legal.TRADEMARKS, 11f, 500, G.MUTE).apply { setPadding(0, ui.dp(12), 0, 0) })
        body.addView(about)
    }

    private fun choice(opts: List<Pair<Int, String>>, cur: Int, set: (Int) -> Unit) = ui.row().apply {
        opts.forEachIndexed { i, (v, n) ->
            val sel = v == cur
            addView(ui.text(n, 14f, 800, if (sel) Color.WHITE else G.INK).apply {
                gravity = Gravity.CENTER
                background = ui.round(if (sel) G.BLUE else G.SOFT, 22)
                layoutParams = LinearLayout.LayoutParams(0, ui.dp(42), 1f).apply { if (i > 0) marginStart = ui.dp(6) }
                setOnClickListener { set(v); refresh() }
            })
        }
    }
}
