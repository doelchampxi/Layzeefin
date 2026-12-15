package com.layzee.finance

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.UUID
import kotlinx.coroutines.flow.Flow

// ==========================================
// 1. ENTITY (Bentuk Tabel di SQLite)
// ==========================================

data class Tag(val id: String = UUID.randomUUID().toString(), val name: String, val sortOrder: Int = 0)

@Entity(tableName = "transactions")
data class Transaction(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val date: Long,
    val categoryName: String,
    val tagName: String,
    val note: String,
    val amount: Long,
    val source: String,
    val type: String,
    /** ID akun dompet pemilik transaksi ("" = Paylater/tanpa akun, tidak memengaruhi saldo). */
    val accountId: String = "",
    /** Nama toko/merchant opsional ("" = tidak diisi). */
    val store: String = ""
)

@Entity(tableName = "categories")
data class CategoryConfig(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val type: String,
    val tags: List<Tag>,
    val sortOrder: Int = 0,
    val iconKey: String? = null
)

@Entity(tableName = "savings")
data class SavingTarget(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val currentAmount: Long,
    val targetAmount: Long,
    val date: Long = System.currentTimeMillis()
)

@Entity(tableName = "debts")
data class Debt(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val totalAmount: Long,
    val remainingAmount: Long,
    val type: String,
    val date: Long = System.currentTimeMillis()
)

/** Riwayat pembayaran cicilan per utang/piutang (untuk sheet detail). */
@Entity(tableName = "debt_payments")
data class DebtPayment(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val debtId: String,
    val amount: Long,
    val date: Long = System.currentTimeMillis()
)

/** Riwayat setor/tarik per target tabungan (amount positif=setor, negatif=tarik). */
@Entity(tableName = "saving_deposits")
data class SavingDeposit(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val savingId: String,
    val amount: Long,
    val date: Long = System.currentTimeMillis()
)

@Entity(tableName = "accounts")
data class Account(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val balance: Long = 0L,
    val sortOrder: Int = 0,
    /** Jenis akun: "BIASA" | "KARTU_KREDIT" | "PAYLATER". */
    val kind: String = "BIASA",
    /** Limit kartu kredit (0 = bukan kartu). Saldo kartu boleh minus sampai -limit. */
    val creditLimit: Long = 0L,
    /** Tanggal jatuh tempo kartu (1-31, 0 = tidak diatur). Info saja di v1. */
    val dueDay: Int = 0
)

/** Rencana cicilan kartu kredit: nempel ke SATU transaksi pembelian (pokok).
 *  Bunga flat per bulan disimpan sebagai nominal hasil hitung saat pembuatan. */
@Entity(tableName = "card_installments")
data class CardInstallment(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val accountId: String,
    val title: String,
    val principal: Long,
    val monthsTotal: Int,
    val monthsPaid: Int = 0,
    val monthlyInterest: Long = 0L,
    val purchaseTxId: String = "",
    val startDate: Long = System.currentTimeMillis()
)

/** Agregat toko + jumlah pemakaian (untuk Kelola Toko).
 *  [sortOrder] -1 = belum diurutkan manual (tampil sesudah yang manual,
 *  urut jumlah pemakaian); >= 0 = posisi urutan manual user. */
data class StoreCount(
    val store: String,
    val count: Int,
    val sortOrder: Int = -1
)

/** Toko tersimpan permanen (bukan hanya dari riwayat transaksi).
 *  Dibuat saat user "+ New" / menyimpan transaksi bertoko / menambah dari
 *  Kelola Toko. [sortOrder] -1 = belum diurutkan manual di Kelola Toko. */
@Entity(tableName = "stores")
data class Store(
    @PrimaryKey val name: String,
    val lastUsed: Long = 0L,
    val sortOrder: Int = -1
)

// ==========================================
// 2. CONVERTER (Penerjemah List Tag ke Teks)
// ==========================================
class Converters {
    @TypeConverter
    fun fromTagList(tags: List<Tag>): String = Gson().toJson(tags)

    @TypeConverter
    fun toTagList(tagsJson: String): List<Tag> {
        val type = object : TypeToken<List<Tag>>() {}.type
        val list: List<Tag> = Gson().fromJson(tagsJson, type) ?: emptyList()
        return list.sortedBy { it.sortOrder }
    }
}

