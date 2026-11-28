package com.layzee.finance

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Test Robolectric untuk pengaturan mata uang (SharedPreferences asli di JVM). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CurrencyHelperTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before
    fun clearPrefs() {
        context.getSharedPreferences("layzee_finance_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun defaultCurrencyIsUsd() {
        assertEquals("USD", CurrencyHelper.getCode(context))
        assertEquals("$", CurrencyHelper.get(context).symbol)
    }

    @Test
    fun setAndGetRoundTrip() {
        CurrencyHelper.setCode(context, "IDR")
        assertEquals("IDR", CurrencyHelper.getCode(context))
        val c = CurrencyHelper.get(context)
        assertEquals("Rp", c.symbol)
        assertEquals("Rupiah", c.name)
    }

    @Test
    fun unknownCodeFallsBackToUsd() {
        CurrencyHelper.setCode(context, "XXX")
        assertEquals("XXX", CurrencyHelper.getCode(context))
        assertEquals("USD", CurrencyHelper.get(context).code)
    }

    @Test
    fun currencyListIsSane() {
        val codes = CurrencyHelper.CURRENCIES.map { it.code }
        assertEquals(codes.size, codes.toSet().size)
        assertEquals("USD", CurrencyHelper.CURRENCIES[0].code)
    }
}
