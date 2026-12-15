package com.layzee.finance

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Penamaan file backup + pola + retensi 7 (rencana 19 §4.4, rencana 20 §4.2). */
class BackupNamingTest {

    @Test
    fun fileNameUsesDatedPattern() {
        val moment = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 13, 2, 0, 5)
            set(Calendar.MILLISECOND, 0)
        }
        val name = BackupFileNaming.fileName(moment.timeInMillis)
        assertEquals("Layzeefin_Backup_2026-12-13_020005.lzenc", name)
    }

    @Test
    fun isBackupFileNameMatchesOnlyPattern() {
        assertTrue(BackupFileNaming.isBackupFile("Layzeefin_Backup_2026-12-13_020005.lzenc"))
        // Ceknya longgar (awalan + akhiran saja): nama tanpa jam tetap dihitung file backup.
        assertTrue(BackupFileNaming.isBackupFile("Layzeefin_Backup_2026-12-13.lzenc"))
        assertFalse(BackupFileNaming.isBackupFile("Layzeefin_Backup_2026-12-13_020005.xlsx"))
        assertFalse(BackupFileNaming.isBackupFile("catatan.txt"))
        assertFalse(BackupFileNaming.isBackupFile(""))
    }

    @Test
    fun retentionKeepsSevenNewest() {
        val names = (1..10).map { day ->
            "Layzeefin_Backup_2026-12-%02d_020000.lzenc".format(day)
        }
        val doomed = BackupFileNaming.retentionDeleteCandidates(names)
        // Diurutkan menurun lalu 7 terbaru dipertahankan: yang dihapus urutannya menurun.
        assertEquals(
            listOf(
                "Layzeefin_Backup_2026-12-03_020000.lzenc",
                "Layzeefin_Backup_2026-12-02_020000.lzenc",
                "Layzeefin_Backup_2026-12-01_020000.lzenc"
            ),
            doomed
        )
    }

    @Test
    fun retentionKeepsAllWhenSevenOrFewer() {
        val names = (1..7).map { day ->
            "Layzeefin_Backup_2026-12-%02d_020000.lzenc".format(day)
        }
        assertTrue(BackupFileNaming.retentionDeleteCandidates(names).isEmpty())
    }

    @Test
    fun retentionNeverTouchesNonPatternFiles() {
        val names = listOf(
            "Layzeefin_Backup_2026-12-01_020000.lzenc",
            "Layzeefin_Backup_2026-12-02_020000.lzenc",
            "Layzeefin_Backup_2026-12-03_020000.lzenc",
            "Layzeefin_Backup_2026-12-04_020000.lzenc",
            "Layzeefin_Backup_2026-12-05_020000.lzenc",
            "Layzeefin_Backup_2026-12-06_020000.lzenc",
            "Layzeefin_Backup_2026-12-07_020000.lzenc",
            "Layzeefin_Backup_2026-12-08_020000.lzenc",
            "catatan-penting.txt",
            "foto.jpg"
        )
        val doomed = BackupFileNaming.retentionDeleteCandidates(names)
        assertEquals(listOf("Layzeefin_Backup_2026-12-01_020000.lzenc"), doomed)
    }

    @Test
    fun retentionSortsByNameNotInputOrder() {
        val names = listOf(
            "Layzeefin_Backup_2026-12-08_020000.lzenc",
            "Layzeefin_Backup_2026-12-01_020000.lzenc",
            "Layzeefin_Backup_2026-12-05_020000.lzenc",
            "Layzeefin_Backup_2026-12-03_020000.lzenc",
            "Layzeefin_Backup_2026-12-02_020000.lzenc",
            "Layzeefin_Backup_2026-12-04_020000.lzenc",
            "Layzeefin_Backup_2026-12-06_020000.lzenc",
            "Layzeefin_Backup_2026-12-07_020000.lzenc"
        )
        val doomed = BackupFileNaming.retentionDeleteCandidates(names)
        assertEquals(listOf("Layzeefin_Backup_2026-12-01_020000.lzenc"), doomed)
    }
}
