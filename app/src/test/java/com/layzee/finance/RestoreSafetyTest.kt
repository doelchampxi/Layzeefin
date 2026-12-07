package com.layzee.finance

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.google.gson.Gson
import java.io.ByteArrayInputStream
import java.util.concurrent.CountDownLatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/**
 * Restore safety (audit F3+F4): budgetStart rusak di file backup tidak boleh
 * men-crash tab Report, dan setiap restore wajib menyimpan snapshot data lama.
 */
@RunWith(RobolectricTestRunner::class)
class RestoreSafetyTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private val gson = Gson()

    private fun putBudgetPlan(
        start: String,
        amount: Long,
        duration: Int
    ) {
        context.getSharedPreferences("layzee_finance_budget_pref", Context.MODE_PRIVATE)
            .edit()
            .putString("budget_plan_start", start)
            .putLong("budget_plan_amount", amount)
            .putInt("budget_plan_duration", duration)
            .commit()
    }

    private fun backupJson(budgetStart: String?): String {
        val settings = BackupSettings(
            budgetStart = budgetStart,
            budgetAmount = 1000,
            budgetDuration = 3
        )
        val data = BackupData(0, 0, emptyList(), emptyList(), emptyList(), emptyList(), settings = settings)
        return gson.toJson(data)
    }

    /** Restore berjalan di IO + callback di Main; pompa looper sampai callback tiba. */
    private fun restoreAndAwait(
        vm: MainViewModel,
        json: String
    ): Boolean {
        val latch = CountDownLatch(1)
        var result = false
        vm.restoreFromBackupData(json) { ok ->
            result = ok
            latch.countDown()
        }
        val deadline = System.currentTimeMillis() + 20_000L
        while (latch.count > 0 && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(50)
        }
        assertTrue("restore callback tidak pernah dipanggil", latch.count == 0L)
        return result
    }

    private fun seedMarkerTransaction(note: String) {
        val dao = AppDatabase.getDatabase(context).appDao()
        // Room menolak akses DB dari thread utama (test Robolectric jalan di main thread).
        runBlocking(Dispatchers.IO) {
            dao.insertTransaction(
                Transaction(
                    date = 1L,
                    categoryName = "Food & Drink",
                    tagName = "Groceries",
                    note = note,
                    amount = 100L,
                    source = "Cash",
                    type = "Pengeluaran"
                )
            )
        }
    }

    private fun allTransactionNotes(): List<String> {
        val dao = AppDatabase.getDatabase(context).appDao()
        return runBlocking(Dispatchers.IO) { dao.getAllTransactionsOnce().map { it.note } }
    }

    @Test
    fun malformedBudgetStartInPrefsReturnsNull() {
        putBudgetPlan("x", 1000, 3)
        assertNull(BudgetHelper.getBudgetPlan(context, "2026-10"))
    }

    @Test
    fun outOfRangeMonthInPrefsReturnsNull() {
        putBudgetPlan("2026-13", 1000, 3)
        assertNull(BudgetHelper.getBudgetPlan(context, "2026-10"))
        putBudgetPlan("2026-00", 1000, 3)
        assertNull(BudgetHelper.getBudgetPlan(context, "2026-10"))
    }

    @Test
    fun shortMonthInPrefsReturnsNull() {
        putBudgetPlan("2026-1", 1000, 3)
        assertNull(BudgetHelper.getBudgetPlan(context, "2026-10"))
    }

    @Test
    fun validBudgetStartInPrefsReturnsPlan() {
        putBudgetPlan("2026-10", 1000, 3)
        val plan = BudgetHelper.getBudgetPlan(context, "2026-10")
        assertNotNull(plan)
        assertEquals(2026, plan!!.startYear)
        assertEquals(9, plan.startMonth0)
        assertEquals(1000L, plan.amount)
        assertEquals(3, plan.durationMonths)
    }

    @Test
    fun isValidYearMonthAcceptsValidRejectsMalformed() {
        assertTrue(BudgetHelper.isValidYearMonth("2026-10"))
        assertFalse(BudgetHelper.isValidYearMonth("x"))
        assertFalse(BudgetHelper.isValidYearMonth("2026-13"))
        assertFalse(BudgetHelper.isValidYearMonth("2026-00"))
        assertFalse(BudgetHelper.isValidYearMonth("2026-1"))
        assertFalse(BudgetHelper.isValidYearMonth("26-10"))
        assertFalse(BudgetHelper.isValidYearMonth(""))
    }

    @Test
    fun restoreWithMalformedBudgetStartSucceedsWithoutApplyingBudget() {
        val vm = MainViewModel(context)
        assertTrue(restoreAndAwait(vm, backupJson("x")))
        assertNull(BudgetHelper.getBudgetPlan(context, "2026-10"))
    }

    @Test
    fun restoreWithValidBudgetStartAppliesPlan() {
        val vm = MainViewModel(context)
        assertTrue(restoreAndAwait(vm, backupJson("2026-10")))
        val plan = BudgetHelper.getBudgetPlan(context, "2026-10")
        assertNotNull(plan)
        assertEquals(2026, plan!!.startYear)
        assertEquals(9, plan.startMonth0)
    }

    @Test
    fun restoreWritesSnapshotOfPreviousData() {
        seedMarkerTransaction("SEBELUM-RESTORE")
        val vm = MainViewModel(context)
        assertTrue(restoreAndAwait(vm, backupJson("2026-10")))
        assertTrue(RestoreSnapshot.hasSnapshot(context))
        val snap = RestoreSnapshot.loadJson(context)
        assertTrue(snap != null && snap.contains("SEBELUM-RESTORE"))
    }

    @Test
    fun restoreFromSnapshotUndoesRestore() {
        seedMarkerTransaction("DATA-ASLI")
        val vm = MainViewModel(context)
        assertTrue(restoreAndAwait(vm, backupJson("2026-10")))
        assertFalse(allTransactionNotes().contains("DATA-ASLI"))
        val snap = RestoreSnapshot.loadJson(context)
        assertNotNull(snap)
        assertTrue(restoreAndAwait(vm, snap!!))
        assertTrue(allTransactionNotes().contains("DATA-ASLI"))
    }

    @Test
    fun snapshotRoundTrip() {
        assertFalse(RestoreSnapshot.hasSnapshot(context))
        assertTrue(RestoreSnapshot.save(context, "{\"tanda\":\"isi\"}"))
        assertTrue(RestoreSnapshot.hasSnapshot(context))
        assertEquals("{\"tanda\":\"isi\"}", RestoreSnapshot.loadJson(context))
        RestoreSnapshot.clear(context)
        assertFalse(RestoreSnapshot.hasSnapshot(context))
        assertNull(RestoreSnapshot.loadJson(context))
    }

    @Test
    fun readCappedBytesReturnsFullContentUnderCap() {
        val data = ByteArray(100) { it.toByte() }
        val out = readCappedBytes(ByteArrayInputStream(data), 1000)
        assertNotNull(out)
        assertEquals(100, out!!.size)
    }

    @Test
    fun readCappedBytesReturnsNullOverCap() {
        val data = ByteArray(100) { it.toByte() }
        assertNull(readCappedBytes(ByteArrayInputStream(data), 50))
    }

    @Test
    fun maxRestoreBytesIs20Mb() {
        assertEquals(20 * 1024 * 1024, MAX_RESTORE_BYTES)
    }
}
