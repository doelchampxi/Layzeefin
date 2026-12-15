package com.layzee.finance

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Penamaan + retensi file backup (rencana 19 §4.5–§4.6).
 * Fungsi murni (tanpa Android), supaya bisa diuji unit tanpa Robolectric.
 */
object BackupFileNaming {
    const val FILE_PREFIX = "Layzeefin_Backup_"
    const val FILE_SUFFIX = ".lzenc"
    const val RETENTION_COUNT = 7
    private const val FILE_DATE_PATTERN = "yyyy-MM-dd_HHmmss"

    /** Nama file baru bertanggal, mis. `Layzeefin_Backup_2026-12-13_020015.lzenc`. */
    fun fileName(nowMillis: Long): String {
        val stamp = SimpleDateFormat(FILE_DATE_PATTERN, Locale.US).format(Date(nowMillis))
        return FILE_PREFIX + stamp + FILE_SUFFIX
    }

    /** Hanya nama berpola backup yang dihitung retensi; file lain tidak pernah disentuh. */
    fun isBackupFile(name: String): Boolean = name.startsWith(FILE_PREFIX) && name.endsWith(FILE_SUFFIX)

    /**
     * Nama-nama yang HARUS dihapus dari daftar file di folder: hanya yang
     * berpola backup, di luar 7 terbaru. Urutan alfabet = kronologis,
     * jadi yang terbaru adalah 7 pertama sesudah diurutkan menurun.
     */
    fun retentionDeleteCandidates(names: List<String>): List<String> {
        val backups = names.filter(::isBackupFile).sortedDescending()
        return if (backups.size <= RETENTION_COUNT) emptyList() else backups.drop(RETENTION_COUNT)
    }
}
