package com.layzee.finance

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Rencana budget pengeluaran: nominal total untuk [durationMonths] bulan sejak [startYear]/[startMonth0]. */
data class BudgetPlan(
    val startYear: Int,
    val startMonth0: Int,
    val amount: Long,
    val durationMonths: Int
) {
    fun contains(
        year: Int,
        month0: Int
    ): Boolean {
        val s = startYear * 12 + startMonth0
        val c = year * 12 + month0
        return c in s until s + durationMonths
    }

    /** ms awal & akhir periode (inklusif). */
    fun rangeMillis(): Pair<Long, Long> {
        val s =
            Calendar.getInstance().apply {
                set(Calendar.YEAR, startYear)
                set(Calendar.MONTH, startMonth0)
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        val e =
            (s.clone() as Calendar).apply {
                add(Calendar.MONTH, durationMonths)
                add(Calendar.MILLISECOND, -1)
            }
        return s.timeInMillis to e.timeInMillis
    }

    fun totalDays(): Int {
        val (st, en) = rangeMillis()
        return ((en - st) / 86400000L + 1).toInt()
    }

    /** Label periode, mis. "Oktober 2026" atau "Okt 2026 – Jan 2027". */
    fun label(locale: Locale): String {
        val (st, en) = rangeMillis()
        return if (durationMonths == 1) {
            SimpleDateFormat("MMMM yyyy", locale).format(st)
        } else {
            SimpleDateFormat("MMM yyyy", locale).format(st) + " – " + SimpleDateFormat("MMM yyyy", locale).format(en)
        }
    }
}

/** Budget pengeluaran — satu plan aktif (durasi 1/3/6/12 bulan). */
object BudgetHelper {
    private const val PREF = "layzee_finance_budget_pref"
    private const val MIN_MONTH = 1
    private const val MAX_MONTH = 12
    private val YEAR_MONTH_REGEX = Regex("(\\d{4})-(\\d{2})")

    /** "YYYY-MM" dengan bulan 01-12; false untuk format lain ("x", "2026-13", ...). */
    fun isValidYearMonth(value: String): Boolean = parseYearMonth(value) != null

    /** Parse "YYYY-MM" -> (tahun, bulan 1-12); null bila format atau bulan rusak. */
    private fun parseYearMonth(value: String): Pair<Int, Int>? {
        val match = YEAR_MONTH_REGEX.matchEntire(value) ?: return null
        val month = match.groupValues[2].toInt()
        return if (month in MIN_MONTH..MAX_MONTH) match.groupValues[1].toInt() to month else null
    }

    fun monthKey(
        year: Int,
        month0: Int
    ): String = "%04d-%02d".format(year, month0 + 1)

    /** Baca plan aktif; fallback ke budget bulanan lama (dianggap plan 1 bulan) untuk kompatibilitas. */
    fun getBudgetPlan(
        context: Context,
        fallbackYearMonth: String? = null
    ): BudgetPlan? {
        val pref = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val start = pref.getString("budget_plan_start", null)
        val amount = pref.getLong("budget_plan_amount", 0L)
        val dur = pref.getInt("budget_plan_duration", 0)
        if (start != null && amount > 0 && dur > 0) {
            // Nilai rusak (mis. dari file backup bikinan) -> plan diabaikan, bukan crash.
            parseYearMonth(start)?.let { (y, m) -> return BudgetPlan(y, m - 1, amount, dur) }
        }
        if (fallbackYearMonth != null) {
            val old = pref.getLong("budget_$fallbackYearMonth", 0L)
            if (old > 0) {
                parseYearMonth(fallbackYearMonth)?.let { (y, m) -> return BudgetPlan(y, m - 1, old, 1) }
            }
        }
        return null
    }

    fun setBudgetPlan(
        context: Context,
        startYearMonth: String,
        amount: Long,
        durationMonths: Int,
        sync: Boolean = false
    ) {
        val editor = context
            .getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit()
            .putString("budget_plan_start", startYearMonth)
            .putLong("budget_plan_amount", amount)
            .putInt("budget_plan_duration", durationMonths)
        if (sync) editor.commit() else editor.apply()
    }

    // Kompat: API lama
    fun getBudget(
        context: Context,
        yearMonth: String
    ): Long = getBudgetPlan(context, yearMonth)?.amount ?: 0L

    fun setBudget(
        context: Context,
        yearMonth: String,
        value: Long
    ) = setBudgetPlan(context, yearMonth, value, 1)
}
