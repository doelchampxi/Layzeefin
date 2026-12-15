package com.layzee.finance

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/**
 * Worker auto backup (rencana 19 §4.2): menjalankan jalur tulis yang sama
 * dengan backup manual + Backup Cepat, lalu sukses/gagal. TIDAK retry
 * dalam hari yang sama — run berikutnya sudah dijadwalkan besok.
 */
class AutoBackupWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val outcome = AutoBackupRunner.run(applicationContext, notifyOnFailure = true)
        return when (outcome) {
            is BackupWriteOutcome.Success -> Result.success()

            is BackupWriteOutcome.Failure -> {
                Log.w("AutoBackupWorker", "Auto backup gagal: ${outcome.reason}")
                Result.failure()
            }
        }
    }
}
