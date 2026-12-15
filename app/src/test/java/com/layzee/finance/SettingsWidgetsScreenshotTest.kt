package com.layzee.finance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.layzee.finance.ui.icons.PhosphorIcons
import com.layzee.finance.ui.settings.SectionHeader
import com.layzee.finance.ui.settings.SettingNavRow
import com.layzee.finance.ui.settings.SettingRow
import com.layzee.finance.ui.theme.LayzeeFinanceTheme
import com.layzee.finance.ui.theme.layzeeColors
import org.junit.Rule
import org.junit.Test

/** Baseline screenshot: komponen ASLI SettingsScreen (SectionHeader, SettingRow, SettingNavRow). */
class SettingsWidgetsScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    @Composable
    private fun Content(isDark: Boolean) {
        LayzeeFinanceTheme(darkTheme = isDark) {
            val colors = MaterialTheme.layzeeColors
            Column(
                Modifier
                    .background(colors.background)
                    .padding(20.dp)
            ) {
                SectionHeader("Tampilan")
                SettingRow(
                    icon = PhosphorIcons.DarkMode,
                    title = "Mode gelap",
                    subtitle = "Ikuti sistem",
                    control = { Switch(checked = isDark, onCheckedChange = {}) }
                )
                SettingRow(
                    icon = PhosphorIcons.Notifications,
                    title = "Pengingat",
                    subtitle = null,
                    control = { Switch(checked = true, onCheckedChange = {}) }
                )
                SettingNavRow(
                    icon = PhosphorIcons.Language,
                    title = "Bahasa",
                    subtitle = "Indonesia",
                    onClick = {}
                )
            }
        }
    }

    @Test
    fun settingsWidgets_light() {
        paparazzi.snapshot { Content(isDark = false) }
    }

    @Test
    fun settingsWidgets_dark() {
        paparazzi.snapshot { Content(isDark = true) }
    }
}
