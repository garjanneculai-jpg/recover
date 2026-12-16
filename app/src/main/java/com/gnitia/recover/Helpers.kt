package com.gnitia.recover

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import android.graphics.BitmapFactory
import android.media.ThumbnailUtils
import android.provider.MediaStore
import android.text.InputType
import android.util.LruCache
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

object Fmt {
    private var loc: Locale = Locale.getDefault()
    private var hm = SimpleDateFormat("HH:mm", loc)
    private var dm = SimpleDateFormat("d MMM, HH:mm", loc)
    private var full = SimpleDateFormat("d MMM yyyy, HH:mm", loc)
    private var today = "today"
    private var yesterday = "yesterday"

    /** Datele în limba aleasă (de apelat cu contextul ecranului). */
    @Synchronized
    fun setup(ctx: Context) {
        loc = ctx.resources.configuration.locales[0]
        hm = SimpleDateFormat("HH:mm", loc)
        dm = SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(loc, "dMMMHHmm"), loc)
        full = SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(loc, "dMMMyyyyHHmm"), loc)
        today = ctx.getString(R.string.today)
        yesterday = ctx.getString(R.string.yesterday)
    }

    fun locale() = loc

    fun time(ts: Long): String {
        val now = Calendar.getInstance()
        val c = Calendar.getInstance().apply { timeInMillis = ts }
        return when {
            c.get(Calendar.YEAR) != now.get(Calendar.YEAR) -> full.format(Date(ts))
            c.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR) -> "$today, " + hm.format(Date(ts))
            c.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR) - 1 -> "$yesterday, " + hm.format(Date(ts))
            else -> dm.format(Date(ts))
        }
    }

    /** Doar ora pentru azi, altfel data scurtă. */
    fun short(ts: Long): String = time(ts).removePrefix("$today, ")

    fun pattern(p: String): SimpleDateFormat = SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(loc, p), loc)

    fun hour(ts: Long): String = hm.format(Date(ts))

    fun size(b: Long) = when {
        b >= 1024 * 1024 -> "%.1f MB".format(b / 1048576.0)
        b >= 1024 -> "${b / 1024} KB"
        else -> "$b B"
    }
}

/** Miniaturi încărcate în fundal. */
object Thumbs {
    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    fun load(act: Activity, path: String, video: Boolean, into: ImageView, px: Int = 360) {
        cache.get(path)?.let { into.setImageBitmap(it); return }
        into.tag = path
        thread {
            val b = try {
                if (video) {
                    @Suppress("DEPRECATION")
                    ThumbnailUtils.createVideoThumbnail(path, MediaStore.Images.Thumbnails.MINI_KIND)
                } else {
                    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(path, o)
                    var s = 1
                    while (o.outWidth / (s * 2) >= px && o.outHeight / (s * 2) >= px) s *= 2
                    BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = s })
                }
            } catch (_: Throwable) { null }
            if (b != null) cache.put(path, b)
            act.runOnUiThread { if (into.tag == path && b != null) into.setImageBitmap(b) }
        }
    }
}

object Files {
    fun open(ctx: Context, path: String, kind: String) {
        try {
            val uri = FileProvider.getUriForFile(ctx, "com.gnitia.recover.files", File(path))
            val type = when (kind) {
                "image" -> "image/*"; "video" -> "video/*"; "voice", "audio" -> "audio/*"
                "status" -> if (path.endsWith(".mp4", true)) "video/*" else "image/*"
                else -> ctx.contentResolver.getType(uri) ?: "*/*"
            }
            ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, type)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        } catch (e: Exception) {
            Toast.makeText(ctx, ctx.getString(R.string.no_app_to_open), Toast.LENGTH_LONG).show()
        }
    }

    fun share(ctx: Context, path: String) {
        try {
            val uri = FileProvider.getUriForFile(ctx, "com.gnitia.recover.files", File(path))
            ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("*/*")
                .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), ctx.getString(R.string.share)))
        } catch (_: Exception) {}
    }
}

