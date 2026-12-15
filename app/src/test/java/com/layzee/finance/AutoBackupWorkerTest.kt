package com.layzee.finance

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Worker auto backup (rencana 19 §4.2): tanpa password -> failure, tanpa retry. */
@RunWith(RobolectricTestRunner::class)
class AutoBackupWorkerTest {

    @Test
    fun noPasswordReturnsFailure() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val worker = TestListenableWorkerBuilder<AutoBackupWorker>(context).build()
        val result = runBlocking { worker.doWork() }
        assertEquals(ListenableWorker.Result.failure(), result)
        // Alasan gagalnya terkait password; di Robolectric persisnya
        // PASSWORD_UNREADABLE (AndroidKeyStore tidak tersedia, create() melempar),
        // di perangkat dengan Keystore jalan alasannya NO_PASSWORD.
        val reason = AutoBackupPrefs.load(context).lastFailureReason
        assertTrue(
            reason == AutoBackupFailureReason.NO_PASSWORD ||
                reason == AutoBackupFailureReason.PASSWORD_UNREADABLE
        )
    }
}
