package com.layzee.finance

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import java.util.*
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** BackupData v10: accounts ikut tersimpan. atmBalance/cashBalance dipertahankan (diisi dari
 *  akun ATM/Tunai) agar file tetap bisa dibaca aplikasi versi lama. */
data class BackupData(val atmBalance: Long, val cashBalance: Long, val transactions: List<Transaction>, val categoryList: List<CategoryConfig>, val savings: List<SavingTarget>, val debts: List<Debt>, val accounts: List<Account>? = null, val stores: List<Store>? = null, val debtPayments: List<DebtPayment>? = null, val savingDeposits: List<SavingDeposit>? = null, val cardInstallments: List<CardInstallment>? = null, val settings: BackupSettings? = null)

/** Pengaturan ikut ter-backup: bahasa, mata uang, tema, budget. PIN kunci TIDAK pernah diekspor. */
data class BackupSettings(val language: String = "system", val currency: String = "USD", val theme: String = "system", val budgetStart: String? = null, val budgetAmount: Long = 0, val budgetDuration: Int = 0)

/** Kategori default fresh install (Inggris universal). Dipakai seeder + Reset Data. */
fun defaultCategoryConfigs() = listOf(
    CategoryConfig(name = "Bills & Utilities", type = "Pengeluaran", iconKey = "receipt", tags = listOf(Tag(name = "Electricity", sortOrder = 0), Tag(name = "Internet", sortOrder = 1), Tag(name = "Water", sortOrder = 2), Tag(name = "Phone", sortOrder = 3)), sortOrder = 0),
    CategoryConfig(name = "Food & Drink", type = "Pengeluaran", iconKey = "restaurant", tags = listOf(Tag(name = "Groceries", sortOrder = 0), Tag(name = "Dining Out", sortOrder = 1), Tag(name = "Coffee", sortOrder = 2)), sortOrder = 1),
    CategoryConfig(name = "Transport", type = "Pengeluaran", iconKey = "directions_car", tags = listOf(Tag(name = "Fuel", sortOrder = 0), Tag(name = "Parking", sortOrder = 1), Tag(name = "Public Transport", sortOrder = 2)), sortOrder = 2),
    CategoryConfig(name = "Shopping", type = "Pengeluaran", iconKey = "shopping_bag", tags = listOf(Tag(name = "Clothes", sortOrder = 0), Tag(name = "Electronics", sortOrder = 1), Tag(name = "Household", sortOrder = 2)), sortOrder = 3),
    CategoryConfig(name = "Health", type = "Pengeluaran", iconKey = "medical_services", tags = listOf(Tag(name = "Pharmacy", sortOrder = 0), Tag(name = "Doctor", sortOrder = 1), Tag(name = "Fitness", sortOrder = 2)), sortOrder = 4),
    CategoryConfig(name = "Entertainment", type = "Pengeluaran", iconKey = "movie", tags = listOf(Tag(name = "Movies", sortOrder = 0), Tag(name = "Games", sortOrder = 1), Tag(name = "Hobbies", sortOrder = 2)), sortOrder = 5),
    CategoryConfig(name = "Others", type = "Pengeluaran", iconKey = "label", tags = listOf(Tag(name = "Gifts", sortOrder = 0), Tag(name = "Donation", sortOrder = 1)), sortOrder = 6),
    CategoryConfig(name = "Income", type = "Pemasukan", iconKey = "attach_money", tags = listOf(Tag(name = "Salary", sortOrder = 0), Tag(name = "Bonus", sortOrder = 1), Tag(name = "Other", sortOrder = 2)), sortOrder = 7)
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = AppDatabase.getDatabase(application).appDao()
    private val gson = Gson()

    /** Daftar akun dompet (satu-satunya sumber balance). */
    val accounts = mutableStateListOf<Account>()

    /** Total saldo semua akun (reaktif untuk UI). */
    // Total saldo = uang pegangan saja: hanya akun BIASA.
    // Akun KARTU_KREDIT & PAYLATER dikeluarkan; saldo minusnya tidak menarik total turun
    // saat belanja, total baru bergerak saat tagihan dibayar dari akun biasa (page Utang).
    val totalBalance by derivedStateOf { accounts.filter { it.kind == "BIASA" }.sumOf { it.balance } }

    /** Akun terpilih di form Home. */
    var selectedAccountId by mutableStateOf<String?>(null)

    // REFACTOR: tidak ada lagi list transaksi global di memori.
    // Layar query per-periode via transactionsBetween(); export/backup pakai getAllTransactionsOnce().
    fun transactionsBetween(start: Long, end: Long): Flow<List<Transaction>> = dao.getTransactionsBetween(start, end)
    suspend fun getAllTransactionsOnce(): List<Transaction> = withContext(Dispatchers.IO) { dao.getAllTransactionsOnce() }

    val categoryList = mutableStateListOf<CategoryConfig>()
    val savings = mutableStateListOf<SavingTarget>()
    val debts = mutableStateListOf<Debt>()

    /** Rencana cicilan kartu kredit aktif & selesai. */
    val cardInstallments = mutableStateListOf<CardInstallment>()

    init {
        // Migrasi sekali jalan: betulkan typo kategori lama (tidak merusak data)
        viewModelScope.launch(Dispatchers.IO) {
            dao.fixTypoCategory()
            dao.fixTypoTransactions()
        }
        viewModelScope.launch {
            dao.getAllAccounts().collect { list ->
                if (list.isEmpty()) {
                    // Install baru: 1 akun saja, saldo 0 — user menambah sendiri sesuai kebutuhan
                    viewModelScope.launch(Dispatchers.IO) {
                        dao.insertAccount(Account(name = "Cash", balance = 0L, sortOrder = 0))
                    }
                } else {
                    accounts.clear()
                    accounts.addAll(list)
                    if (selectedAccountId == null || accounts.none { it.id == selectedAccountId }) {
                        selectedAccountId = list.first().id
                    }
                }
            }
        }
        // Kategori default HANYA ditanam sekali saat fresh install (flag), bukan tiap list kosong.
        // User boleh mengosongkan semua kategori — aplikasi aman (tombol simpan menolak bila kategori null).
        val catPrefs = application.getSharedPreferences("layzee_finance_cat_prefs", Context.MODE_PRIVATE)
        // Penjaga agar seeder kategori tidak jalan ganda (balapan hapus-semua vs seeder)
        val seedingCats = AtomicBoolean(false)
        viewModelScope.launch {
            dao.getAllCategories().collect { list ->
                if (list.isEmpty() && !catPrefs.getBoolean("cats_seeded", false)) {
                    // Seed atomik 1 transaksi: Flow emisi 1x berisi 8 kategori — tanpa rentetan
                    // clear/addAll beruntun yang sempat bikin force close saat semua kategori dihapus
                    if (seedingCats.compareAndSet(false, true)) {
                        viewModelScope.launch(Dispatchers.IO) {
                            try {
                                // Default universal berbahasa Inggris (bahasa utama aplikasi)
                                dao.seedCategories(defaultCategoryConfigs())
                                catPrefs.edit().putBoolean("cats_seeded", true).apply()
                            } finally {
                                seedingCats.set(false)
                            }
                        }
                    }
                } else {
                    // Pernah punya kategori = sudah lewat fase fresh install; jangan pernah seed otomatis lagi
                    if (!catPrefs.getBoolean("cats_seeded", false)) catPrefs.edit().putBoolean("cats_seeded", true).apply()
                    categoryList.clear()
                    categoryList.addAll(list)
                }
            }
        }
        viewModelScope.launch {
            dao.getAllSavings().collect { list ->
                savings.clear()
                savings.addAll(list)
            }
        }
        viewModelScope.launch {
            dao.getAllDebts().collect { list ->
                debts.clear()
                debts.addAll(list)
            }
        }
        viewModelScope.launch {
            dao.getAllCardInstallments().collect { list ->
                cardInstallments.clear()
                cardInstallments.addAll(list)
            }
        }
    }

    fun addTransaction(tx: Transaction) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.insertTransaction(tx)
            // Toko ikut tersimpan permanen saat transaksi disimpan
            if (tx.store.isNotBlank()) {
                dao.insertStore(Store(tx.store.trim(), System.currentTimeMillis()))
                dao.touchStore(tx.store.trim(), System.currentTimeMillis())
            }
        }
    }
    fun addCategory(cat: CategoryConfig) {
        viewModelScope.launch(Dispatchers.IO) {
            val fixedTags = cat.tags.mapIndexed { i, t -> t.copy(sortOrder = i) }
            if (dao.getCategoryById(cat.id) == null) {
                // Kategori baru: taruh di urutan paling bawah
                dao.insertCategory(cat.copy(sortOrder = dao.getMaxCategorySortOrder() + 1, tags = fixedTags))
            } else {
                // Edit: pertahankan sortOrder kategori, samakan sortOrder tag dengan posisi di daftar
                dao.insertCategory(cat.copy(tags = fixedTags))
            }
        }
    }
    fun deleteCategory(cat: CategoryConfig) {
        viewModelScope.launch(Dispatchers.IO) { dao.deleteCategory(cat) }
    }

    /** Drag & drop: simpan urutan baru kategori dalam satu tab (tipe). Flow getAllCategories me-refresh UI otomatis. */
    fun reorderCategories(type: String, orderedIds: List<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            val ordered = orderedIds.mapNotNull { id -> categoryList.find { it.id == id } }
            val others = categoryList.filter { it.type != type }.sortedBy { it.sortOrder }
            val combined = if (type == "Pengeluaran") ordered + others else others + ordered
            combined.forEachIndexed { i, cat -> dao.updateCategorySortOrder(cat.id, i) }
        }
    }

    /**
     * Drag & drop Kelola Akun: simpan urutan manual akun (posisi = indeks).
     * Semua daftar akun (chip SUMBER Home, dialog transfer, Reset Saldo, dll.)
     * membaca Flow getAllAccounts yang ORDER BY sortOrder, jadi satu urutan
     * ini berlaku konsisten di mana pun akun ditampilkan.
     */
    fun reorderAccounts(orderedIds: List<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            orderedIds.forEachIndexed { i, id -> dao.updateAccountSortOrder(id, i) }
        }
    }
    fun addSaving(sav: SavingTarget) {
        viewModelScope.launch(Dispatchers.IO) { dao.insertSaving(sav) }
    }
    fun deleteSaving(sav: SavingTarget) {
        viewModelScope.launch(Dispatchers.IO) { dao.deleteSaving(sav) }
    }

    /** Kembalikan data yang dihapus (tombol URUNGKAN): insert ulang TANPA efek saldo. */
    fun restoreSaving(sav: SavingTarget) {
        viewModelScope.launch(Dispatchers.IO) { dao.insertSaving(sav) }
    }
    fun addDebt(debt: Debt) {
        viewModelScope.launch(Dispatchers.IO) { dao.insertDebt(debt) }
    }
    fun deleteDebt(debt: Debt) {
        viewModelScope.launch(Dispatchers.IO) { dao.deleteDebt(debt) }
    }

    /** Kembalikan data yang dihapus (tombol URUNGKAN): insert ulang TANPA efek saldo. */
    fun restoreDebt(debt: Debt) {
        viewModelScope.launch(Dispatchers.IO) { dao.insertDebt(debt) }
    }

    /** Koreksi saldo per-akun: buat transaksi penyesuaian + set saldo langsung. */
    fun forceUpdateBalances(newBalances: Map<String, Long>) {
        viewModelScope.launch(Dispatchers.IO) {
            newBalances.forEach { (id, newBal) ->
                val acc = dao.getAccountById(id) ?: return@forEach
                val diff = newBal - acc.balance
                if (diff != 0L) {
                    val type = if (diff > 0) "Pemasukan" else "Pengeluaran"
                    val note = "Koreksi Saldo ${acc.name} (" + (if (diff > 0) "Naik" else "Turun") + ")"
                    dao.insertTransaction(Transaction(date = System.currentTimeMillis(), categoryName = "Lain-lain", tagName = "Penyesuaian Saldo", note = note, amount = kotlin.math.abs(diff), source = acc.name, accountId = id, type = type))
                    dao.updateAccountBalance(id, newBal)
                }
            }
        }
    }
    fun deleteTransaction(tx: Transaction) {
        val total = tx.amount
        // Balikkan efek saldo via accountId (accountId kosong = Paylater -> skip, perilaku lama dipertahankan)
        if (tx.accountId.isNotBlank()) {
            when (tx.type) {
                "Pemasukan" -> adjustAccountBalance(tx.accountId, -total)

                "Pengeluaran" -> adjustAccountBalance(tx.accountId, total)

                "Mutasi" -> {
                    val (fromId, toId) = mutasiAccountIds(tx.note)
                    if (fromId != null) adjustAccountBalance(fromId, total)
                    if (toId != null) adjustAccountBalance(toId, -total)
                }
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            if (tx.categoryName == "Tabungan" || tx.categoryName == "Savings") {
                val target = savings.find { it.name == tx.tagName }
                if (target != null) {
                    // FIX: branch "Mutasi/Tabungan" yang mati sudah dihapus — tipe itu tidak pernah dibuat
                    val isIsi = tx.type == "Pengeluaran"
                    dao.insertSaving(target.copy(currentAmount = target.currentAmount + (if (isIsi) -total else total)))
                }
            } else if (tx.categoryName == "Lain-lain" && tx.tagName == "Hutang/Piutang") {
                val dName = if (tx.source.startsWith("Paylater: ")) tx.source.removePrefix("Paylater: ") else tx.note.substringAfter(": ").trim()
                val target = debts.find { it.name == dName }
                if (target != null) {
                    var newTotalAmt = target.totalAmount
                    var newRemAmt = target.remainingAmount
                    if (tx.note.startsWith("Pembayaran") || tx.note.startsWith("Pelunasan")) {
                        newRemAmt += total
                    } else if (tx.note.startsWith("Terima Hutang") || tx.note.startsWith("Beri Piutang") || tx.note.startsWith("Pencairan Paylater")) {
                        newTotalAmt -= total
                        newRemAmt -= total
                    }
                    dao.insertDebt(target.copy(totalAmount = newTotalAmt, remainingAmount = newRemAmt))
                }
            }
            // Transaksi pembelian cicilan kartu dihapus -> rencananya ikut gugur (batas v1)
            dao.getAllCardInstallmentsOnce().filter { it.purchaseTxId == tx.id }.forEach { dao.deleteCardInstallment(it) }
            dao.deleteTransaction(tx)
        }
    }

    fun editNormalTransaction(oldTx: Transaction, newAmt: Long, newSrc: String, newNote: String, newDate: Long): Boolean {
        val oldTotal = oldTx.amount
        val newTotal = newAmt
        // Hitung delta per akun dulu di memori (tanpa menulis), lalu validasi kecukupan
        val deltas = mutableMapOf<String, Long>()
        fun addDelta(id: String?, d: Long) {
            if (!id.isNullOrBlank() && d != 0L) deltas[id] = (deltas[id] ?: 0L) + d
        }

        // Balikkan transaksi lama (accountId kosong = Paylater -> skip)
        if (oldTx.accountId.isNotBlank()) {
            when (oldTx.type) {
                "Pemasukan" -> addDelta(oldTx.accountId, -oldTotal)

                "Pengeluaran" -> addDelta(oldTx.accountId, oldTotal)

                "Mutasi" -> {
                    val (fromId, toId) = mutasiAccountIds(oldTx.note)
                    addDelta(fromId, oldTotal)
                    addDelta(toId, -oldTotal)
                }
            }
        }
        // Terapkan yang baru; newSrc adalah NAMA akun (UI lama: "ATM"/"Cash")
        val newAccId = accountIdByName(newSrc).orEmpty()
        var checkId: String? = null
        when (oldTx.type) {
            "Pemasukan" -> addDelta(newAccId, newTotal)

            "Pengeluaran" -> {
                addDelta(newAccId, -newTotal)
                checkId = newAccId.ifBlank { null }
            }

            "Mutasi" -> {
                // Arah mutasi dibaca dari note lama (perilaku lama dipertahankan)
                val (fromId, toId) = mutasiAccountIds(oldTx.note)
                addDelta(fromId, -newTotal)
                addDelta(toId, newTotal)
                checkId = fromId
            }
        }
        // Validasi: saldo akun sumber tidak boleh negatif.
        // Akun kredit (KARTU_KREDIT/PAYLATER) dikecualikan: saldonya memang boleh minus (= tagihan).
        if (checkId != null) {
            val acc = accounts.find { it.id == checkId } ?: return false
            if (acc.kind !in creditKinds && acc.balance + (deltas[checkId] ?: 0L) < 0L) return false
            // Pengeluaran akun kredit hasil edit juga tidak boleh melewati limit
            if (acc.kind in creditKinds && oldTx.type == "Pengeluaran" && acc.balance + (deltas[checkId] ?: 0L) < -acc.creditLimit) return false
        }
        viewModelScope.launch(Dispatchers.IO) {
            deltas.forEach { (id, d) ->
                val a = dao.getAccountById(id)
                if (a != null) dao.updateAccountBalance(id, a.balance + d)
            }
            dao.insertTransaction(oldTx.copy(amount = newAmt, source = newSrc, accountId = newAccId, note = newNote, date = newDate))
        }
        return true
    }

    // ==========================================
    // API AKUN DOMPET (untuk UI fase 2)
    // ==========================================

    /** Hasil hapus akun: diblokir bila saldo != 0 atau masih ada transaksi terkait. */
    enum class DeleteAccountResult { SUCCESS, HAS_BALANCE, HAS_TRANSACTIONS }

    /** Jenis akun kredit: saldo boleh minus (= tagihan berjalan) dan punya limit.
     *  PAYLATER sejajar KARTU_KREDIT (akun dibuat dari Settings). */
    private val creditKinds = setOf("KARTU_KREDIT", "PAYLATER")

    /** Tambah akun baru. false bila nama kosong atau sudah ada (case-insensitive).
     *  kind kredit ("KARTU_KREDIT"/"PAYLATER") wajib limit > 0; dueDay 1-31 (0 = tidak diatur). */
    fun addAccount(name: String, kind: String = "BIASA", creditLimit: Long = 0L, dueDay: Int = 0): Boolean {
        val clean = name.trim()
        val valid = clean.isNotEmpty() &&
            accounts.none { it.name.equals(clean, ignoreCase = true) } &&
            (kind !in creditKinds || creditLimit > 0L)
        if (!valid) return false
        viewModelScope.launch(Dispatchers.IO) {
            dao.insertAccount(
                Account(
                    name = clean,
                    balance = 0L,
                    sortOrder = dao.getMaxAccountSortOrder() + 1,
                    kind = kind,
                    creditLimit = if (kind in creditKinds) creditLimit else 0L,
                    dueDay = if (kind in creditKinds) dueDay.coerceIn(0, 31) else 0
                )
            )
        }
        return true
    }

    // ==========================================
    // KARTU KREDIT (versi ringan + cicilan)
    // ==========================================

    // Serialisasi pembayaran kartu/cicilan: cegah ketuk ganda memproses dua kali
    private val cardMutex = Mutex()

    fun addCardInstallment(plan: CardInstallment) {
        viewModelScope.launch(Dispatchers.IO) { dao.insertCardInstallment(plan) }
    }

    /** Bayar tagihan akun kredit (bebas nominal): Mutasi dari akun sumber ke akun kredit.
     *  Pola PERSIS mutasi Home agar pembalikan saldo edit/hapus tetap bekerja. */
    fun payCardBill(card: Account, from: Account, amount: Long, date: Long) {
        if (amount <= 0L || from.id == card.id) return
        viewModelScope.launch(Dispatchers.IO) {
            cardMutex.withLock {
                val fromNow = dao.getAccountById(from.id) ?: return@withLock
                val cardNow = dao.getAccountById(card.id) ?: return@withLock
                dao.insertTransaction(
                    Transaction(
                        date = date,
                        categoryName = "Transfer Saldo",
                        tagName = if (cardNow.kind == "PAYLATER") "Paylater" else "Kartu Kredit",
                        note = "Mutasi: ${fromNow.name} -> ${cardNow.name}",
                        amount = amount,
                        source = fromNow.name,
                        accountId = fromNow.id,
                        type = "Mutasi"
                    )
                )
                dao.updateAccountBalance(fromNow.id, fromNow.balance - amount)
                dao.updateAccountBalance(cardNow.id, cardNow.balance + amount)
            }
        }
    }

    /** Bayar cicilan bulan berjalan: bunga diposting sebagai Pengeluaran kartu,
     *  lalu (porsi pokok + bunga) dibayar sebagai Mutasi ke kartu; monthsPaid +1. */
    fun payCardInstallment(plan: CardInstallment, from: Account, date: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            cardMutex.withLock {
                // Baca rencana SEGAR dari DB (snapshot UI bisa basi / ketuk ganda)
                val fresh = dao.getAllCardInstallmentsOnce().find { it.id == plan.id } ?: return@withLock
                if (fresh.monthsPaid >= fresh.monthsTotal) return@withLock
                val portion = CardInstallmentMath.principalPortion(fresh.principal, fresh.monthsTotal, fresh.monthsPaid)
                val interest = fresh.monthlyInterest
                val total = portion + interest
                if (total <= 0L || from.id == fresh.accountId) return@withLock
                val card = dao.getAccountById(fresh.accountId) ?: return@withLock
                val fromNow = dao.getAccountById(from.id) ?: return@withLock
                if (fromNow.balance < total) return@withLock
                val isPaylater = card.kind == "PAYLATER"
                val kindTag = if (isPaylater) "Paylater" else "Kartu Kredit"
                var cardBalance = card.balance
                if (interest > 0L) {
                    dao.insertTransaction(
                        Transaction(
                            date = date,
                            categoryName = if (isPaylater) "Bunga Paylater" else "Bunga Kartu Kredit",
                            tagName = kindTag,
                            note = "Bunga cicilan: ${fresh.title} (${fresh.monthsPaid + 1}/${fresh.monthsTotal})",
                            amount = interest,
                            source = card.name,
                            accountId = card.id,
                            type = "Pengeluaran"
                        )
                    )
                    cardBalance -= interest
                }
                dao.insertTransaction(
                    Transaction(
                        date = date,
                        categoryName = "Transfer Saldo",
                        tagName = kindTag,
                        note = "Mutasi: ${fromNow.name} -> ${card.name}",
                        amount = total,
                        source = fromNow.name,
                        accountId = fromNow.id,
                        type = "Mutasi"
                    )
                )
                dao.updateAccountBalance(fromNow.id, fromNow.balance - total)
                dao.updateAccountBalance(card.id, cardBalance + total)
                dao.insertCardInstallment(fresh.copy(monthsPaid = fresh.monthsPaid + 1))
            }
        }
    }

    /** Lunasi SATU rencana cicilan lebih awal:
     *  PAYLATER sisa bunga TETAP dibayar penuh (model flat); KARTU_KREDIT sisa bunga
     *  GUGUR, cukup sisa pokok (penalti bank tidak dimodelkan). Bunga yang dibayar
     *  diposting sebagai Pengeluaran kartu, totalnya sebagai Mutasi; rencana ditutup. */
    fun payOffCardInstallment(plan: CardInstallment, from: Account, date: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            cardMutex.withLock {
                val fresh = dao.getAllCardInstallmentsOnce().find { it.id == plan.id } ?: return@withLock
                if (fresh.monthsPaid >= fresh.monthsTotal) return@withLock
                val card = dao.getAccountById(fresh.accountId) ?: return@withLock
                val fromNow = dao.getAccountById(from.id) ?: return@withLock
                if (fromNow.id == card.id) return@withLock
                val isPaylater = card.kind == "PAYLATER"
                val remainingPrincipal = CardInstallmentMath.remainingPrincipal(fresh.principal, fresh.monthsTotal, fresh.monthsPaid)
                val interestDue = CardInstallmentMath.payoffInterest(fresh.monthlyInterest, fresh.monthsTotal, fresh.monthsPaid, waived = !isPaylater)
                val total = remainingPrincipal + interestDue
                if (total <= 0L || fromNow.balance < total) return@withLock
                val kindTag = if (isPaylater) "Paylater" else "Kartu Kredit"
                var cardBalance = card.balance
                if (interestDue > 0L) {
                    dao.insertTransaction(
                        Transaction(
                            date = date,
                            categoryName = if (isPaylater) "Bunga Paylater" else "Bunga Kartu Kredit",
                            tagName = kindTag,
                            note = "Bunga pelunasan cicilan: ${fresh.title}",
                            amount = interestDue,
                            source = card.name,
                            accountId = card.id,
                            type = "Pengeluaran"
                        )
                    )
                    cardBalance -= interestDue
                }
                dao.insertTransaction(
                    Transaction(
                        date = date,
                        categoryName = "Transfer Saldo",
                        tagName = kindTag,
                        note = "Mutasi: ${fromNow.name} -> ${card.name}",
                        amount = total,
                        source = fromNow.name,
                        accountId = fromNow.id,
                        type = "Mutasi"
                    )
                )
                dao.updateAccountBalance(fromNow.id, fromNow.balance - total)
                dao.updateAccountBalance(card.id, cardBalance + total)
                dao.insertCardInstallment(fresh.copy(monthsPaid = fresh.monthsTotal))
            }
        }
    }

    /** Lunasi SELURUH tagihan akun kredit sekaligus: tagihan berjalan DITAMBAH
     *  bunga pelunasan semua rencana aktif (aturan per jenis seperti payOffCardInstallment),
     *  lalu semua rencana itu DITUTUP agar tidak menagih dua kali. Saldo kartu berakhir nol. */
    fun payOffCard(card: Account, from: Account, date: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            cardMutex.withLock {
                val cardNow = dao.getAccountById(card.id) ?: return@withLock
                val fromNow = dao.getAccountById(from.id) ?: return@withLock
                if (fromNow.id == cardNow.id) return@withLock
                val outstanding = (-cardNow.balance).coerceAtLeast(0L)
                if (outstanding <= 0L) return@withLock
                val isPaylater = cardNow.kind == "PAYLATER"
                val kindTag = if (isPaylater) "Paylater" else "Kartu Kredit"
                val openPlans = dao.getAllCardInstallmentsOnce().filter { it.accountId == cardNow.id && it.monthsPaid < it.monthsTotal }
                val interestTotal = openPlans.sumOf { p -> CardInstallmentMath.payoffInterest(p.monthlyInterest, p.monthsTotal, p.monthsPaid, waived = !isPaylater) }
                val total = outstanding + interestTotal
                if (fromNow.balance < total) return@withLock
                var cardBalance = cardNow.balance
                openPlans.forEach { p ->
                    val due = CardInstallmentMath.payoffInterest(p.monthlyInterest, p.monthsTotal, p.monthsPaid, waived = !isPaylater)
                    if (due > 0L) {
                        dao.insertTransaction(
                            Transaction(
                                date = date,
                                categoryName = if (isPaylater) "Bunga Paylater" else "Bunga Kartu Kredit",
                                tagName = kindTag,
                                note = "Bunga pelunasan cicilan: ${p.title}",
                                amount = due,
                                source = cardNow.name,
                                accountId = cardNow.id,
                                type = "Pengeluaran"
                            )
                        )
                        cardBalance -= due
                    }
                }
                dao.insertTransaction(
                    Transaction(
                        date = date,
                        categoryName = "Transfer Saldo",
                        tagName = kindTag,
                        note = "Mutasi: ${fromNow.name} -> ${cardNow.name}",
                        amount = total,
                        source = fromNow.name,
                        accountId = fromNow.id,
                        type = "Mutasi"
                    )
                )
                dao.updateAccountBalance(fromNow.id, fromNow.balance - total)
                dao.updateAccountBalance(cardNow.id, cardBalance + total)
                openPlans.forEach { p -> dao.insertCardInstallment(p.copy(monthsPaid = p.monthsTotal)) }
            }
        }
    }

    /** Rename akun. false bila nama kosong atau bentrok dengan akun lain. */
    fun renameAccount(account: Account, newName: String): Boolean {
        val clean = newName.trim()
        if (clean.isEmpty()) return false
        if (accounts.any { it.id != account.id && it.name.equals(clean, ignoreCase = true) }) return false
        viewModelScope.launch(Dispatchers.IO) { dao.updateAccount(account.copy(name = clean)) }
        return true
    }

    /** Hapus akun. Suspend: cek transaksi asli via DB (query ringan COUNT). */
    suspend fun deleteAccount(accountId: String): DeleteAccountResult {
        val acc = accounts.find { it.id == accountId } ?: return DeleteAccountResult.SUCCESS
        if (acc.balance != 0L) return DeleteAccountResult.HAS_BALANCE
        // Transaksi koreksi ("Penyesuaian Saldo") adalah catatan sistem, bukan riwayat asli —
        // tidak menghalangi hapus; ikut dibersihkan saat akun dihapus.
        val hasRealTx = withContext(Dispatchers.IO) { dao.countRealTransactions(accountId) } > 0
        if (hasRealTx) return DeleteAccountResult.HAS_TRANSACTIONS
        withContext(Dispatchers.IO) {
            dao.deleteCorrectionTransactions(accountId)
            dao.deleteAccount(acc)
        }
        if (selectedAccountId == accountId) {
            selectedAccountId = accounts.firstOrNull { it.id != accountId }?.id
        }
        return DeleteAccountResult.SUCCESS
    }

    /** Pilih akun aktif untuk form Home. */
    fun selectAccount(accountId: String) {
        selectedAccountId = accountId
    }

    /** Tambah/kurang saldo akun. accountId kosong (Paylater) diabaikan. */
    fun adjustAccountBalance(accountId: String, delta: Long) {
        if (accountId.isBlank() || delta == 0L) return
        val acc = accounts.find { it.id == accountId } ?: return
        viewModelScope.launch(Dispatchers.IO) { dao.updateAccountBalance(accountId, acc.balance + delta) }
    }

    /** Set saldo akun langsung. */
    fun setAccountBalance(accountId: String, balance: Long) {
        if (accountId.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) { dao.updateAccountBalance(accountId, balance) }
    }

    /** Cari ID akun dari nama (untuk migrasi logika source -> akun). */
    fun accountIdByName(name: String): String? = accounts.find { it.name == name }?.id

    /** Nama akun untuk ditampilkan; fallback ke tx.source bila akun sudah dihapus. */
    fun accountNameFor(tx: Transaction): String = accounts.find { it.id == tx.accountId }?.name ?: tx.source

    /** Parse note "Mutasi: A -> B" menjadi pair accountId (from, to). */
    private fun mutasiAccountIds(note: String): Pair<String?, String?> {
        val parts = note.substringAfter("Mutasi:", "").trim().split("->").map { it.trim() }
        if (parts.size != 2) return null to null
        return accountIdByName(parts[0]) to accountIdByName(parts[1])
    }

    // ==========================================
    // API TOKO (untuk UI fase 2)
    // ==========================================

    /** Daftar toko: tabel stores (terbaru) + riwayat transaksi (pengisi). Panggil dari IO. */
    fun getRecentStores(limit: Int = 6): List<String> {
        val saved = dao.getAllStores().map { it.name }
        val hist = dao.getRecentStores(200).filter { h -> saved.none { it.equals(h, ignoreCase = true) } }
        return (saved + hist).take(limit)
    }

    /** Simpan toko permanen (dipakai saat "+ New"). Panggil dari IO / coroutine. */
    fun addStore(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.insertStore(Store(clean, System.currentTimeMillis()))
            dao.touchStore(clean, System.currentTimeMillis())
        }
    }

    /** Agregat toko + jumlah pemakaian (untuk Kelola Toko). Panggil dari IO. */
    fun getStoreCounts(): List<StoreCount> = dao.getStoreCounts()

    /** Tambah toko dari Kelola Toko (nama sudah divalidasi UI: tidak kosong/duplikat). */
    suspend fun addStoreFromSettings(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        withContext(Dispatchers.IO) {
            dao.insertStoreAtEnd(clean, System.currentTimeMillis())
        }
    }

    /** Drag & drop Kelola Toko: simpan urutan manual (posisi = indeks daftar). */
    suspend fun reorderStores(orderedNames: List<String>) {
        withContext(Dispatchers.IO) { dao.saveStoreOrder(orderedNames) }
    }

    /** Rename toko di semua transaksi terkait + tabel stores (posisi manual dipertahankan). */
    fun renameStore(oldName: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val oldSortOrder = dao.getStore(oldName)?.sortOrder ?: -1
            dao.renameStore(oldName, clean)
            dao.deleteStoreByName(oldName)
            dao.insertStore(Store(clean, System.currentTimeMillis(), oldSortOrder))
        }
    }

    /** Hapus toko: kosongkan field store pada transaksi terkait + hapus dari tabel. */
    fun clearStore(name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.clearStore(name)
            dao.deleteStoreByName(name)
        }
    }

    /** Delegasi tipis ke [BackupDataBuilder] — satu jalur kode untuk manual, auto, dan cepat. */
    suspend fun generateBackupData(): String = BackupDataBuilder.build(dao, getApplication())

    // --- RIWAYAT HUTANG & TABUNGAN ---
    fun recordDebtPayment(debtId: String, amount: Long, date: Long) {
        viewModelScope.launch(Dispatchers.IO) { dao.insertDebtPayment(DebtPayment(debtId = debtId, amount = amount, date = date)) }
    }
    fun recordSavingDeposit(savingId: String, amount: Long, date: Long) {
        viewModelScope.launch(Dispatchers.IO) { dao.insertSavingDeposit(SavingDeposit(savingId = savingId, amount = amount, date = date)) }
    }
    fun debtPayments(debtId: String): Flow<List<DebtPayment>> = dao.getDebtPayments(debtId)
    fun savingDeposits(savingId: String): Flow<List<SavingDeposit>> = dao.getSavingDeposits(savingId)

    /** RESET DATA: hapus SEMUA data & kembalikan seperti fresh install (atomik).
     *  Akun: 1x "Cash" saldo 0. Kategori: 8 default Inggris. PIN ikut dihapus. */
    suspend fun resetAllData(context: android.content.Context) = withContext(Dispatchers.IO) {
        dao.replaceAllData(
            txs = emptyList(),
            cats = defaultCategoryConfigs(),
            savs = emptyList(),
            dbs = emptyList(),
            accs = listOf(Account(name = "Cash", balance = 0L, sortOrder = 0)),
            stor = emptyList(),
            pay = emptyList(),
            dep = emptyList()
        )
        AppLockHelper.clearPin(context)
        AppLockHelper.setMode(context, "none")
    }

    /** Blok budget dari backup hanya diterapkan bila tanggalnya valid dan nominal/durasi > 0. */
    private fun shouldApplyBudget(
        budgetStart: String,
        amount: Long,
        duration: Int
    ): Boolean = BudgetHelper.isValidYearMonth(budgetStart) && amount > 0 && duration > 0

    /** Restore dari JSON. Semua kerja di IO; hasil via callback SETELAH selesai.
     *  try-catch di dalam coroutine agar tidak ada crash tak tertangkap. */
    fun restoreFromBackupData(jsonStr: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = try {
                val data = gson.fromJson(jsonStr, BackupData::class.java)
                    ?: throw Exception("JSON kosong")
                // Validasi null (gson bisa bypass null-safety Kotlin untuk file lama/rusak).
                // Backup lama tidak punya accountId/store -> gson isi null -> sanitasi ke default.
                val txs = (data.transactions ?: throw Exception("Data transaksi rusak"))
                    .map { it.copy(accountId = it.accountId ?: "", store = it.store ?: "") }
                val cats = data.categoryList ?: throw Exception("Data kategori rusak")
                val savs = data.savings ?: emptyList()
                val dbs = data.debts ?: emptyList()
                // --- Akun: pakai dari backup bila ada; bila tidak, bangun ulang (file lama) ---
                val backupAccs = data.accounts?.takeIf { it.isNotEmpty() }
                val finalAccs: List<Account>
                val finalTxs: List<Transaction>
                if (backupAccs != null) {
                    // Dedupe by nama (pola kategori): simpan entri pertama.
                    // kind bisa null dari backup versi lama (gson) -> sanitasi ke BIASA.
                    val seen = linkedMapOf<String, Account>()
                    backupAccs.forEach { a ->
                        val k = a.name.trim().lowercase()
                        if (!seen.containsKey(k)) seen[k] = a.copy(kind = a.kind ?: "BIASA")
                    }
                    finalAccs = seen.values.toList()
                    // Transaksi yatim (accountId tak dikenal) -> akun pertama
                    val validIds = finalAccs.map { it.id }.toSet()
                    val firstId = finalAccs.first().id
                    finalTxs = txs.map { tx ->
                        if (tx.accountId.isNotBlank() && tx.accountId !in validIds) tx.copy(accountId = firstId) else tx
                    }
                } else {
                    // LEGACY (backup v9 ke bawah): rekonstruksi akun dari saldo + source
                    val legacy = legacyAccountsFrom(data.atmBalance, data.cashBalance, txs.map { it.source })
                    finalAccs = legacy
                    val idByName = legacy.associate { it.name to it.id }
                    val firstId = legacy.first().id
                    finalTxs = txs.map { tx ->
                        val aid = when {
                            tx.source.startsWith("Paylater") -> ""
                            else -> idByName[tx.source] ?: firstId
                        }
                        tx.copy(accountId = aid)
                    }
                }
                // DEDUPE kategori: file backup lama bisa berisi duplikat (nama+tipe sama, ID beda).
                // Simpan entri pertama (urutan stabil); gabungkan: iconKey diambil dari duplikat
                // yang punya custom icon, dan tags digabung (union berdasarkan nama) agar tidak ada
                // subkategori yang hilang.
                val dedupedCats = linkedMapOf<Pair<String, String>, CategoryConfig>()
                cats.forEach { c ->
                    val key = c.name.trim() to c.type
                    val cur = dedupedCats[key]
                    if (cur == null) {
                        dedupedCats[key] = c
                    } else {
                        val iconKey = if (cur.iconKey.isNullOrBlank()) c.iconKey else cur.iconKey
                        val seen = cur.tags.map { it.name.trim().lowercase() }.toMutableSet()
                        val mergedTags = cur.tags.toMutableList()
                        c.tags.forEach { t ->
                            if (seen.add(t.name.trim().lowercase())) mergedTags.add(t)
                        }
                        dedupedCats[key] = cur.copy(iconKey = iconKey, tags = mergedTags)
                    }
                }
                // ATOMIK: clear + insert dalam satu transaksi DB agar Flow tidak melihat
                // state kosong sesaat (pemicu re-seed duplikat).
                // Toko: dedupe by nama (case-insensitive), simpan entri pertama.
                val seenStores = linkedMapOf<String, Store>()
                (data.stores ?: emptyList()).forEach { s ->
                    val k = s.name.trim().lowercase()
                    if (k.isNotEmpty() && !seenStores.containsKey(k)) seenStores[k] = s.copy(name = s.name.trim())
                }
                // Cicilan yatim (akunnya ter-dedupe/hilang) dipetakan ke akun pertama, sama seperti transaksi
                val validAccIds = finalAccs.map { it.id }.toSet()
                val firstAccId = finalAccs.firstOrNull()?.id ?: ""
                val finalInsts = (data.cardInstallments ?: emptyList()).map { inst ->
                    if (inst.accountId !in validAccIds) inst.copy(accountId = firstAccId) else inst
                }
                // Pengaman restore: simpan snapshot data saat ini sebelum ditimpa,
                // supaya restore bisa di-undo. Gagal snapshot tidak menggagalkan restore.
                try {
                    RestoreSnapshot.save(getApplication(), generateBackupData())
                } catch (e: Exception) {
                    Log.w("MainViewModel", "Snapshot pra-restore gagal", e)
                }
                dao.replaceAllData(finalTxs, dedupedCats.values.toList(), savs, dbs, finalAccs, seenStores.values.toList(), data.debtPayments ?: emptyList(), data.savingDeposits ?: emptyList(), finalInsts)
                // Pengaturan dari backup (file lama: settings null -> lewati, pengaturan saat ini dipertahankan).
                // sync = commit(): nilai harus sudah di disk sebelum UI me-restart aplikasi sesudah restore
                // (tema restore dulu tidak terpakai karena apply() asinkron + tanpa restart).
                data.settings?.let { s ->
                    val ctx = getApplication<Application>()
                    LocaleHelper.setLanguage(ctx, s.language ?: "system", sync = true)
                    CurrencyHelper.setCode(ctx, s.currency ?: "USD", sync = true)
                    ThemeHelper.setTheme(ctx, s.theme ?: "system", sync = true)
                    // budgetStart rusak (mis. "x" dari file bikinan) -> blok budget dilewati;
                    // bahasa/mata uang/tema tetap diterapkan.
                    val budgetStart = s.budgetStart
                    if (budgetStart != null &&
                        shouldApplyBudget(budgetStart, s.budgetAmount ?: 0, s.budgetDuration ?: 0)
                    ) {
                        BudgetHelper.setBudgetPlan(ctx, budgetStart, s.budgetAmount, s.budgetDuration, sync = true)
                    }
                }
                true
            } catch (e: Exception) {
                false
            }
            launch(Dispatchers.Main) { onDone(ok) }
        }
    }

    /** Bangun daftar akun dari backup lama (tanpa field accounts): ATM & Tunai dari saldo,
     *  source lain jadi akun bersaldo 0, Paylater dilewati (tidak punya akun). */
    private fun legacyAccountsFrom(atmBal: Long, cashBal: Long, sources: List<String>): List<Account> {
        val out = linkedMapOf<String, Account>()
        fun add(name: String, balance: Long) {
            if (!out.containsKey(name)) {
                out[name] = Account(name = name, balance = balance, sortOrder = out.size)
            }
        }
        add("ATM", atmBal)
        add("Tunai", cashBal)
        sources.forEach { src ->
            when {
                src == "ATM" || src == "Tunai" || src == "Cash" -> Unit
                src.startsWith("Paylater") -> Unit
                else -> add(src, 0L)
            }
        }
        return out.values.toList()
    }
}
