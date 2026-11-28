package com.layzee.finance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.layzee.finance.ui.components.AccountChip
import com.layzee.finance.ui.components.BalanceHeader
import com.layzee.finance.ui.components.EmptyState
import com.layzee.finance.ui.components.LayzeeBottomBar
import com.layzee.finance.ui.components.SectionHeader
import com.layzee.finance.ui.components.SummaryBlocks
import com.layzee.finance.ui.components.TransactionDisplay
import com.layzee.finance.ui.components.TransactionRow
import com.layzee.finance.ui.icons.PhosphorIcons
import com.layzee.finance.ui.theme.LayzeeFinanceTheme
import com.layzee.finance.ui.theme.LayzeeSpacing
import com.layzee.finance.ui.theme.layzeeColors
import org.junit.Rule
import org.junit.Test

/** Screenshot coverage for the shared Daak-clean components (Task 2). */
class ComponentsScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    @Composable
    private fun Canvas(isDark: Boolean) {
        LayzeeFinanceTheme(darkTheme = isDark) {
            val colors = MaterialTheme.layzeeColors
            Column(Modifier.background(colors.background)) {
                Column(Modifier.padding(LayzeeSpacing.xl)) {
                    BalanceHeader(
                        monthLabel = "November 2026",
                        balanceText = "Rp 13.980.000",
                        onPrevMonth = {},
                        onNextMonth = {}
                    )
                    Spacer(Modifier.height(LayzeeSpacing.lg))
                    SummaryBlocks(expenseText = "Rp 2,45 jt", incomeText = "Rp 5 jt")
                    Spacer(Modifier.height(LayzeeSpacing.xl))
                    SectionHeader(title = "Terbaru", actionText = "Lihat semua", onAction = {})
                    TransactionRow(
                        data =
                            TransactionDisplay(
                                categoryName = "Makanan",
                                iconKey = "restaurant",
                                title = "Makanan",
                                subtitle = "Cash • Hari ini",
                                amountText = "-Rp 45.000",
                                isIncome = false
                            ),
                        onClick = {}
                    )
                    TransactionRow(
                        data =
                            TransactionDisplay(
                                categoryName = "Gaji",
                                iconKey = null,
                                title = "Gaji",
                                subtitle = "BCA • Kemarin",
                                amountText = "+Rp 5.000.000",
                                isIncome = true
                            ),
                        onClick = {}
                    )
                    Spacer(Modifier.height(LayzeeSpacing.md))
                    AccountChip(name = "Cash", balanceText = "Rp 1,5 jt", selected = true, onClick = {})
                    EmptyState(
                        icon = PhosphorIcons.ReceiptLong,
                        title = "Belum ada transaksi",
                        subtitle = "Transaksi pertama dicatat dari Beranda"
                    )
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
    fun components_light() {
        paparazzi.snapshot { Canvas(isDark = false) }
    }

    @Test
    fun components_dark() {
        paparazzi.snapshot { Canvas(isDark = true) }
    }
}
