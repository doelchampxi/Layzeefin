package com.layzee.finance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.layzee.finance.ui.icons.PhosphorIcons
import com.layzee.finance.ui.theme.LayzeeFinanceTheme
import com.layzee.finance.ui.theme.layzeeColors
import org.junit.Rule
import org.junit.Test

/**
 * REPRODUKSI SETIA kolom statis LockScreen (LockScreen asli membaca mode kunci
 * dan bisa memicu BiometricPrompt, tidak aman dirender di lingkungan snapshot).
 * Ukuran/warna kini dari design system; PinPad-nya komponen ASLI.
 */
class LockReproScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    @Composable
    private fun Content(isDark: Boolean) {
        LayzeeFinanceTheme(darkTheme = isDark) {
            val colors = MaterialTheme.layzeeColors
            Column(
                Modifier.background(colors.surface).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    PhosphorIcons.Fingerprint,
                    contentDescription = null,
                    tint = colors.brand,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(R.string.set_lock_unlock),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = colors.ink
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.set_lock_enter_pin),
                    color = colors.inkSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(6) {
                        Box(Modifier.size(14.dp).background(colors.border, CircleShape))
                    }
                }
                Spacer(Modifier.height(24.dp))
                PinPad(onDigit = {}, onBack = {})
            }
        }
    }

    @Test
    fun lockRepro_light() {
        paparazzi.snapshot { Content(isDark = false) }
    }

    @Test
    fun lockRepro_dark() {
        paparazzi.snapshot { Content(isDark = true) }
    }
}
