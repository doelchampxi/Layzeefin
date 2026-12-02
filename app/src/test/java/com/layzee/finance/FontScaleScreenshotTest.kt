package com.layzee.finance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.layzee.finance.ui.components.EmptyState
import com.layzee.finance.ui.components.EmptyStateAction
import com.layzee.finance.ui.components.LayzeeBottomBar
import com.layzee.finance.ui.components.LayzeePrimaryButton
import com.layzee.finance.ui.components.SummaryBlocks
import com.layzee.finance.ui.icons.PhosphorIcons
import com.layzee.finance.ui.theme.LayzeeFinanceTheme
import com.layzee.finance.ui.theme.LayzeeSpacing
import com.layzee.finance.ui.theme.layzeeColors
import org.junit.Rule
import org.junit.Test

/**
 * Cek skala font sistem besar (1.3x): komponen bersama yang paling rapat
 * teksnya (bar bawah, keadaan kosong beraksi, tombol utama, ringkasan)
 * tidak boleh kepotong atau tumpang tindih. Golden direkam pertama kali
 * saat build verifikasi ronde aksesibilitas (2 Des 2026).
 */
class FontScaleScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(fontScale = 1.3f))

    @Composable
    private fun Canvas(isDark: Boolean) {
        LayzeeFinanceTheme(darkTheme = isDark) {
            val colors = MaterialTheme.layzeeColors
            Column(Modifier.background(colors.background)) {
                Column(Modifier.padding(LayzeeSpacing.xl)) {
                    SummaryBlocks(expenseText = "Rp 2,45 jt", incomeText = "Rp 5 jt")
                    Spacer(Modifier.height(LayzeeSpacing.lg))
                    EmptyState(
                        icon = PhosphorIcons.Savings,
                        title = "Belum ada target tabungan",
                        subtitle = "Bikin target pertamamu biar nabungnya ada arah.",
                        action = EmptyStateAction("Buat Target") {}
                    )
                    Spacer(Modifier.height(LayzeeSpacing.lg))
                    LayzeePrimaryButton(text = "SIMPAN", onClick = {})
                }
                LayzeeBottomBar(
                    currentIndex = 0,
                    labels = listOf("Catat", "Tabungan", "Utang", "Laporan", "Setelan"),
                    onSelect = {}
                )
            }
        }
    }

    @Test
    fun font_scale_large_light() {
        paparazzi.snapshot { Canvas(isDark = false) }
    }

    @Test
    fun font_scale_large_dark() {
        paparazzi.snapshot { Canvas(isDark = true) }
    }
}
