package com.layzee.finance

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Penyimpanan password auto backup (rencana 19 §4.3): semantik simpan/baca/hapus
 * lewat konstruktor injeksi. Jalur EncryptedSharedPreferences asli (create())
 * TIDAK diuji di sini: Robolectric tidak menyediakan AndroidKeyStore, jadi
 * MasterKey gagal dibuat — jalur itu hanya jalan di perangkat/emulator.
 */
@RunWith(RobolectricTestRunner::class)
class AutoBackupPasswordStoreTest {

    private lateinit var store: AutoBackupPasswordStore

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val prefs = context.getSharedPreferences("test-auto-backup-pw", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        store = AutoBackupPasswordStore(prefs)
    }

    @Test
    fun saveThenLoadReturnsPassword() {
        store.save("rahasia-123")
        assertEquals("rahasia-123", store.load())
    }

    @Test
    fun clearReturnsNull() {
        store.save("rahasia-123")
        store.clear()
        assertNull(store.load())
    }

    @Test
    fun loadBeforeSaveReturnsNull() {
        assertNull(store.load())
    }

    @Test
    fun saveOverwritesPreviousPassword() {
        store.save("pertama-123")
        store.save("kedua-456")
        assertEquals("kedua-456", store.load())
    }
}
