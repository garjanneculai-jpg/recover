package com.gnitia.recover

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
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
    private val hm = SimpleDateFormat("HH:mm", Locale("ro"))
    private val dm = SimpleDateFormat("d MMM, HH:mm", Locale("ro"))
    private val full = SimpleDateFormat("d MMM yyyy, HH:mm", Locale("ro"))

    fun time(ts: Long): String {
        val now = Calendar.getInstance()
        val c = Calendar.getInstance().apply { timeInMillis = ts }
        return when {
            c.get(Calendar.YEAR) != now.get(Calendar.YEAR) -> full.format(Date(ts))
            c.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR) -> "azi, " + hm.format(Date(ts))
            c.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR) - 1 -> "ieri, " + hm.format(Date(ts))
            else -> dm.format(Date(ts))
        }
    }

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
            Toast.makeText(ctx, "Nicio aplicație nu poate deschide acest fișier.", Toast.LENGTH_LONG).show()
        }
    }

    fun share(ctx: Context, path: String) {
        try {
            val uri = FileProvider.getUriForFile(ctx, "com.gnitia.recover.files", File(path))
            ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("*/*")
                .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Trimite"))
        } catch (_: Exception) {}
    }
}

/** Cod PIN la deschidere. */
object Lock {
    @Volatile var unlocked = false

    fun require(act: Activity, ui: Ui, then: () -> Unit) {
        val pin = Prefs(act).pin
        if (pin.isEmpty() || unlocked) { then(); return }
        val f = ui.field("Cod PIN", type = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        val box = LinearLayout(act).apply { setPadding(ui.dp(22), ui.dp(4), ui.dp(22), 0); addView(f) }
        AlertDialog.Builder(act)
            .setTitle("🔒 Gnitia Recover")
            .setView(box)
            .setCancelable(false)
            .setPositiveButton("Deschide") { _, _ ->
                if (f.text.toString() == pin) { unlocked = true; then() }
                else { Toast.makeText(act, "Cod greșit", Toast.LENGTH_SHORT).show(); act.finish() }
            }
            .setNegativeButton("Ieși") { _, _ -> act.finish() }
            .show()
    }
}

fun View.gone() { visibility = View.GONE }
