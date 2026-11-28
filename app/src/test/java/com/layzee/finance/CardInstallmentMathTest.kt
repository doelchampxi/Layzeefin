package com.layzee.finance

import org.junit.Assert.assertEquals
import org.junit.Test

/** Uji matematika cicilan kartu: contoh Bang 3 juta, 3x, bunga 1%/bulan. */
class CardInstallmentMathTest {
    @Test
    fun interest_flatOnePercentOfThreeMillion() {
        assertEquals(30_000L, CardInstallmentMath.monthlyInterest(3_000_000L, 1.0))
    }

    @Test
    fun interest_decimalPercent() {
        assertEquals(15_000L, CardInstallmentMath.monthlyInterest(2_000_000L, 0.75))
    }

    @Test
    fun interest_zeroCases() {
        assertEquals(0L, CardInstallmentMath.monthlyInterest(3_000_000L, 0.0))
        assertEquals(0L, CardInstallmentMath.monthlyInterest(0L, 1.0))
    }

    @Test
    fun portions_evenSplit() {
        assertEquals(1_000_000L, CardInstallmentMath.principalPortion(3_000_000L, 3, 0))
        assertEquals(1_000_000L, CardInstallmentMath.principalPortion(3_000_000L, 3, 1))
        assertEquals(1_000_000L, CardInstallmentMath.principalPortion(3_000_000L, 3, 2))
    }

    @Test
    fun portions_remainderGoesToLastMonth() {
        assertEquals(333_333L, CardInstallmentMath.principalPortion(1_000_000L, 3, 0))
        assertEquals(333_333L, CardInstallmentMath.principalPortion(1_000_000L, 3, 1))
        assertEquals(333_334L, CardInstallmentMath.principalPortion(1_000_000L, 3, 2))
    }

    @Test
    fun portions_sumEqualsPrincipal() {
        val principal = 7_500_000L
        val months = 12
        val sum = (0 until months).sumOf { CardInstallmentMath.principalPortion(principal, months, it) }
        assertEquals(principal, sum)
    }

    @Test
    fun monthlyTotal_combinesPortionAndInterest() {
        assertEquals(1_030_000L, CardInstallmentMath.monthlyTotal(3_000_000L, 3, 0, 30_000L))
    }

    @Test
    fun portions_invalidIndexIsZero() {
        assertEquals(0L, CardInstallmentMath.principalPortion(3_000_000L, 3, 3))
        assertEquals(0L, CardInstallmentMath.principalPortion(3_000_000L, 0, 0))
    }

    @Test
    fun remainingPrincipal_partialAndDone() {
        // Contoh Bang: 5 juta, 6x; sesudah 1 bulan sisa pokok 5 x 833.333 + sisa bagi di bulan terakhir
        assertEquals(5_000_000L, CardInstallmentMath.remainingPrincipal(5_000_000L, 6, 0))
        assertEquals(4_166_667L, CardInstallmentMath.remainingPrincipal(5_000_000L, 6, 1))
        assertEquals(0L, CardInstallmentMath.remainingPrincipal(5_000_000L, 6, 6))
    }

    @Test
    fun payoffInterest_paylaterPaysAllRemaining() {
        // Paylater: bunga 50 ribu/bln, sisa 5 bulan -> 250 ribu tetap dibayar
        assertEquals(250_000L, CardInstallmentMath.payoffInterest(50_000L, 6, 1, waived = false))
    }

    @Test
    fun payoffInterest_creditCardWaived() {
        assertEquals(0L, CardInstallmentMath.payoffInterest(50_000L, 6, 1, waived = true))
        assertEquals(0L, CardInstallmentMath.payoffInterest(50_000L, 6, 6, waived = false))
    }
}
