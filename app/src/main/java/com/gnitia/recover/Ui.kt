package com.gnitia.recover

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

/** Stilul Gnitia (ca Gnitia Maps / gnitia.com) : alb, albastru, butoane rotunjite, font Manrope. */
object G {
    var dark = false
        private set
    var BG = 0; var CARD = 0; var INK = 0; var MUTE = 0; var LINE = 0; var BLUE = 0; var BLUE_SOFT = 0
    var SOFT = 0; var GREEN = 0; var GREEN_SOFT = 0; var RED = 0; var RED_SOFT = 0; var NAVY = 0
    init { palette(false) }

    private fun palette(d: Boolean) {
        fun c(light: String, night: String) = Color.parseColor(if (d) night else light)
        dark = d
        BG = c("#F2F3F5", "#0B1220"); CARD = c("#FFFFFF", "#151E2E"); INK = c("#0F1A33", "#E8EDF5")
        MUTE = c("#5B6B84", "#93A1B8"); LINE = c("#E3E6EB", "#243046"); BLUE = c("#1A73E8", "#4C8DF6")
        BLUE_SOFT = c("#E3EFFF", "#1A2B4A"); SOFT = c("#EEF2F8", "#1E293B"); GREEN = c("#16A34A", "#34D399")
        GREEN_SOFT = c("#E3F6EA", "#10301F"); RED = c("#E5352B", "#F87171"); RED_SOFT = c("#FDECEA", "#3A1717")
        NAVY = c("#052EA6", "#9CC0FF")
    }

    /** Tema aleasă: 0 = ca sistemul, 1 = luminoasă, 2 = întunecată. */
    fun init(ctx: Context) {
        val night = (ctx.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        palette(when (Prefs(ctx).theme) { 1 -> false; 2 -> true; else -> night })
    }

    /** Fereastră de dialog în tema aleasă. */
    fun dialog(ctx: Context) = android.app.AlertDialog.Builder(ctx,
        if (dark) android.R.style.Theme_Material_Dialog_Alert else android.R.style.Theme_Material_Light_Dialog_Alert)

    private val cache = HashMap<Int, Typeface>()

    /** Manrope la grosimea cerută (500, 600, 700, 800). */
    fun font(ctx: Context, weight: Int): Typeface = cache.getOrPut(weight) {
        try {
            Typeface.Builder(ctx.assets, "manrope.ttf").setFontVariationSettings("'wght' $weight").build()
        } catch (e: Exception) {
            if (weight >= 700) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
    }
}

class Ui(private val ctx: Context) {
    fun dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), ctx.resources.displayMetrics).toInt()

    fun round(color: Int, radiusDp: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radiusDp).toFloat()
        if (stroke != null) setStroke(dp(1), stroke)
    }

    private fun pressable(color: Int, radiusDp: Int) =
        RippleDrawable(ColorStateList.valueOf(Color.parseColor("#22000000")), round(color, radiusDp), null)

    fun text(s: CharSequence, size: Float = 15f, weight: Int = 500, color: Int = G.INK) = TextView(ctx).apply {
        text = s; textSize = size; setTextColor(color); typeface = G.font(ctx, weight)
        setLineSpacing(0f, 1.15f)
    }

    fun title(s: String) = text(s, 22f, 800).apply { letterSpacing = -0.02f }

    /** Eticheta mică deasupra unei secțiuni. */
    fun section(s: String) = text(s.uppercase(), 12f, 700, G.MUTE).apply {
        letterSpacing = 0.08f
        setPadding(dp(6), dp(18), dp(6), dp(8))
    }

    fun card(color: Int = G.CARD) = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(16), dp(18), dp(16))
        background = round(color, 22, if (color == G.CARD) G.LINE else null)
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
    }

    fun row() = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }

    fun col() = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

    /** Buton mare rotunjit : albastru (principal) sau gri-albăstrui (secundar). */
    fun button(label: String, primary: Boolean = true, onClick: () -> Unit) = text(
        label, 16f, 800, if (primary) Color.WHITE else G.INK
    ).apply {
        gravity = Gravity.CENTER
        background = pressable(if (primary) G.BLUE else G.SOFT, 28)
        setPadding(dp(18), 0, dp(18), 0)
        minHeight = dp(52)
        isClickable = true
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, dp(52)).apply { topMargin = dp(10) }
    }

    /** Buton mic tip „pastilă”. */
    fun pill(label: String, fg: Int = Color.WHITE, bg: Int = G.BLUE, onClick: (() -> Unit)? = null) = text(label, 13f, 800, fg).apply {
        gravity = Gravity.CENTER
        background = pressable(bg, 20)
        setPadding(dp(14), dp(8), dp(14), dp(8))
        if (onClick != null) { isClickable = true; setOnClickListener { onClick() } }
    }

    fun link(label: String, onClick: () -> Unit) = text(label, 14f, 700, G.BLUE).apply {
        setPadding(0, dp(10), 0, dp(4)); isClickable = true; setOnClickListener { onClick() }
    }

    /** Cerc colorat cu o pictogramă (emoji). */
    fun badge(icon: String, bg: Int, sizeDp: Int = 42) = text(icon, 19f).apply {
        gravity = Gravity.CENTER
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(bg) }
        layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)).apply { marginEnd = dp(14) }
    }

    fun field(hint: String, value: String = "", type: Int = InputType.TYPE_CLASS_TEXT) = EditText(ctx).apply {
        this.hint = hint; setText(value); inputType = type; isSingleLine = true
        textSize = 16f; typeface = G.font(ctx, 600); setTextColor(G.INK); setHintTextColor(G.MUTE)
        background = round(G.SOFT, 16)
        setPadding(dp(16), dp(14), dp(16), dp(14))
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(12) }
    }

    fun divider() = View(ctx).apply {
        setBackgroundColor(G.LINE)
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, dp(1)).apply { topMargin = dp(10); bottomMargin = dp(10) }
    }

    fun space(h: Int) = View(ctx).apply { layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, dp(h)) }
}
