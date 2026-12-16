package com.gnitia.recover

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.ViewOutlineProvider
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Termeni, confidențialitate, licențe și acordul de la prima pornire. */
object Legal {
    /** Crește când termenii se schimbă: utilizatorul trebuie să accepte din nou. */
    const val VERSION = 1
    const val SOURCE = "https://github.com/garjanneculai-jpg/recover"

    fun accepted(ctx: Context) = Prefs(ctx).termsVersion >= VERSION

    const val TRADEMARKS = "WhatsApp, Messenger, Instagram, Facebook, TikTok, Telegram, Signal, Viber, Snapchat și " +
        "celelalte nume de aplicații sunt mărci ale proprietarilor lor. Gnitia Recover nu este afiliată, sponsorizată " +
        "sau aprobată de aceștia și nu le accesează serverele sau conturile."

    private fun read(ctx: Context, name: String): String = try {
        ctx.assets.open("legal/$name").bufferedReader().use { it.readText() }
    } catch (_: Exception) { "Document indisponibil. Îl găsești la $SOURCE" }

    /** Markdown simplu → text ușor de citit. */
    private fun plain(md: String) = md.lines().joinToString("\n") { l ->
        l.replace(Regex("^#{1,6}\\s*"), "").replace("**", "").replace("`", "")
            .replace(Regex("^\\|?\\s*-{3,}.*$"), "").replace(Regex("^---$"), "──────────")
            .replace(Regex("^\\|(.*)\\|$")) { m -> m.groupValues[1].split("|").joinToString(" · ") { it.trim() } }
            .replace(Regex("^\\*(.+)\\*$"), "$1")
    }.replace(Regex("\n{3,}"), "\n\n")

    fun show(act: Activity, title: String, file: String) {
        val ui = Ui(act)
        val tv = ui.text(plain(read(act, file)), 13f, 500).apply {
            setTextIsSelectable(true); setPadding(ui.dp(22), ui.dp(8), ui.dp(22), ui.dp(8))
        }
        AlertDialog.Builder(act).setTitle(title)
            .setView(ScrollView(act).apply { addView(tv) })
            .setPositiveButton("Închide", null).show()
    }

    fun terms(act: Activity) = show(act, "Termeni și condiții", "TERMS.md")
    fun privacy(act: Activity) = show(act, "Confidențialitate", "PRIVACY.md")
    fun licenses(act: Activity) = AlertDialog.Builder(act).setTitle("Licențe")
        .setItems(arrayOf("Gnitia Recover — licența MIT", "Componente terțe (AndroidX, Kotlin, Manrope)")) { _, w ->
            if (w == 0) show(act, "Licența MIT", "LICENSE") else show(act, "Licențe terțe", "THIRD_PARTY_NOTICES.md")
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
                setImageResource(R.drawable.gnitia_logo)
                layoutParams = LinearLayout.LayoutParams(ui.dp(52), ui.dp(52)).apply { marginEnd = ui.dp(14) }
                clipToOutline = true
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(v: View, o: Outline) = o.setRoundRect(0, 0, v.width, v.height, ui.dp(15).toFloat())
                }
            })
            addView(ui.col().apply {
                addView(ui.title("Bine ai venit"))
                addView(ui.text("Gnitia Recover", 14f, 700, G.MUTE))
            })
            setPadding(0, 0, 0, ui.dp(18))
        })

        root.addView(ui.card().apply {
            addView(ui.text("Ce face aplicația", 16f, 800))
            listOf(
                "📩  Păstrează o copie a mesajelor din notificările aplicațiilor pe care le alegi.",
                "🗑  Îți arată mesajele șterse sau modificate de expeditor.",
                "📁  Opțional, păstrează pozele, vocalele și fișierele primite.",
                "🔒  Totul rămâne pe telefonul tău. Aplicația nu are acces la Internet.",
            ).forEach { addView(ui.text(it, 14f, 500).apply { setPadding(0, ui.dp(10), 0, 0) }) }
        })
        root.addView(ui.space(12))
        root.addView(ui.card(G.RED_SOFT).apply {
            addView(ui.text("⚖️  Folosire legală", 16f, 800, G.RED))
            addView(ui.text("Instalarea pe telefonul altei persoane fără acordul ei, ca să-i citești mesajele, este interzisă " +
                "și poate fi infracțiune (violarea secretului corespondenței, art. 302 Cod penal). Nu publica și nu folosi " +
                "mesajele altora împotriva lor.", 14f, 500).apply { setPadding(0, ui.dp(8), 0, 0) })
        })

        root.addView(ui.section("Confirmă"))
        val checks = BooleanArray(3)
        lateinit var accept: TextView
        fun paintAccept() {
            val ok = checks.all { it }
            accept.isEnabled = ok
            accept.alpha = if (ok) 1f else 0.4f
        }
        val box = ui.card().apply { setPadding(ui.dp(16), ui.dp(4), ui.dp(16), ui.dp(12)) }
        listOf(
            "Instalez și folosesc aplicația doar pe telefonul meu, pentru mesajele primite de mine.",
            "Nu voi publica, distribui sau folosi mesajele altor persoane fără acordul lor.",
            "Am cel puțin 16 ani și accept Termenii și Politica de confidențialitate.",
        ).forEachIndexed { i, label ->
            val mark = ui.text("", 15f, 800, Color.WHITE).apply {
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(ui.dp(26), ui.dp(26)).apply { marginEnd = ui.dp(12) }
            }
            fun paint() {
                mark.text = if (checks[i]) "✓" else ""
                mark.background = ui.round(if (checks[i]) G.BLUE else Color.WHITE, 8, if (checks[i]) null else G.MUTE)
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
            addView(ui.link("Termeni") { terms(act) })
            addView(ui.text("  ·  ", 14f, 700, G.MUTE).apply { setPadding(0, ui.dp(10), 0, ui.dp(4)) })
            addView(ui.link("Confidențialitate") { privacy(act) })
        })
        root.addView(box)

        accept = ui.button("Accept și continui") {
            if (checks.all { it }) { Prefs(act).termsVersion = VERSION; onAccept() }
        }
        root.addView(accept)
        paintAccept()
        root.addView(ui.button("Refuz", primary = false) { act.finishAffinity() })
        root.addView(ui.text(TRADEMARKS, 11f, 500, G.MUTE).apply {
            gravity = Gravity.CENTER; setPadding(ui.dp(6), ui.dp(18), ui.dp(6), 0)
        })
        return ScrollView(act).apply {
            setBackgroundColor(G.BG); isFillViewport = true
            addView(root, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
    }
}
