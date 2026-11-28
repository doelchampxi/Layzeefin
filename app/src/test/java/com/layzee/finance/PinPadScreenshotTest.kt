package com.layzee.finance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.layzee.finance.ui.theme.LayzeeFinanceTheme
import com.layzee.finance.ui.theme.layzeeColors
import org.junit.Rule
import org.junit.Test

/**
 * Screenshot test untuk PinPad (komponen ASLI dari ui/LockScreen.kt).
 * Verifikasi bug: angka PIN harus kelihatan di DARK maupun LIGHT mode.
 * Warna kini dari design system (layzeeColors) lewat tema.
 */
class PinPadScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    @Composable
    private fun Content(isDark: Boolean) {
        LayzeeFinanceTheme(darkTheme = isDark) {
            val colors = MaterialTheme.layzeeColors
            Box(Modifier.background(colors.surface).padding(24.dp)) {
                PinPad(onDigit = {}, onBack = {})
            }
        }
    }

    @Test
    fun pinPad_dark() {
        paparazzi.snapshot { Content(isDark = true) }
    }

    @Test
    fun pinPad_light() {
        paparazzi.snapshot { Content(isDark = false) }
    }
}
