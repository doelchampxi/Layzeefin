package com.layzee.finance

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import java.util.Locale

/** Helper pengaturan bahasa aplikasi: "system" (default), "id", "en". */
object LocaleHelper {
    private const val PREFS = "layzee_finance_prefs"
    private const val KEY_LANG = "app_language"

    fun getLanguage(context: Context): String = context
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getString(KEY_LANG, "system") ?: "system"

    fun setLanguage(
        context: Context,
        lang: String,
        sync: Boolean = false
    ) {
        val editor = context
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANG, lang)
        if (sync) editor.commit() else editor.apply()
    }

    fun resolveLocale(context: Context): Locale = when (getLanguage(context)) {
        "id" -> {
            Locale("id", "ID")
        }

        "en" -> {
            Locale.ENGLISH
        }

        // "system": bila bahasa HP bukan Indonesia/Inggris (mis. Prancis/Jepang),
        // fallback eksplisit ke Inggris — jangan Locale.getDefault() (resource default = Indonesia).
        else -> {
            val sysLang = Locale.getDefault().language
            if (sysLang == "id" || sysLang == "in") Locale("id", "ID") else Locale.ENGLISH
        }
    }

    fun wrapContext(context: Context): Context {
        val locale = resolveLocale(context)
        Locale.setDefault(locale)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        return if (Build.VERSION.SDK_INT >= 17) {
            context.createConfigurationContext(config)
        } else {
            @Suppress("DEPRECATION")
            context.resources.updateConfiguration(config, context.resources.displayMetrics)
            context
        }
    }
}