/** Cod PIN și/sau amprentă / față la deschidere. Deblocarea ține cât timp aplicația e folosită. */
object Lock {
    @Volatile var unlocked = false
    @Volatile private var lastSeen = 0L

    /** De apelat în onPause: după 1 minut în fundal, aplicația se blochează din nou. */
    fun touch() { lastSeen = System.currentTimeMillis() }

    fun bioAvailable(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < 28) return false
        if (Build.VERSION.SDK_INT >= 30) {
            val bm = ctx.getSystemService(BiometricManager::class.java) ?: return false
            return bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS
        }
        if (Build.VERSION.SDK_INT >= 29) {
            @Suppress("DEPRECATION")
            return ctx.getSystemService(BiometricManager::class.java)?.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
        }
        return ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
    }

    /** Există o metodă de blocare (cod sau amprentă)? */
    fun configured(ctx: Context) = Prefs(ctx).pin.isNotEmpty() || (Prefs(ctx).bio && bioAvailable(ctx))

    /** `always` = cere din nou, chiar dacă aplicația e deja deblocată (conversații blocate). */
    fun require(act: Activity, ui: Ui, always: Boolean = false, onFail: (() -> Unit)? = null, then: () -> Unit) {
        val p = Prefs(act)
        if (unlocked && System.currentTimeMillis() - lastSeen > 60_000 && lastSeen > 0) unlocked = false
        val bio = p.bio && bioAvailable(act)
        if (p.pin.isEmpty() && !bio) { then(); return }
        if (unlocked && !always) { then(); return }
        val fail = onFail ?: { act.finish() }
        if (bio) biometric(act, ui, p.pin, then, fail) else pinDialog(act, ui, p.pin, then, fail)
    }

    private fun ok(then: () -> Unit) { unlocked = true; lastSeen = 0; then() }

    private fun biometric(act: Activity, ui: Ui, pin: String, then: () -> Unit, fail: () -> Unit) {
        val exec = ContextCompat.getMainExecutor(act)
        val b = BiometricPrompt.Builder(act)
            .setTitle("Gnitia Recover")
            .setSubtitle(act.getString(R.string.unlock_bio))
        if (Build.VERSION.SDK_INT >= 30) {
            b.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL)
        } else {
            b.setNegativeButton(act.getString(if (pin.isNotEmpty()) R.string.use_pin else R.string.exit), exec) { _, _ ->
                if (pin.isNotEmpty()) pinDialog(act, ui, pin, then, fail) else fail()
            }
        }
        try {
            b.build().authenticate(CancellationSignal(), exec, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = ok(then)
                override fun onAuthenticationError(code: Int, msg: CharSequence?) {
                    if (code == BiometricPrompt.BIOMETRIC_ERROR_CANCELED && Build.VERSION.SDK_INT < 30) return
                    if (pin.isNotEmpty()) pinDialog(act, ui, pin, then, fail) else fail()
                }
            })
        } catch (_: Exception) {
            if (pin.isNotEmpty()) pinDialog(act, ui, pin, then, fail) else then()
        }
    }

    private fun pinDialog(act: Activity, ui: Ui, pin: String, then: () -> Unit, fail: () -> Unit) {
        if (act.isFinishing) return
        val f = ui.field(act.getString(R.string.pin), type = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        val box = LinearLayout(act).apply { setPadding(ui.dp(22), ui.dp(4), ui.dp(22), 0); addView(f) }
        G.dialog(act)
            .setTitle("🔒 Gnitia Recover")
            .setView(box)
            .setCancelable(false)
            .setPositiveButton(act.getString(R.string.open)) { _, _ ->
                if (f.text.toString() == pin) ok(then)
                else { Toast.makeText(act, act.getString(R.string.wrong_pin), Toast.LENGTH_SHORT).show(); fail() }
            }
            .setNegativeButton(act.getString(R.string.cancel)) { _, _ -> fail() }
            .show()
    }
}

fun View.gone() { visibility = View.GONE }
