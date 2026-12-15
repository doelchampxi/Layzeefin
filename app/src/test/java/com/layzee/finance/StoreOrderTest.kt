package com.layzee.finance

import android.app.Application
import androidx.compose.runtime.mutableStateListOf
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.layzee.finance.ui.settings.StoreNameError
import com.layzee.finance.ui.settings.moveDraggedStore
import com.layzee.finance.ui.settings.validateNewStoreName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Kelola Toko (perintah Bang 14 Des 2026): tambah toko dengan validasi,
 * urutan manual drag & drop tersimpan permanen (kolom stores.sortOrder),
 * dan migrasi database 7 -> 8 yang aman untuk user rilis 1.7.
 */
@RunWith(RobolectricTestRunner::class)
class StoreOrderTest {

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

    private fun tx(store: String) = Transaction(
        date = 1_767_000_000_000L,
        categoryName = "Makanan",
        tagName = "Makan Siang",
        note = "uji toko",
        amount = 10_000L,
        source = "BCA",
        type = "Pengeluaran",
        store = store
    )

    // --- Validasi nama toko baru ---

    @Test
    fun validate_emptyAndBlank_rejected() {
        assertEquals(StoreNameError.EMPTY, validateNewStoreName("", listOf("Indomaret")))
        assertEquals(StoreNameError.EMPTY, validateNewStoreName("   ", listOf("Indomaret")))
    }

    @Test
    fun validate_duplicateCaseInsensitive_rejected() {
        val existing = listOf("Indomaret", "Warung Kopi")
        assertEquals(StoreNameError.DUPLICATE, validateNewStoreName("Indomaret", existing))
        assertEquals(StoreNameError.DUPLICATE, validateNewStoreName("indomaret", existing))
        assertEquals(StoreNameError.DUPLICATE, validateNewStoreName("  WARUNG KOPI ", existing))
    }

    @Test
    fun validate_newName_accepted() {
        assertNull(validateNewStoreName("Alfamart", listOf("Indomaret")))
        assertNull(validateNewStoreName("  Alfamart  ", emptyList()))
    }

    // --- Urutan daftar Kelola Toko ---

    @Test
    fun storeCounts_withoutManualOrder_sortedByCountDesc() = runBlocking {
        withContext(Dispatchers.IO) {
            dao.insertStore(Store("Indomaret", 100L))
            repeat(3) { dao.insertTransaction(tx("Indomaret")) }
            repeat(2) { dao.insertTransaction(tx("Alfamart")) }
            dao.insertTransaction(tx("Shopee"))
            val names = dao.getStoreCounts().map { it.store }
            assertEquals(listOf("Indomaret", "Alfamart", "Shopee"), names)
        }
    }

    @Test
    fun saveStoreOrder_materializesHistoryOnlyStore_andPersistsOrder() = runBlocking {
        withContext(Dispatchers.IO) {
            dao.insertStore(Store("Indomaret", 100L))
            repeat(3) { dao.insertTransaction(tx("Indomaret")) }
            // Alfamart hanya ada di riwayat transaksi, belum di tabel stores.
            repeat(2) { dao.insertTransaction(tx("Alfamart")) }
            dao.insertTransaction(tx("Shopee"))
            assertNull(dao.getStore("Alfamart"))

            // User menyeret Shopee ke atas, Alfamart tengah, Indomaret bawah.
            dao.saveStoreOrder(listOf("Shopee", "Alfamart", "Indomaret"))

            // Toko riwayat termaterialisasi dengan posisinya.
            assertNotNull(dao.getStore("Alfamart"))
            assertEquals(1, dao.getStore("Alfamart")!!.sortOrder)
            // Urutan manual menang atas jumlah pemakaian.
            val counts = dao.getStoreCounts()
            assertEquals(listOf("Shopee", "Alfamart", "Indomaret"), counts.map { it.store })
            assertEquals(listOf(0, 1, 2), counts.map { it.sortOrder })
            // lastUsed toko lama tidak disentuh materialisasi.
            assertEquals(100L, dao.getStore("Indomaret")!!.lastUsed)
        }
    }

    @Test
    fun insertStoreAtEnd_withoutManualOrder_staysUnordered() = runBlocking {
        withContext(Dispatchers.IO) {
            repeat(2) { dao.insertTransaction(tx("Indomaret")) }
            dao.insertStoreAtEnd("Toko Baru", 500L)
            assertEquals(-1, dao.getStore("Toko Baru")!!.sortOrder)
            // Belum ada urutan manual: daftar tetap urut jumlah pemakaian,
            // toko baru (0x) di bawah.
            assertEquals(
                listOf("Indomaret", "Toko Baru"),
                dao.getStoreCounts().map { it.store }
            )
        }
    }