// ==========================================
// 3. DAO (Data Access Object - Pintu Penghubung SQL)
// ==========================================
@Dao
interface AppDao {
    // --- TRANSAKSI ---
    @Query("SELECT * FROM transactions ORDER BY date DESC")
    fun getAllTransactions(): Flow<List<Transaction>>

    // REFACTOR per-periode (standar Ivy Wallet): layar query sesuai kebutuhan,
    // tidak lagi menampung seluruh tabel di memori sepanjang aplikasi jalan.
    @Query("SELECT * FROM transactions WHERE date BETWEEN :start AND :end ORDER BY date DESC")
    fun getTransactionsBetween(start: Long, end: Long): Flow<List<Transaction>>

    // Satu tembak untuk export/backup (panggil dari Dispatchers.IO)
    @Query("SELECT * FROM transactions ORDER BY date DESC")
    fun getAllTransactionsOnce(): List<Transaction>

    // Cek transaksi asli per akun (abaikan catatan sistem "Penyesuaian Saldo")
    @Query("SELECT COUNT(*) FROM transactions WHERE accountId = :accountId AND tagName != 'Penyesuaian Saldo'")
    fun countRealTransactions(accountId: String): Int

    // --- RIWAYAT HUTANG & TABUNGAN (sheet detail) ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertDebtPayment(p: DebtPayment)

    @Query("SELECT * FROM debt_payments WHERE debtId = :debtId ORDER BY date DESC")
    fun getDebtPayments(debtId: String): Flow<List<DebtPayment>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertSavingDeposit(d: SavingDeposit)

    @Query("SELECT * FROM saving_deposits WHERE savingId = :savingId ORDER BY date DESC")
    fun getSavingDeposits(savingId: String): Flow<List<SavingDeposit>>

    @Query("SELECT * FROM debt_payments")
    fun getAllDebtPaymentsOnce(): List<DebtPayment>

