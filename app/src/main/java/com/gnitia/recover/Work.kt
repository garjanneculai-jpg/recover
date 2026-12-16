package com.gnitia.recover

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.io.File
import java.util.concurrent.TimeUnit

/** La fiecare 15 minute: copiază fișierele noi (dacă a scăpat ceva) și curăță ce e prea vechi. */
class Work(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        MediaWatch.scan(applicationContext)
        cleanup(applicationContext)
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
