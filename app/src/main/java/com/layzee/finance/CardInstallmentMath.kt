package com.layzee.finance

/** Matematika cicilan kartu kredit (murni, teruji unit). Bunga FLAT dari pokok awal,
 *  pola cicilan kartu kredit Indonesia: angsuran = porsi pokok + bunga tetap per bulan. */
object CardInstallmentMath {
    /** Bunga per bulan dari persen (desimal boleh): round(principal x pct / 100). */
    fun monthlyInterest(principal: Long, percentPerMonth: Double): Long {
        if (principal <= 0 || percentPerMonth <= 0.0) return 0L
        return kotlin.math.round(principal * percentPerMonth / 100.0).toLong()
    }

    /** Porsi pokok bulan ke-index (0-based): bagi rata, SISA bagi masuk bulan terakhir. */
    fun principalPortion(principal: Long, months: Int, index: Int): Long {
        if (months <= 0 || index < 0 || index >= months) return 0L
        val base = principal / months
        return if (index == months - 1) principal - base * (months - 1) else base
    }

    /** Total bayar bulan ke-index = porsi pokok bulan itu + bunga bulanan. */
    fun monthlyTotal(principal: Long, months: Int, index: Int, monthlyInterest: Long): Long = principalPortion(principal, months, index) + monthlyInterest

    /** Sisa pokok sesudah [monthsPaid] bulan terbayar: jumlah porsi pokok bulan-bulan sisa. */
    fun remainingPrincipal(principal: Long, months: Int, monthsPaid: Int): Long {
        if (months <= 0 || monthsPaid >= months) return 0L
        return (monthsPaid.coerceAtLeast(0) until months).sumOf { principalPortion(principal, months, it) }
    }

    /** Bunga yang ikut dibayar saat pelunasan dipercepat (ronde 11, model Bang):
     *  bunga GUGUR (waived, pola kartu kredit) -> 0; bunga TETAP dibayar (pola paylater flat)
     *  -> bunga bulanan x jumlah bulan sisa. */
    fun payoffInterest(monthlyInterest: Long, months: Int, monthsPaid: Int, waived: Boolean): Long {
        if (waived || monthlyInterest <= 0L) return 0L
        val remaining = months - monthsPaid
        return if (remaining > 0) monthlyInterest * remaining else 0L
    }
}