    @Query("SELECT * FROM saving_deposits")
    fun getAllSavingDepositsOnce(): List<SavingDeposit>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertAllDebtPayments(list: List<DebtPayment>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertAllSavingDeposits(list: List<SavingDeposit>)

    @Query("DELETE FROM debt_payments")
    fun clearDebtPayments()

    @Query("DELETE FROM saving_deposits")
    fun clearSavingDeposits()

    // Kata 'suspend' dan ': Long/Int' DIHAPUS agar KSP aman tentram!
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertTransaction(tx: Transaction)

    @Delete
    fun deleteTransaction(tx: Transaction)

    // FIX: dipakai saat restore agar data lama tidak ikut "hidup lagi" (replace, bukan merge)
    @Query("DELETE FROM transactions")
    fun clearTransactions()

    @Query("DELETE FROM categories")
    fun clearCategories()

    @Query("DELETE FROM savings")
    fun clearSavings()

    @Query("DELETE FROM debts")
    fun clearDebts()

    // --- KATEGORI ---
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC")
    fun getAllCategories(): Flow<List<CategoryConfig>>

    // Satu tembak untuk backup (panggil dari Dispatchers.IO).
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC")
    fun getAllCategoriesOnce(): List<CategoryConfig>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertCategory(cat: CategoryConfig)

    /** Seed 8 kategori default dalam SATU transaksi: Flow hanya emisi 1x (tanpa rentetan
     *  clear/addAll beruntun yang sempat bikin force close saat semua kategori dihapus). */
    @androidx.room.Transaction
    fun seedCategories(cats: List<CategoryConfig>) {
        cats.forEach { insertCategory(it) }
    }

    @Delete
    fun deleteCategory(cat: CategoryConfig)

    // --- Urutan drag & drop (diset dari UI) ---
    @Query("SELECT * FROM categories WHERE id = :id")
    fun getCategoryById(id: String): CategoryConfig?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM categories")
    fun getMaxCategorySortOrder(): Int

    @Query("UPDATE categories SET sortOrder = :sortOrder WHERE id = :id")
    fun updateCategorySortOrder(id: String, sortOrder: Int)

    // --- Ikon kategori pilihan user ---
    @Query("UPDATE categories SET iconKey = :iconKey WHERE id = :id")
    fun updateCategoryIcon(id: String, iconKey: String?)

    // --- Migrasi sekali jalan: betulkan typo lama "Tagihan & luran" ---
    @Query("UPDATE categories SET name = 'Tagihan & Iuran' WHERE name = 'Tagihan & luran'")
    fun fixTypoCategory()

    @Query("UPDATE transactions SET categoryName = 'Tagihan & Iuran' WHERE categoryName = 'Tagihan & luran'")
    fun fixTypoTransactions()

    // --- TABUNGAN ---
    @Query("SELECT * FROM savings")
    fun getAllSavings(): Flow<List<SavingTarget>>

    // Satu tembak untuk backup (panggil dari Dispatchers.IO).
    @Query("SELECT * FROM savings")
    fun getAllSavingsOnce(): List<SavingTarget>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertSaving(saving: SavingTarget)

    @Delete
    fun deleteSaving(saving: SavingTarget)

    // --- UTANG ---
    @Query("SELECT * FROM debts")
    fun getAllDebts(): Flow<List<Debt>>

    // Satu tembak untuk backup (panggil dari Dispatchers.IO).
    @Query("SELECT * FROM debts")
    fun getAllDebtsOnce(): List<Debt>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertDebt(debt: Debt)

    @Delete
    fun deleteDebt(debt: Debt)

    // --- CICILAN KARTU KREDIT ---
    @Query("SELECT * FROM card_installments ORDER BY startDate ASC")
    fun getAllCardInstallments(): Flow<List<CardInstallment>>

    @Query("SELECT * FROM card_installments")
    fun getAllCardInstallmentsOnce(): List<CardInstallment>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertCardInstallment(plan: CardInstallment)

    @Delete
    fun deleteCardInstallment(plan: CardInstallment)

    @Query("DELETE FROM card_installments")
    fun clearCardInstallments()

    // --- AKUN DOMPET (multi-akun) ---
    @Query("SELECT * FROM accounts ORDER BY sortOrder ASC")
    fun getAllAccounts(): Flow<List<Account>>

    // Satu tembak untuk backup (panggil dari Dispatchers.IO).
    @Query("SELECT * FROM accounts ORDER BY sortOrder ASC")
    fun getAllAccountsOnce(): List<Account>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertAccount(account: Account)

    @Update
    fun updateAccount(account: Account)

    @Delete
    fun deleteAccount(account: Account)

    /** Hapus transaksi koreksi saldo ("Penyesuaian Saldo") milik akun — catatan sistem,
     *  bukan riwayat asli user. Dipakai saat hapus akun agar tidak menghalangi. */
    @Query("DELETE FROM transactions WHERE accountId = :accountId AND tagName = 'Penyesuaian Saldo'")
    fun deleteCorrectionTransactions(accountId: String)

    @Query("SELECT * FROM accounts WHERE id = :id")
    fun getAccountById(id: String): Account?

    @Query("SELECT * FROM accounts WHERE name = :name LIMIT 1")
    fun getAccountByName(name: String): Account?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM accounts")
    fun getMaxAccountSortOrder(): Int

    @Query("UPDATE accounts SET balance = :balance WHERE id = :id")
    fun updateAccountBalance(id: String, balance: Long)

    @Query("UPDATE accounts SET sortOrder = :sortOrder WHERE id = :id")
    fun updateAccountSortOrder(id: String, sortOrder: Int)

    @Query("DELETE FROM accounts")
    fun clearAccounts()

    /** Restore atomik: clear + insert dalam SATU transaksi DB.
     *  Tanpa ini, Flow collector melihat state kosong sesaat dan me-re-seed
     *  kategori/akun default -> duplikat setelah restore (race condition). */
    @androidx.room.Transaction
    fun replaceAllData(
        txs: List<Transaction>,
        cats: List<CategoryConfig>,
        savs: List<SavingTarget>,
        dbs: List<Debt>,
        accs: List<Account>,
        stor: List<Store>,
        pay: List<DebtPayment> = emptyList(),
        dep: List<SavingDeposit> = emptyList(),
        inst: List<CardInstallment> = emptyList()
    ) {
        clearTransactions()
        clearCategories()
        clearSavings()
        clearDebts()
        clearAccounts()
        clearStores()
        clearDebtPayments()
        clearSavingDeposits()
        clearCardInstallments()
        accs.forEach { insertAccount(it) }
        txs.forEach { insertTransaction(it) }
        cats.forEach { insertCategory(it) }
        savs.forEach { insertSaving(it) }
        dbs.forEach { insertDebt(it) }
        stor.forEach { insertStore(it) }
        pay.forEach { insertDebtPayment(it) }
        dep.forEach { insertSavingDeposit(it) }
        inst.forEach { insertCardInstallment(it) }
    }

    // --- TOKO (store): chip Home + Kelola Toko ---
    // Gabungan tabel stores (toko permanen, termasuk yang baru diketik) + riwayat transaksi,
    // diurutkan dari yang terakhir dipakai. Tanpa ini, toko baru hilang dari chip saat diklik
    // karena hanya tampil sebagai selectedStore sementara.
    @Query("SELECT store FROM (SELECT name AS store, lastUsed AS rec FROM stores UNION ALL SELECT store AS store, date AS rec FROM transactions WHERE store != '') GROUP BY store ORDER BY MAX(rec) DESC LIMIT :limit")
    fun getRecentStores(limit: Int): List<String>

    /** Daftar toko + jumlah pemakaian untuk Kelola Toko: gabungan tabel stores & riwayat.
     *  Urutan: yang sudah diurutkan manual (sortOrder >= 0) duluan sesuai posisinya,
     *  sisanya (sortOrder -1, termasuk toko yang hanya ada di riwayat) urut jumlah
     *  pemakaian seperti perilaku lama. */
    @Query(
        "SELECT * FROM (" +
            "SELECT s.name AS store, " +
            "(SELECT COUNT(*) FROM transactions t WHERE t.store = s.name) AS count, " +
            "s.sortOrder AS sortOrder FROM stores s " +
            "UNION SELECT store AS store, COUNT(*) AS count, -1 AS sortOrder " +
            "FROM transactions WHERE store != '' " +
            "AND store NOT IN (SELECT name FROM stores) GROUP BY store" +
            ") ORDER BY CASE WHEN sortOrder < 0 THEN 1 ELSE 0 END, sortOrder ASC, count DESC"
    )
    fun getStoreCounts(): List<StoreCount>

    @Query("UPDATE transactions SET store = :newName WHERE store = :oldName")
    fun renameStore(oldName: String, newName: String)

    @Query("UPDATE transactions SET store = '' WHERE store = :name")
    fun clearStore(name: String)

    // --- TABEL STORES (toko permanen) ---
    @Query("SELECT * FROM stores ORDER BY lastUsed DESC")
    fun getAllStores(): List<Store>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insertStore(store: Store)

    @Query("UPDATE stores SET lastUsed = :ts WHERE name = :name")
    fun touchStore(name: String, ts: Long)

    @Query("DELETE FROM stores WHERE name = :name")
    fun deleteStoreByName(name: String)

    @Query("DELETE FROM stores")
    fun clearStores()

    @Query("SELECT * FROM stores WHERE name = :name")
    fun getStore(name: String): Store?

    @Query("UPDATE stores SET sortOrder = :sortOrder WHERE name = :name")
    fun updateStoreSortOrder(name: String, sortOrder: Int)

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM stores")
    fun maxStoreSortOrder(): Int

    /**
     * Simpan urutan manual Kelola Toko (drag & drop): posisi = indeks daftar.
     * Toko yang hanya ada di riwayat transaksi dimaterialisasi ke tabel stores
     * (insert IGNORE, lastUsed 0) supaya posisinya ikut tersimpan permanen;
     * toko yang sudah ada hanya diperbarui sortOrder-nya, lastUsed tidak disentuh.
     */
    @androidx.room.Transaction
    fun saveStoreOrder(orderedNames: List<String>) {
        orderedNames.forEachIndexed { index, name ->
            insertStore(Store(name = name, lastUsed = 0L, sortOrder = index))
            updateStoreSortOrder(name, index)
        }
    }

    /**
     * Tambah toko dari Kelola Toko: bila urutan manual sudah ada, toko baru
     * ditaruh di paling akhir (max + 1); bila belum pernah diurutkan manual,
     * sortOrder tetap -1 supaya daftar tetap urut jumlah pemakaian.
     */
    @androidx.room.Transaction
    fun insertStoreAtEnd(name: String, ts: Long) {
        val max = maxStoreSortOrder()
        insertStore(Store(name = name, lastUsed = ts, sortOrder = if (max >= 0) max + 1 else -1))
    }
}

/** Versi skema Room saat ini; naikkan + tambah migrasi tiap skema berubah. */
private const val DATABASE_VERSION = 8

// ==========================================
// 4a. MIGRASI 1 -> 2: kolom sortOrder untuk drag & drop
// ==========================================
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE categories ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
        // Isi sortOrder kategori berdasar alfabet nama (data lama tetap rapi),
        // dan sortOrder tiap tag berdasar alfabet nama tag.
        val gson = Gson()
        val tagType = object : TypeToken<List<Tag>>() {}.type
        val cursor = db.query("SELECT id, tags FROM categories ORDER BY name COLLATE NOCASE ASC")
        var order = 0
        while (cursor.moveToNext()) {
            val id = cursor.getString(0)
            db.execSQL("UPDATE categories SET sortOrder = ? WHERE id = ?", arrayOf(order, id))
            try {
                val tagsJson = cursor.getString(1) ?: "[]"
                val tags: List<Tag> = gson.fromJson(tagsJson, tagType) ?: emptyList()
                val fixed = tags.sortedBy { it.name }.mapIndexed { i, t -> t.copy(sortOrder = i) }
                db.execSQL("UPDATE categories SET tags = ? WHERE id = ?", arrayOf(gson.toJson(fixed), id))
            } catch (_: Exception) { /* biarkan tag apa adanya */ }
            order++
        }
        cursor.close()
    }
}

