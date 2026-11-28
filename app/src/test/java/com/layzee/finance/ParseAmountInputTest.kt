package com.layzee.finance

import org.junit.Assert.assertEquals
import org.junit.Test

/** Test unit murni JVM untuk parsing nominal & keamanan field CSV. */
class ParseAmountInputTest {

    @Test
    fun parsesGroupedNumbers() {
        assertEquals(2420000L, parseAmountInput("2.420.000"))
        assertEquals(2420000L, parseAmountInput("Rp 2,420,000"))
        assertEquals(1500L, parseAmountInput("1500"))
    }

    @Test
    fun emptyOrInvalidReturnsDefault() {
        assertEquals(0L, parseAmountInput(""))
        assertEquals(0L, parseAmountInput("abc"))
        assertEquals(500L, parseAmountInput("", 500L))
        assertEquals(500L, parseAmountInput("Rp", 500L))
    }

    @Test
    fun overflowReturnsDefault() {
        assertEquals(0L, parseAmountInput("99999999999999999999999999"))
        assertEquals(42L, parseAmountInput("99999999999999999999999999", 42L))
    }

    @Test
    fun leadingZerosParseNormally() {
        assertEquals(7L, parseAmountInput("007"))
        assertEquals(0L, parseAmountInput("0"))
    }

    @Test
    fun csvFieldQuotesAndEscapes() {
        assertEquals("\"a;b\"", csvField("a;b"))
        assertEquals("\"say \"\"hi\"\"\"", csvField("say \"hi\""))
        assertEquals("\"\"", csvField(""))
    }
}
