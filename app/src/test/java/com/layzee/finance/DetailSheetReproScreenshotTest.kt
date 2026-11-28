package com.layzee.finance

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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.layzee.finance.ui.theme.LayzeeFinanceTheme
import com.layzee.finance.ui.theme.layzeeColors
import org.junit.Rule
import org.junit.Test

/**
 * REPRODUKSI SETIA isi HistoryDetailSheet (ui/DetailSheet.kt). Sheet aslinya
 * memakai ModalBottomSheet (jendela terpisah) yang tidak tertangkap Paparazzi
 * (golden-nya terbukti layar kosong), jadi yang direproduksi adalah kolom
 * kontennya persis: ukuran, warna, dan susunannya. Warna kini dari design system.
 */
class DetailSheetReproScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    private data class Row(val number: String, val label: String, val date: String, val amount: String)

    private val rows =
        listOf(
            Row("1", "Cicilan", "3 Nov 2026", "Rp 400.000"),
            Row("2", "Cicilan", "3 Okt 2026", "Rp 400.000")
        )

    @Composable
    private fun ColumnScope.SheetSummary(accent: Color, progress: Float) {
        val colors = MaterialTheme.layzeeColors
        val type = MaterialTheme.typography
        Text("Pinjaman Budi", fontWeight = FontWeight.Bold, style = type.titleLarge, color = colors.ink)
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .background(accent.copy(alpha = 0.12f), RoundedCornerShape(999.dp))
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Text("Hutang", style = type.labelSmall, fontWeight = FontWeight.Bold, color = accent, letterSpacing = 1.sp)
        }
        Spacer(Modifier.height(12.dp))
        Text("Total", style = type.bodyMedium, color = colors.inkSecondary)
        Text("Rp 2.000.000", style = type.headlineSmall, fontWeight = FontWeight.Black, color = colors.ink)
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(10.dp),
            color = accent,
            trackColor = colors.surfaceSoft,
            strokeCap = StrokeCap.Round
        )
        Spacer(Modifier.height(6.dp))
        Text("${(progress * 100).toInt()}%", style = type.labelMedium, fontWeight = FontWeight.Bold, color = accent)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("Terbayar", style = type.bodySmall, color = colors.inkSecondary)
                Text("Rp 800.000", style = type.bodyLarge, fontWeight = FontWeight.Bold, color = colors.ink)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Sisa", style = type.bodySmall, color = colors.inkSecondary)
                Text("Rp 1.200.000", style = type.bodyLarge, fontWeight = FontWeight.Bold, color = colors.ink)
            }
        }
    }

    @Composable
    private fun ColumnScope.HistoryList(accent: Color) {
        val colors = MaterialTheme.layzeeColors
        val type = MaterialTheme.typography
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Riwayat", fontWeight = FontWeight.Bold, style = type.titleSmall, color = colors.ink)
            Text("${rows.size}x", style = type.bodySmall, color = colors.inkSecondary)
        }
        Spacer(Modifier.height(8.dp))
        rows.forEach { r ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(30.dp)
                        .background(accent.copy(alpha = 0.12f), RoundedCornerShape(999.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(r.number, style = type.labelMedium, fontWeight = FontWeight.Bold, color = accent)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.label, fontWeight = FontWeight.Medium, style = type.bodyMedium, color = colors.ink)
                    Text(r.date, style = type.bodySmall, color = colors.inkSecondary)
                }
                Text(r.amount, fontWeight = FontWeight.Bold, style = type.bodyMedium, color = colors.ink)
            }
        }
    }

    @Composable
    private fun Content(isDark: Boolean) {
        LayzeeFinanceTheme(darkTheme = isDark) {
            val colors = MaterialTheme.layzeeColors
            val accent = colors.expense
            Column(
                Modifier
                    .background(colors.background)
                    .padding(16.dp)
            ) {
                Column(
                    Modifier
                        .background(colors.surface, RoundedCornerShape(24.dp))
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 20.dp, bottom = 28.dp)
                ) {
                    SheetSummary(accent, progress = 0.4f)
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = colors.inkSecondary.copy(alpha = 0.2f))
                    Spacer(Modifier.height(12.dp))
                    HistoryList(accent)
                }
            }
        }
    }

    @Test
    fun detailSheet_light() {
        paparazzi.snapshot { Content(isDark = false) }
    }

    @Test
    fun detailSheet_dark() {
        paparazzi.snapshot { Content(isDark = true) }
    }

    // ===== Repro TransactionDetailSheet (ronde feedback 2): catatan panjang tampil utuh =====

    @Composable
    private fun TxRow(label: String, value: String) {
        val colors = MaterialTheme.layzeeColors
        val type = MaterialTheme.typography
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            Text(label, style = type.bodyMedium, color = colors.inkSecondary, modifier = Modifier.width(96.dp))
            Text(value, style = type.bodyMedium, fontWeight = FontWeight.Medium, color = colors.ink, modifier = Modifier.weight(1f))
        }
    }

    @Composable
    private fun TxDetailContent(isDark: Boolean) {
        LayzeeFinanceTheme(darkTheme = isDark) {
            val colors = MaterialTheme.layzeeColors
            val type = MaterialTheme.typography
            Column(
                Modifier
                    .background(colors.background)
                    .padding(16.dp)
            ) {
                Column(
                    Modifier
                        .background(colors.surface, RoundedCornerShape(24.dp))
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 20.dp, bottom = 28.dp)
                ) {
                    Text("Lain-lain - Hutang/Piutang", fontWeight = FontWeight.Bold, style = type.titleLarge, color = colors.ink)
                    Spacer(Modifier.height(4.dp))
                    Text("Rp 100.000", style = type.headlineSmall, fontWeight = FontWeight.Black, color = colors.income)
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = colors.inkSecondary.copy(alpha = 0.2f))
                    Spacer(Modifier.height(6.dp))
                    TxRow("Tanggal", "Kamis, 26 November 2026")
                    TxRow("Jenis", "Pemasukan")
                    TxRow("Sumber", "ke BCA")
                    TxRow("Catatan", "Terima Cicilan Piutang: Gembos, cicilan bulan November, dibayar lewat transfer sesudah gajian, sisanya dua kali lagi")
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            Modifier.weight(1f).height(50.dp).background(colors.brand, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Edit Transaksi", fontWeight = FontWeight.Bold, color = colors.selectedFg)
                        }
                        Box(
                            Modifier.weight(1f).height(50.dp).background(colors.expense.copy(alpha = 0.12f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Hapus Transaksi", fontWeight = FontWeight.Bold, color = colors.expense)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun txDetail_light() {
        paparazzi.snapshot { TxDetailContent(isDark = false) }
    }

    @Test
    fun txDetail_dark() {
        paparazzi.snapshot { TxDetailContent(isDark = true) }
    }
}