// ==========================================
// 4b. MIGRASI 2 -> 3: tanggal custom utang & tabungan + iconKey kategori
// ==========================================
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Tanggal custom: kolom baru; data lama diisi waktu migrasi
        // (tanggal asli tidak diketahui) agar tidak epoch 1970.
        val now = System.currentTimeMillis()
        db.execSQL("ALTER TABLE debts ADD COLUMN date INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE debts SET date = ?", arrayOf(now))
        db.execSQL("ALTER TABLE savings ADD COLUMN date INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE savings SET date = ?", arrayOf(now))
        // Ikon kategori pilihan user (null = pakai pemetaan nama otomatis)
        db.execSQL("ALTER TABLE categories ADD COLUMN iconKey TEXT")
    }
}

// ==========================================
// 4c. MIGRASI 3 -> 4: multi-akun + kolom toko
// ==========================================
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Tabel akun dompet
        db.execSQL("CREATE TABLE IF NOT EXISTS accounts (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, balance INTEGER NOT NULL DEFAULT 0, sortOrder INTEGER NOT NULL DEFAULT 0)")
        // Kolom baru transaksi
        db.execSQL("ALTER TABLE transactions ADD COLUMN accountId TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE transactions ADD COLUMN store TEXT NOT NULL DEFAULT ''")
        // Baca saldo lama sebelum tabel balances di-drop
        var atmBal = 0L
        var cashBal = 0L
        val bc = db.query("SELECT atmBalance, cashBalance FROM balances WHERE id = 1")
        if (bc.moveToFirst()) {
            atmBal = bc.getLong(0)
            cashBal = bc.getLong(1)
        }
        bc.close()
        // Kumpulkan source distinct dari transaksi lama
        val sources = mutableListOf<String>()
        val sc = db.query("SELECT DISTINCT source FROM transactions")
        while (sc.moveToNext()) {
            sc.getString(0)?.let { sources.add(it) }
        }
        sc.close()
        // Seed akun: ATM & Cash selalu ada; source lain jadi akun (kecuali Paylater).
        // "Tunai" lama digabung ke "Cash".
        val idByName = linkedMapOf<String, String>()
        fun addAccount(name: String, balance: Long) {
            if (idByName.containsKey(name)) return
            val id = UUID.randomUUID().toString()
            db.execSQL(
                "INSERT INTO accounts (id, name, balance, sortOrder) VALUES (?, ?, ?, ?)",
                arrayOf<Any>(id, name, balance, idByName.size)
            )
            idByName[name] = id
        }
        addAccount("ATM", atmBal)
        addAccount("Cash", cashBal)
        sources.forEach { src ->
            when {
                src == "ATM" || src == "Tunai" || src == "Cash" -> Unit

                // sudah ada
                src.startsWith("Paylater") -> Unit

                // paylater tidak punya akun; accountId ""
                else -> addAccount(src, 0L)
            }
        }
        // Backfill accountId transaksi lama ("Tunai" legacy digabung ke "Cash")
        idByName.forEach { (name, id) ->
            if (name == "Cash") {
                db.execSQL("UPDATE transactions SET accountId = ? WHERE source = 'Cash' OR source = 'Tunai'", arrayOf(id))
            } else {
                db.execSQL("UPDATE transactions SET accountId = ? WHERE source = ?", arrayOf(id, name))
            }
        }
        // Source tak dikenal (selain Paylater) -> akun pertama
        val firstId = idByName.values.first()
        db.execSQL("UPDATE transactions SET accountId = ? WHERE accountId = '' AND source NOT LIKE 'Paylater%'", arrayOf(firstId))
        // Balances kini sepenuhnya digantikan tabel accounts
        db.execSQL("DROP TABLE balances")
    }
}

