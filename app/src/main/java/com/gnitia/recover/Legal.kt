package com.gnitia.recover

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Termeni, confidențialitate, licențe și acordul de la prima pornire. */
object Legal {
    /** Crește când termenii se schimbă: utilizatorul trebuie să accepte din nou. */
    const val VERSION = 4
    const val SOURCE = "https://github.com/garjanneculai-jpg/recover"

    fun accepted(ctx: Context) = Prefs(ctx).termsVersion >= VERSION

    fun trademarks(ctx: Context) = ctx.getString(R.string.trademarks)

    /** Textul complet există în română (versiunea care prevalează) și în engleză. */
    /** Originalul în română; altfel traducerea completă în limba aplicației, dacă există; altfel engleza. */
    private fun docName(ctx: Context, base: String): String {
        val lang = ctx.resources.configuration.locales[0].language
        if (lang == "ro") return "$base.md"
        val own = "$base.$lang.md"
        val has = try { ctx.assets.list("legal")?.contains(own) == true } catch (_: Exception) { false }
        return if (has) own else "$base.en.md"
    }

    private fun read(ctx: Context, name: String): String = try {
        ctx.assets.open("legal/$name").bufferedReader().use { it.readText() }
    } catch (_: Exception) { ctx.getString(R.string.doc_missing, SOURCE) }

    /** Markdown simplu → text ușor de citit. */
    private fun plain(md: String) = md.lines().joinToString("\n") { l ->
        l.replace(Regex("^#{1,6}\\s*"), "").replace("**", "").replace("`", "")
            .replace(Regex("^\\|?\\s*-{3,}.*$"), "").replace(Regex("^---$"), "──────────")
            .replace(Regex("^\\|(.*)\\|$")) { m -> m.groupValues[1].split("|").joinToString(" · ") { it.trim() } }
            .replace(Regex("^\\*(.+)\\*$"), "$1")
    }.replace(Regex("\n{3,}"), "\n\n")

    fun show(act: Activity, title: String, file: String) {
        val ui = Ui(act)
        val lang = act.resources.configuration.locales[0].language
        val note = if (file.endsWith(".en.md") && lang != "en") act.getString(R.string.legal_translation_note) + "\n\n" else ""
        val tv = ui.text(note + plain(read(act, file)), 13f, 500).apply {
            setTextIsSelectable(true); setPadding(ui.dp(22), ui.dp(8), ui.dp(22), ui.dp(8))
        }
        G.dialog(act).setTitle(title)
            .setView(ScrollView(act).apply { addView(tv) })
            .setPositiveButton(act.getString(R.string.close), null).show()
    }

    fun terms(act: Activity) = show(act, act.getString(R.string.terms), docName(act, "TERMS"))
    fun privacy(act: Activity) = show(act, act.getString(R.string.privacy), docName(act, "PRIVACY"))
    fun licenses(act: Activity) = G.dialog(act).setTitle(act.getString(R.string.licenses))
        .setItems(arrayOf(act.getString(R.string.license_mit), act.getString(R.string.license_third))) { _, w ->
            if (w == 0) show(act, act.getString(R.string.license_mit), "LICENSE")
            else show(act, act.getString(R.string.license_third), "THIRD_PARTY_NOTICES.md")
        }.show()

