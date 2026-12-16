package com.gnitia.recover

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import java.io.File
import kotlin.concurrent.thread

class MainActivity : Base() {

    companion object {
        const val T_DELETED = 0; const val T_CHATS = 1; const val T_MEDIA = 2; const val T_APPS = 3
        const val T_SETTINGS = 4; const val T_NOTIFS = 5; const val T_SMS = 6; const val T_CALLS = 7

        /** Alegerea limbii (din Setări, din ghid și din ecranul de bun venit). */
        fun pickLanguage(act: Activity) {
            val codes = Lang.codes
            val cur = Lang.current(act)
            G.dialog(act).setTitle("🌐  " + act.getString(R.string.language))
                .setSingleChoiceItems(codes.map { Lang.name(act, it) }.toTypedArray(), codes.indexOf(cur).coerceAtLeast(0)) { d, w ->
                    d.dismiss()
                    if (codes[w] != cur) Lang.set(act, codes[w])
                }.show()
        }
    }

    private lateinit var prefs: Prefs
    private lateinit var heroBox: LinearLayout
    private lateinit var tabsBox: LinearLayout
    private lateinit var body: LinearLayout
    private var tab = 0
    private var mediaKind: String? = null
    private var query = ""
    private var ready = false
    /** 0 = șterse, 1 = modificate, 2 = statistici. */
    private var deletedView = 0
    // Filtrele căutării
    private var fApp: String? = null
    private var fDays = 0
    private var fDeleted = false
    private var notifQuery = ""
    /** Butoanele ▶ și timpul fiecărui fișier audio vizibil. */
    private val playViews = HashMap<String, Pair<TextView, TextView>>()