// ==========================================
// 4d. MIGRASI 4 -> 5: tabel stores (toko permanen)
// ==========================================
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS stores (name TEXT NOT NULL PRIMARY KEY, lastUsed INTEGER NOT NULL DEFAULT 0)")
        // Angkat toko-toko dari riwayat transaksi jadi data permanen
        db.execSQL("INSERT OR IGNORE INTO stores (name, lastUsed) SELECT DISTINCT store, 0 FROM transactions WHERE store != ''")
    }
}

// ==========================================
// 4e. MIGRASI 5 -> 6: tabel riwayat hutang & tabungan
// ==========================================
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS debt_payments (id TEXT NOT NULL PRIMARY KEY, debtId TEXT NOT NULL, amount INTEGER NOT NULL, date INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS saving_deposits (id TEXT NOT NULL PRIMARY KEY, savingId TEXT NOT NULL, amount INTEGER NOT NULL, date INTEGER NOT NULL)")
    }
}

// ==========================================
// 4f. MIGRASI 6 -> 7: akun kartu kredit + tabel cicilan kartu
// ==========================================
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE accounts ADD COLUMN kind TEXT NOT NULL DEFAULT 'BIASA'")
        db.execSQL("ALTER TABLE accounts ADD COLUMN creditLimit INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE accounts ADD COLUMN dueDay INTEGER NOT NULL DEFAULT 0")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS card_installments (id TEXT NOT NULL PRIMARY KEY, accountId TEXT NOT NULL, title TEXT NOT NULL, " +
                "principal INTEGER NOT NULL, monthsTotal INTEGER NOT NULL, monthsPaid INTEGER NOT NULL, monthlyInterest INTEGER NOT NULL, " +
                "purchaseTxId TEXT NOT NULL, startDate INTEGER NOT NULL)"
        )
    }
}

// ==========================================
// 4g. MIGRASI 7 -> 8: urutan manual toko (drag & drop Kelola Toko)
// ==========================================
val MIGRATION_7_8 = object : Migration(DATABASE_VERSION - 1, DATABASE_VERSION) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // -1 = belum diurutkan manual; daftar Kelola Toko tetap urut jumlah
        // pemakaian seperti sebelumnya sampai user menyeret urutannya sendiri.
        db.execSQL("ALTER TABLE stores ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT -1")
    }
}

// ==========================================
// 4. DATABASE UTAMA (Merakit Semua Tabel)
// ==========================================

@Database(
    entities = [Transaction::class, CategoryConfig::class, SavingTarget::class, Debt::class, Account::class, Store::class, DebtPayment::class, SavingDeposit::class, CardInstallment::class],
    version = DATABASE_VERSION,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appDao(): AppDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase = INSTANCE ?: synchronized(this) {
            val instance = Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "layzee_finance_room_db"
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8).build()
            INSTANCE = instance
            instance
        }
    }
}
