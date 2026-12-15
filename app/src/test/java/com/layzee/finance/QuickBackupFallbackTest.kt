package com.layzee.finance

import org.junit.Assert.assertEquals
import org.junit.Test

/** Matriks fallback Backup Cepat (rencana 20 §4.5): 4 keadaan -> 4 aksi. */
class QuickBackupFallbackTest {

    @Test
    fun bothReadyWritesDirectly() {
        assertEquals(
            QuickBackupAction.WRITE_DIRECT,
            decideQuickBackupAction(hasPassword = true, hasFolder = true, passwordReadable = true)
        )
    }

    @Test
    fun missingFolderPicksFolderThenWrites() {
        assertEquals(
            QuickBackupAction.PICK_FOLDER,
            decideQuickBackupAction(hasPassword = true, hasFolder = false, passwordReadable = true)
        )
    }

    @Test
    fun missingPasswordFallsToManual() {
        assertEquals(
            QuickBackupAction.FALL_TO_MANUAL,
            decideQuickBackupAction(hasPassword = false, hasFolder = true, passwordReadable = true)
        )
    }

    @Test
    fun missingBothFallsToManual() {
        assertEquals(
            QuickBackupAction.FALL_TO_MANUAL,
            decideQuickBackupAction(hasPassword = false, hasFolder = false, passwordReadable = true)
        )
    }

    @Test
    fun unreadablePasswordStopsWithWarning() {
        assertEquals(
            QuickBackupAction.STOP_UNREADABLE,
            decideQuickBackupAction(hasPassword = false, hasFolder = true, passwordReadable = false)
        )
        assertEquals(
            QuickBackupAction.STOP_UNREADABLE,
            decideQuickBackupAction(hasPassword = true, hasFolder = true, passwordReadable = false)
        )
    }
}
