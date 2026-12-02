package com.layzee.finance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.layzee.finance.ui.components.AccountChip
import com.layzee.finance.ui.components.CategoryIconBadge
import com.layzee.finance.ui.components.LayzeeBottomBar
import com.layzee.finance.ui.icons.PhosphorIcons
import com.layzee.finance.ui.theme.LayzeeFinanceTheme
import com.layzee.finance.ui.theme.layzeeColors
import org.junit.Rule
import org.junit.Test

/**
 * Replika formulir Home (page Record) untuk screenshot regresi.
 * Setia kode HomeScreen sekarang: urutan Kategori, Subkategori, Toko,
 * Sumber, slot info kartu 26dp (kosong saat akun biasa terpilih), trio,
 * field nominal, SIMPAN. Saldo 36sp, spasi antar komponen dibagi rata,
 * trio dan SIMPAN versi ramping (2 Des 2026).
 */
class HomeFormReproScreenshotTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    private val cats =
        listOf(
            "Makanan" to "restaurant",
            "Transport" to "directions_car",
            "Belanja" to "shopping_bag",
            "Tagihan" to "receipt",
            "Kesehatan" to "favorite",
            "Hiburan" to "sports_esports",
            "Pendidikan" to "school",
            "Lainnya" to null
        )

    @Composable
    private fun SectionLabel(text: String) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.layzeeColors.inkSecondary,
            letterSpacing = 1.5.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
        )
    }

    @Composable
    private fun FormHead() {
        val colors = MaterialTheme.layzeeColors
        Column(Modifier.background(colors.background)) {
            FormTop()
            FormCategories()
            FormSubcategory()
            FormStore()
            FormAccounts()
            FormTrio()
            FormAmount()
        }
    }

    @Composable
    private fun FormTop() {
        val colors = MaterialTheme.layzeeColors
        Column {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 11.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    stringResource(R.string.home_total_balance),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.inkSecondary,
                    letterSpacing = 1.5.sp
                )
                Text(
                    "Rp 13.980.000",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.ink,
                    letterSpacing = (-0.5).sp
                )
            }
            FormSummaryCard()
            FormTypeToggle()
        }
    }

    @Composable
    private fun FormSummaryCard() {
        val colors = MaterialTheme.layzeeColors
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .background(colors.surface, RoundedCornerShape(20.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Pemasukan · November", style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary)
                Text("+ Rp 5.250.000", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.income)
            }
            Box(modifier = Modifier.size(width = 1.dp, height = 36.dp).background(colors.border))
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Pengeluaran · November", style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary)
                Text("- Rp 3.410.000", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.expense)
            }
        }
    }

    @Composable
    private fun FormTypeToggle() {
        val colors = MaterialTheme.layzeeColors
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 9.dp)
                    .background(colors.surfaceSoft, RoundedCornerShape(999.dp))
                    .padding(4.dp)
        ) {
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .background(colors.selectedBg, RoundedCornerShape(999.dp))
                        .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Pengeluaran",
                    fontWeight = FontWeight.Bold,
                    color = colors.selectedFg,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Box(
                modifier = Modifier.weight(1f).padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Pemasukan",
                    fontWeight = FontWeight.Bold,
                    color = colors.inkSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }

    @Composable
    private fun FormCategories() {
        val colors = MaterialTheme.layzeeColors
        Column {
            SectionLabel(stringResource(R.string.home_category))
            Row(
                modifier =
                    Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                cats.forEachIndexed { idx, (name, key) ->
                    val sel = idx == 0
                    Row(
                        modifier =
                            Modifier
                                .background(
                                    if (sel) colors.selectedBg else colors.surface,
                                    RoundedCornerShape(999.dp)
                                )
                                .clip(RoundedCornerShape(999.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CategoryIconBadge(categoryName = name, iconKey = key, size = 28)
                        Text(
                            name,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (sel) colors.selectedFg else colors.inkSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun FormSubcategory() {
        val colors = MaterialTheme.layzeeColors
        Column {
            SectionLabel(stringResource(R.string.home_subcategory))
            Row(
                modifier = Modifier.padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Makan Siang", "Jajan", "Kopi").forEachIndexed { idx, tag ->
                    val sel = idx == 0
                    Box(
                        modifier =
                            Modifier
                                .background(
                                    if (sel) colors.ink else colors.surfaceSoft,
                                    RoundedCornerShape(999.dp)
                                )
                                .clip(RoundedCornerShape(999.dp))
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            tag,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (sel) colors.surface else colors.inkSecondary
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun FormStore() {
        val colors = MaterialTheme.layzeeColors
        Column {
            SectionLabel(stringResource(R.string.home_store_optional))
            Row(
                modifier = Modifier.padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Indomaret", "Warteg").forEach { store ->
                    Box(
                        modifier =
                            Modifier
                                .background(colors.surfaceSoft, RoundedCornerShape(999.dp))
                                .clip(RoundedCornerShape(999.dp))
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            store,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.inkSecondary
                        )
                    }
                }
                Box(
                    modifier =
                        Modifier
                            .background(colors.surfaceSoft, RoundedCornerShape(999.dp))
                            .clip(RoundedCornerShape(999.dp))
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        stringResource(R.string.home_store_new),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.inkSecondary
                    )
                }
            }
        }
    }

    @Composable
    private fun FormAccounts() {
        val colors = MaterialTheme.layzeeColors
        Column {
            SectionLabel(stringResource(R.string.home_source))
            Row(
                modifier =
                    Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AccountChip(name = "Cash", balanceText = "Rp 1,5 jt", selected = true, onClick = {})
                AccountChip(name = "BCA", balanceText = "Rp 12,4 jt", selected = false, onClick = {})
                AccountChip(name = "Paylater", balanceText = "—", selected = false, onClick = {})
            }
            // Slot info kartu kredit/paylater: tinggi tetap 26dp di kode asli,
            // teks limit hanya muncul untuk akun kredit.
            // Cash terpilih: slot tetap disediakan tapi kosong, persis kode asli.
            Box(
                modifier = Modifier.fillMaxWidth().height(26.dp).padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterStart
            ) {
            }
        }
    }

    @Composable
    private fun FormTrio() {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HomeTrioButton(icon = PhosphorIcons.SwapHoriz, label = stringResource(R.string.home_trio_transfer), accent = false, modifier = Modifier.weight(1f)) {}
            HomeTrioButton(icon = PhosphorIcons.CalendarMonth, label = stringResource(R.string.home_trio_date), accent = false, modifier = Modifier.weight(1f)) {}
            HomeTrioButton(icon = PhosphorIcons.Edit, label = stringResource(R.string.home_trio_note), accent = false, modifier = Modifier.weight(1f)) {}
        }
    }

    // Replika tombol SIMPAN HomeScreen (tombolnya menyatu di HomeScreen,
    // bukan komponen bersama): tinggi 48dp, sudut 18dp, teks labelMedium
    // ExtraBold dengan letterSpacing 1sp.
    @Composable
    private fun SaveButtonReplica(text: String) {
        val colors = MaterialTheme.layzeeColors
        Box(
            modifier = Modifier.fillMaxWidth()
                .height(48.dp)
                .background(colors.selectedBg, RoundedCornerShape(18.dp))
                .clip(RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
                color = colors.selectedFg
            )
        }
    }

    @Composable
    private fun FormAmount() {
        val colors = MaterialTheme.layzeeColors
        Column {
            // Field nominal asli: OutlinedTextField sudut 20dp, awalan "Rp",
            // placeholder "0" di tengah, ikon kalkulator di ujung.
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .border(1.dp, colors.border, RoundedCornerShape(20.dp))
                        .height(72.dp)
                        .padding(horizontal = 16.dp)
            ) {
                Text(
                    "Rp",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.inkSecondary,
                    modifier = Modifier.align(Alignment.CenterStart)
                )
                Text(
                    "0",
                    style = MaterialTheme.typography.displayMedium,
                    color = colors.inkSecondary.copy(alpha = 0.4f),
                    modifier = Modifier.align(Alignment.Center)
                )
                Icon(
                    PhosphorIcons.Calculate,
                    contentDescription = null,
                    tint = colors.inkSecondary,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
            Box(Modifier.padding(horizontal = 20.dp)) {
                SaveButtonReplica(text = stringResource(R.string.home_save_btn))
            }
            Spacer(Modifier.height(28.dp))
            LayzeeBottomBar(
                currentIndex = 0,
                labels = listOf("Catat", "Tabungan", "Utang", "Laporan", "Atur"),
                onSelect = {}
            )
        }
    }

    @Test
    fun homeForm_light() {
        paparazzi.snapshot {
            LayzeeFinanceTheme(darkTheme = false) { FormHead() }
        }
    }

    @Test
    fun homeForm_dark() {
        paparazzi.snapshot {
            LayzeeFinanceTheme(darkTheme = true) { FormHead() }
        }
    }
}
