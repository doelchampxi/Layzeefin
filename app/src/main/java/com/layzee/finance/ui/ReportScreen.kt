package com.layzee.finance

import android.app.DatePickerDialog
import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.layzee.finance.LocaleHelper
import com.layzee.finance.ui.TransactionDetailSheet
import com.layzee.finance.ui.TxDetailData
import com.layzee.finance.ui.components.EmptyState
import com.layzee.finance.ui.icons.PhosphorIcons
import com.layzee.finance.ui.theme.PieChartColors
import com.layzee.finance.ui.theme.layzeeColors
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.cos
import kotlin.math.sin

// --- LAYAR 4: LAPORAN ---

// 1 Januari 2024 jatuh pada hari Senin; dipakai sebagai jangkar nama hari buat label puncak mingguan.
private const val WEEKDAY_REF_YEAR = 2024

/** Tambahan subtitle dompet: "dari X" (uang keluar) / "ke X" (uang masuk).
 *  Dilewati untuk Mutasi (catatan sudah "A -> B") & Paylater (bukan dompet). */
private fun walletSuffix(tx: Transaction, context: Context): String? {
    val src = tx.source.trim()
    if (tx.type == "Mutasi" || src.isBlank() || src.startsWith("Paylater")) return null
    return if (tx.type == "Pemasukan") {
        context.getString(R.string.wallet_to, src)
    } else {
        context.getString(R.string.wallet_from, src)
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
fun ReportScreen(viewModel: MainViewModel) {
    var filterType by remember { mutableStateOf("Semua") }
    var showChart by remember { mutableStateOf(false) }
    var showAccountBreakdown by remember { mutableStateOf(false) }
    var showAllTxDialog by remember { mutableStateOf(false) }
    var chartViewType by remember { mutableStateOf("Pengeluaran") }
    val catLabel = stringResource(R.string.rep_category)
    val subcatLabel = stringResource(R.string.rep_subcategory)
    var chartGroupBy by remember { mutableStateOf(catLabel) }
    var chartType by remember { mutableStateOf("Pie") }
    // Irisan diagram terpilih (di-hoist supaya daftar detail di bawahnya bisa ikut menyaring)
    var selectedSlice by remember { mutableIntStateOf(-1) }

    var txToActOn by remember { mutableStateOf<Transaction?>(null) }
    var txDetail by remember { mutableStateOf<Transaction?>(null) }
    var txToDelete by remember { mutableStateOf<Transaction?>(null) }
    var txToEdit by remember { mutableStateOf<Transaction?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedTagFilter by remember { mutableStateOf<String?>(null) }
    var showFilterDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    // Aksen seleksi yang tetap kontras di dark mode (identik di light mode)
    val colors = MaterialTheme.layzeeColors
    val selAccent = colors.brand
    val onSelAccent = colors.selectedFg
    val chipUnselBg = colors.surfaceSoft
    val surfaceColor = colors.surface
    val textColor = colors.ink
    var anchorDate by remember { mutableStateOf(Calendar.getInstance()) }
    var periodType by remember { mutableStateOf("Bulan") } // Hari | Minggu | Bulan | Tahun
    // Rentang periode dari anchor + tipe
    val (rangeStart, rangeEnd, periodLabel) = remember(anchorDate, periodType) {
        val cal = anchorDate.clone() as Calendar
        fun atStartOfDay(c: Calendar) = c.apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val id = LocaleHelper.resolveLocale(context)
        when (periodType) {
            "Hari" -> {
                val st = atStartOfDay(cal.clone() as Calendar)
                val en = (st.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_MONTH, 1)
                    add(Calendar.MILLISECOND, -1)
                }
                Triple(st.timeInMillis, en.timeInMillis, SimpleDateFormat("d MMMM yyyy", id).format(cal.time))
            }

            "Minggu" -> {
                val st = atStartOfDay(cal.clone() as Calendar).apply {
                    val diff = (get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
                    add(Calendar.DAY_OF_MONTH, -diff)
                }
                val en = (st.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_MONTH, 7)
                    add(Calendar.MILLISECOND, -1)
                }
                Triple(st.timeInMillis, en.timeInMillis, SimpleDateFormat("d MMM", id).format(st.time) + " \u2013 " + SimpleDateFormat("d MMM yyyy", id).format(en.time))
            }

            "Tahun" -> {
                val st = atStartOfDay(cal.clone() as Calendar).apply { set(Calendar.DAY_OF_YEAR, 1) }
                val en = (st.clone() as Calendar).apply {
                    add(Calendar.YEAR, 1)
                    add(Calendar.MILLISECOND, -1)
                }
                Triple(st.timeInMillis, en.timeInMillis, SimpleDateFormat("yyyy", id).format(cal.time))
            }

            else -> {
                val st = atStartOfDay(cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
                val en = (st.clone() as Calendar).apply {
                    add(Calendar.MONTH, 1)
                    add(Calendar.MILLISECOND, -1)
                }
                Triple(st.timeInMillis, en.timeInMillis, SimpleDateFormat("MMMM yyyy", id).format(cal.time))
            }
        }
    }
    // Budget bulanan (per bulan tampil) — khusus pengeluaran
    val budgetKey = BudgetHelper.monthKey(anchorDate.get(Calendar.YEAR), anchorDate.get(Calendar.MONTH))
    var budgetPlan by remember(budgetKey) { mutableStateOf(BudgetHelper.getBudgetPlan(context, budgetKey)) }
    // Plan yang mencakup bulan yang sedang dilihat (bisa multi-bulan)
    val activePlan = budgetPlan?.takeIf { it.contains(anchorDate.get(Calendar.YEAR), anchorDate.get(Calendar.MONTH)) }
    var showBudgetDialog by remember { mutableStateOf(false) }

    // REFACTOR per-periode: query DB sesuai kebutuhan (tidak menampung semua di memori).
    // Wide range mencakup periode tampil + rentang budget plan (kartu budget & pace butuh data di luar bulan tampil).
    val planMillis = activePlan?.rangeMillis()
    val wideStart = minOf(rangeStart, planMillis?.first ?: rangeStart)
    val wideEnd = maxOf(rangeEnd, planMillis?.second ?: rangeEnd)
    val txWide by viewModel.transactionsBetween(wideStart, wideEnd).collectAsState(initial = emptyList())
    // Pilihan irisan gugur bila jenis/pengelompokan/periode berubah (indeksnya bisa menunjuk kelompok lain)
    LaunchedEffect(chartViewType, chartGroupBy, rangeStart) { selectedSlice = -1 }
    // Hitungan berat dimemo: toggle jenis/diagram tidak menghitung ulang dari nol.
    val txInPeriod = remember(txWide, rangeStart, rangeEnd) { txWide.filter { it.date in rangeStart..rangeEnd } }
    // Daftar kategori & tag yang ada di periode ini (untuk filter cepat)
    val noSubLabel = stringResource(R.string.rep_no_subcat)
    val availableFilters = remember(txInPeriod) { (txInPeriod.map { it.categoryName } + txInPeriod.map { it.tagName }).distinct().sorted() }
    val filteredList = remember(txInPeriod, filterType, searchQuery, selectedTagFilter) {
        txInPeriod.filter { tx ->
            val typeOk = when (filterType) {
                "Hanya Pemasukan" -> tx.type == "Pemasukan" "Hanya Pengeluaran" -> tx.type == "Pengeluaran" else -> true
            }
            val q = searchQuery.trim().lowercase()
            val searchOk = q.isBlank() || tx.note.lowercase().contains(q) || tx.categoryName.lowercase().contains(q) || tx.tagName.lowercase().contains(q) || tx.source.lowercase().contains(q) || tx.store.lowercase().contains(q)
            val tagOk = selectedTagFilter == null || tx.tagName == selectedTagFilter || tx.categoryName == selectedTagFilter
            typeOk && searchOk && tagOk
        }
    }
    val totalPemasukan = remember(txInPeriod) { txInPeriod.filter { it.type == "Pemasukan" }.sumOf { it.amount } }
    val totalPengeluaran = remember(txInPeriod) { txInPeriod.filter { it.type == "Pengeluaran" }.sumOf { it.amount } }
    val neracaPeriode = totalPemasukan - totalPengeluaran
    // Derivasi diagram dimemo di level fungsi (isi LazyColumn bukan konteks @Composable, remember tidak sah di sana)
    val chartDataTx = remember(txInPeriod, chartViewType) { txInPeriod.filter { it.type == chartViewType } }
    val groupedDataList = remember(chartDataTx, chartGroupBy, noSubLabel) { chartDataTx.groupBy { if (chartGroupBy == catLabel) it.categoryName else it.tagName.ifBlank { noSubLabel } }.mapValues { entry -> entry.value.sumOf { it.amount } }.toList().sortedByDescending { it.second } }
    val totalVal = remember(groupedDataList) { groupedDataList.sumOf { it.second } }
    // Detail di bawah diagram mengikuti irisan yang dipilih
    val detailTx = remember(chartDataTx, groupedDataList, selectedSlice, chartGroupBy, noSubLabel) {
        if (selectedSlice in groupedDataList.indices) {
            val key = groupedDataList[selectedSlice].first
            chartDataTx.filter { (if (chartGroupBy == catLabel) it.categoryName else it.tagName.ifBlank { noSubLabel }) == key }
        } else {
            chartDataTx
        }
    }

    // Satu LazyColumn buat seluruh page: header jadi item, jadi tidak ada
    // komponen scroll di dalam scroll (pola itu crash di landscape).
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.rep_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = textColor)
                // Toggle tampilan: ikon bersih
                IconButton(onClick = { showChart = !showChart }, modifier = Modifier.size(40.dp)) {
                    Icon(if (showChart) PhosphorIcons.List else PhosphorIcons.PieChart, contentDescription = null, tint = selAccent, modifier = Modifier.size(24.dp))
                }
            }
        }

        // Kartu ringkasan MINIMALIS: strip ramping (label kiri, nominal kanan, chevron);
        // ketuk -> ngembang (Income/Expense + rincian dompet). Disembunyikan saat mode diagram.
        if (!showChart) {
            item {
                Card(onClick = { showAccountBreakdown = !showAccountBreakdown }, modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp), shape = RoundedCornerShape(16.dp), elevation = CardDefaults.cardElevation(0.dp), colors = CardDefaults.cardColors(containerColor = surfaceColor)) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.rep_balance), style = MaterialTheme.typography.labelMedium, color = colors.inkSecondary, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                            Text(formatMoneyShort(context, viewModel.totalBalance), fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleLarge, color = textColor)
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(if (showAccountBreakdown) PhosphorIcons.ExpandLess else PhosphorIcons.ExpandMore, contentDescription = null, tint = selAccent, modifier = Modifier.size(18.dp))
                        }
                        if (showAccountBreakdown) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(stringResource(R.string.rep_income), style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary, fontWeight = FontWeight.Medium)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(formatMoneyShort(context, totalPemasukan), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = colors.income)
                                }
                                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(stringResource(R.string.rep_expense), style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary, fontWeight = FontWeight.Medium)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(formatMoneyShort(context, totalPengeluaran), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = colors.expense)
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            viewModel.accounts.forEach { acc ->
                                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(acc.name, style = MaterialTheme.typography.bodyMedium, color = textColor, fontWeight = FontWeight.Medium)
                                    Text(formatMoney(context, acc.balance), style = MaterialTheme.typography.bodyMedium, color = textColor, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Pilih periode: kontrol segmen (pola tab Debts). FilterChip bantalannya besar:
        // "Tahunan" membungkus lalu "Mingguan" kepotong — segmen ramping ini muat penuh.
        item {
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).background(surfaceColor, RoundedCornerShape(999.dp)).padding(4.dp)) {
                listOf("Hari" to stringResource(R.string.rep_period_day), "Minggu" to stringResource(R.string.rep_period_week), "Bulan" to stringResource(R.string.rep_period_month), "Tahun" to stringResource(R.string.rep_period_year)).forEach { (v, label) ->
                    val sel = periodType == v
                    Box(modifier = Modifier.weight(1f).background(if (sel) textColor else Color.Transparent, RoundedCornerShape(999.dp)).clip(RoundedCornerShape(999.dp)).clickable { periodType = v }.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = if (sel) surfaceColor else colors.inkSecondary, maxLines = 1)
                    }
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                fun stepCal(dir: Int) {
                    val newCal = anchorDate.clone() as Calendar
                    when (periodType) {
                        "Hari" -> newCal.add(Calendar.DAY_OF_MONTH, dir)
                        "Minggu" -> newCal.add(Calendar.DAY_OF_MONTH, 7 * dir)
                        "Tahun" -> newCal.add(Calendar.YEAR, dir)
                        else -> newCal.add(Calendar.MONTH, dir)
                    }
                    anchorDate = newCal
                }
                IconButton(onClick = { stepCal(-1) }) { Icon(PhosphorIcons.KeyboardArrowLeft, null, tint = textColor) }
                // Tap label -> lompat via kalender
                Surface(onClick = {
                    val cal = anchorDate
                    DatePickerDialog(context, { _, y, m, d -> anchorDate = Calendar.getInstance().apply { set(y, m, d) } }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                }, shape = RoundedCornerShape(999.dp), color = Color.Transparent) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(periodLabel, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge, color = textColor)
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(PhosphorIcons.CalendarMonth, contentDescription = stringResource(R.string.rep_pick_date), tint = colors.inkSecondary, modifier = Modifier.size(16.dp))
                    }
                }
                IconButton(onClick = { stepCal(1) }) { Icon(PhosphorIcons.KeyboardArrowRight, null, tint = textColor) }
            }
        }

        if (!showChart) {
            // Kolom pencarian: SATU kotak utuh — kiri ikon search, kanan ikon filter di dalam
            item {
                OutlinedTextField(
                    value = searchQuery, onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.rep_search), color = colors.inkSecondary, style = MaterialTheme.typography.bodyMedium) },
                    leadingIcon = { Icon(PhosphorIcons.Search, contentDescription = null, tint = colors.inkSecondary, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(48.dp)) {
                                    Icon(PhosphorIcons.Clear, contentDescription = stringResource(R.string.rep_clear), tint = colors.inkSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                            Box(contentAlignment = Alignment.TopEnd) {
                                IconButton(onClick = { showFilterDialog = true }, modifier = Modifier.size(48.dp)) {
                                    Icon(PhosphorIcons.FilterList, contentDescription = stringResource(R.string.rep_filter_title), tint = if (selectedTagFilter != null) selAccent else colors.inkSecondary, modifier = Modifier.size(22.dp))
                                }
                                if (selectedTagFilter != null) {
                                    Box(modifier = Modifier.size(10.dp).background(selAccent, CircleShape).align(Alignment.TopEnd).offset(x = (-8).dp, y = 8.dp))
                                }
                            }
                        }
                    },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor),
                    shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = selAccent, unfocusedBorderColor = colors.border)
                )
            }
            // Chip filter yang aktif — tap untuk hapus
            if (selectedTagFilter != null) {
                item {
                    Row(modifier = Modifier.padding(bottom = 10.dp)) {
                        Box(modifier = Modifier.background(selAccent, RoundedCornerShape(999.dp)).clip(RoundedCornerShape(999.dp)).clickable { selectedTagFilter = null }.padding(horizontal = 14.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(selectedTagFilter!!, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = onSelAccent)
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(PhosphorIcons.Clear, contentDescription = null, tint = onSelAccent, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }
            item {
                val filterOptions = listOf(stringResource(R.string.rep_filter_all) to "Semua", stringResource(R.string.rep_filter_income) to "Hanya Pemasukan", stringResource(R.string.rep_filter_expense) to "Hanya Pengeluaran")
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 12.dp)
                ) {
                    items(filterOptions) { (display, value) ->
                        FilterChip(
                            selected = filterType == value,
                            onClick = { filterType = value },
                            label = { Text(display) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = selAccent.copy(alpha = 0.1f), selectedLabelColor = selAccent, containerColor = surfaceColor, labelColor = textColor),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.dp, Color.Transparent)
                        )
                    }
                }
            }
            item {
                val headerColor = when (filterType) {
                    "Hanya Pemasukan" -> colors.income "Hanya Pengeluaran" -> colors.expense else -> if (neracaPeriode >= 0) colors.income else colors.expense
                }
                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        if (filterType == "Hanya Pemasukan") {
                            stringResource(R.string.rep_total_in, formatMoney(context, totalPemasukan))
                        } else if (filterType == "Hanya Pengeluaran") {
                            stringResource(R.string.rep_total_out, formatMoney(context, totalPengeluaran))
                        } else {
                            stringResource(R.string.rep_neraca2, formatMoney(context, neracaPeriode))
                        },
                        fontWeight = FontWeight.Bold,
                        color = headerColor
                    )
                    TextButton(onClick = { showAllTxDialog = true }) { Text(stringResource(R.string.rep_view_all), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = selAccent) }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth().background(surfaceColor, RoundedCornerShape(8.dp)).padding(8.dp)) {
                    Text(stringResource(R.string.rep_date), modifier = Modifier.weight(1f), color = colors.inkSecondary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.rep_category), modifier = Modifier.weight(2f), color = colors.inkSecondary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.rep_nominal), modifier = Modifier.weight(1.5f), color = colors.inkSecondary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                }
            }

            if (filteredList.isEmpty()) {
                item {
                    EmptyState(
                        icon = PhosphorIcons.ReceiptLong,
                        title = stringResource(R.string.rep_no_tx),
                        subtitle = stringResource(R.string.rep_empty_desc)
                    )
                }
            } else {
                items(filteredList, key = { it.id }) { tx ->
                    val color = when (tx.type) {
                        "Pemasukan" -> colors.income "Pengeluaran" -> colors.expense "Mutasi" -> colors.inkSecondary else -> colors.inkSecondary
                    }
                    Row(modifier = Modifier.fillMaxWidth().clickable { }.pointerInput(Unit) { detectTapGestures(onTap = { txDetail = tx }, onLongPress = { txToActOn = tx }) }.padding(horizontal = 8.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(formatDateShort(tx.date), modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = textColor)
                        Column(modifier = Modifier.weight(2f)) {
                            // Format baris: kategori 1 baris, subkategori 1 baris, keterangan 1 baris
                            // dengan urutan sumber - toko - catatan (yang esensial di depan, catatan kena potong terakhir)
                            Text(tx.categoryName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall, color = textColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (tx.tagName.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(tx.tagName, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            val subLine = listOf(
                                walletSuffix(tx, context),
                                tx.store.takeIf { it.isNotBlank() },
                                tx.note.takeIf { it.isNotBlank() }
                            ).filterNotNull().joinToString(" • ")
                            if (subLine.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(subLine, style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Text(formatMoney(context, tx.amount), modifier = Modifier.weight(1.5f), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Black, color = color, textAlign = TextAlign.End, maxLines = 1)
                    }
                    HorizontalDivider(color = colors.inkSecondary.copy(alpha = 0.1f), thickness = 1.dp)
                }
            }
        } else {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    listOf("Pengeluaran", "Pemasukan").forEach { t ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { chartViewType = t }.padding(8.dp)) {
                            RadioButton(selected = chartViewType == t, onClick = { chartViewType = t }, colors = RadioButtonDefaults.colors(selectedColor = colors.brand))
                            Text(
                                if (t == "Pengeluaran") {
                                    stringResource(R.string.rep_expense)
                                } else {
                                    stringResource(R.string.rep_income)
                                },
                                color = textColor,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { listOf(catLabel, subcatLabel).forEach { t -> FilterChip(selected = chartGroupBy == t, onClick = { chartGroupBy = t }, label = { Text(t, style = MaterialTheme.typography.labelMedium) }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = selAccent.copy(alpha = 0.1f), selectedLabelColor = selAccent, containerColor = surfaceColor, labelColor = textColor), shape = RoundedCornerShape(12.dp), modifier = Modifier.padding(horizontal = 4.dp), border = BorderStroke(0.dp, Color.Transparent)) } }
                // Jenis diagram: Pie / Batang / Garis
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    listOf("Pie" to stringResource(R.string.chart_pie), "Line" to stringResource(R.string.chart_line)).forEach { (v, label) ->
                        FilterChip(selected = chartType == v, onClick = { chartType = v }, label = { Text(label, style = MaterialTheme.typography.labelMedium) }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = selAccent.copy(alpha = 0.15f), selectedLabelColor = selAccent, containerColor = surfaceColor, labelColor = textColor), shape = RoundedCornerShape(12.dp), modifier = Modifier.padding(horizontal = 4.dp), border = BorderStroke(0.dp, Color.Transparent))
                    }
                }
            }

            // Kartu Budget — khusus tab Pengeluaran & periode Bulanan (mendukung multi-bulan)
            if (chartViewType == "Pengeluaran" && periodType == "Bulan") {
                item {
                    if (activePlan != null) {
                        val (pStart, pEnd) = activePlan.rangeMillis()
                        val spentInPlan = remember(txWide, activePlan) { txWide.filter { it.type == "Pengeluaran" && it.date in pStart..pEnd }.sumOf { it.amount } }
                        val totalDays = activePlan.totalDays()
                        val todayMs = Calendar.getInstance().timeInMillis
                        val elapsedDays = when {
                            todayMs > pEnd -> totalDays
                            todayMs < pStart -> 0
                            else -> ((todayMs - pStart) / 86400000L + 1).toInt()
                        }
                        val remainingDays = (totalDays - elapsedDays).coerceAtLeast(0)
                        BudgetCard(
                            monthLabel = activePlan.label(LocaleHelper.resolveLocale(context)),
                            spent = spentInPlan,
                            budget = activePlan.amount,
                            remainingDays = remainingDays,
                            onSetBudget = { showBudgetDialog = true },
                            context = context
                        )
                    } else {
                        BudgetCard(monthLabel = periodLabel, spent = 0L, budget = 0L, remainingDays = 0, onSetBudget = { showBudgetDialog = true }, context = context)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }

            item {
                if (totalVal > 0) {
                    // Interaktif: klik baris keterangan -> potongan/bar terkait ditandai + detail tersaring
                    when (chartType) {
                        "Line" -> {
                            val bucketCount = when (periodType) {
                                "Hari" -> 24 "Minggu" -> 7 "Tahun" -> 12 else -> anchorDate.getActualMaximum(Calendar.DAY_OF_MONTH)
                            }
                            // Satu lintasan: dulu tiap bucket memfilter ulang seluruh daftar
                            val dailyTotals = remember(chartDataTx, periodType, rangeStart) {
                                val sums = LongArray(bucketCount)
                                chartDataTx.forEach { tx ->
                                    val idx = when (periodType) {
                                        "Hari" -> ((tx.date - rangeStart) / 3600000L).toInt()
                                        "Tahun" -> Calendar.getInstance().apply { timeInMillis = tx.date }.get(Calendar.MONTH)
                                        else -> ((tx.date - rangeStart) / 86400000L).toInt()
                                    }
                                    if (idx in 0 until bucketCount) sums[idx] += tx.amount
                                }
                                sums.mapIndexed { b, sum -> (b + 1) to sum }
                            }
                            val lineColor = if (chartViewType == "Pemasukan") colors.income else colors.expense
                            val lineBudget = if (chartViewType == "Pengeluaran" && periodType == "Bulan" && activePlan != null) activePlan.amount else 0L
                            val monthAbbr = (0..11).map {
                                SimpleDateFormat("MMM", LocaleHelper.resolveLocale(context)).format(
                                    Calendar.getInstance().apply { set(Calendar.MONTH, it) }.time
                                )
                            }
                            val xLabels = if (periodType == "Tahun") monthAbbr else null
                            // Pace & aktual memperhitungkan hari/belanja sebelum bulan ini dalam plan multi-bulan
                            val (paceStart, _) = activePlan?.rangeMillis() ?: (0L to 0L)
                            val paceDayOffset = if (activePlan != null) ((rangeStart - paceStart) / 86400000L).toInt().coerceAtLeast(0) else 0
                            val actualOffset = remember(txWide, activePlan, rangeStart) { if (activePlan != null) txWide.filter { it.type == "Pengeluaran" && it.date in paceStart until rangeStart }.sumOf { it.amount } else 0L }
                            LineChartTrend(daily = dailyTotals, lineColor = lineColor, context = context, budget = lineBudget, xLabels = xLabels, paceTotalDays = activePlan?.totalDays() ?: 0, paceDayOffset = paceDayOffset, actualOffset = actualOffset)
                            if (lineBudget > 0) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                    LineLegendItem(
                                        color = lineColor,
                                        dashed = false,
                                        label = stringResource(R.string.chart_actual)
                                    )
                                    Spacer(modifier = Modifier.width(16.dp))
                                    LineLegendItem(
                                        color = selAccent,
                                        dashed = true,
                                        label = stringResource(R.string.chart_pace)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            val maxDay = dailyTotals.maxByOrNull { it.second }
                            val avg = if (bucketCount > 0) totalVal / bucketCount else 0L
                            val avgLabel = when (periodType) {
                                "Hari" -> stringResource(R.string.chart_avg_hour) "Tahun" -> stringResource(R.string.chart_avg_month) else -> stringResource(R.string.chart_avg_day)
                            }
                            val peakLabel = if (maxDay == null || maxDay.second <= 0) {
                                "-"
                            } else {
                                when (periodType) {
                                    "Hari" -> stringResource(R.string.chart_peak_hour, maxDay.first - 1)

                                    "Minggu" -> {
                                        val monday = Calendar.getInstance().apply { set(WEEKDAY_REF_YEAR, 0, 1) }
                                        monday.add(Calendar.DAY_OF_MONTH, maxDay.first - 1)
                                        SimpleDateFormat("EEE", LocaleHelper.resolveLocale(context))
                                            .format(monday.time)
                                    }

                                    "Tahun" -> monthAbbr[maxDay.first - 1]

                                    else -> stringResource(R.string.chart_peak_day, maxDay.first)
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(formatMoneyShort(context, totalVal), fontWeight = FontWeight.Black, style = MaterialTheme.typography.bodyMedium, color = textColor)
                                    Text(
                                        stringResource(R.string.chart_total),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.inkSecondary
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(formatMoneyShort(context, avg), fontWeight = FontWeight.Black, style = MaterialTheme.typography.bodyMedium, color = textColor)
                                    Text(avgLabel, style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(peakLabel, fontWeight = FontWeight.Black, style = MaterialTheme.typography.bodyMedium, color = textColor)
                                    Text(stringResource(R.string.chart_peak), style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary)
                                }
                            }
                        }

                        else -> {
                            Box(modifier = Modifier.fillMaxWidth().height(280.dp), contentAlignment = Alignment.Center) { PieChartPolyline(dataList = groupedDataList, total = totalVal, selectedIndex = selectedSlice) }
                            Spacer(modifier = Modifier.height(16.dp))
                            ChartLegend(groupedDataList = groupedDataList, totalVal = totalVal, selectedSlice = selectedSlice, onSelect = { selectedSlice = it }, context = context)
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                } else {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { Text(stringResource(R.string.rep_no_data), color = colors.inkSecondary) }
                }
            }

            if (totalVal > 0) {
                item { Text(stringResource(R.string.rep_detail), fontWeight = FontWeight.Bold, color = textColor, modifier = Modifier.padding(bottom = 8.dp)) }
                items(detailTx, key = { it.id }) { tx ->
                    val groupKey = if (chartGroupBy == catLabel) tx.categoryName else tx.tagName.ifBlank { noSubLabel }
                    val groupIndex = groupedDataList.indexOfFirst { it.first == groupKey }
                    val sliceColor = if (groupIndex != -1) PieChartColors[groupIndex % PieChartColors.size] else colors.inkSecondary

                    Row(modifier = Modifier.fillMaxWidth().clickable { }.pointerInput(Unit) { detectTapGestures(onTap = { txDetail = tx }, onLongPress = { txToActOn = tx }) }.padding(horizontal = 8.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(formatDateShort(tx.date), modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = textColor)
                        Column(modifier = Modifier.weight(2f)) {
                            Text(tx.categoryName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall, color = textColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (tx.tagName.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(tx.tagName, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            val subLine = listOf(
                                walletSuffix(tx, context),
                                tx.store.takeIf { it.isNotBlank() },
                                tx.note.takeIf { it.isNotBlank() }
                            ).filterNotNull().joinToString(" • ")
                            if (subLine.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(subLine, style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Text(formatMoney(context, tx.amount), modifier = Modifier.weight(1.5f), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Black, color = sliceColor, textAlign = TextAlign.End, maxLines = 1)
                    }
                    HorizontalDivider(color = colors.inkSecondary.copy(alpha = 0.1f), thickness = 1.dp)
                }
            }
        }
    }

    if (showFilterDialog) {
        AlertDialog(
            onDismissRequest = { showFilterDialog = false },
            containerColor = surfaceColor,
            title = { Text(stringResource(R.string.rep_filter_title), color = textColor, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(stringResource(R.string.rep_filter_hint), style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                    Spacer(modifier = Modifier.height(12.dp))
                    if (availableFilters.isEmpty()) {
                        Text(stringResource(R.string.rep_no_data), style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            availableFilters.forEach { f ->
                                val sel = selectedTagFilter == f
                                Box(modifier = Modifier.background(if (sel) selAccent else chipUnselBg, RoundedCornerShape(999.dp)).clip(RoundedCornerShape(999.dp)).clickable { selectedTagFilter = if (sel) null else f }.padding(horizontal = 14.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                                    Text(f, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = if (sel) onSelAccent else colors.inkSecondary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showFilterDialog = false }) { Text(stringResource(R.string.btn_close), color = selAccent, fontWeight = FontWeight.Bold) } }
        )
    }

    if (showBudgetDialog) {
        var budgetInput by remember(budgetKey) { mutableStateOf(TextFieldValue(if ((budgetPlan?.amount ?: 0L) > 0) formatMoneyPlain(context, budgetPlan!!.amount) else "")) }
        var durationMonths by remember(budgetKey) { mutableIntStateOf(budgetPlan?.durationMonths ?: 1) }
        AlertDialog(
            onDismissRequest = { showBudgetDialog = false },
            containerColor = surfaceColor,
            title = { Text(stringResource(R.string.budget_dialog_title), color = textColor, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    OutlinedTextField(
                        value = budgetInput,
                        onValueChange = { budgetInput = formatAmountField(context, it) },
                        label = { Text(stringResource(R.string.budget_hint), color = colors.inkSecondary) },
                        textStyle = LocalTextStyle.current.copy(color = textColor),
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = selAccent)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(stringResource(R.string.budget_duration), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall, color = textColor)
                    Spacer(modifier = Modifier.height(8.dp))
                    // Stepper − / + : custom bebas, min 1 bulan
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        IconButton(onClick = { if (durationMonths > 1) durationMonths-- }, modifier = Modifier.size(52.dp).background(chipUnselBg, RoundedCornerShape(16.dp))) {
                            Icon(PhosphorIcons.Remove, contentDescription = null, tint = textColor)
                        }
                        Column(modifier = Modifier.weight(1f).background(chipUnselBg, RoundedCornerShape(14.dp)).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("$durationMonths", fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleLarge, color = textColor)
                            Text(stringResource(R.string.budget_months_caps), style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary, letterSpacing = 1.sp)
                        }
                        IconButton(onClick = { durationMonths++ }, modifier = Modifier.size(52.dp).background(chipUnselBg, RoundedCornerShape(16.dp))) {
                            Icon(PhosphorIcons.Add, contentDescription = null, tint = textColor)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    // Shortcut cepat 1 / 6 / 12
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(1, 6, 12).forEach { d ->
                            FilterChip(selected = durationMonths == d, onClick = { durationMonths = d }, label = { Text("$d ${stringResource(R.string.budget_mo)}", style = MaterialTheme.typography.labelMedium) }, modifier = Modifier.weight(1f), colors = FilterChipDefaults.filterChipColors(selectedContainerColor = selAccent.copy(alpha = 0.15f), selectedLabelColor = selAccent, containerColor = surfaceColor, labelColor = textColor), shape = RoundedCornerShape(12.dp), border = BorderStroke(0.dp, Color.Transparent))
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(stringResource(R.string.budget_starts, periodLabel), style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val v = parseAmountInput(budgetInput.text)
                    BudgetHelper.setBudgetPlan(context, budgetKey, v, durationMonths)
                    budgetPlan = BudgetHelper.getBudgetPlan(context, budgetKey)
                    showBudgetDialog = false
                }) { Text(stringResource(R.string.home_save_btn), fontWeight = FontWeight.Bold, color = selAccent) }
            },
            dismissButton = { TextButton(onClick = { showBudgetDialog = false }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
        )
    }

    // Layar penuh: semua transaksi periode berjalan dengan kolom lega.
    // Digambar sebagai halaman di jendela utama, BUKAN Dialog: jendela dialog
    // terpisah tidak mewarisi perlakuan edge-to-edge jendela utama, jadi area
    // system bar-nya hitam tidak mengikuti tema (terbukti di perangkat asli
    // 1 Des 2026; styling jendela dialog dari dalam komposisi tidak mengubah
    // itu). Halaman di jendela utama memakai system bar yang sama seperti
    // semua layar lain di aplikasi.
    BackHandler(enabled = showAllTxDialog) { showAllTxDialog = false }
    if (showAllTxDialog) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.rep_all_tx_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = textColor)
                    IconButton(onClick = { showAllTxDialog = false }) { Icon(PhosphorIcons.Close, contentDescription = null, tint = textColor) }
                }
                Text(periodLabel, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary, modifier = Modifier.padding(bottom = 12.dp))
                if (filteredList.isEmpty()) {
                    EmptyState(
                        icon = PhosphorIcons.ReceiptLong,
                        title = stringResource(R.string.rep_no_tx),
                        subtitle = stringResource(R.string.rep_empty_desc)
                    )
                } else {
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(filteredList, key = { it.id }) { tx ->
                            val color = when (tx.type) {
                                "Pemasukan" -> colors.income "Pengeluaran" -> colors.expense "Mutasi" -> colors.inkSecondary else -> colors.inkSecondary
                            }
                            Column(modifier = Modifier.fillMaxWidth().clickable { }.pointerInput(Unit) { detectTapGestures(onTap = { txDetail = tx }, onLongPress = { txToActOn = tx }) }.padding(vertical = 14.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tx.categoryName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge, color = textColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (tx.tagName.isNotBlank()) {
                                            Text(tx.tagName, style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(formatMoney(context, tx.amount), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Black, color = color, maxLines = 1)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                val meta = listOf(
                                    formatDateShort(tx.date),
                                    walletSuffix(tx, context),
                                    tx.store.takeIf { it.isNotBlank() },
                                    tx.note.takeIf { it.isNotBlank() }
                                ).filterNotNull().joinToString(" • ")
                                if (meta.isNotBlank()) Text(meta, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            HorizontalDivider(color = colors.inkSecondary.copy(alpha = 0.1f), thickness = 1.dp)
                        }
                    }
                }
            }
        }
    }

    // Detail transaksi: ketuk baris (catatan tampil utuh)
    if (txDetail != null) {
        val tx = txDetail!!
        TransactionDetailSheet(
            onDismiss = { txDetail = null },
            data = TxDetailData(
                title = if (tx.tagName.isBlank()) tx.categoryName else "${tx.categoryName} - ${tx.tagName}",
                amountText = formatMoney(context, tx.amount),
                amountColor = when (tx.type) {
                    "Pemasukan" -> colors.income
                    "Pengeluaran" -> colors.expense
                    else -> colors.inkSecondary
                },
                dateText = formatDate(tx.date),
                typeText = when (tx.type) {
                    "Pemasukan" -> stringResource(R.string.rep_income)
                    "Pengeluaran" -> stringResource(R.string.rep_expense)
                    else -> stringResource(R.string.home_transfer_title)
                },
                sourceText = walletSuffix(tx, context) ?: tx.source.ifBlank { null },
                storeText = tx.store.ifBlank { null },
                noteText = tx.note.ifBlank { null }
            ),
            onEdit = {
                txToEdit = tx
                txDetail = null
            },
            onDelete = {
                txToDelete = tx
                txDetail = null
            }
        )
    }

    // Opsi transaksi: bottom sheet modern (ganti dialog jadul)
    if (txToActOn != null) {
        val tx = txToActOn!!
        ModalBottomSheet(
            onDismissRequest = { txToActOn = null },
            containerColor = surfaceColor,
            dragHandle = { BottomSheetDefaults.DragHandle() }
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
                Text(stringResource(R.string.rep_options), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, color = colors.inkSecondary, letterSpacing = 1.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .clickable {
                            txToEdit = tx
                            txToActOn = null
                        }
                        .padding(vertical = 14.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(38.dp).background(selAccent.copy(alpha = 0.12f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                        Icon(PhosphorIcons.Edit, contentDescription = null, tint = selAccent, modifier = Modifier.size(19.dp))
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(stringResource(R.string.rep_edit), style = MaterialTheme.typography.bodyLarge, color = textColor, fontWeight = FontWeight.Medium)
                }
                HorizontalDivider(color = colors.inkSecondary.copy(alpha = 0.12f), thickness = 1.dp)
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .clickable {
                            txToDelete = tx
                            txToActOn = null
                        }
                        .padding(vertical = 14.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(38.dp).background(colors.expense.copy(alpha = 0.12f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                        Icon(PhosphorIcons.DeleteOutline, contentDescription = null, tint = colors.expense, modifier = Modifier.size(19.dp))
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(stringResource(R.string.rep_delete), style = MaterialTheme.typography.bodyLarge, color = colors.expense, fontWeight = FontWeight.Medium)
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { txToActOn = null },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = chipUnselBg, contentColor = textColor)
                ) { Text(stringResource(R.string.btn_cancel), fontWeight = FontWeight.Bold) }
            }
        }
    }

    // Warning HAPUS transaksi: tampilkan detail + penjelasan konsekuensi
    if (txToDelete != null) {
        val tx = txToDelete!!
        AlertDialog(
            onDismissRequest = { txToDelete = null },
            containerColor = surfaceColor,
            title = { Text(stringResource(R.string.rep_delete_confirm), color = textColor, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        (if (tx.tagName.isBlank()) tx.categoryName else "${tx.categoryName} - ${tx.tagName}") +
                            "\n" + formatMoney(context, tx.amount) + " • " + formatDateShort(tx.date),
                        color = textColor,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 19.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(stringResource(R.string.rep_delete_cannot_undo), color = colors.inkSecondary, style = MaterialTheme.typography.bodySmall, lineHeight = 17.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteTransaction(tx)
                    txToDelete = null
                }) { Text(stringResource(R.string.btn_delete), color = colors.expense, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { txToDelete = null }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
        )
    }

    if (txToEdit != null) {
        var eAmt by remember { mutableStateOf(TextFieldValue(formatMoneyPlain(context, txToEdit!!.amount))) }
        var eNote by remember { mutableStateOf(txToEdit!!.note) }
        var eSrc by remember { mutableStateOf(viewModel.accounts.find { it.name == txToEdit!!.source }?.name ?: viewModel.accounts.firstOrNull()?.name.orEmpty()) }
        var eDate by remember { mutableLongStateOf(txToEdit!!.date) }
        val isSpecial = txToEdit!!.categoryName == "Tabungan" || txToEdit!!.categoryName == "Savings" || (txToEdit!!.categoryName == "Lain-lain" && txToEdit!!.tagName == "Hutang/Piutang") || txToEdit!!.type == "Mutasi" || txToEdit!!.source.startsWith("Paylater: ")

        AlertDialog(
            onDismissRequest = { txToEdit = null },
            modifier = Modifier.imePadding(),
            properties = DialogProperties(decorFitsSystemWindows = false),
            containerColor = surfaceColor,
            title = { Text(stringResource(R.string.rep_edit), color = textColor, fontWeight = FontWeight.Bold) },
            text = {
                // Kolom catatan dipaku di bawah area scroll supaya tidak
                // mepet keyboard dan isi dialog tidak naik-turun saat mengetik.
                Column {
                    Column(modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                        if (isSpecial) {
                            Text(stringResource(R.string.rep_special_tx), style = MaterialTheme.typography.labelSmall, color = colors.expense, lineHeight = 14.sp)
                            Spacer(modifier = Modifier.height(16.dp))
                        } else {
                            OutlinedTextField(
                                value = eAmt,
                                onValueChange = { eAmt = formatAmountField(context, it) },
                                label = { Text(stringResource(R.string.rep_nominal), color = colors.inkSecondary) },
                                textStyle = LocalTextStyle.current.copy(color = textColor),
                                shape = RoundedCornerShape(12.dp),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.brand),
                                singleLine = true
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(stringResource(R.string.rep_account_label), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall, color = textColor)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                viewModel.accounts.forEach { acc ->
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { eSrc = acc.name }) {
                                        RadioButton(selected = eSrc == acc.name, onClick = { eSrc = acc.name }, colors = RadioButtonDefaults.colors(selectedColor = colors.brand))
                                        Text(acc.name, color = textColor, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                    OutlinedTextField(
                        value = eNote,
                        onValueChange = { eNote = it },
                        label = { Text(stringResource(R.string.home_note_hint), color = colors.inkSecondary) },
                        textStyle = LocalTextStyle.current.copy(color = textColor),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.brand),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = eDate }
                        DatePickerDialog(context, { _, y, m, d ->
                            val nCal = Calendar.getInstance().apply { set(y, m, d) }
                            eDate = nCal.timeInMillis
                        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                    }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = colors.surfaceSoft, contentColor = textColor), border = BorderStroke(1.dp, colors.surfaceSoft)) {
                        Icon(PhosphorIcons.DateRange, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(formatDateShort(eDate))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val nAmt = parseAmountInput(eAmt.text)
                    if (isSpecial) {
                        viewModel.addTransaction(txToEdit!!.copy(note = eNote, date = eDate))
                        txToEdit = null
                    } else {
                        val success = viewModel.editNormalTransaction(txToEdit!!, nAmt, eSrc, eNote, eDate)
                        if (success) txToEdit = null else Toast.makeText(context, context.getString(R.string.msg_insufficient_balance), Toast.LENGTH_SHORT).show()
                    }
                }) { Text(stringResource(R.string.home_save_btn), fontWeight = FontWeight.Bold, color = colors.brand) }
            },
            dismissButton = { TextButton(onClick = { txToEdit = null }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
        )
    }
}

/** Kartu Budget Bulanan: progress pengeluaran vs rencana */
@Composable
fun BudgetCard(monthLabel: String, spent: Long, budget: Long, remainingDays: Int, onSetBudget: () -> Unit, context: android.content.Context) {
    val colors = MaterialTheme.layzeeColors
    val selAccent = colors.brand
    val chipUnselBg = colors.surfaceSoft
    val textColor = colors.ink
    val surfaceColor = colors.surface
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(0.dp), colors = CardDefaults.cardColors(containerColor = surfaceColor)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.budget_title, monthLabel), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, color = textColor)
                TextButton(onClick = onSetBudget) { Text(stringResource(R.string.budget_set), color = selAccent, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall) }
            }
            if (budget > 0) {
                val pct = spent.toFloat() / budget
                Spacer(modifier = Modifier.height(8.dp))
                Text("${formatMoneyShort(context, spent)} / ${formatMoneyShort(context, budget)}", fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium, color = textColor)
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(progress = { pct.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(10.dp), color = if (pct > 0.9f) colors.expense else selAccent, trackColor = chipUnselBg, strokeCap = StrokeCap.Round)
                Spacer(modifier = Modifier.height(8.dp))
                val summary = when {
                    spent > budget -> stringResource(R.string.budget_over, formatMoneyShort(context, spent - budget))
                    remainingDays == 0 -> stringResource(R.string.budget_month_done)
                    else -> "${stringResource(R.string.budget_used)} ${(pct * 100).toInt()}% • ${stringResource(R.string.budget_left)} ${formatMoneyShort(context, budget - spent)} • ±${formatMoneyShort(context, (budget - spent) / remainingDays)}${stringResource(R.string.budget_per_day)} (${stringResource(R.string.budget_days_left, remainingDays)})"
                }
                Text(summary, style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary, lineHeight = 15.sp)
            } else {
                Text(stringResource(R.string.budget_empty_desc), style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
            }
        }
    }
}

/** Daftar keterangan vertikal — bisa diklik untuk menandai potongan/bar terkait */
@Composable
fun ChartLegend(groupedDataList: List<Pair<String, Long>>, totalVal: Long, selectedSlice: Int, onSelect: (Int) -> Unit, context: android.content.Context) {
    val colors = MaterialTheme.layzeeColors
    val selAccent = colors.brand
    val textColor = colors.ink
    groupedDataList.forEachIndexed { index, (cat, amt) ->
        val sliceColor = PieChartColors[index % PieChartColors.size]
        val sel = selectedSlice == index
        Row(
            modifier = Modifier.fillMaxWidth()
                .background(if (sel) selAccent.copy(alpha = 0.12f) else Color.Transparent, RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .clickable { onSelect(if (sel) -1 else index) }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(modifier = Modifier.size(12.dp).background(sliceColor, RoundedCornerShape(50)))
                Spacer(modifier = Modifier.width(12.dp))
                Text(cat, style = MaterialTheme.typography.bodyMedium, color = textColor)
            }
            Text("${formatMoney(context, amt)} (${(amt.toFloat() / totalVal * 100).toInt()}%)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, color = textColor)
        }
    }
}

/**
 * Satu entri legenda diagram garis. Semua entri dibangun identik: kotak contoh
 * garis sama besar, garis digambar tepat di tengah kotak, jarak ke teks sama.
 */
@Composable
private fun LineLegendItem(color: Color, dashed: Boolean, label: String) {
    val colors = MaterialTheme.layzeeColors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(modifier = Modifier.width(24.dp).height(12.dp)) {
            val midY = size.height / 2
            val dashEffect = if (dashed) {
                PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 3.5.dp.toPx()), 0f)
            } else {
                null
            }
            drawLine(
                color = color,
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = dashEffect
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary)
    }
}

/** Diagram garis: tren harian; kalau budget diset -> kumulatif aktual vs garis pace ideal */
@Composable
fun LineChartTrend(daily: List<Pair<Int, Long>>, lineColor: Color, context: android.content.Context, budget: Long = 0L, xLabels: List<String>? = null, paceTotalDays: Int = 0, paceDayOffset: Int = 0, actualOffset: Long = 0L) {
    val colors = MaterialTheme.layzeeColors
    val selAccent = colors.brand
    val hasBudget = budget > 0
    // Mode budget: plot kumulatif agar bisa dibandingkan dengan pace
    val cumVals = daily.runningFold(0L) { acc, (_, v) -> acc + v }.drop(1)
    val plotVals: List<Long> = if (hasBudget) cumVals.map { it + actualOffset } else daily.map { it.second }
    val paceDays = if (paceTotalDays > 0) paceTotalDays else daily.size.coerceAtLeast(1)
    val paceVals: List<Long> = if (hasBudget) daily.mapIndexed { i, _ -> budget * (paceDayOffset + i + 1) / paceDays } else emptyList()
    val maxVal = maxOf(plotVals.maxOrNull() ?: 0L, if (hasBudget) budget else 0L).coerceAtLeast(1L).toFloat()
    Canvas(modifier = Modifier.fillMaxWidth().height(240.dp).padding(horizontal = 8.dp)) {
        val padL = 132f
        val padR = 20f
        val padT = 20f
        val padB = 52f
        val w = size.width - padL - padR
        val h = size.height - padT - padB
        if (w <= 0 || h <= 0 || daily.isEmpty()) return@Canvas
        val n = daily.size
        fun x(i: Int) = padL + w * i / (n - 1).coerceAtLeast(1)
        fun y(v: Long) = padT + h * (1 - v / maxVal)
        val grayPaint = Paint().apply {
            color = colors.inkSecondary.toArgb()
            textSize = 26f
        }
        grayPaint.textAlign = Paint.Align.RIGHT
        for (g in 0..3) {
            val gv = (maxVal * g / 3).toLong()
            val gy = y(gv)
            drawLine(colors.inkSecondary.copy(alpha = 0.3f), Offset(padL, gy), Offset(padL + w, gy), 2f)
            drawContext.canvas.nativeCanvas.drawText(formatMoneyShort(context, gv), padL - 12f, gy + 9f, grayPaint)
        }
        grayPaint.textAlign = Paint.Align.CENTER
        listOf(1, 8, 15, 22, n).distinct().filter { it in 1..n }.forEach { d ->
            drawContext.canvas.nativeCanvas.drawText(xLabels?.getOrNull(d - 1) ?: "$d", x(d - 1), size.height - 14f, grayPaint)
        }
        // Garis pace ideal (putus-putus hijau) — di bawah garis aktual
        if (hasBudget) {
            val pacePath = Path().apply {
                moveTo(x(0), y(paceVals[0]))
                paceVals.forEachIndexed { i, v -> lineTo(x(i), y(v)) }
            }
            drawPath(pacePath, selAccent, style = Stroke(width = 4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)))
        }
        val areaPath = Path().apply {
            moveTo(x(0), y(plotVals[0]))
            plotVals.forEachIndexed { i, v -> lineTo(x(i), y(v)) }
            lineTo(x(n - 1), padT + h)
            lineTo(x(0), padT + h)
            close()
        }
        drawPath(areaPath, Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.25f), lineColor.copy(alpha = 0.02f))))
        val linePath = Path().apply {
            moveTo(x(0), y(plotVals[0]))
            plotVals.forEachIndexed { i, v -> lineTo(x(i), y(v)) }
        }
        drawPath(linePath, lineColor, style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        plotVals.forEachIndexed { i, v ->
            drawCircle(lineColor, 7f, Offset(x(i), y(v)))
            drawCircle(colors.surface, 3.5f, Offset(x(i), y(v)))
        }
    }
}

@Composable
fun PieChartPolyline(dataList: List<Pair<String, Long>>, total: Long, selectedIndex: Int = -1) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        var startAngle = -90f
        val radius = size.minDimension / 2.8f
        val center = Offset(size.width / 2, size.height / 2)

        dataList.forEachIndexed { index, pair ->
            val sweep = (pair.second.toFloat() / total) * 360f
            val sliceColor = PieChartColors[index % PieChartColors.size]
            val isSel = index == selectedIndex
            // Potongan terpilih: menonjol keluar; yang lain meredup
            val dim = if (selectedIndex != -1 && !isSel) 0.3f else 1f
            val explode = if (isSel) 22f else 0f
            val midAngle = startAngle + sweep / 2
            val angleRad = Math.toRadians(midAngle.toDouble())
            val offX = cos(angleRad).toFloat() * explode
            val offY = sin(angleRad).toFloat() * explode

            drawArc(
                color = sliceColor.copy(alpha = dim),
                startAngle = startAngle,
                sweepAngle = sweep,
                useCenter = true,
                topLeft = Offset(center.x - radius + offX, center.y - radius + offY),
                size = Size(radius * 2, radius * 2)
            )
            startAngle += sweep
        }
    }
}