    private val saveZip = registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) longTask(t(R.string.saving_backup)) { t(R.string.backup_saved, Backup.export(this, uri)) }
    }
    private val openZip = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) restoreFrom(uri)
    }
    private val pickBackupDir = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                prefs.backupTree = uri.toString()
                if (prefs.backupEvery == 0) prefs.backupEvery = 7
            } catch (_: Exception) { toast(t(R.string.err_folder)) }
            refresh()
        }
    }
    private val pickFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val path = uri?.let { MediaWatch.treeToPath(it) }
        if (path != null) {
            prefs.folders = prefs.folders + path
            MediaWatch.startAsync(this); refresh()
        } else if (uri != null) toast(t(R.string.err_folder))
    }

    /** Lucru lung în fundal, cu o fereastră „Așteaptă…”. */
    private fun longTask(label: String, work: () -> String) {
        val d = dlg().setMessage(label).setCancelable(false).show()
        thread {
            val msg = try { work() } catch (e: Throwable) { t(R.string.error_x, e.message ?: e.javaClass.simpleName) }
            runOnUiThread { d.dismiss(); toast(msg); refresh() }
        }
    }

    private fun restoreFrom(uri: Uri) {
        confirmRestore {
            val d = dlg().setMessage(t(R.string.restoring)).setCancelable(false).show()
            thread {
                val r = try { Backup.fetch(this, uri) } catch (e: Throwable) { null }
                runOnUiThread {
                    d.dismiss()
                    if (r == null) { toast(t(R.string.err_read)); return@runOnUiThread }
                    val (file, enc) = r
                    if (!enc) longTask(t(R.string.restoring)) { t(R.string.restored, Backup.restore(this, file, null)) }
                    else askPassword(t(R.string.backup_password_enter)) { pw ->
                        longTask(t(R.string.restoring)) {
                            try { t(R.string.restored, Backup.restore(this, file, pw)) }
                            catch (_: Backup.WrongPassword) { t(R.string.wrong_password) }
                        }
                    }
                }
            }
        }
    }

    private fun confirmRestore(go: () -> Unit) = confirm(t(R.string.restore_warning), t(R.string.continue_)) { go() }

    private fun askPassword(title: String, onOk: (String) -> Unit) {
        val f = ui.field(t(R.string.password), type = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        dlg().setTitle(title).setView(LinearLayout(this).apply { setPadding(ui.dp(22), 0, ui.dp(22), 0); addView(f) })
            .setPositiveButton(t(R.string.ok)) { _, _ -> onOk(f.text.toString()) }
            .setNegativeButton(t(R.string.cancel), null).show()
    }

    /** Permisiunile SMS / apeluri; după răspuns copiem imediat ce e nou. */
    private val askPhone = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.any { !it }) toast(t(R.string.phone_denied))
        syncPhone()
    }
    private val exportPhone = registerForActivityResult(ActivityResultContracts.CreateDocument("text/html")) { uri ->
        if (uri != null) longTask(t(R.string.please_wait)) { t(R.string.phone_exported, Phone.exportHtml(this, uri)) }
    }

    private fun syncPhone() {
        thread {
            Phone.sync(this)
            runOnUiThread { if (ready && !isFinishing) refresh() }
        }
    }

    /** Restaurarea SMS: Recover devine temporar aplicația de mesaje implicită, pune mesajele, apoi te trimite înapoi. */
    private var smsRestoring = false
    private val askSmsRole = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (!SmsRole.isDefault(this)) { smsRestoring = false; toast(t(R.string.sms_role_denied)); return@registerForActivityResult }
        restoreSmsNow()
    }

    private fun restoreSmsNow() {
        smsRestoring = true
        val d = dlg().setMessage(t(R.string.restoring)).setCancelable(false).show()
        thread {
            val r = try { SmsRole.restore(this) } catch (_: Throwable) { null }
            runOnUiThread {
                d.dismiss(); smsRestoring = false
                val msg = if (r == null) t(R.string.phone_denied) else t(R.string.sms_restored, r.first, r.second)
                askBackToSmsApp(msg)
            }
        }
    }

    private fun startSmsRestore() {
        if (!Phone.canSms(this)) { askPhone.launch(arrayOf(Manifest.permission.READ_SMS)); return }
        confirm(t(R.string.restore_sms_q), t(R.string.continue_)) {
            SmsRole.rememberPrevious(this)
            if (SmsRole.isDefault(this)) { restoreSmsNow(); return@confirm }
            val i = SmsRole.requestIntent(this)
            if (i == null) { toast(t(R.string.sms_role_unavailable)); return@confirm }
            smsRestoring = true
            try { askSmsRole.launch(i) } catch (_: Exception) { smsRestoring = false; toast(t(R.string.sms_role_unavailable)) }
        }
    }

    /** Cât timp Recover e aplicația de mesaje implicită, îți amintim să alegi înapoi aplicația ta. */
    private fun askBackToSmsApp(head: String? = null) {
        val prev = SmsRole.previousLabel(this)
        dlg().setMessage((if (head != null) head + "\n\n" else "") + t(R.string.sms_back_note))
            .setPositiveButton(if (prev.isNotEmpty()) t(R.string.sms_back_to, prev) else t(R.string.sms_back)) { _, _ -> SmsRole.openBack(this) }
            .setNegativeButton(t(R.string.later), null).show()
    }

    private val askNotif = registerForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }
    private val askStorage = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        MediaWatch.startAsync(this); refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        tab = intent.getIntExtra("tab", 0)
        Notifier.channels(this)
        Apps.autoSelect(this)
        when {
            !Legal.accepted(this) -> show(Legal.consentView(this) { recreate() })
            !prefs.onboarded -> {} // ghidul apare în onResume
            else -> {
                show(buildUi())
                Lock.require(this, ui) { ready = true; refresh() }
            }
        }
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

    private var onboard: Onboard? = null

    override fun onResume() {
        super.onResume()
        if (!Legal.accepted(this)) return
        Apps.autoSelect(this)
        if (Listener.hasAccess(this)) {
            Listener.rebind(this)
            Work.schedule(this)
            Health.keepAlive(this)
            thread { MediaWatch.scan(this); runOnUiThread { if (ready && !isFinishing) refresh() } }
        }
        if (Legal.accepted(this) && (prefs.smsBackup || prefs.callsBackup)) {
            thread { val (a, b) = Phone.sync(this); if (a + b > 0) runOnUiThread { if (ready && !isFinishing) refresh() } }
        }
        if (!prefs.onboarded) { recreateOnboardIfNeeded(); return }
        if (ready) refresh()
        if (ready && !smsRestoring && SmsRole.isDefault(this)) askBackToSmsApp()
    }

    /** Ghidul își redesenează pasul (permisiunile pot fi date între timp). */
    private fun recreateOnboardIfNeeded() {
        val o = onboard ?: Onboard(this) { prefs.onboarded = true; recreate() }.also { onboard = it }
        show(o.view())
    }

    private fun toggleRow(label: String, sub: String?, value: Boolean, onChange: (Boolean) -> Unit) = ui.row().apply {
        setPadding(0, ui.dp(12), 0, ui.dp(2))
        addView(ui.col().apply {
            layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = ui.dp(10) }
            addView(ui.text(label, 14f, 700))
            if (sub != null) addView(ui.text(sub, 12f, 500, G.MUTE))
        })
        addView(ui.pill(t(if (value) R.string.yes else R.string.no), if (value) Color.WHITE else G.INK, if (value) G.BLUE else G.SOFT) {
            onChange(!value); refresh()
        })
    }

    private fun appIcon(pkg: String, sizeDp: Int = 42): View {
        val d = Apps.icon(this, pkg)
        if (d == null && pkg.startsWith(MediaWatch.DIR)) return ui.badge("📁", G.BLUE_SOFT, sizeDp)
        return ImageView(this).apply {
            if (d != null) setImageDrawable(d) else setImageResource(R.mipmap.ic_launcher)
            layoutParams = LinearLayout.LayoutParams(ui.dp(sizeDp), ui.dp(sizeDp)).apply { marginEnd = ui.dp(14) }
        }
    }

    private fun chip(label: String, sel: Boolean, first: Boolean = false, onClick: () -> Unit) =
        ui.pill(label, if (sel) Color.WHITE else G.INK, if (sel) G.BLUE else G.CARD, onClick).apply {
            layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { if (!first) marginStart = ui.dp(6) }
        }

    private fun chipRow(vararg chips: View) = HorizontalScrollView(this).apply {
        isHorizontalScrollBarEnabled = false
        addView(LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.HORIZONTAL; setPadding(0, ui.dp(12), 0, ui.dp(4))
            chips.forEach { addView(it) }
        })
    }

    // ---------------- Ecranul ----------------

    private fun buildUi(): View {
        val root = ui.col().apply {
            setPadding(ui.dp(16), ui.dp(18), ui.dp(16), ui.dp(28))
            setBackgroundColor(G.BG)
        }
        root.addView(ui.row().apply {
            addView(ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.logo_full)
                layoutParams = LinearLayout.LayoutParams(ui.dp(46), ui.dp(46)).apply { marginEnd = ui.dp(12) }
            })
            addView(ui.col().apply {
                layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
                addView(ui.title("Gnitia Recover"))
                addView(ui.text(t(R.string.tagline), 13f, 600, G.MUTE))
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
            T_DELETED -> deletedTab()
            T_CHATS -> convosTab()
            T_MEDIA -> mediaTab()
            T_APPS -> appsTab()
            T_NOTIFS -> notifsTab()
            T_SMS -> smsTab()
            T_CALLS -> callsTab()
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
                addView(ui.badge("⚠", G.CARD, 52))
                addView(ui.col().apply {
                    layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
                    addView(ui.text(t(R.string.one_step), 19f, 800, G.RED))
                    addView(ui.text(t(R.string.one_step_text), 14f, 500))
                })
            })
            card.addView(ui.button(t(R.string.allow_notif_access)) { Onboard.openListenerSettings(this) })
            if (Build.VERSION.SDK_INT >= 33) {
                card.addView(ui.text(t(R.string.restricted_hint), 13f, 500, G.MUTE).apply { setPadding(0, ui.dp(12), 0, 0) })
                card.addView(ui.button(t(R.string.open_app_info), primary = false) {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                })
            }
        } else {
            val on = prefs.enabled
            card = ui.card(if (on) G.GREEN_SOFT else G.SOFT).apply { setPadding(ui.dp(20), ui.dp(18), ui.dp(20), ui.dp(16)) }
            card.addView(ui.row().apply {
                addView(ui.badge(if (on) "🛡" else "⏸", G.CARD, 52))
                addView(ui.col().apply {
                    layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
                    addView(ui.text(t(if (on) R.string.active else R.string.stopped), 19f, 800, if (on) G.GREEN else G.MUTE))
                    addView(ui.text(if (on) resources.getQuantityString(R.plurals.apps_watched, prefs.apps.size, prefs.apps.size)
                        else t(R.string.nothing_saved), 14f, 500))
                })
            })
            card.addView(ui.row().apply {
                setPadding(0, ui.dp(14), 0, 0)
                fun stat(n: Int, label: String, first: Boolean) = ui.col().apply {
                    gravity = Gravity.CENTER
                    background = ui.round(G.CARD, 18)
                    setPadding(ui.dp(6), ui.dp(10), ui.dp(6), ui.dp(10))
                    layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { if (!first) marginStart = ui.dp(8) }
                    addView(ui.text(n.toString(), 20f, 800, G.INK).apply { gravity = Gravity.CENTER })
                    addView(ui.text(label, 12f, 600, G.MUTE).apply { gravity = Gravity.CENTER; maxLines = 1 })
                }
                val db = Db.get(this@MainActivity)
                addView(stat(db.count(), t(R.string.s_messages), true))
                addView(stat(db.count("deleted=1"), t(R.string.s_deleted), false))
                addView(stat(db.mediaCount(), t(R.string.s_files), false))
            })
            if (on && !Listener.connected && prefs.apps.isNotEmpty()) {
                card.addView(ui.text("⚠  " + t(R.string.service_sleeping), 13f, 600, G.RED).apply { setPadding(0, ui.dp(12), 0, 0) })
                card.addView(ui.button(t(R.string.restart_service), primary = false) {
                    Listener.rebind(this@MainActivity); Onboard.openListenerSettings(this@MainActivity)
                })
            }
            val missingNotif = Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            if (missingNotif && prefs.notifyDeleted) card.addView(ui.button("🔔  " + t(R.string.allow_alerts)) {
                askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
            })
            if (prefs.saveMedia && !MediaWatch.hasAccess(this)) card.addView(ui.button("📁  " + t(R.string.allow_media)) {
                askFiles()
            })
        }
        heroBox.addView(card)
    }

    private fun askFiles() {
        if (Build.VERSION.SDK_INT >= 30) Onboard.openAllFiles(this)
        else askStorage.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    private fun refreshTabs() {
        tabsBox.removeAllViews()
        val names = listOf("🗑" to R.string.tab_deleted, "💬" to R.string.tab_chats, "🖼" to R.string.tab_media,
            "📱" to R.string.tab_apps, "⚙️" to R.string.tab_settings)
        names.forEachIndexed { i, (icon, n) ->
            val sel = i == tab || (i == T_SETTINGS && tab >= T_NOTIFS)
            tabsBox.addView(ui.col().apply {
                gravity = Gravity.CENTER
                background = ui.round(if (sel) G.BLUE else G.CARD, 18, if (sel) null else G.LINE)
                layoutParams = LinearLayout.LayoutParams(0, ui.dp(56), 1f).apply { if (i > 0) marginStart = ui.dp(4) }
                addView(ui.text(icon, 16f).apply { gravity = Gravity.CENTER })
                addView(ui.text(t(n), 11f, 800, if (sel) Color.WHITE else G.INK).apply {
                    gravity = Gravity.CENTER; maxLines = 1
                    setAutoSizeTextTypeUniformWithConfiguration(7, 11, 1, TypedValue.COMPLEX_UNIT_SP)
                    layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, ui.dp(16)).apply { marginStart = ui.dp(2); marginEnd = ui.dp(2) }
                })
                isClickable = true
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

    private fun locked(m: Msg) = prefs.isLocked(m.pkg, m.convo)

    private fun openChat(pkg: String, convo: String) = startActivity(ChatActivity.intent(this, pkg, convo))

    private fun header(m: Msg, sentLabel: String) = ui.row().apply {
        addView(appIcon(m.pkg, 36))
        addView(ui.col().apply {
            layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
            addView(ui.text(Show.who(this@MainActivity, m), 15f, 800))
            addView(ui.text("${Apps.label(this@MainActivity, m.pkg)} · $sentLabel", 12f, 600, G.MUTE))
        })
    }

    // ---------------- Șterse ----------------

    private fun deletedTab() {
        body.addView(chipRow(
            chip("🗑  " + t(R.string.tab_deleted), deletedView == 0, true) { deletedView = 0; refresh() },
            chip("✏️  " + t(R.string.edited), deletedView == 1) { deletedView = 1; refresh() },
            chip("📊  " + t(R.string.stats), deletedView == 2) { deletedView = 2; refresh() },
        ))
        when (deletedView) {
            1 -> { editedTab(); return }
            2 -> { statsTab(); return }
        }
        val list = Db.get(this).deleted()
        if (list.isEmpty()) {
            empty("🗑", t(R.string.no_deleted), t(R.string.no_deleted_sub))
            return
        }
        body.addView(ui.section(t(R.string.recovered_deleted)))
        list.forEach { m -> body.addView(deletedCard(m)) }
    }

    private fun bubbleText(text: String, bg: Int, color: Int = G.INK, size: Float = 15f, weight: Int = 600) =
        ui.text(text, size, weight, color).apply {
            background = ui.round(bg, 14)
            setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8))
            setTextIsSelectable(true)
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = ui.dp(8) }
        }

    private fun editedTab() {
        val db = Db.get(this)
        val list = db.edited()
        if (list.isEmpty()) {
            empty("✏️", t(R.string.no_edited), t(R.string.no_edited_sub))
            return
        }
        body.addView(ui.section(t(R.string.edited_messages)))
        list.forEach { m ->
            val edits = db.edits(m.id)
            body.addView(ui.card().apply {
                (layoutParams as LinearLayout.LayoutParams).bottomMargin = ui.dp(10)
                addView(header(m, t(R.string.sent_x, Fmt.time(m.ts))))
                if (locked(m)) addView(bubbleText("🔒 " + t(R.string.hidden_text), G.SOFT, G.MUTE))
                else {
                    edits.forEach { e ->
                        addView(bubbleText(e.text, G.SOFT, G.MUTE, 14f, 500).apply {
                            paintFlags = paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
                        })
                    }
                    addView(bubbleText(m.text, G.BLUE_SOFT))
                }
                addView(ui.text("✏️ " + t(R.string.edited_x, Fmt.time(edits.lastOrNull()?.at ?: m.ts)), 12f, 700, G.BLUE)
                    .apply { setPadding(0, ui.dp(8), 0, 0) })
                isClickable = true
                setOnClickListener { openChat(m.pkg, m.convo) }
            })
        }
    }

    private fun deletedCard(m: Msg) = ui.card().apply {
        (layoutParams as LinearLayout.LayoutParams).bottomMargin = ui.dp(10)
        addView(header(m, t(R.string.sent_x, Fmt.time(m.ts))))
        val hidden = locked(m)
        addView(bubbleText(if (hidden) "🔒 " + t(R.string.hidden_text) else Show.text(this@MainActivity, m.text), G.RED_SOFT,
            if (m.text == Db.UNKNOWN || hidden) G.MUTE else G.INK).apply {
            background = ui.round(G.RED_SOFT, 16)
            setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(10))
        })
        if (!hidden && m.image != null && File(m.image).exists()) addView(ImageView(this@MainActivity).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, ui.dp(180)).apply { topMargin = ui.dp(8) }
            clipToOutline = true; background = ui.round(G.SOFT, 16)
            Thumbs.load(this@MainActivity, m.image, false, this)
            setOnClickListener { Files.open(this@MainActivity, m.image, "image") }
        })
        addView(ui.text("🗑 " + t(R.string.deleted_x, Fmt.time(m.deletedAt)), 12f, 700, G.RED).apply { setPadding(0, ui.dp(8), 0, 0) })
        isClickable = true
        setOnClickListener { openChat(m.pkg, m.convo) }
    }

    // ---------------- Statistici ----------------

    private fun bar(label: String, value: Int, max: Int, color: Int, icon: View? = null) = ui.row().apply {
        setPadding(0, ui.dp(6), 0, ui.dp(6))
        if (icon != null) addView(icon)
        addView(ui.col().apply {
            layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
            addView(ui.row().apply {
                addView(ui.text(label, 13f, 700).apply {
                    layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f); maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })
                addView(ui.text(value.toString(), 13f, 800, color))
            })
            addView(LinearLayout(this@MainActivity).apply {
                background = ui.round(G.SOFT, 4)
                layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, ui.dp(8)).apply { topMargin = ui.dp(4) }
                val w = if (max > 0) value.toFloat() / max else 0f
                addView(View(this@MainActivity).apply {
                    background = ui.round(color, 4)
                    layoutParams = LinearLayout.LayoutParams(0, MATCH_PARENT, w.coerceIn(0.01f, 1f))
                })
                addView(View(this@MainActivity).apply { layoutParams = LinearLayout.LayoutParams(0, MATCH_PARENT, (1f - w).coerceIn(0f, 0.99f)) })
            })
        })
    }

    private fun statsTab() {
        val s = Db.get(this).stats()
        if (s.total == 0) { empty("📊", t(R.string.no_stats), t(R.string.no_stats_sub)); return }
        body.addView(ui.space(10))
        body.addView(ui.card().apply {
            val items = listOf(s.total to R.string.s_messages, s.deleted to R.string.s_deleted, s.edited to R.string.s_edited,
                s.media to R.string.s_files, s.mediaDeleted to R.string.s_files_deleted, s.deletedWeek to R.string.s_deleted_week)
            items.chunked(3).forEach { row ->
                addView(ui.row().apply {
                    setPadding(0, ui.dp(4), 0, ui.dp(4))
                    row.forEachIndexed { i, (n, l) ->
                        addView(ui.col().apply {
                            gravity = Gravity.CENTER
                            layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { if (i > 0) marginStart = ui.dp(6) }
                            background = ui.round(G.SOFT, 14); setPadding(ui.dp(4), ui.dp(8), ui.dp(4), ui.dp(8))
                            addView(ui.text(n.toString(), 18f, 800).apply { gravity = Gravity.CENTER })
                            addView(ui.text(t(l), 11f, 600, G.MUTE).apply { gravity = Gravity.CENTER; maxLines = 2 })
                        })
                    }
                })
            }
        })
        if (s.topDeleters.isNotEmpty()) {
            body.addView(ui.section(t(R.string.top_deleters)))
            body.addView(ui.card().apply {
                val max = s.topDeleters.maxOf { it.third }
                s.topDeleters.forEach { (pkg, who, n) -> addView(bar(who, n, max, G.RED, appIcon(pkg, 30))) }
            })
        }
        body.addView(ui.section(t(R.string.deleted_by_hour)))
        body.addView(ui.card().apply {
            val max = s.byHour.maxOrNull() ?: 0
            addView(ui.row().apply {
                gravity = Gravity.BOTTOM
                layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, ui.dp(110))
                s.byHour.forEachIndexed { h, n ->
                    addView(LinearLayout(this@MainActivity).apply {
                        orientation = LinearLayout.VERTICAL; gravity = Gravity.BOTTOM
                        layoutParams = LinearLayout.LayoutParams(0, MATCH_PARENT, 1f).apply { marginStart = ui.dp(1); marginEnd = ui.dp(1) }
                        val hgt = if (max > 0) (ui.dp(100) * n / max).coerceAtLeast(if (n > 0) ui.dp(3) else ui.dp(1)) else ui.dp(1)
                        addView(View(this@MainActivity).apply {
                            background = ui.round(if (n > 0) G.BLUE else G.LINE, 3)
                            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, hgt)
                        })
                        contentDescription = "$h:00 — $n"
                    })
                }
            })
            addView(ui.row().apply {
                setPadding(0, ui.dp(4), 0, 0)
                listOf("0", "6", "12", "18", "23").forEachIndexed { i, l ->
                    addView(ui.text(l, 10f, 600, G.MUTE).apply {
                        gravity = when (i) { 0 -> Gravity.START; 4 -> Gravity.END; else -> Gravity.CENTER }
                        layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
                    })
                }
            })
        })
        body.addView(ui.section(t(R.string.per_app)))
        body.addView(ui.card().apply {
            val max = s.perApp.maxOfOrNull { it.second } ?: 0
            s.perApp.forEach { (pkg, n, d) ->
                addView(bar("${Apps.label(this@MainActivity, pkg)}  ·  🗑 $d", n, max, G.BLUE, appIcon(pkg, 30)))
            }
        })
    }

    // ---------------- Conversații ----------------

    private var searchField: EditText? = null
    private var convoList: LinearLayout? = null

    private fun convosTab() {
        val f = searchField ?: ui.field("🔍  " + t(R.string.search_hint), query).also { ed ->
            ed.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) { query = s?.toString().orEmpty(); fillConvos() }
            })
            searchField = ed
        }
        (f.parent as? LinearLayout)?.removeView(f)
        body.addView(f)
        // Filtre: aplicație, perioadă, doar cu mesaje șterse.
        val periods = listOf(0 to R.string.f_any_time, 1 to R.string.f_24h, 7 to R.string.f_7d, 30 to R.string.f_30d)
        body.addView(chipRow(
            chip("📱  " + (fApp?.let { Apps.label(this, it) } ?: t(R.string.f_all_apps)), fApp != null, true) {
                val apps = Db.get(this).convoApps()
                val labels = listOf(t(R.string.f_all_apps)) + apps.map { Apps.label(this, it) }
                dlg().setItems(labels.toTypedArray()) { _, w -> fApp = if (w == 0) null else apps[w - 1]; refresh() }.show()
            },
            chip("🕒  " + t(periods.first { it.first == fDays }.second), fDays != 0) {
                val i = periods.indexOfFirst { it.first == fDays }
                fDays = periods[(i + 1) % periods.size].first; refresh()
            },
            chip("🗑  " + t(R.string.f_with_deleted), fDeleted) { fDeleted = !fDeleted; refresh() },
        ))
        convoList = ui.col(); body.addView(convoList)
        fillConvos()
    }

    private fun fillConvos() {
        val box = convoList ?: return
        box.removeAllViews()
        val since = if (fDays > 0) System.currentTimeMillis() - fDays * 86_400_000L else 0
        val pinned = prefs.pinned
        val list = Db.get(this).conversations(query, fApp, since, fDeleted)
            .sortedByDescending { Prefs.key(it.pkg, it.convo) in pinned }
        if (list.isEmpty()) {
            val filtered = query.isNotBlank() || fApp != null || fDays > 0 || fDeleted
            box.addView(ui.text(t(if (filtered) R.string.nothing_found else R.string.no_chats), 14f, 500, G.MUTE)
                .apply { setPadding(ui.dp(6), ui.dp(18), ui.dp(6), 0) })
            return
        }
        box.addView(ui.space(10))
        val card = ui.card().apply { setPadding(ui.dp(14), ui.dp(4), ui.dp(14), ui.dp(4)) }
        list.forEachIndexed { i, c ->
            val k = Prefs.key(c.pkg, c.convo)
            val isLocked = k in prefs.locked
            if (i > 0) card.addView(ui.divider().apply { (layoutParams as LinearLayout.LayoutParams).apply { topMargin = 0; bottomMargin = 0 } })
            card.addView(ui.row().apply {
                setPadding(0, ui.dp(12), 0, ui.dp(12))
                addView(appIcon(c.pkg, 40))
                addView(ui.col().apply {
                    layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = ui.dp(8) }
                    val prefix = (if (k in pinned) "📌 " else "") + (if (isLocked) "🔒 " else "") + (if (c.group) "👥 " else "")
                    addView(ui.text(prefix + c.convo, 15f, 800).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                    addView(ui.text(if (isLocked) t(R.string.locked_chat) else Show.text(this@MainActivity, c.lastText), 13f, 500, G.MUTE)
                        .apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                })
                addView(ui.col().apply {
                    gravity = Gravity.END
                    addView(ui.text(Fmt.short(c.lastTs), 11f, 600, G.MUTE))
                    if (c.deletedCount > 0) addView(ui.text("🗑 ${c.deletedCount}", 12f, 800, G.RED).apply {
                        background = ui.round(G.RED_SOFT, 12); setPadding(ui.dp(8), ui.dp(2), ui.dp(8), ui.dp(2))
                        layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = ui.dp(4) }
                    })
                })
                isClickable = true
                setOnClickListener { openChat(c.pkg, c.convo) }
                setOnLongClickListener { convoMenu(c.pkg, c.convo); true }
            })
        }
        box.addView(card)
    }

    /** Fixează / blochează / șterge o conversație (apăsare lungă). */
    private fun convoMenu(pkg: String, convo: String) {
        val k = Prefs.key(pkg, convo)
        val pin = k in prefs.pinned
        val lock = k in prefs.locked
        dlg().setTitle(convo).setItems(arrayOf(
            "📌  " + t(if (pin) R.string.unpin else R.string.pin_chat),
            "🔒  " + t(if (lock) R.string.unlock_chat else R.string.lock_chat),
            "🗑  " + t(R.string.delete_chat),
        )) { _, w ->
            when (w) {
                0 -> { prefs.pinned = if (pin) prefs.pinned - k else prefs.pinned + k; refresh() }
                1 -> toggleLock(this, pkg, convo) { refresh() }
                2 -> confirm(t(R.string.delete_chat_q, convo), t(R.string.delete)) {
                    if (pkg == Db.SMS) Db.get(this).deleteSmsThread(convo) else Db.get(this).deleteConvo(pkg, convo); refresh()
                }
            }
        }.show()
    }

    // ---------------- Media ----------------

    private fun mediaTab() {
        val kinds = listOf(null to R.string.m_all, "deleted" to R.string.m_deleted, "image" to R.string.m_photos,
            "video" to R.string.m_videos, "voice" to R.string.m_voice, "audio" to R.string.m_audio, "doc" to R.string.m_docs,
            "status" to R.string.m_status)
        body.addView(chipRow(*kinds.mapIndexed { i, (k, n) ->
            chip((if (k == "deleted") "🗑 " else "") + t(n), k == mediaKind, i == 0) { mediaKind = k; refresh() }
        }.toTypedArray()))

        if (!MediaWatch.hasAccess(this) || !prefs.saveMedia) {
            empty("📁", t(R.string.media_off), t(R.string.media_off_sub))
            if (prefs.saveMedia) body.addView(ui.button(t(R.string.allow_access)) { askFiles() })
            return
        }
        val list = Db.get(this).media(mediaKind).filter { File(it.path).exists() }
        if (list.isEmpty()) {
            empty("🖼", t(R.string.no_files), t(R.string.no_files_sub))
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
            body.addView(ui.section(t(R.string.voice_audio_docs)))
            val card = ui.card().apply { setPadding(ui.dp(14), ui.dp(4), ui.dp(14), ui.dp(4)) }
            other.forEachIndexed { i, m ->
                if (i > 0) card.addView(ui.divider().apply { (layoutParams as LinearLayout.LayoutParams).apply { topMargin = 0; bottomMargin = 0 } })
                card.addView(ui.row().apply {
                    setPadding(0, ui.dp(10), 0, ui.dp(10))
                    addView(ui.badge(when (m.kind) { "voice" -> "🎤"; "audio" -> "🎵"; else -> "📄" },
                        if (m.deleted) G.RED_SOFT else G.BLUE_SOFT, 38))
                    val audio = m.kind == "voice" || m.kind == "audio"
                    val info = "${Apps.label(this@MainActivity, m.pkg)} · ${Fmt.time(m.ts)} · ${Fmt.size(m.size)}" +
                        if (m.deleted) " · " + t(R.string.tag_deleted) else ""
                    val sub = ui.text(info, 12f, 600, if (m.deleted) G.RED else G.MUTE).apply { tag = info }
                    addView(ui.col().apply {
                        layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
                        addView(ui.text(m.name, 14f, 700).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.MIDDLE })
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
            m.deleted -> t(R.string.tag_deleted)
            m.kind == "video" || (m.kind == "status" && m.path.endsWith(".mp4", true)) -> "▶"
            m.kind == "status" -> t(R.string.tag_status)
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
        dlg().setTitle(m.name)
            .setItems(arrayOf(t(R.string.open), t(R.string.share_save), t(R.string.delete_copy))) { _, w ->
                when (w) {
                    0 -> Files.open(this, m.path, m.kind)
                    1 -> Files.share(this, m.path)
                    2 -> { File(m.path).delete(); Db.get(this).removeMedia(m.id); refresh() }
                }
            }.show()
    }

    // ---------------- Apps ----------------

    private var appsCount: TextView? = null

    /** Meniul „Apps”: aplicațiile urmărite, de bifat, și cele ale căror notificări sunt ascunse. */
    private fun appsTab() {
        body.addView(ui.space(12))
        body.addView(ui.card(G.BLUE_SOFT).apply {
            addView(ui.row().apply {
                addView(ui.badge("📱", G.CARD, 46))
                addView(ui.col().apply {
                    layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
                    appsCount = ui.text(resources.getQuantityString(R.plurals.apps_watched, prefs.apps.size, prefs.apps.size), 17f, 800, G.NAVY)
                    addView(appsCount)
                    addView(ui.text(t(R.string.apps_hint), 13f, 500))
                })
            })
            addView(ui.text("🔕  " + t(R.string.block_hint), 12f, 500, G.MUTE).apply { setPadding(0, ui.dp(10), 0, 0) })
        })
        body.addView(ui.section(t(if (prefs.showAllApps) R.string.all_apps else R.string.found_messengers)))
        val appsCard = ui.card().apply { setPadding(ui.dp(14), ui.dp(6), ui.dp(14), ui.dp(10)) }
        appsCard.addView(ui.text(t(R.string.loading_apps), 13f, 600, G.MUTE).apply { setPadding(0, ui.dp(12), 0, ui.dp(12)) })
        body.addView(appsCard)
        // Lista (nume + pictograme) se pregătește în fundal; ecranul rămâne fluid.
        val showAll = prefs.showAllApps
        thread {
            val known = Apps.knownInstalled(this)
            val all = if (showAll) Apps.launchable(this) else known.map { Apps.App(it, Apps.label(this, it)) }
            val sel = prefs.apps
            val sorted = all.sortedWith(compareBy({ it.pkg !in sel }, { it.pkg !in known }, { it.label.lowercase() }))
            sorted.forEach { Apps.icon(this, it.pkg) }
            runOnUiThread { if (!isFinishing && tab == T_APPS && appsCard.isAttachedToWindow) fillApps(appsCard, sorted) }
        }
    }

    private fun fillApps(appsCard: LinearLayout, sorted: List<Apps.App>) {
        appsCard.removeAllViews()
        if (sorted.isEmpty()) appsCard.addView(ui.text(t(R.string.no_messengers), 13f, 500, G.MUTE)
            .apply { setPadding(0, ui.dp(10), 0, 0) })
        sorted.forEach { a ->
            val check = ui.text("", 16f, 800, Color.WHITE).apply {
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(ui.dp(26), ui.dp(26))
            }
            fun paint() {
                val on = a.pkg in prefs.apps
                check.text = if (on) "✓" else ""
                check.background = ui.round(if (on) G.BLUE else G.CARD, 8, if (on) null else G.MUTE)
            }
            paint()
            val bell = ui.text("", 16f).apply {
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(ui.dp(36), ui.dp(36)).apply { marginEnd = ui.dp(8) }
            }
            fun paintBell() {
                val b = a.pkg in prefs.blocked
                bell.text = if (b) "🔕" else "🔔"
                bell.background = ui.round(if (b) G.RED_SOFT else G.SOFT, 18)
                bell.contentDescription = t(if (b) R.string.block_on else R.string.block_off)
            }
            paintBell()
            bell.setOnClickListener {
                val b = a.pkg in prefs.blocked
                if (!b) confirm(t(R.string.block_q, a.label), t(R.string.block)) {
                    prefs.blocked = prefs.blocked + a.pkg; paintBell()
                } else { prefs.blocked = prefs.blocked - a.pkg; paintBell() }
            }
            appsCard.addView(ui.row().apply {
                setPadding(0, ui.dp(8), 0, ui.dp(8))
                addView(appIcon(a.pkg, 36))
                addView(ui.text(a.label, 15f, 700).apply { layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f) })
                addView(bell)
                addView(check)
                isClickable = true
                // Doar căsuța și antetul se schimbă, nu tot ecranul.
                setOnClickListener {
                    prefs.setApp(a.pkg, a.pkg !in prefs.apps); paint(); refreshHero()
                    appsCount?.text = resources.getQuantityString(R.plurals.apps_watched, prefs.apps.size, prefs.apps.size)
                    MediaWatch.startAsync(this@MainActivity)
                }
            })
        }
        appsCard.addView(ui.link(t(if (prefs.showAllApps) R.string.show_messengers else R.string.show_all_apps)) {
            prefs.showAllApps = !prefs.showAllApps; refresh()
        })
    }

    // ---------------- Istoricul notificărilor ----------------

    private fun notifsTab() {
        body.addView(ui.link("‹  " + t(R.string.tab_settings)) { tab = T_SETTINGS; refresh() })
        body.addView(ui.section(t(R.string.notif_history)))
        if (!prefs.allNotifs) {
            body.addView(ui.card().apply {
                addView(ui.text(t(R.string.notif_history_sub), 13f, 500, G.MUTE))
                addView(ui.button(t(R.string.turn_on)) { prefs.allNotifs = true; refresh() })
            })
            return
        }
        val field = ui.field("🔍  " + t(R.string.search_hint), notifQuery)
        body.addView(field)
        val listBox = ui.col(); body.addView(listBox)
        fun fill() {
            listBox.removeAllViews()
            val list = Db.get(this).notifs(notifQuery)
            if (list.isEmpty()) {
                listBox.addView(ui.text(t(R.string.no_notifs), 14f, 500, G.MUTE).apply { setPadding(ui.dp(6), ui.dp(18), ui.dp(6), 0) }); return
            }
            listBox.addView(ui.space(10))
            val card = ui.card().apply { setPadding(ui.dp(14), ui.dp(4), ui.dp(14), ui.dp(4)) }
            list.forEachIndexed { i, n ->
                if (i > 0) card.addView(ui.divider().apply { (layoutParams as LinearLayout.LayoutParams).apply { topMargin = 0; bottomMargin = 0 } })
                card.addView(ui.row().apply {
                    gravity = Gravity.TOP
                    setPadding(0, ui.dp(10), 0, ui.dp(10))
                    addView(appIcon(n.pkg, 32))
                    addView(ui.col().apply {
                        layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
                        addView(ui.text(n.title.ifEmpty { Apps.label(this@MainActivity, n.pkg) }, 14f, 800).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                        if (n.text.isNotEmpty()) addView(ui.text(n.text, 13f, 500).apply { setTextIsSelectable(true) })
                        addView(ui.text("${Apps.label(this@MainActivity, n.pkg)} · ${Fmt.time(n.ts)}", 11f, 600, G.MUTE))
                    })
                })
            }
            listBox.addView(card)
        }
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { notifQuery = s?.toString().orEmpty(); fill() }
        })
        fill()
        body.addView(ui.button(t(R.string.clear_history), primary = false) {
            confirm(t(R.string.clear_history_q), t(R.string.delete)) { Db.get(this).clearNotifs(); refresh() }
        })
    }

    // ---------------- Setări ----------------

    private fun settingsTab() {
        // Limbă și aspect
        body.addView(ui.section(t(R.string.appearance)))
        body.addView(ui.card().apply {
            addView(ui.row().apply {
                addView(ui.text("🌐  " + t(R.string.language), 14f, 700).apply { layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f) })
                addView(ui.pill(Lang.name(this@MainActivity, Lang.current(this@MainActivity)), G.INK, G.SOFT) { pickLanguage(this@MainActivity) })
            })
            addView(ui.text("🌓  " + t(R.string.theme), 14f, 700).apply { setPadding(0, ui.dp(14), 0, ui.dp(8)) })
            addView(choice(listOf(0 to t(R.string.theme_system), 1 to t(R.string.theme_light), 2 to t(R.string.theme_dark)), prefs.theme) {
                prefs.theme = it; recreate()
            })
        })

        body.addView(ui.section(t(R.string.options)))
        val opt = ui.card().apply { setPadding(ui.dp(18), ui.dp(4), ui.dp(18), ui.dp(16)) }
        opt.addView(toggleRow(t(R.string.o_enabled), null, prefs.enabled) { prefs.enabled = it })
        opt.addView(toggleRow(t(R.string.o_notify_deleted), t(R.string.o_notify_deleted_sub), prefs.notifyDeleted) {
            prefs.notifyDeleted = it
            if (it && Build.VERSION.SDK_INT >= 33) askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
        })
        opt.addView(toggleRow(t(R.string.o_notify_edited), t(R.string.o_notify_edited_sub), prefs.notifyEdited) { prefs.notifyEdited = it })
        opt.addView(toggleRow(t(R.string.o_ignore_groups), t(R.string.o_ignore_groups_sub), prefs.ignoreGroups) { prefs.ignoreGroups = it })
        opt.addView(toggleRow(t(R.string.o_save_media), t(R.string.o_save_media_sub), prefs.saveMedia) {
            prefs.saveMedia = it
            if (it && !MediaWatch.hasAccess(this)) askFiles()
            MediaWatch.startAsync(this)
        })
        opt.addView(toggleRow(t(R.string.o_statuses), t(R.string.o_statuses_sub), prefs.saveStatuses) { prefs.saveStatuses = it })
        opt.addView(toggleRow(t(R.string.o_all_notifs), t(R.string.o_all_notifs_sub), prefs.allNotifs) {
            prefs.allNotifs = it; if (!it) Db.get(this).clearNotifs()
        })
        if (prefs.allNotifs) opt.addView(ui.link("🔔  " + t(R.string.notif_history) + "  ›") { tab = T_NOTIFS; refresh() })
        opt.addView(ui.text(t(R.string.o_max_size), 14f, 700).apply { setPadding(0, ui.dp(16), 0, ui.dp(8)) })
        opt.addView(choice(listOf(10 to "10 MB", 50 to "50 MB", 200 to "200 MB"), prefs.maxMediaMb) { prefs.maxMediaMb = it })
        opt.addView(ui.text(t(R.string.o_keep), 14f, 700).apply { setPadding(0, ui.dp(16), 0, ui.dp(8)) })
        opt.addView(choice(listOf(0 to t(R.string.o_forever), 30 to t(R.string.o_days, 30), 90 to t(R.string.o_days, 90),
            365 to t(R.string.o_1year)), prefs.keepDays) {
            prefs.keepDays = it; thread { Work.cleanup(this) }
        })
        body.addView(opt)

        // Cuvinte cheie
        body.addView(ui.section(t(R.string.keywords)))
        body.addView(ui.card().apply {
            addView(ui.text(t(R.string.keywords_sub), 13f, 500, G.MUTE))
            if (prefs.keywords.isNotEmpty()) addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                prefs.keywords.sorted().forEach { w ->
                    addView(ui.row().apply {
                        setPadding(0, ui.dp(8), 0, 0)
                        addView(ui.text("🔔  $w", 14f, 700).apply { layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f) })
                        addView(ui.pill(t(R.string.remove), G.INK, G.SOFT) { prefs.keywords = prefs.keywords - w; refresh() })
                    })
                }
            })
            addView(ui.button("＋  " + t(R.string.add_keyword), primary = false) {
                val f = ui.field(t(R.string.keyword_hint))
                dlg().setTitle(t(R.string.add_keyword))
                    .setView(LinearLayout(this@MainActivity).apply { setPadding(ui.dp(22), 0, ui.dp(22), 0); addView(f) })
                    .setPositiveButton(t(R.string.save)) { _, _ ->
                        val w = f.text.toString().trim()
                        if (w.length >= 2) {
                            prefs.keywords = prefs.keywords + w
                            if (Build.VERSION.SDK_INT >= 33) askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
                            refresh()
                        }
                    }.setNegativeButton(t(R.string.cancel), null).show()
            })
        })

        // Dosare urmărite
        body.addView(ui.section(t(R.string.folders)))
        body.addView(ui.card().apply {
            addView(ui.text(t(R.string.folders_sub), 13f, 500, G.MUTE))
            prefs.folders.sorted().forEach { f ->
                addView(ui.row().apply {
                    setPadding(0, ui.dp(8), 0, 0)
                    addView(ui.text("📁  " + f.removePrefix("/storage/emulated/0/"), 13f, 700).apply {
                        layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
                    })
                    addView(ui.pill(t(R.string.remove), G.INK, G.SOFT) { prefs.folders = prefs.folders - f; MediaWatch.startAsync(this@MainActivity); refresh() })
                })
            }
            addView(ui.button("＋  " + t(R.string.add_folder), primary = false) {
                if (!MediaWatch.hasAccess(this@MainActivity)) { askFiles(); return@button }
                try { pickFolder.launch(null) } catch (_: Exception) { toast(t(R.string.err_folder)) }
            })
        })

        if (prefs.excluded.isNotEmpty()) {
            body.addView(ui.section(t(R.string.excluded)))
            val ex = ui.card().apply { setPadding(ui.dp(14), ui.dp(4), ui.dp(14), ui.dp(4)) }
            prefs.excluded.sorted().forEachIndexed { i, k ->
                val (pkg, convo) = Prefs.split(k)
                if (i > 0) ex.addView(ui.divider().apply { (layoutParams as LinearLayout.LayoutParams).apply { topMargin = 0; bottomMargin = 0 } })
                ex.addView(ui.row().apply {
                    setPadding(0, ui.dp(10), 0, ui.dp(10))
                    addView(appIcon(pkg, 32))
                    addView(ui.text(convo, 14f, 700).apply { layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f) })
                    addView(ui.pill(t(R.string.remove), G.INK, G.SOFT) { prefs.excluded = prefs.excluded - k; refresh() })
                })
            }
            body.addView(ex)
        }

        phoneSection()
        backupSection()

        // Widget
        body.addView(ui.section(t(R.string.widget)))
        body.addView(ui.card().apply {
            addView(ui.text(t(R.string.widget_sub), 13f, 500, G.MUTE))
            addView(toggleRow(t(R.string.widget_private), t(R.string.widget_private_sub), prefs.widgetPrivate) {
                prefs.widgetPrivate = it; RecentWidget.update(this@MainActivity)
            })
        })

        securitySection()
        aboutSection()
    }

    // ---------------- SMS și apeluri ----------------

    private fun phoneSection() {
        body.addView(ui.section(t(R.string.phone_backup)))
        val db = Db.get(this)
        body.addView(ui.card().apply {
            addView(ui.text(t(R.string.phone_backup_sub), 13f, 500, G.MUTE))
            addView(toggleRow("✉️  " + t(R.string.sms_backup), t(R.string.saved_count, db.smsCount()), prefs.smsBackup && Phone.canSms(this@MainActivity)) {
                prefs.smsBackup = it
                if (it) askPhone.launch(arrayOf(Manifest.permission.READ_SMS))
            })
            addView(toggleRow("📞  " + t(R.string.calls_backup), t(R.string.saved_count, db.callCount()), prefs.callsBackup && Phone.canCalls(this@MainActivity)) {
                prefs.callsBackup = it
                if (it) askPhone.launch(arrayOf(Manifest.permission.READ_CALL_LOG))
            })
            if ((prefs.smsBackup && !Phone.canSms(this@MainActivity)) || (prefs.callsBackup && !Phone.canCalls(this@MainActivity)))
                addView(ui.text(t(R.string.restricted_hint), 12f, 500, G.MUTE).apply { setPadding(0, ui.dp(10), 0, 0) })
            if (db.smsCount() > 0) addView(ui.link("✉️  " + t(R.string.see_sms) + "  ›") { tab = T_SMS; refresh() })
            if (db.callCount() > 0) addView(ui.link("📞  " + t(R.string.see_calls) + "  ›") { tab = T_CALLS; refresh() })
            if (db.smsCount() + db.callCount() > 0) {
                addView(ui.button("📄  " + t(R.string.phone_export), primary = false) {
                    val d = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
                    exportPhone.launch("GnitiaRecover-SMS-$d.html")
                })
                addView(ui.text(t(R.string.phone_export_note), 12f, 500, G.MUTE).apply { setPadding(0, ui.dp(8), 0, 0) })
            }
            if (db.callCount() > 0) addView(ui.button("↩️  " + t(R.string.restore_calls), primary = false) {
                if (!Phone.canWriteCalls(this@MainActivity) || !Phone.canCalls(this@MainActivity)) {
                    askPhone.launch(arrayOf(Manifest.permission.READ_CALL_LOG, Manifest.permission.WRITE_CALL_LOG)); return@button
                }
                confirm(t(R.string.restore_calls_q), t(R.string.continue_)) {
                    longTask(t(R.string.please_wait)) {
                        val n = Phone.restoreCalls(this@MainActivity)
                        if (n < 0) t(R.string.phone_denied) else t(R.string.calls_restored, n)
                    }
                }
            })
            if (db.smsCount() > 0) {
                addView(ui.button("↩️  " + t(R.string.restore_sms), primary = false) { startSmsRestore() })
                addView(ui.text(t(R.string.restore_sms_note), 12f, 500, G.MUTE).apply { setPadding(0, ui.dp(8), 0, 0) })
            }
        })
    }

    private var phoneQuery = ""

    private fun phoneSearch(onChange: () -> Unit) = ui.field("🔍  " + t(R.string.search_hint), phoneQuery).apply {
        addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { phoneQuery = s?.toString().orEmpty(); onChange() }
        })
    }

    private fun smsTab() {
        body.addView(ui.link("‹  " + t(R.string.tab_settings)) { tab = T_SETTINGS; refresh() })
        body.addView(ui.section("✉️  SMS"))
        val box = ui.col()
        fun fill() {
            box.removeAllViews()
            val list = Db.get(this).smsThreads(phoneQuery)
            if (list.isEmpty()) { box.addView(ui.text(t(R.string.nothing_found), 14f, 500, G.MUTE).apply { setPadding(ui.dp(6), ui.dp(18), 0, 0) }); return }
            box.addView(ui.space(10))
            val card = ui.card().apply { setPadding(ui.dp(14), ui.dp(4), ui.dp(14), ui.dp(4)) }
            list.forEachIndexed { i, th ->
                val locked = prefs.isLocked(Db.SMS, th.address)
                if (i > 0) card.addView(ui.divider().apply { (layoutParams as LinearLayout.LayoutParams).apply { topMargin = 0; bottomMargin = 0 } })
                card.addView(ui.row().apply {
                    setPadding(0, ui.dp(12), 0, ui.dp(12))
                    addView(ui.badge("✉️", G.BLUE_SOFT, 40))
                    addView(ui.col().apply {
                        layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = ui.dp(8) }
                        addView(ui.text((if (locked) "🔒 " else "") + th.name.ifEmpty { th.address }, 15f, 800).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                        addView(ui.text(if (locked) t(R.string.locked_chat) else th.last, 13f, 500, G.MUTE).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                    })
                    addView(ui.col().apply {
                        gravity = Gravity.END
                        addView(ui.text(Fmt.short(th.ts), 11f, 600, G.MUTE))
                        addView(ui.text(th.count.toString(), 12f, 800, G.BLUE))
                    })
                    isClickable = true
                    setOnClickListener { openChat(Db.SMS, th.address) }
                    setOnLongClickListener { convoMenu(Db.SMS, th.address); true }
                })
            }
            box.addView(card)
        }
        body.addView(phoneSearch { fill() })
        body.addView(box)
        fill()
    }

    private fun callsTab() {
        body.addView(ui.link("‹  " + t(R.string.tab_settings)) { tab = T_SETTINGS; refresh() })
        body.addView(ui.section("📞  " + t(R.string.calls)))
        val box = ui.col()
        fun fill() {
            box.removeAllViews()
            val list = Db.get(this).calls(phoneQuery, 1000)
            if (list.isEmpty()) { box.addView(ui.text(t(R.string.nothing_found), 14f, 500, G.MUTE).apply { setPadding(ui.dp(6), ui.dp(18), 0, 0) }); return }
            box.addView(ui.space(10))
            val card = ui.card().apply { setPadding(ui.dp(14), ui.dp(4), ui.dp(14), ui.dp(4)) }
            list.forEachIndexed { i, c ->
                if (i > 0) card.addView(ui.divider().apply { (layoutParams as LinearLayout.LayoutParams).apply { topMargin = 0; bottomMargin = 0 } })
                card.addView(ui.row().apply {
                    setPadding(0, ui.dp(10), 0, ui.dp(10))
                    addView(ui.badge(Phone.typeIcon(c.type), if (c.type == android.provider.CallLog.Calls.MISSED_TYPE) G.RED_SOFT else G.SOFT, 38))
                    addView(ui.col().apply {
                        layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
                        addView(ui.text(c.name.ifEmpty { c.number }, 15f, 800).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                        addView(ui.text("${Phone.typeLabel(this@MainActivity, c.type)} · ${Fmt.time(c.ts)}" +
                            (if (c.name.isNotEmpty()) " · ${c.number}" else ""), 12f, 600, G.MUTE))
                    })
                    if (c.duration > 0) addView(ui.text(Phone.duration(c.duration), 12f, 700, G.MUTE))
                })
            }
            box.addView(card)
        }
        body.addView(phoneSearch { fill() })
        body.addView(box)
        fill()
    }

    private fun backupSection() {
        body.addView(ui.section(t(R.string.backup)))
        val bk = ui.card()
        bk.addView(ui.text(t(R.string.backup_sub), 13f, 500, G.MUTE))
        bk.addView(ui.button("💾  " + t(R.string.backup_save)) { saveZip.launch(Backup.fileName(this)) })
        bk.addView(ui.button("📂  " + t(R.string.backup_restore), primary = false) {
            openZip.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
        })
        // Parola copiilor
        bk.addView(toggleRow("🔐  " + t(R.string.backup_encrypt), t(R.string.backup_encrypt_sub), Backup.encrypted(this)) { on ->
            if (!on) { Backup.setPassword(this, null); return@toggleRow }
            val f1 = ui.field(t(R.string.password), type = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
            val f2 = ui.field(t(R.string.password_repeat), type = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
            dlg().setTitle(t(R.string.backup_password_new))
                .setMessage(t(R.string.backup_password_warn))
                .setView(LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(22), 0, ui.dp(22), 0); addView(f1); addView(f2) })
                .setPositiveButton(t(R.string.save)) { _, _ ->
                    val a = f1.text.toString(); val b = f2.text.toString()
                    when {
                        a.length < 6 -> toast(t(R.string.password_short))
                        a != b -> toast(t(R.string.password_mismatch))
                        else -> longTask(t(R.string.please_wait)) { Backup.setPassword(this, a); t(R.string.password_set) }
                    }
                }.setNegativeButton(t(R.string.cancel), null).show()
        })
        // Copia automată
        bk.addView(ui.text("🔁  " + t(R.string.auto_backup), 14f, 700).apply { setPadding(0, ui.dp(16), 0, ui.dp(4)) })
        val tree = prefs.backupTree
        bk.addView(ui.text(if (tree.isEmpty()) t(R.string.auto_backup_sub) else t(R.string.auto_backup_folder,
            Uri.decode(Uri.parse(tree).lastPathSegment ?: tree).substringAfter(':')), 13f, 500, G.MUTE).apply { setPadding(0, 0, 0, ui.dp(8)) })
        if (tree.isNotEmpty()) {
            bk.addView(choice(listOf(0 to t(R.string.off), 1 to t(R.string.daily), 7 to t(R.string.weekly)), prefs.backupEvery) {
                prefs.backupEvery = it
            })
            if (prefs.lastBackup > 0) bk.addView(ui.text(t(R.string.last_backup, Fmt.time(prefs.lastBackup)), 12f, 600, G.MUTE)
                .apply { setPadding(0, ui.dp(8), 0, 0) })
            bk.addView(ui.button(t(R.string.backup_now), primary = false) {
                longTask(t(R.string.saving_backup)) { if (Backup.auto(this, force = true)) t(R.string.backup_done) else t(R.string.err_write) }
            })
        }
        bk.addView(ui.button(t(if (tree.isEmpty()) R.string.choose_folder else R.string.change_folder), primary = false) {
            try { pickBackupDir.launch(null) } catch (_: Exception) { toast(t(R.string.err_folder)) }
        })
        body.addView(bk)
    }

    private fun securitySection() {
        body.addView(ui.section(t(R.string.security)))
        val sec = ui.card()
        if (Lock.bioAvailable(this)) {
            sec.addView(toggleRow(t(R.string.bio_unlock), null, prefs.bio) {
                if (it && Build.VERSION.SDK_INT < 30 && prefs.pin.isEmpty()) toast(t(R.string.set_pin_first))
                else { prefs.bio = it; Lock.unlocked = true; RecentWidget.update(this) }
            })
            sec.addView(ui.space(8))
        }
        sec.addView(ui.text(t(if (prefs.pin.isEmpty()) R.string.pin_none else R.string.pin_on), 14f, 600, G.MUTE))
        sec.addView(ui.button(t(if (prefs.pin.isEmpty()) R.string.pin_set else R.string.pin_remove), primary = prefs.pin.isEmpty()) {
            if (prefs.pin.isNotEmpty()) { prefs.pin = ""; RecentWidget.update(this); refresh(); return@button }
            setPin { refresh() }
        })
        sec.addView(ui.text(t(R.string.locked_chats_hint), 12f, 500, G.MUTE).apply { setPadding(0, ui.dp(10), 0, 0) })

        sec.addView(toggleRow(t(R.string.health_alerts), t(R.string.health_alerts_sub), prefs.healthAlerts) { prefs.healthAlerts = it })
        sec.addView(toggleRow(t(R.string.keepalive), t(R.string.keepalive_sub), prefs.keepAlive) {
            prefs.keepAlive = it; Health.keepAlive(this)
        })
        val pm = getSystemService(PowerManager::class.java)
        if (!pm.isIgnoringBatteryOptimizations(packageName)) {
            sec.addView(ui.text(Onboard.batteryAdvice(this), 13f, 500, G.MUTE).apply { setPadding(0, ui.dp(14), 0, 0) })
            sec.addView(ui.button("🔋  " + t(R.string.battery_unrestricted), primary = false) { Onboard.openBattery(this) })
        }
        sec.addView(ui.button(t(R.string.notif_access), primary = false) { Onboard.openListenerSettings(this) })
        sec.addView(ui.button(t(R.string.guide_again), primary = false) { prefs.onboarded = false; prefs.onboardStep = 0; recreate() })
        sec.addView(ui.button(t(R.string.delete_all), primary = false) {
            confirm(t(R.string.delete_all_q), t(R.string.delete)) {
                Db.get(this).clearAll(); File(filesDir, "media").deleteRecursively(); RecentWidget.update(this); refresh()
            }
        }.apply { setTextColor(G.RED) })
        body.addView(sec)

        body.addView(ui.text(t(R.string.how_it_works), 12f, 500, G.MUTE).apply { setPadding(ui.dp(6), ui.dp(14), ui.dp(6), 0) })
    }

    private fun setPin(then: () -> Unit) {
        val f = ui.field(t(R.string.pin_digits), type = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        dlg().setTitle(t(R.string.pin_new))
            .setView(LinearLayout(this).apply { setPadding(ui.dp(22), 0, ui.dp(22), 0); addView(f) })
            .setPositiveButton(t(R.string.save)) { _, _ ->
                val p = f.text.toString().filter { it.isDigit() }
                if (p.length in 4..8) { prefs.pin = p; Lock.unlocked = true; RecentWidget.update(this); then() }
                else toast(t(R.string.pin_length))
            }.setNegativeButton(t(R.string.cancel), null).show()
    }

    private fun aboutSection() {
        body.addView(ui.section(t(R.string.about)))
        val about = ui.card()
        val ver = try { packageManager.getPackageInfo(packageName, 0).versionName } catch (_: Exception) { "" }
        about.addView(ui.row().apply {
            addView(ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.logo_full)
                layoutParams = LinearLayout.LayoutParams(ui.dp(40), ui.dp(40)).apply { marginEnd = ui.dp(12) }
            })
            addView(ui.text("Gnitia Recover $ver", 16f, 800))
        })
        about.addView(ui.text(t(R.string.about_text), 13f, 500, G.MUTE).apply { setPadding(0, ui.dp(8), 0, ui.dp(4)) })
        about.addView(ui.link("📄  " + t(R.string.terms)) { Legal.terms(this) })
        about.addView(ui.link("🔒  " + t(R.string.privacy)) { Legal.privacy(this) })
        about.addView(ui.link("⚖️  " + t(R.string.licenses)) { Legal.licenses(this) })
        about.addView(ui.link("💻  " + t(R.string.source_code)) { Legal.openSource(this) })
        about.addView(ui.text(Legal.trademarks(this), 11f, 500, G.MUTE).apply { setPadding(0, ui.dp(12), 0, 0) })
        body.addView(about)
    }

    private fun choice(opts: List<Pair<Int, String>>, cur: Int, set: (Int) -> Unit) = ui.row().apply {
        opts.forEachIndexed { i, (v, n) ->
            val sel = v == cur
            addView(ui.text(n, 14f, 800, if (sel) Color.WHITE else G.INK).apply {
                gravity = Gravity.CENTER; maxLines = 1
                setAutoSizeTextTypeUniformWithConfiguration(9, 14, 1, TypedValue.COMPLEX_UNIT_SP)
                background = ui.round(if (sel) G.BLUE else G.SOFT, 22)
                setPadding(ui.dp(4), 0, ui.dp(4), 0)
                layoutParams = LinearLayout.LayoutParams(0, ui.dp(42), 1f).apply { if (i > 0) marginStart = ui.dp(6) }
                setOnClickListener { set(v); refresh() }
            })
        }
    }
}

/** Blochează / deblochează o conversație: textul ei e ascuns peste tot și cere amprenta sau codul la deschidere. */
fun toggleLock(act: Base, pkg: String, convo: String, done: () -> Unit) {
    val p = Prefs(act)
    val k = Prefs.key(pkg, convo)
    if (k in p.locked) {
        Lock.require(act, act.ui, always = true, onFail = {}) { p.locked = p.locked - k; RecentWidget.update(act); done() }
        return
    }
    if (!Lock.configured(act)) { act.toast(act.getString(R.string.lock_needs_pin)); return }
    p.locked = p.locked + k
    RecentWidget.update(act)
    done()
}
