package com.layzee.finance

import android.content.Context
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Perakit JSON backup (rencana 19 §4.3, dipakai bersama rencana 20).
 *
 * Dipindah dari `MainViewModel.generateBackupData()`: fungsi ini mandiri —
 * membaca SEMUA data dari DAO + helper konteks, bukan dari StateFlow
 * ViewModel — supaya Worker (tanpa ViewModel) dan tombol Backup Cepat
 * memakai SATU jalur kode yang sama dengan backup manual. Bila format
 * `BackupData` berubah, ketiganya ikut berubah bersama.
 *
 * Semua pembacaan DAO berjalan di `Dispatchers.IO`, termasuk
 * `getAllStores()` yang dulu sempat terpanggil di luar `withContext`.
 */
object BackupDataBuilder {
    private val gson = Gson()

    suspend fun build(dao: AppDao, context: Context): String = withContext(Dispatchers.IO) {
        val accs = dao.getAllAccountsOnce()
        // Kompatibilitas baca: file lama hanya kenal atmBalance/cashBalance.
        val atmBal = accs.find { it.name == "ATM" }?.balance ?: 0L
        val cashBal = accs.find { it.name == "Cash" }?.balance
            ?: accs.find { it.name == "Tunai" }?.balance ?: 0L
        val txs = dao.getAllTransactionsOnce()
        val cats = dao.getAllCategoriesOnce()
        val savs = dao.getAllSavingsOnce()
        val dbs = dao.getAllDebtsOnce()
        val stores = dao.getAllStores()
        val pays = dao.getAllDebtPaymentsOnce()
        val deps = dao.getAllSavingDepositsOnce()
        val inst = dao.getAllCardInstallmentsOnce()
        val plan = BudgetHelper.getBudgetPlan(context)
        val settings = BackupSettings(
            language = LocaleHelper.getLanguage(context),
            currency = CurrencyHelper.getCode(context),
            theme = ThemeHelper.getTheme(context),
            budgetStart = plan?.let { "%04d-%02d".format(it.startYear, it.startMonth0 + 1) },
            budgetAmount = plan?.amount ?: 0,
            budgetDuration = plan?.durationMonths ?: 0
        )
        gson.toJson(
            BackupData(
                atmBalance = atmBal,
                cashBalance = cashBal,
                transactions = txs,
                categoryList = cats,
                savings = savs,
                debts = dbs,
                accounts = accs,
                stores = stores,
                debtPayments = pays,
                savingDeposits = deps,
                cardInstallments = inst,
                settings = settings
            )
        )
    }
}
