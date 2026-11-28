package com.layzee.finance

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.layzee.finance.ui.icons.PhosphorIcons
import com.layzee.finance.ui.theme.LayzeeFinanceTheme
import com.layzee.finance.ui.theme.layzeeColors
import org.junit.Rule
import org.junit.Test

/**
 * REPRODUKSI SETIA blok visual utama DebtScreen + SavingsScreen (kedua layar
 * butuh MainViewModel + Room sehingga tidak bisa dirender terisolasi).
 * Ukuran, warna, dan string persis dari file layar masing-masing.
 */
class DebtSavingsReproScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    @Composable
    private fun ColumnScope.DebtHeader() {
        val ctx = LocalContext.current
        val colors = MaterialTheme.layzeeColors
        Text(
            stringResource(R.string.debt_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            color = colors.ink
        )
        Text(
            stringResource(R.string.debt_total_remaining, formatMoneyShort(ctx, 1_200_000L)),
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().background(colors.surfaceSoft, RoundedCornerShape(999.dp)).padding(4.dp)) {
            val tabs = listOf(stringResource(R.string.debt_tab_owe), stringResource(R.string.debt_tab_receivable))
            tabs.forEachIndexed { i, label ->
                val sel = i == 0
                Box(
                    Modifier
                        .weight(1f)
                        .background(if (sel) colors.ink else Color.Transparent, RoundedCornerShape(999.dp))
                        .clip(RoundedCornerShape(999.dp))
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (sel) colors.surface else colors.inkSecondary
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    @Composable
    private fun DebtCard() {
        val ctx = LocalContext.current
        val colors = MaterialTheme.layzeeColors
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            elevation = CardDefaults.cardElevation(0.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surface)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    Text(
                        "Budi",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.ink
                    )
                    Text(
                        stringResource(
                            R.string.debt_remaining,
                            formatMoneyShort(ctx, 1_200_000L),
                            formatMoneyShort(ctx, 2_000_000L)
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkSecondary
                    )
                }
                LinearProgressIndicator(
                    progress = { 0.4f },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    color = colors.brand,
                    trackColor = colors.surfaceSoft,
                    strokeCap = StrokeCap.Round
                )
                Button(
                    onClick = {},
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    elevation = ButtonDefaults.buttonElevation(0.dp),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = colors.brand,
                            contentColor = colors.selectedFg
                        )
                ) { Text(stringResource(R.string.debt_pay), fontWeight = FontWeight.Bold) }
            }
        }
    }

    @Composable
    private fun DebtBlock(isDark: Boolean) {
        LayzeeFinanceTheme(darkTheme = isDark) {
            val colors = MaterialTheme.layzeeColors
            Column(
                Modifier
                    .background(colors.background)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                DebtHeader()
                DebtCard()
            }
        }
    }

    @Composable
    private fun SavingsCardHeader() {
        val ctx = LocalContext.current
        val colors = MaterialTheme.layzeeColors
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    Modifier
                        .background(colors.surfaceSoft, RoundedCornerShape(12.dp))
                        .size(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(PhosphorIcons.Savings, null, tint = colors.brand, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        "Liburan",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.ink
                    )
                    Text(
                        "${formatMoneyShort(ctx, 750_000L)} / ${formatMoneyShort(ctx, 3_000_000L)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkSecondary
                    )
                }
            }
            Text(
                "25%",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Black,
                color = colors.ink
            )
        }
    }

    @Composable
    private fun SavingsCardButtons() {
        val colors = MaterialTheme.layzeeColors
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {},
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(12.dp),
                elevation = ButtonDefaults.buttonElevation(0.dp),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = colors.brand,
                        contentColor = colors.selectedFg
                    )
            ) { Text(stringResource(R.string.sav_add), fontWeight = FontWeight.Bold) }
            Button(
                onClick = {},
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(12.dp),
                elevation = ButtonDefaults.buttonElevation(0.dp),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = colors.surfaceSoft,
                        contentColor = colors.ink
                    )
            ) { Text(stringResource(R.string.sav_withdraw), fontWeight = FontWeight.Medium) }
        }
    }

    @Composable
    private fun SavingsCard() {
        val colors = MaterialTheme.layzeeColors
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            elevation = CardDefaults.cardElevation(0.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surface)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SavingsCardHeader()
                LinearProgressIndicator(
                    progress = { 0.25f },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    color = colors.brand,
                    trackColor = colors.surfaceSoft,
                    strokeCap = StrokeCap.Round
                )
                SavingsCardButtons()
            }
        }
    }

    @Composable
    private fun SavingsBlock(isDark: Boolean) {
        LayzeeFinanceTheme(darkTheme = isDark) {
            val colors = MaterialTheme.layzeeColors
            Column(
                Modifier
                    .background(colors.background)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    stringResource(R.string.sav_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.ink
                )
                Text(
                    stringResource(R.string.sav_active, 2),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
                Spacer(Modifier.height(12.dp))
                SavingsCard()
            }
        }
    }

    @Test
    fun debt_light() {
        paparazzi.snapshot { DebtBlock(isDark = false) }
    }

    @Test
    fun debt_dark() {
        paparazzi.snapshot { DebtBlock(isDark = true) }
    }

    @Test
    fun savings_light() {
        paparazzi.snapshot { SavingsBlock(isDark = false) }
    }

    @Test
    fun savings_dark() {
        paparazzi.snapshot { SavingsBlock(isDark = true) }
    }
}
