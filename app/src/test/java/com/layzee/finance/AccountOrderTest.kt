package com.layzee.finance

import android.app.Application
import androidx.compose.runtime.mutableStateListOf
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.layzee.finance.ui.settings.moveDraggedAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Urutan manual akun (perintah Bang 14 Des 2026): drag & drop di Kelola Akun
 * tersimpan permanen di accounts.sortOrder. Semua daftar akun (chip SUMBER
 * Home, dialog transfer, Reset Saldo) membaca query ORDER BY sortOrder yang
 * sama, jadi urutan ini yang berlaku di mana pun akun ditampilkan.
 */
@RunWith(RobolectricTestRunner::class)
class AccountOrderTest {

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
    fun accountOrder_savedViaSortOrder_returnedInManualOrder() = runBlocking {
        withContext(Dispatchers.IO) {
            val bca = Account(name = "BCA", balance = 1_000_000L, sortOrder = 0)
            val dana = Account(name = "DANA", balance = 500_000L, sortOrder = 1)
            val tunai = Account(name = "Tunai", balance = 200_000L, sortOrder = 2)
            dao.insertAccount(bca)
            dao.insertAccount(dana)
            dao.insertAccount(tunai)
            assertEquals(
                listOf("BCA", "DANA", "Tunai"),
                dao.getAllAccountsOnce().map { it.name }
            )

            // User menyeret Tunai ke atas, BCA ke tengah, DANA ke bawah
            // (persis yang dilakukan MainViewModel.reorderAccounts).
            listOf(tunai.id, bca.id, dana.id).forEachIndexed { i, id ->
                dao.updateAccountSortOrder(id, i)
            }
            val ordered = dao.getAllAccountsOnce()
            assertEquals(listOf("Tunai", "BCA", "DANA"), ordered.map { it.name })
            assertEquals(listOf(0, 1, 2), ordered.map { it.sortOrder })
            // Saldo tidak ikut berubah hanya karena urutan digeser.
            assertEquals(200_000L, ordered[0].balance)
        }
    }

    @Test
    fun moveDraggedAccount_dragDownOnePitch_swapsWithNext() {
        val list = mutableStateListOf(
            Account(name = "BCA", sortOrder = 0),
            Account(name = "DANA", sortOrder = 1),
            Account(name = "Tunai", sortOrder = 2)
        )
        val pitch = 100f
        val rest = moveDraggedAccount(list, list[0].id, pitch, pitch)
        assertEquals(listOf("DANA", "BCA", "Tunai"), list.map { it.name })
        assertEquals(0f, rest, 0.001f)
    }

    @Test
    fun moveDraggedAccount_dragUpBeyondTop_clampedAtTop() {
        val list = mutableStateListOf(
            Account(name = "BCA", sortOrder = 0),
            Account(name = "DANA", sortOrder = 1),
            Account(name = "Tunai", sortOrder = 2)
        )
        val pitch = 100f
        moveDraggedAccount(list, list[2].id, -pitch * 5, pitch)
        assertEquals(listOf("Tunai", "BCA", "DANA"), list.map { it.name })
    }
}
