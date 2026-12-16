package com.gnitia.recover

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

/** Ce au în comun ecranele: limba, tema (luminoasă / întunecată), marginile de sistem. */
abstract class Base : ComponentActivity() {
    lateinit var ui: Ui

    override fun attachBaseContext(base: Context) = super.attachBaseContext(Lang.wrap(base))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        G.init(this)
        Fmt.setup(this)
        ui = Ui(this)
        window.setBackgroundDrawable(ColorDrawable(G.BG))
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !G.dark
            isAppearanceLightNavigationBars = !G.dark
        }
    }

    /** Pune ecranul și păstrează-l în afara barelor de sistem (și a tastaturii). */
    fun show(v: View) {
        setContentView(v)
        ViewCompat.setOnApplyWindowInsetsListener(v) { view, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or
                WindowInsetsCompat.Type.ime())
            view.setPadding(b.left, b.top, b.right, b.bottom)
            WindowInsetsCompat.CONSUMED
        }
    }

    fun t(id: Int, vararg a: Any): String = getString(id, *a)

    fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    fun dlg() = G.dialog(this)

    /** Confirmare simplă: mesaj + buton de acțiune + Anulează. */
    fun confirm(msg: String, yes: String, action: () -> Unit) {
        dlg().setMessage(msg).setPositiveButton(yes) { _, _ -> action() }.setNegativeButton(t(R.string.cancel), null).show()
    }
}