    fun openSource(act: Activity) = try {
        act.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SOURCE)))
    } catch (_: Exception) {}

    /** Ecranul de la prima pornire: fără acord, aplicația nu salvează nimic. */
    fun consentView(act: Activity, onAccept: () -> Unit): View {
        val ui = Ui(act)
        val root = ui.col().apply { setPadding(ui.dp(18), ui.dp(22), ui.dp(18), ui.dp(28)); setBackgroundColor(G.BG) }

        root.addView(ui.row().apply {
            addView(ImageView(act).apply {
                setImageResource(R.drawable.logo_full)
                layoutParams = LinearLayout.LayoutParams(ui.dp(52), ui.dp(52)).apply { marginEnd = ui.dp(14) }
            })
            addView(ui.col().apply {
                addView(ui.title(act.getString(R.string.welcome)))
                addView(ui.text("Gnitia Recover", 14f, 700, G.MUTE))
            })
            setPadding(0, 0, 0, ui.dp(10))
        })
        root.addView(ui.pill("🌐  " + Lang.name(act, Lang.current(act)), G.INK, G.CARD) { MainActivity.pickLanguage(act) }.apply {
            layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { bottomMargin = ui.dp(14) }
        })

        root.addView(ui.card().apply {
            addView(ui.text(act.getString(R.string.c_what), 16f, 800))
            listOf(
                "📩  " + act.getString(R.string.c_what1),
                "🗑  " + act.getString(R.string.c_what2),
                "📁  " + act.getString(R.string.c_what3),
                "🔒  " + act.getString(R.string.c_what4),
            ).forEach { addView(ui.text(it, 14f, 500).apply { setPadding(0, ui.dp(10), 0, 0) }) }
        })
        root.addView(ui.space(12))
        root.addView(ui.card(G.RED_SOFT).apply {
            addView(ui.text("⚖️  " + act.getString(R.string.c_legal), 16f, 800, G.RED))
            addView(ui.text(act.getString(R.string.c_legal_text), 14f, 500).apply { setPadding(0, ui.dp(8), 0, 0) })
        })

        root.addView(ui.section(act.getString(R.string.c_confirm)))
        val checks = BooleanArray(3)
        lateinit var accept: TextView
        fun paintAccept() {
            val ok = checks.all { it }
            accept.isEnabled = ok
            accept.alpha = if (ok) 1f else 0.4f
        }
        val box = ui.card().apply { setPadding(ui.dp(16), ui.dp(4), ui.dp(16), ui.dp(12)) }
        listOf(
            act.getString(R.string.c_check1),
            act.getString(R.string.c_check2),
            act.getString(R.string.c_check3),
        ).forEachIndexed { i, label ->
            val mark = ui.text("", 15f, 800, Color.WHITE).apply {
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(ui.dp(26), ui.dp(26)).apply { marginEnd = ui.dp(12) }
            }
            fun paint() {
                mark.text = if (checks[i]) "✓" else ""
                mark.background = ui.round(if (checks[i]) G.BLUE else G.CARD, 8, if (checks[i]) null else G.MUTE)
            }
            paint()
            box.addView(ui.row().apply {
                setPadding(0, ui.dp(12), 0, 0)
                addView(mark)
                addView(ui.text(label, 14f, 600).apply { layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f) })
                isClickable = true
                setOnClickListener { checks[i] = !checks[i]; paint(); paintAccept() }
            })
        }
        box.addView(ui.row().apply {
            setPadding(ui.dp(38), ui.dp(4), 0, 0)
            addView(ui.link(act.getString(R.string.terms)) { terms(act) })
            addView(ui.text("  ·  ", 14f, 700, G.MUTE).apply { setPadding(0, ui.dp(10), 0, ui.dp(4)) })
            addView(ui.link(act.getString(R.string.privacy)) { privacy(act) })
        })
        root.addView(box)

        accept = ui.button(act.getString(R.string.c_accept)) {
            if (checks.all { it }) { Prefs(act).termsVersion = VERSION; onAccept() }
        }
        root.addView(accept)
        paintAccept()
        root.addView(ui.button(act.getString(R.string.c_refuse), primary = false) { act.finishAffinity() })
        root.addView(ui.text(trademarks(act), 11f, 500, G.MUTE).apply {
            gravity = Gravity.CENTER; setPadding(ui.dp(6), ui.dp(18), ui.dp(6), 0)
        })
        return ScrollView(act).apply {
            setBackgroundColor(G.BG); isFillViewport = true
            addView(root, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
    }
}
