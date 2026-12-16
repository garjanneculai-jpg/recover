package com.gnitia.recover

import android.app.Notification
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle

/**
 * Răspuns din aplicație: folosim butonul „Răspunde” al notificării originale, cât timp ea e încă afișată.
 * Mesajul pleacă prin aplicația de mesagerie, exact ca atunci când răspunzi din bara de notificări.
 */
object Replies {
    private class R(val sbnKey: String, val action: Notification.Action, val at: Long)

    private val map = HashMap<String, R>()

    private fun replyAction(n: Notification): Notification.Action? = n.actions?.firstOrNull { a ->
        a.remoteInputs?.any { it.allowFreeFormInput } == true && a.actionIntent != null
    }

    fun seen(pkg: String, convo: String, sbnKey: String, n: Notification) {
        val a = replyAction(n) ?: return
        synchronized(map) { map[Prefs.key(pkg, convo)] = R(sbnKey, a, System.currentTimeMillis()) }
    }

    fun removed(sbnKey: String) = synchronized(map) { map.values.removeAll { it.sbnKey == sbnKey } }

    fun can(pkg: String, convo: String) = synchronized(map) { map.containsKey(Prefs.key(pkg, convo)) }

    /** Trimite textul. Întoarce false dacă notificarea nu mai există. */
    fun send(ctx: Context, pkg: String, convo: String, text: String): Boolean {
        val r = synchronized(map) { map[Prefs.key(pkg, convo)] } ?: return false
        return try {
            val inputs = r.action.remoteInputs
            val results = Bundle().apply { inputs.forEach { putCharSequence(it.resultKey, text) } }
            val intent = Intent()
            RemoteInput.addResultsToIntent(inputs, intent, results)
            r.action.actionIntent.send(ctx, 0, intent)
            Db.get(ctx).insert(pkg, convo, Show.ME, text, System.currentTimeMillis(), false, true)
            true
        } catch (_: Exception) {
            synchronized(map) { map.remove(Prefs.key(pkg, convo)) }
            false
        }
    }
}
