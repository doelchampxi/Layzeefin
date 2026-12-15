package com.layzee.finance

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Perakit JSON backup (rencana 19 §4.3): JSON-nya memuat semua data yang
 * dimasukkan, dan deterministik (dua kali bangun = hasil sama).
 *
 * Catatan: MainViewModel.generateBackupData() hanyalah delegasi satu baris ke
 * BackupDataBuilder.build() — kesamaan jalur kode dijamin konstruksi itu dan
 * tidak diuji di sini, karena membangun MainViewModel di JVM yang sama
 * meracuni inisialisasi bridge Paparazzi (test screenshot gagal massal).
 * Test ini memakai database in-memory supaya tidak menyentuh singleton.
 */
@RunWith(RobolectricTestRunner::class)
class BackupDataBuilderTest {

    private lateinit var context: Application
    private lateinit var db: AppDatabase
    private lateinit var dao: AppDao

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        dao = db.appDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun builderContainsAllInsertedData() = runBlocking {
        // Room melarang akses database di main thread: tulis lewat IO.
        withContext(Dispatchers.IO) {
            dao.insertAccount(Account(name = "BCA", balance = 1_000_000L))
            dao.insertCategory(CategoryConfig(name = "Makanan", type = "Pengeluaran", tags = emptyList()))
            dao.insertTransaction(
                Transaction(
                    date = 1_767_000_000_000L,
                    categoryName = "Makanan",
                    tagName = "Makan Siang",
                    note = "uji builder",
                    amount = 50_000L,
                    source = "BCA",
                    type = "Pengeluaran"
                )
            )
        }
        val json = BackupDataBuilder.build(dao, context)
        assertTrue(json.contains("\"name\":\"BCA\""))
        assertTrue(json.contains("\"categoryName\":\"Makanan\""))
        assertTrue(json.contains("50000"))
        // Deterministik: bangun kedua kalinya harus identik.
        assertEquals(json, BackupDataBuilder.build(dao, context))
    }
}
