package com.gnitia.recover

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.io.File
import java.util.concurrent.TimeUnit

/** La fiecare 15 minute: fișiere noi, curățenie, verificarea serviciului, copia automată și widgetul. */
class Work(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        MediaWatch.scan(ctx)
        Phone.sync(ctx) // înainte de copia automată, ca să intre și SMS-urile noi
        cleanup(ctx)
        Health.check(ctx)
        try { Backup.auto(ctx) } catch (_: Throwable) {}
        RecentWidget.update(ctx)
        return Result.success()
    }

    companion object {
        fun schedule(ctx: Context) {
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
                "scan", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<Work>(15, TimeUnit.MINUTES).build()
            )
        }

        fun cleanup(ctx: Context) {
            val days = Prefs(ctx).keepDays
            if (days <= 0) return
            Db.get(ctx).purge(System.currentTimeMillis() - days * 86_400_000L).forEach { File(it).delete() }
        }
    }
}
