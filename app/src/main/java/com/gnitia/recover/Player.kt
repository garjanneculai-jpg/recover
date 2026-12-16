package com.gnitia.recover

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.widget.Toast

/** Lecteur intégré pour les messages vocaux et l'audio (un seul à la fois). */
object Player {
    private var mp: MediaPlayer? = null
    var current: String? = null
        private set
    private val h = Handler(Looper.getMainLooper())

    /** (fichier, position ms, durée ms, en lecture) */
    var onTick: ((String, Int, Int, Boolean) -> Unit)? = null

    fun isPlaying(path: String) = current == path && mp?.isPlaying == true

    fun toggle(ctx: Context, path: String) {
        val m = mp
        if (current == path && m != null) {
            if (m.isPlaying) m.pause() else m.start()
            tick(); return
        }
        stop()
        try {
            mp = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                setDataSource(path)
                setOnCompletionListener { stop() }
                prepare()
                start()
            }
            current = path
            tick()
        } catch (e: Exception) {
            stop()
            Toast.makeText(ctx, ctx.getString(R.string.cant_play), Toast.LENGTH_SHORT).show()
        }
    }

    fun stop() {
        h.removeCallbacksAndMessages(null)
        try { mp?.release() } catch (_: Exception) {}
        mp = null
        val p = current
        current = null
        if (p != null) onTick?.invoke(p, 0, 0, false)
    }

    private fun tick() {
        h.removeCallbacksAndMessages(null)
        val m = mp ?: return
        val p = current ?: return
        onTick?.invoke(p, m.currentPosition, m.duration, m.isPlaying)
        if (m.isPlaying) h.postDelayed({ tick() }, 250)
    }

    fun fmt(ms: Int): String { val s = ms / 1000; return "%d:%02d".format(s / 60, s % 60) }
}
