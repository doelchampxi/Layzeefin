package com.layzee.finance

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Jalur tulis bersama auto + cepat (rencana 19 §4.2–§4.7, rencana 20 §4.5). */
@RunWith(RobolectricTestRunner::class)
class AutoBackupRunnerTest {

    private lateinit var context: Application
    private lateinit var store: AutoBackupPasswordStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        // Injeksi prefs biasa: jalur EncryptedSharedPreferences asli (create())
        // butuh AndroidKeyStore yang tidak tersedia di Robolectric.
        val prefs = context.getSharedPreferences("test-auto-backup-pw", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        store = AutoBackupPasswordStore(prefs)
        AutoBackupPrefs.saveEnabled(context, false)
        AutoBackupPrefs.saveFolderUri(context, "")
    }

    private fun seedPasswordAndFolder() {
        store.save("test-password-123")
        AutoBackupPrefs.saveFolderUri(context, "content://test/backup")
    }

    @Test
    fun successWritesDatedFileUpdatesStatusAndDecrypts() = runBlocking {
        val dao = AppDatabase.getDatabase(context).appDao()
        withContext(Dispatchers.IO) {
            dao.insertAccount(Account(name = "BCA", balance = 1_000_000L))
        }
        val handle = InMemoryBackupFolderHandle()
        seedPasswordAndFolder()
        val outcome = AutoBackupRunner.run(
            context,
            folderResolver = { _, _ -> handle },
            passwordStore = store
        )
        assertTrue(outcome is BackupWriteOutcome.Success)
        val fileName = (outcome as BackupWriteOutcome.Success).fileName
        assertTrue(BackupFileNaming.isBackupFile(fileName))
        assertEquals(1, handle.listNames().size)
        val bytes = handle.bytes(fileName)
        assertNotNull(bytes)
        val json = CryptoUtils.decrypt(bytes!!, "test-password-123")
        assertTrue(json.contains("\"name\":\"BCA\""))
        val status = AutoBackupPrefs.load(context)
        assertTrue(status.lastSuccessMillis > 0L)
        assertEquals(fileName, status.lastFileName)
        assertNull(status.lastFailureReason)
    }

    @Test
    fun noPasswordFailsWithReason() = runBlocking {
        AutoBackupPrefs.saveFolderUri(context, "content://test/backup")
        val handle = InMemoryBackupFolderHandle()
        val outcome = AutoBackupRunner.run(
            context,
            folderResolver = { _, _ -> handle },
            passwordStore = store
        )
        assertEquals(
            BackupWriteOutcome.Failure(AutoBackupFailureReason.NO_PASSWORD),
            outcome
        )
        assertTrue(handle.listNames().isEmpty())
        assertEquals(
            AutoBackupFailureReason.NO_PASSWORD,
            AutoBackupPrefs.load(context).lastFailureReason
        )
    }

    @Test
    fun noFolderFailsWithReason() = runBlocking {
        store.save("test-password-123")
        val handle = InMemoryBackupFolderHandle()
        val outcome = AutoBackupRunner.run(
            context,
            folderResolver = { _, _ -> handle },
            passwordStore = store
        )
        assertEquals(
            BackupWriteOutcome.Failure(AutoBackupFailureReason.NO_FOLDER),
            outcome
        )
        assertTrue(handle.listNames().isEmpty())
    }

    @Test
    fun unreachableFolderFailsWithReason() = runBlocking {
        store.save("test-password-123")
        AutoBackupPrefs.saveFolderUri(context, "content://test/backup")
        val outcome = AutoBackupRunner.run(
            context,
            folderResolver = { _, _ -> null },
            passwordStore = store
        )
        assertEquals(
            BackupWriteOutcome.Failure(AutoBackupFailureReason.FOLDER_UNREACHABLE),
            outcome
        )
    }

    @Test
    fun retentionKeepsSevenAfterSuccess() = runBlocking {
        val handle = InMemoryBackupFolderHandle()
        (1..8).forEach { day ->
            handle.put("Layzeefin_Backup_2026-12-%02d_020000.lzenc".format(day), byteArrayOf(1))
        }
        seedPasswordAndFolder()
        val outcome = AutoBackupRunner.run(
            context,
            folderResolver = { _, _ -> handle },
            passwordStore = store
        )
        assertTrue(outcome is BackupWriteOutcome.Success)
        val names = handle.listNames()
        assertEquals(7, names.size)
        assertFalse(names.contains("Layzeefin_Backup_2026-12-01_020000.lzenc"))
        assertFalse(names.contains("Layzeefin_Backup_2026-12-02_020000.lzenc"))
        assertTrue(names.contains((outcome as BackupWriteOutcome.Success).fileName))
    }

    /** Handle folder dalam memori: byte disimpan saat stream ditutup. */
    private class InMemoryBackupFolderHandle : BackupFolderHandle {
        private val files = LinkedHashMap<String, ByteArray>()

        override fun listNames(): List<String> = files.keys.toList()

        override fun createFile(name: String): OutputStream? = object : ByteArrayOutputStream() {
            override fun close() {
                super.close()
                files[name] = toByteArray()
            }
        }

        override fun delete(name: String): Boolean = files.remove(name) != null

        override fun findFile(name: String): Boolean = files.containsKey(name)

        fun bytes(name: String): ByteArray? = files[name]

        fun put(name: String, bytes: ByteArray) {
            files[name] = bytes
        }
    }
}
