package com.layzee.finance

import android.util.Log
import java.io.IOException

/** Hasil satu penulisan file backup. */
sealed interface BackupWriteOutcome {
    data class Success(val fileName: String) : BackupWriteOutcome
    data class Failure(val reason: AutoBackupFailureReason) : BackupWriteOutcome
}

/**
 * Penulis file backup ke folder (rencana 19 §4.5–§4.6, dipakai ulang
 * rencana 20 §4.5 tanpa perubahan): nama bertanggal, sufiks bila
 * tabrakan, hapus file setengah tertulis saat gagal, lalu retensi 7.
 * Bekerja di atas [BackupFolderHandle] supaya bisa diuji tanpa SAF.
 */
object BackupWriter {

    fun writeBytes(
        handle: BackupFolderHandle,
        bytes: ByteArray,
        nowMillis: Long = System.currentTimeMillis()
    ): BackupWriteOutcome {
        val fileName = uniqueName(handle, BackupFileNaming.fileName(nowMillis))
        val stream = try {
            handle.createFile(fileName)
        } catch (e: IOException) {
            Log.w("BackupWriter", "Buat file backup gagal", e)
            null
        } catch (e: SecurityException) {
            Log.w("BackupWriter", "Buat file backup gagal", e)
            null
        } catch (e: IllegalArgumentException) {
            Log.w("BackupWriter", "Buat file backup gagal", e)
            null
        } catch (e: IllegalStateException) {
            Log.w("BackupWriter", "Buat file backup gagal", e)
            null
        } ?: return BackupWriteOutcome.Failure(AutoBackupFailureReason.WRITE_FAILED)
        return try {
            stream.use { it.write(bytes) }
            applyRetention(handle)
            BackupWriteOutcome.Success(fileName)
        } catch (e: IOException) {
            Log.w("BackupWriter", "Tulis backup gagal, file setengah tertulis dihapus", e)
            deleteHalfWritten(handle, fileName)
            BackupWriteOutcome.Failure(AutoBackupFailureReason.WRITE_FAILED)
        } catch (e: SecurityException) {
            Log.w("BackupWriter", "Tulis backup gagal, file setengah tertulis dihapus", e)
            deleteHalfWritten(handle, fileName)
            BackupWriteOutcome.Failure(AutoBackupFailureReason.WRITE_FAILED)
        }
    }

    private fun deleteHalfWritten(handle: BackupFolderHandle, fileName: String) {
        try {
            handle.delete(fileName)
        } catch (e: SecurityException) {
            Log.w("BackupWriter", "Hapus file setengah tertulis gagal", e)
        } catch (e: IllegalStateException) {
            Log.w("BackupWriter", "Hapus file setengah tertulis gagal", e)
        }
    }

    /** Nama unik: sufiks _1, _2, ... bila nama bertanggal sudah ada (detik sama). */
    private fun uniqueName(handle: BackupFolderHandle, baseName: String): String {
        if (!handle.findFile(baseName)) return baseName
        var suffix = 1
        while (true) {
            val candidate = baseName.removeSuffix(BackupFileNaming.FILE_SUFFIX) +
                "_$suffix" + BackupFileNaming.FILE_SUFFIX
            if (!handle.findFile(candidate)) return candidate
            suffix++
        }
    }

    /** Retensi: hapus file berpola di luar 7 terbaru; file lain tidak pernah disentuh. */
    private fun applyRetention(handle: BackupFolderHandle) {
        val toDelete = try {
            BackupFileNaming.retentionDeleteCandidates(handle.listNames())
        } catch (e: IllegalArgumentException) {
            Log.w("BackupWriter", "Hitung retensi gagal", e)
            return
        }
        toDelete.forEach { name ->
            try {
                handle.delete(name)
            } catch (e: SecurityException) {
                Log.w("BackupWriter", "Hapus file lama gagal: $name", e)
            } catch (e: IllegalStateException) {
                Log.w("BackupWriter", "Hapus file lama gagal: $name", e)
            }
        }
    }
}