    @Test
    fun insertStoreAtEnd_withManualOrder_appendedAtEnd() = runBlocking {
        withContext(Dispatchers.IO) {
            dao.saveStoreOrder(listOf("Shopee", "Indomaret"))
            dao.insertStoreAtEnd("Toko Baru", 500L)
            assertEquals(2, dao.getStore("Toko Baru")!!.sortOrder)
            assertEquals(
                listOf("Shopee", "Indomaret", "Toko Baru"),
                dao.getStoreCounts().map { it.store }
            )
        }
    }

    // --- Logika geser long-press drag (tanpa ikon handle) ---

    @Test
    fun moveDraggedStore_dragDownOnePitch_swapsWithNext() {
        val list = mutableStateListOf(
            StoreCount("Indomaret", 3),
            StoreCount("Alfamart", 2),
            StoreCount("Shopee", 1)
        )
        val pitch = 100f
        // Seret Indomaret turun sejauh satu pitch penuh.
        val rest = moveDraggedStore(list, "Indomaret", pitch, pitch)
        assertEquals(listOf("Alfamart", "Indomaret", "Shopee"), list.map { it.store })
        assertEquals(0f, rest, 0.001f)
    }

    @Test
    fun moveDraggedStore_smallDrag_noSwapYet() {
        val list = mutableStateListOf(
            StoreCount("Indomaret", 3),
            StoreCount("Alfamart", 2)
        )
        val pitch = 100f
        // Geser kurang dari setengah pitch: urutan belum berubah.
        val rest = moveDraggedStore(list, "Indomaret", pitch * 0.4f, pitch)
        assertEquals(listOf("Indomaret", "Alfamart"), list.map { it.store })
        assertEquals(pitch * 0.4f, rest, 0.001f)
    }

    @Test
    fun moveDraggedStore_dragUpBeyondTop_clampedAtTop() {
        val list = mutableStateListOf(
            StoreCount("Indomaret", 3),
            StoreCount("Alfamart", 2),
            StoreCount("Shopee", 1)
        )
        val pitch = 100f
        moveDraggedStore(list, "Shopee", -pitch * 5, pitch)
        assertEquals(listOf("Shopee", "Indomaret", "Alfamart"), list.map { it.store })
    }

    // --- Migrasi 7 -> 8 ---

    @Test
    fun migration7to8_addsSortOrderColumn_keepsExistingStores() {
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(7) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    // Skema stores persis versi 7 (MIGRATION_4_5).
                    db.execSQL(
                        "CREATE TABLE stores (name TEXT NOT NULL PRIMARY KEY, " +
                            "lastUsed INTEGER NOT NULL DEFAULT 0)"
                    )
                    db.execSQL(
                        "INSERT INTO stores (name, lastUsed) VALUES " +
                            "('Indomaret', 111), ('Alfamart', 222)"
                    )
                }

                override fun onUpgrade(
                    db: SupportSQLiteDatabase,
                    oldVersion: Int,
                    newVersion: Int
                ) = Unit
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val sqlite = helper.writableDatabase
        try {
            MIGRATION_7_8.migrate(sqlite)

            // Kolom sortOrder ada: INTEGER NOT NULL DEFAULT -1.
            val columns = mutableMapOf<String, Triple<String, Int, String?>>()
            sqlite.query("PRAGMA table_info(stores)").use { cursor ->
                while (cursor.moveToNext()) {
                    columns[cursor.getString(1)] = Triple(
                        cursor.getString(2),
                        cursor.getInt(3),
                        cursor.getString(4)
                    )
                }
            }
            assertEquals(setOf("name", "lastUsed", "sortOrder"), columns.keys)
            assertEquals(Triple("INTEGER", 1, "-1"), columns["sortOrder"])

            // Data lama utuh, sortOrder terisi -1 (belum diurutkan manual).
            sqlite.query("SELECT name, lastUsed, sortOrder FROM stores ORDER BY name").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Alfamart", c.getString(0))
                assertEquals(222L, c.getLong(1))
                assertEquals(-1, c.getInt(2))
                assertTrue(c.moveToNext())
                assertEquals("Indomaret", c.getString(0))
                assertEquals(111L, c.getLong(1))
                assertEquals(-1, c.getInt(2))
            }
        } finally {
            helper.close()
        }
    }
}
