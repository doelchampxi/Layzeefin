package com.layzee.finance

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Penjadwalan auto backup (rencana 19 §4.2): harian, sekitar jam 02:00
 * lokal, constraint hanya battery-not-low. WorkManager TIDAK menjamin jam
 * persis — yang dijanjikan ke user adalah "sekali sehari, sekitar jam
 * 02:00", dan baris status "Backup terakhir" adalah alat deteksinya.
 */
object AutoBackupScheduler {
    const val UNIQUE_WORK_NAME = "layzeefin-auto-backup"
    private const val UNIQUE_NOW_NAME = "layzeefin-auto-backup-now"
    private const val TARGET_HOUR = 2
    private const val INTERVAL_HOURS = 24L
    private const val DAY_MILLIS = 24L * 60L * 60L * 1000L

    /**
     * Jeda (ms) dari [nowMillis] ke jam 02:00 lokal berikutnya.
     * Tepat 02:00 -> 24 jam, bukan 0 (jangan langsung jalan).
     */
    fun initialDelayToNext2am(nowMillis: Long): Long {
        val target = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, TARGET_HOUR)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        var delay = target.timeInMillis - nowMillis
        if (delay <= 0) delay += DAY_MILLIS
        return delay
    }

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(INTERVAL_HOURS, TimeUnit.HOURS)
            .setInitialDelay(initialDelayToNext2am(System.currentTimeMillis()), TimeUnit.MILLISECONDS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    /** "Backup sekarang": Worker yang sama sebagai one-time request. */
    fun runNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<AutoBackupWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            UNIQUE_NOW_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
    }
}
