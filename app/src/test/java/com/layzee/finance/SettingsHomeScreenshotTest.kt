package com.layzee.finance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.layzee.finance.ui.settings.SettingsHomeActions
import com.layzee.finance.ui.settings.SettingsHomeContent
import com.layzee.finance.ui.settings.SettingsHomeState
import com.layzee.finance.ui.theme.LayzeeFinanceTheme
import com.layzee.finance.ui.theme.layzeeColors
import org.junit.Rule
import org.junit.Test

/**
 * Baseline screenshot beranda Settings revisi v2 (inline, seamless):
 * Tampilan + Keamanan inline, empat baris navigasi (tanpa footer versi).
 * Angka ringkasan adalah contoh, sama seperti mockup yang disetujui.
 */
class SettingsHomeScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    @Composable
    private fun Content(isDark: Boolean) {
        LayzeeFinanceTheme(darkTheme = isDark) {
            val colors = MaterialTheme.layzeeColors
            Box(
                Modifier
                    .fillMaxSize()
                    .background(colors.background)
            ) {
                SettingsHomeContent(
                    state = SettingsHomeState(
                        theme = "system",
                        languageLabel = "Indonesia",
                        currencyLabel = "Rupiah",
                        lockMode = "none",
                        accountsSummary = "4 akun • total Rp 36.676.000",
                        categoriesSummary = "12 kategori • 101 subkategori",
                        storesSummary = "31 toko",
                        dataSummary = "Backup • Ekspor Data"
                    ),
                    actions = SettingsHomeActions(
                        onThemePick = {},
                        onLanguageClick = {},
                        onCurrencyClick = {},
                        onLockPick = {},
                        onChangePinClick = {},
                        onNavigate = {}
                    )
                )
            }
        }
    }

    @Test
    fun settingsHome_light() {
        paparazzi.snapshot { Content(isDark = false) }
    }

    @Test
    fun settingsHome_dark() {
        paparazzi.snapshot { Content(isDark = true) }
    }
}
