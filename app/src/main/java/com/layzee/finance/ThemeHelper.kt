package com.layzee.finance

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable

/** Tema aplikasi: "system" (default), "light", "dark". */
object ThemeHelper {
    private const val PREFS = "layzee_finance_prefs"
    private const val KEY_THEME = "app_theme"

    fun getTheme(context: Context): String = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_THEME, "system") ?: "system"

    fun setTheme(
        context: Context,
        theme: String,
        sync: Boolean = false
    ) {
        val editor = context
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME, theme)
        // sync = commit(): nilai WAJIB sudah di disk sebelum pemanggil me-restart aplikasi (restore)
        if (sync) editor.commit() else editor.apply()
    }

    @Composable
    fun isDarkTheme(context: Context): Boolean = when (getTheme(context)) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
}
