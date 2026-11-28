package com.layzee.finance

import android.content.Context
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Test Robolectric untuk format uang USD/IDR & perilaku field nominal. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MoneyFormattingTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before
    fun clearPrefs() {
        context.getSharedPreferences("layzee_finance_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun formatMoneyUsd() {
        assertEquals("$2,420,000", formatMoney(context, 2420000L))
        assertEquals("-$1,500", formatMoney(context, -1500L))
        assertEquals("$0", formatMoney(context, 0L))
    }

    @Test
    fun formatMoneyIdr() {
        CurrencyHelper.setCode(context, "IDR")
        assertEquals("Rp 2.420.000", formatMoney(context, 2420000L))
        assertEquals("-Rp 2.420.000", formatMoney(context, -2420000L))
    }

    @Test
    fun formatMoneyPlainGroupingDiffersPerCurrency() {
        assertEquals("2,420,000", formatMoneyPlain(context, 2420000L))
        CurrencyHelper.setCode(context, "IDR")
        assertEquals("2.420.000", formatMoneyPlain(context, 2420000L))
    }

    @Test
    fun formatMoneyShortUsd() {
        assertEquals("$2.4M", formatMoneyShort(context, 2400000L))
        assertEquals("$1.5K", formatMoneyShort(context, 1500L))
        assertEquals("$999", formatMoneyShort(context, 999L))
        assertEquals("-$2.4M", formatMoneyShort(context, -2400000L))
    }

    @Test
    fun formatMoneyShortIdr() {
        CurrencyHelper.setCode(context, "IDR")
        assertEquals("Rp 2,4 jt", formatMoneyShort(context, 2400000L))
        assertEquals("Rp 500 rb", formatMoneyShort(context, 500000L))
        assertEquals("Rp 750", formatMoneyShort(context, 750L))
    }

    @Test
    fun amountFieldFormatsAndKeepsCursorAtEnd() {
        val result = formatAmountField(context, TextFieldValue("2420000", TextRange(7)))
        assertEquals("2,420,000", result.text)
        assertEquals(9, result.selection.start)
    }

    @Test
    fun amountFieldEmptyStaysEmpty() {
        val result = formatAmountField(context, TextFieldValue("abc", TextRange(3)))
        assertEquals("", result.text)
        assertEquals(0, result.selection.start)
    }
}
