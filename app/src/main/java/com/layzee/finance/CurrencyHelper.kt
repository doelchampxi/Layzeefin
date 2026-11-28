package com.layzee.finance

import android.content.Context

/** Pengaturan mata uang global aplikasi. Default: USD. */
object CurrencyHelper {
    data class Currency(
        val code: String,
        val symbol: String,
        val name: String
    )

    val CURRENCIES =
        listOf(
            Currency("USD", "$", "US Dollar"),
            Currency("IDR", "Rp", "Rupiah"),
            Currency("EUR", "€", "Euro"),
            Currency("GBP", "£", "British Pound"),
            Currency("JPY", "¥", "Japanese Yen"),
            Currency("SGD", "S$", "Singapore Dollar"),
            Currency("MYR", "RM", "Malaysian Ringgit"),
            Currency("THB", "฿", "Thai Baht"),
            Currency("PHP", "₱", "Philippine Peso"),
            Currency("INR", "₹", "Indian Rupee"),
            Currency("AUD", "A$", "Australian Dollar"),
            Currency("CAD", "C$", "Canadian Dollar"),
            Currency("CNY", "¥", "Chinese Yuan"),
            Currency("KRW", "₩", "South Korean Won"),
            Currency("HKD", "HK$", "Hong Kong Dollar")
        )

    private const val PREFS = "layzee_finance_prefs"
    private const val KEY_CURRENCY = "app_currency"

    fun getCode(context: Context): String = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_CURRENCY, "USD") ?: "USD"

    fun setCode(
        context: Context,
        code: String,
        sync: Boolean = false
    ) {
        val editor = context
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CURRENCY, code)
        if (sync) editor.commit() else editor.apply()
    }

    fun get(context: Context): Currency = CURRENCIES.find { it.code == getCode(context) } ?: CURRENCIES[0]
}
