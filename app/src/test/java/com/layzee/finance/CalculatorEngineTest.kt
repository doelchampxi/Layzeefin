package com.layzee.finance

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Kalkulator nominal form Catat: backspace hapus satu karakter dan
 * "Pakai hasil" mengevaluasi ekspresi berjalan dulu (perintah Bang).
 */
class CalculatorEngineTest {
    private fun CalculatorEngine.type(keys: String) {
        keys.forEach { press(it.toString()) }
    }

    @Test
    fun useResult_evaluatesPendingExpressionWithoutEquals() {
        val engine = CalculatorEngine()
        engine.type("50000+20000")
        assertEquals("70000", engine.useResult())
    }

    @Test
    fun useResult_trailingOperatorIgnored() {
        val engine = CalculatorEngine()
        engine.type("50000+")
        assertEquals("50000", engine.useResult())
    }

    @Test
    fun useResult_plainNumberAndAfterEquals() {
        val plain = CalculatorEngine()
        plain.type("12345")
        assertEquals("12345", plain.useResult())

        val afterEquals = CalculatorEngine()
        afterEquals.type("50000+20000=")
        assertEquals("70000", afterEquals.display)
        assertEquals("70000", afterEquals.useResult())
    }

    @Test
    fun backspace_deletesOneCharacterAtATime() {
        val engine = CalculatorEngine()
        engine.type("50000")
        engine.press(CalculatorEngine.BACKSPACE)
        assertEquals("5000", engine.display)
        engine.press(CalculatorEngine.BACKSPACE)
        assertEquals("500", engine.display)
    }

    @Test
    fun backspace_untilEmptyIsSafe() {
        val engine = CalculatorEngine()
        engine.type("12")
        engine.press(CalculatorEngine.BACKSPACE)
        assertEquals("1", engine.display)
        engine.press(CalculatorEngine.BACKSPACE)
        assertEquals("0", engine.display)
        // Backspace di keadaan kosong tidak crash dan tetap "0".
        engine.press(CalculatorEngine.BACKSPACE)
        assertEquals("0", engine.display)
        // Mengetik lagi sesudah kosong berjalan normal.
        engine.type("7")
        assertEquals("7", engine.display)
    }

    @Test
    fun backspace_afterOperatorDeletesOperator() {
        val engine = CalculatorEngine()
        engine.type("50000+")
        engine.press(CalculatorEngine.BACKSPACE)
        assertEquals("50000", engine.display)
        // Operator hilang: pakai hasil = angka itu sendiri, dan angka
        // bisa diedit lagi digit demi digit.
        assertEquals("50000", engine.useResult())
        engine.press(CalculatorEngine.BACKSPACE)
        assertEquals("5000", engine.display)
    }

    @Test
    fun backspace_fixesTypoMidCalculation() {
        val engine = CalculatorEngine()
        engine.type("50000+20001")
        engine.press(CalculatorEngine.BACKSPACE)
        engine.type("0")
        assertEquals("70000", engine.useResult())
    }

    @Test
    fun clear_stillClearsEverything() {
        val engine = CalculatorEngine()
        engine.type("50000+20000")
        engine.press("C")
        assertEquals("0", engine.display)
        assertEquals("", engine.history)
        assertEquals("0", engine.useResult())
    }
}
