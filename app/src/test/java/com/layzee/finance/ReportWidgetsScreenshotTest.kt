package com.layzee.finance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.layzee.finance.ui.theme.LayzeeFinanceTheme
import com.layzee.finance.ui.theme.layzeeColors
import org.junit.Rule
import org.junit.Test

/** Baseline screenshot: komponen ASLI ReportScreen (BudgetCard + PieChartPolyline). */
class ReportWidgetsScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    @Composable
    private fun Content(isDark: Boolean) {
        val ctx = LocalContext.current
        LayzeeFinanceTheme(darkTheme = isDark) {
            val colors = MaterialTheme.layzeeColors
            Column(
                Modifier
                    .fillMaxSize()
                    .background(colors.background)
                    .padding(20.dp)
            ) {
                BudgetCard(
                    monthLabel = "November 2026",
                    spent = 2_450_000L,
                    budget = 4_000_000L,
                    remainingDays = 6,
                    onSetBudget = {},
                    context = ctx
                )
                Spacer(Modifier.height(16.dp))
                Box(Modifier.weight(1f)) {
                    PieChartPolyline(
                        dataList =
                            listOf(
                                "Makanan" to 900_000L,
                                "Transport" to 650_000L,
                                "Belanja" to 500_000L,
                                "Lainnya" to 400_000L
                            ),
                        total = 2_450_000L,
                        selectedIndex = 0
                    )
                }
            }
        }
    }

    @Test
    fun reportWidgets_light() {
        paparazzi.snapshot { Content(isDark = false) }
    }

    @Test
    fun reportWidgets_dark() {
        paparazzi.snapshot { Content(isDark = true) }
    }
}
