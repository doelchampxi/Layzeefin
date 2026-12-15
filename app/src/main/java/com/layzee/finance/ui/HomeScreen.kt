package com.layzee.finance

import android.app.DatePickerDialog
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.layzee.finance.ui.components.AccountChip
import com.layzee.finance.ui.components.CategoryIconBadge
import com.layzee.finance.ui.icons.PhosphorIcons
import com.layzee.finance.ui.theme.layzeeColors
import java.util.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// --- LAYAR 1: HOME (Quick Entry modern, malas-friendly) ---

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(viewModel: MainViewModel) {
    val colors = MaterialTheme.layzeeColors
    val ink = colors.ink
    val surface = colors.surface
    val expenseLabel = stringResource(R.string.home_expense)
    val incomeLabel = stringResource(R.string.home_income)

    var typeSelection by remember { mutableStateOf("Pengeluaran") }
    var amountInput by remember { mutableStateOf(TextFieldValue("")) }
    var amountFocused by remember { mutableStateOf(false) }
    // Sumber dana: akun terpilih (viewModel.selectedAccountId); paylater kini akun PAYLATER dari Settings
    var showMutasiDialog by remember { mutableStateOf(false) }
    var mutasiFromId by remember { mutableStateOf<String?>(null) }
    var mutasiToId by remember { mutableStateOf<String?>(null) }
    var mutasiAmount by remember { mutableStateOf(TextFieldValue("")) }
    // Toko (opsional): chip teks dari riwayat transaksi
    var selectedStore by remember { mutableStateOf("") }
    var storeOptions by remember { mutableStateOf(listOf<String>()) }
    var allStores by remember { mutableStateOf(listOf<String>()) }
    var showNewStoreField by remember { mutableStateOf(false) }
    var newStoreInput by remember { mutableStateOf("") }
    var storeToDelete by remember { mutableStateOf<String?>(null) }
    var showCalculator by remember { mutableStateOf(false) }
    // Pop-up catatan: draft terpisah, diterapkan saat Simpan ditekan
    var showNoteDialog by remember { mutableStateOf(false) }
    var noteDraft by remember { mutableStateOf("") }
    var lastSaveClick by remember { mutableLongStateOf(0L) }
    // Feedback simpan: idle -> success (animasi + getar)
    var saveSuccess by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun refreshStores() {
        scope.launch {
            val list = withContext(Dispatchers.IO) { viewModel.getRecentStores(100) }
            allStores = list
            storeOptions = list.take(6)
        }
    }
    LaunchedEffect(Unit) { refreshStores() }
    // Ringkasan bulan berjalan buat kartu header (Mutasi tidak dihitung)
    val nowCal = remember { Calendar.getInstance() }
    val monthStart = remember {
        (nowCal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val monthEnd = remember {
        (nowCal.clone() as Calendar).apply {
            add(Calendar.MONTH, 1)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    // Flow bulan diingat sekali: transactionsBetween() membuat Flow baru tiap
    // pemanggilan, jadi tanpa remember, collectAsState restart tanpa henti
    // (angka bulan flip $0 <-> nilai asli dan layar recompose terus).
    val monthFlow = remember(monthStart, monthEnd) { viewModel.transactionsBetween(monthStart, monthEnd) }
    val monthTxs by monthFlow.collectAsState(initial = emptyList())
    val monthIncome = monthTxs.filter { it.type == "Pemasukan" }.sumOf { it.amount }
    val monthExpense = monthTxs.filter { it.type == "Pengeluaran" }.sumOf { it.amount }
    val monthName = remember { java.text.SimpleDateFormat("MMMM", Locale.getDefault()).format(Date()) }
    // Akun aktif form (fallback akun pertama bila belum termuat)
    val activeAccountId = viewModel.selectedAccountId ?: viewModel.accounts.firstOrNull()?.id.orEmpty()
    val activeAccount = viewModel.accounts.find { it.id == activeAccountId }

    val filteredCats = viewModel.categoryList.filter { it.type == typeSelection }

    var selectedCat by remember(typeSelection) { mutableStateOf(if (filteredCats.isNotEmpty()) filteredCats[0] else null) }
    var selectedTag by remember(selectedCat) { mutableStateOf(if (selectedCat?.tags?.isNotEmpty() == true) selectedCat!!.tags[0] else null) }
    // Kategori pertama dipilih otomatis begitu daftarnya selesai termuat:
    // remember di atas keburu menghitung saat daftar masih kosong di buka pertama, jadi pilihannya
    // kosong terus dan baris subkategori baru muncul sesudah ketukan manual (tombol simpan bergeser).
    LaunchedEffect(filteredCats) {
        if (selectedCat == null && filteredCats.isNotEmpty()) selectedCat = filteredCats[0]
    }
    var note by remember { mutableStateOf("") }
    var selectedDate by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val context = LocalContext.current
    // Aksen seleksi = tinta di kedua mode (status terpilih, bukan warna brand)
    val selAccent = colors.selectedBg
    val onSelAccent = colors.selectedFg
    val trackBg = colors.surfaceSoft

    fun vibrateTick() {
        try {
            val vib = if (Build.VERSION.SDK_INT >= 31) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                // API 24/25 belum punya VibrationEffect (API 26+); pakai vibrate lama.
                @Suppress("DEPRECATION")
                vib.vibrate(40)
            }
        } catch (_: Exception) {}
    }

    fun doSave() {
        val nowClick = System.currentTimeMillis()
        if (nowClick - lastSaveClick < 2000 || saveSuccess) return
        lastSaveClick = nowClick

        val amt = parseAmountInput(amountInput.text)
        // Subkategori opsional — kecuali Tabungan yang butuh target
        if (amt <= 0 || selectedCat == null) {
            Toast.makeText(context, context.getString(R.string.msg_fill_first), Toast.LENGTH_SHORT).show()
            return
        }
        val tagName = selectedTag?.name ?: ""
        val acc = activeAccount
        if (acc == null) {
            Toast.makeText(context, context.getString(R.string.msg_fill_first), Toast.LENGTH_SHORT).show()
            return
        }
        if (typeSelection == "Pengeluaran") {
            val isCard = acc.kind == "KARTU_KREDIT" || acc.kind == "PAYLATER"
            // Akun kredit: cek LIMIT (saldo boleh minus s.d. -limit). Akun biasa: cek saldo.
            val allowed = if (isCard) amt <= acc.creditLimit + acc.balance else acc.balance >= amt
            if (allowed) {
                viewModel.adjustAccountBalance(acc.id, -amt)
                val txId = java.util.UUID.randomUUID().toString()
                viewModel.addTransaction(Transaction(id = txId, date = selectedDate, categoryName = selectedCat!!.name, tagName = tagName, note = note, amount = amt, source = acc.name, accountId = acc.id, type = "Pengeluaran", store = selectedStore))
            } else {
                Toast.makeText(context, context.getString(if (isCard) R.string.msg_card_limit_exceeded else R.string.msg_insufficient_balance), Toast.LENGTH_SHORT).show()
                return
            }
        } else {
            viewModel.adjustAccountBalance(acc.id, amt)
            viewModel.addTransaction(Transaction(date = selectedDate, categoryName = selectedCat!!.name, tagName = tagName, note = note, amount = amt, source = acc.name, accountId = acc.id, type = "Pemasukan", store = selectedStore))
        }
        vibrateTick()
        saveSuccess = true
        Toast.makeText(context, context.getString(R.string.msg_saved, formatMoney(context, amt), selectedCat!!.name), Toast.LENGTH_SHORT).show()
        amountInput = TextFieldValue("")
        note = ""
        selectedStore = ""
        showNewStoreField = false
        newStoreInput = ""
        refreshStores()
        scope.launch {
            delay(1400)
            saveSuccess = false
        }
    }

    // Formulir utama: satu-satunya pintu input. Di portrait TANPA scroll:
    // tinggi alami tumpukan diukur pada tahap layout (batas atas dilonggarkan)
    // lalu jarak vertikal dikompresi sekali lewat gapScale sampai pas satu
    // layar, supaya tidak ada elemen yang teremas Column (font sistem besar
    // atau layar pendek). Bila skala menyentuh lantai, mode ringkas mengecilkan
    // teks saldo dan nominal. Di landscape formulir boleh digeser, karena
    // tingginya tidak akan pernah cukup untuk satu layar penuh.
    var gapScale by remember { mutableFloatStateOf(1f) }
    var compact by remember { mutableStateOf(false) }
    // Saran toko buat field toko baru; dihitung di sini (bukan di dalam
    // konten) supaya jumlahnya bisa masuk tanda tangan skala celah.
    val newStoreSuggestions = if (!showNewStoreField) {
        emptyList()
    } else {
        val querySt = newStoreInput.trim()
        allStores.filter { it.contains(querySt, ignoreCase = true) && !it.equals(querySt, ignoreCase = true) }.take(5)
    }

    // Tanda tangan input yang menentukan skala celah (ruang tersedia, total
    // celah, orientasi, seksi yang tampil). Skala hanya dihitung ulang bila
    // tanda tangan ini berubah: tinggi alami yang terukur berayun ~12-14dp
    // tiap frame tanpa sebab yang jelas, dan bila tiap ayunan menulis ulang
    // gapScale, layar berkedip 60x/detik. Dengan pembekuan ini goyangan
    // pengukuran tidak bisa lagi menggerakkan UI; posisi tiap elemen jadi batu.
    var gapSignature by remember { mutableStateOf<GapSignature?>(null) }
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val formScrollState = rememberScrollState()
    LaunchedEffect(isLandscape) {
        if (isLandscape) gapScale = 1f
    }
    Column(
        modifier = Modifier.layout { measurable, constraints ->
            // Ukur tumpukan pada tinggi alaminya (batas atas dilonggarkan),
            // lalu hitung skala celah dari defisit terhadap ruang induk.
            val placeable = measurable.measure(
                if (isLandscape) {
                    constraints
                } else {
                    constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
                }
            )
            if (!isLandscape && constraints.maxHeight != Constraints.Infinity && placeable.height > 0) {
                // Total celah vertikal berskala pada skala 1 (dp),
                // mengikuti seksi yang sedang tampil.
                var totalGapDp = BASE_VERTICAL_GAP_DP
                if (selectedCat?.tags?.isNotEmpty() == true) totalGapDp += SUBCATEGORY_GAP_DP
                if (showNewStoreField) totalGapDp += NEW_STORE_GAP_DP
                val signature = GapSignature(
                    availablePx = constraints.maxHeight,
                    totalGapDp = totalGapDp,
                    isLandscape = isLandscape,
                    hasCategories = filteredCats.isNotEmpty(),
                    hasAccounts = viewModel.accounts.isNotEmpty(),
                    suggestionCount = newStoreSuggestions.size
                )
                if (signature != gapSignature) {
                    gapSignature = signature
                    val target = adaptiveGapScale(
                        placeable.height.toFloat(),
                        constraints.maxHeight.toFloat(),
                        totalGapDp.dp.toPx(),
                        gapScale
                    )
                    if (kotlin.math.abs(target - gapScale) > GAP_SCALE_EPSILON) {
                        gapScale = target
                    }
                    if (!compact && target <= COMPACT_ON_SCALE) {
                        compact = true
                    } else if (compact && target >= COMPACT_OFF_SCALE) {
                        compact = false
                    }
                }
            }
            layout(placeable.width, minOf(placeable.height, constraints.maxHeight)) {
                placeable.placeRelative(0, 0)
            }
        }
            .fillMaxWidth()
            .then(if (isLandscape) Modifier.fillMaxSize().verticalScroll(formScrollState) else Modifier)
    ) {
        // Header ringkas & rapi
        // Header: total saldo jadi titik fokus
        // di tengah layar; label TOTAL SALDO menggantikan teks Layzeefin.
        // Tombol Transfer pindah ke trio di bawah Toko.
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 11.dp * gapScale),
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
                formatMoney(context, viewModel.totalBalance),
                style = if (compact) {
                    MaterialTheme.typography.headlineMedium
                } else {
                    MaterialTheme.typography.displaySmall
                },
                fontWeight = FontWeight.ExtraBold,
                color = ink,
                letterSpacing = (-0.5).sp
            )
        }

        // Kartu ringkasan bulan berjalan
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp * gapScale)
                .background(surface, RoundedCornerShape(20.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp * gapScale),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${stringResource(R.string.home_income)} · $monthName", style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary)
                Text("+ ${formatMoney(context, monthIncome)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.income)
            }
            Box(modifier = Modifier.width(1.dp).height(36.dp).background(colors.border))
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${stringResource(R.string.home_expense)} · $monthName", style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary)
                Text("- ${formatMoney(context, monthExpense)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.expense)
            }
        }

        // Segmented: Pengeluaran / Pemasukan
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 9.dp * gapScale)
                .background(trackBg, RoundedCornerShape(999.dp))
                .padding(4.dp)
        ) {
            listOf("Pengeluaran" to expenseLabel, "Pemasukan" to incomeLabel).forEach { (typeVal, label) ->
                val isSelected = typeSelection == typeVal
                Box(
                    modifier = Modifier.weight(1f)
                        .background(if (isSelected) selAccent else Color.Transparent, RoundedCornerShape(999.dp)).clip(RoundedCornerShape(999.dp))
                        .clickable {
                            typeSelection = typeVal
                        }
                        .padding(vertical = 10.dp * gapScale),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, fontWeight = FontWeight.Bold, color = if (isSelected) onSelAccent else colors.inkSecondary, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        // Kategori: chip satu baris gulir horizontal (muat banyak, halaman tidak memanjang)
        Text(
            stringResource(R.string.home_category),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = colors.inkSecondary,
            letterSpacing = 1.5.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp * gapScale)
        )
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            filteredCats.forEach { cat ->
                val sel = selectedCat?.id == cat.id
                Row(
                    modifier = Modifier
                        .background(if (sel) colors.selectedBg else surface, RoundedCornerShape(999.dp))
                        .clip(RoundedCornerShape(999.dp))
                        .clickable {
                            selectedCat = cat
                            selectedTag = if (cat.tags.isNotEmpty()) cat.tags[0] else null
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp * gapScale),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryIconBadge(categoryName = cat.name, iconKey = cat.iconKey, size = 28)
                    Text(
                        cat.name,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (sel) colors.selectedFg else colors.inkSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        // Subkategori: muncul saat kategori dipilih
        val tags = selectedCat?.tags ?: emptyList()
        if (tags.isNotEmpty()) {
            Text(
                stringResource(R.string.home_subcategory),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = colors.inkSecondary,
                letterSpacing = 1.5.sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp * gapScale)
            )
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tags.forEach { tag ->
                    val sel = selectedTag?.id == tag.id
                    // Kontras tegas di dark mode: yang tak terpilih jauh lebih redup
                    val chipBg = if (sel) ink else colors.surfaceSoft
                    val chipText = if (sel) surface else colors.inkSecondary
                    Box(
                        modifier = Modifier
                            .background(chipBg, RoundedCornerShape(999.dp)).clip(RoundedCornerShape(999.dp))
                            .clickable { selectedTag = tag }
                            .padding(horizontal = 16.dp, vertical = 10.dp * gapScale),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(tag.name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = chipText)
                    }
                }
            }
        }

        // Toko (opsional): chip TEKS dari riwayat, 1 baris horizontal scroll
        Text(
            stringResource(R.string.home_store_optional),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = colors.inkSecondary,
            letterSpacing = 1.5.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp * gapScale)
        )
        // Toko yang baru diketik & dipilih ikut tampil sebagai chip meski belum ada di riwayat
        val visibleStores = remember(storeOptions, selectedStore) {
            if (selectedStore.isNotBlank() && storeOptions.none { it.equals(selectedStore, ignoreCase = true) }) {
                listOf(selectedStore) + storeOptions
            } else {
                storeOptions
            }
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            visibleStores.forEach { st ->
                val selSt = selectedStore == st
                val chipBg = if (selSt) ink else colors.surfaceSoft
                val chipText = if (selSt) surface else colors.inkSecondary
                Box(
                    modifier = Modifier
                        .background(chipBg, RoundedCornerShape(999.dp)).clip(RoundedCornerShape(999.dp))
                        .combinedClickable(onClick = { selectedStore = if (selSt) "" else st }, onLongClick = { storeToDelete = st })
                        .padding(horizontal = 16.dp, vertical = 10.dp * gapScale),
                    contentAlignment = Alignment.Center
                ) {
                    Text(st, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = chipText, maxLines = 1)
                }
            }
            Box(
                modifier = Modifier
                    .background(colors.surfaceSoft, RoundedCornerShape(999.dp)).clip(RoundedCornerShape(999.dp))
                    .clickable {
                        showNewStoreField = !showNewStoreField
                        newStoreInput = ""
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp * gapScale),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(R.string.home_store_new), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = colors.inkSecondary)
            }
        }
        if (showNewStoreField) {
            val suggestions = newStoreSuggestions
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp * gapScale)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newStoreInput,
                        onValueChange = { newStoreInput = it },
                        placeholder = {
                            Text(

                                stringResource(R.string.home_store_hint),

                                color = colors.inkSecondary,

                                style = MaterialTheme.typography.labelMedium

                            )
                        },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = ink),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(

                            focusedBorderColor = colors.ink,

                            unfocusedBorderColor = colors.border

                        )
                    )
                    Button(onClick = {
                        val clean = newStoreInput.trim()
                        if (clean.isNotEmpty()) {
                            // Simpan permanen ke tabel stores agar tidak hilang
                            viewModel.addStore(clean)
                            selectedStore = allStores.find { it.equals(clean, ignoreCase = true) } ?: clean
                            refreshStores()
                        }
                        showNewStoreField = false
                        newStoreInput = ""
                    }, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = colors.ink, contentColor = colors.background)) { Text(stringResource(R.string.btn_confirm), fontWeight = FontWeight.Bold) }
                }
                if (suggestions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    suggestions.forEach { sg ->
                        Text(
                            sg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkSecondary,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable {
                                selectedStore = sg
                                showNewStoreField = false
                                newStoreInput = ""
                            }.padding(vertical = 8.dp * gapScale, horizontal = 4.dp)
                        )
                    }
                }
            }
        }
        // Konfirmasi hapus toko (long-press chip)
        if (storeToDelete != null) {
            AlertDialog(
                onDismissRequest = { storeToDelete = null },
                containerColor = surface,
                title = { Text(stringResource(R.string.home_store_delete_title), color = ink, fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        stringResource(R.string.home_store_delete_msg, storeToDelete!!),
                        color = colors.inkSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val gone = storeToDelete!!
                        storeToDelete = null
                        if (selectedStore == gone) selectedStore = ""
                        viewModel.clearStore(gone)
                        refreshStores()
                    }) { Text(stringResource(R.string.btn_delete), fontWeight = FontWeight.Bold, color = colors.expense) }
                },
                dismissButton = { TextButton(onClick = { storeToDelete = null }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
            )
        }

        // Akun sumber dana: chip dinamis dari daftar akun (termasuk kartu kredit & paylater)
        Text(
            stringResource(R.string.home_source),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = colors.inkSecondary,
            letterSpacing = 1.5.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp * gapScale)
        )
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            viewModel.accounts.forEach { acc ->
                AccountChip(
                    name = acc.name,
                    balanceText = formatMoneyShort(context, acc.balance),
                    selected = activeAccountId == acc.id,
                    onClick = {
                        viewModel.selectAccount(acc.id)
                    }
                )
            }
        }

        // Info akun kredit bila sumber adalah KARTU KREDIT / PAYLATER (cicilan dibuat dari page Debts).
        // Slot tinggi TETAP: ruangnya selalu disediakan walau teksnya
        // hanya muncul untuk akun kredit, supaya tombol SIMPAN tidak bergeser saat sumber diganti.
        val cardAcc = activeAccount?.takeIf { it.kind == "KARTU_KREDIT" || it.kind == "PAYLATER" }
        Box(modifier = Modifier.fillMaxWidth().height(26.dp).padding(horizontal = 20.dp), contentAlignment = Alignment.CenterStart) {
            if (cardAcc != null) {
                Text(
                    stringResource(R.string.home_card_info, formatMoneyShort(context, cardAcc.creditLimit), formatMoneyShort(context, (-cardAcc.balance).coerceAtLeast(0))) +
                        if (cardAcc.dueDay in 1..31) " • " + stringResource(R.string.home_card_due, cardAcc.dueDay) else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.brand
                )
            }
        }

        // Trio aksi: Transfer / Tanggal / Catatan
        // jadi tiga tombol simetris di bawah Sumber, masing-masing membuka pop-up.
        // Panel tanggal + field catatan keluar dari badan formulir agar halaman
        // pas satu layar tanpa scroll.
        val todayCal = Calendar.getInstance()
        val selCal = Calendar.getInstance().apply { timeInMillis = selectedDate }
        val isToday = todayCal.get(Calendar.YEAR) == selCal.get(Calendar.YEAR) && todayCal.get(Calendar.DAY_OF_YEAR) == selCal.get(Calendar.DAY_OF_YEAR)
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 16.dp * gapScale, bottom = 10.dp * gapScale),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HomeTrioButton(icon = PhosphorIcons.SwapHoriz, label = stringResource(R.string.home_trio_transfer), accent = false, modifier = Modifier.weight(1f)) {
                val biasaAccs = viewModel.accounts.filter { it.kind == "BIASA" }
                mutasiFromId = biasaAccs.firstOrNull { it.id == viewModel.selectedAccountId }?.id ?: biasaAccs.firstOrNull()?.id
                mutasiToId = biasaAccs.firstOrNull { it.id != mutasiFromId }?.id
                showMutasiDialog = true
            }
            HomeTrioButton(icon = PhosphorIcons.CalendarMonth, label = if (isToday) stringResource(R.string.home_trio_date) else formatDateShort(selectedDate), accent = !isToday, modifier = Modifier.weight(1f)) {
                val cal = Calendar.getInstance().apply { timeInMillis = selectedDate }
                DatePickerDialog(context, { _, y, m, d -> selectedDate = Calendar.getInstance().apply { set(y, m, d) }.timeInMillis }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
            }
            HomeTrioButton(icon = PhosphorIcons.Edit, label = stringResource(R.string.home_trio_note), accent = note.isNotBlank(), modifier = Modifier.weight(1f)) {
                noteDraft = note
                showNoteDialog = true
            }
        }

        // Nominal: field angka di bawah trio, diketik pakai keyboard biasa
        // (tanpa pad angka di dalam halaman)
        OutlinedTextField(
            value = amountInput,
            onValueChange = { amountInput = formatAmountField(context, it) },
            placeholder = {
                if (!amountFocused) {
                    Text(
                        "0",
                        color = colors.inkSecondary.copy(alpha = 0.4f),
                        style = if (compact) {
                            MaterialTheme.typography.displaySmall
                        } else {
                            MaterialTheme.typography.displayMedium
                        }
                    )
                }
            },
            textStyle =
                (
                    if (compact) {
                        MaterialTheme.typography.displaySmall
                    } else {
                        MaterialTheme.typography.displayMedium
                    }
                    ).copy(color = ink, textAlign = TextAlign.Center),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .onFocusChanged { amountFocused = it.isFocused },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            prefix = {
                Text(
                    moneySymbol(context) + " ",
                    color = colors.inkSecondary,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            trailingIcon = {
                IconButton(onClick = { showCalculator = true }) {
                    Icon(
                        PhosphorIcons.Calculate,
                        contentDescription = stringResource(R.string.home_calculator),
                        tint = colors.inkSecondary
                    )
                }
            },
            colors =
                OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    // Kursor disembunyikan sampai ada angka diketik (biar rapi)
                    cursorColor = if (amountInput.text.isEmpty()) Color.Transparent else ink
                )
        )

        // Tombol SIMPAN menyatu dengan halaman, duduk di bawah pad angka
        Button(
            onClick = { doSave() },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp * gapScale).height(48.dp),
            shape = RoundedCornerShape(18.dp),
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = if (saveSuccess) colors.success else colors.selectedBg,
                    contentColor = if (saveSuccess) Color.White else colors.selectedFg
                )
        ) {
            if (saveSuccess) {
                Icon(PhosphorIcons.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    stringResource(R.string.home_saved),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
            } else {
                Text(
                    stringResource(R.string.home_save_btn),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
            }
        }
        Spacer(modifier = Modifier.height(28.dp * gapScale))
    }

    if (showCalculator) {
        CalculatorDialog(onDismiss = { showCalculator = false }, onResult = { amountInput = formatAmountField(context, TextFieldValue(it)) })
    }
    if (showNoteDialog) {
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            containerColor = surface,
            title = { Text(stringResource(R.string.home_trio_note), color = ink, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    placeholder = {
                        Text(

                            stringResource(R.string.home_note_placeholder),

                            color = colors.inkSecondary,

                            style = MaterialTheme.typography.labelMedium

                        )
                    },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = ink),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = false,
                    minLines = 3,
                    maxLines = 6,
                    colors = OutlinedTextFieldDefaults.colors(

                        focusedBorderColor = colors.ink,

                        unfocusedBorderColor = colors.border

                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    note = noteDraft
                    showNoteDialog = false
                }) { Text(stringResource(R.string.btn_save), fontWeight = FontWeight.Bold, color = colors.brand) }
            },
            dismissButton = { TextButton(onClick = { showNoteDialog = false }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
        )
    }
    if (showMutasiDialog) {
        // Transfer hanya antar akun BIASA: KARTU_KREDIT & PAYLATER
        // dikeluarkan dua arah. Belanja kartu/paylater lewat Record (ada cek limit),
        // bayarnya eksklusif lewat page Utang supaya hitungan cicilan tetap sinkron.
        val biasaAccs = viewModel.accounts.filter { it.kind == "BIASA" }
        AlertDialog(onDismissRequest = { showMutasiDialog = false }, containerColor = surface, title = { Text(stringResource(R.string.home_transfer_title), color = ink, fontWeight = FontWeight.Bold) }, text = {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.home_transfer_sub), style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                // Dropdown From/To saling mengecualikan: dompet yang sama tak bisa dipilih di keduanya
                val transferFromId = mutasiFromId ?: biasaAccs.firstOrNull()?.id
                AccountPickerRow(label = stringResource(R.string.home_transfer_from), accounts = biasaAccs.filter { it.id != mutasiToId }, selectedId = transferFromId, onSelect = { mutasiFromId = it })
                Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center) {
                    Icon(PhosphorIcons.ArrowDownward, contentDescription = null, tint = selAccent, modifier = Modifier.size(22.dp))
                }
                AccountPickerRow(label = stringResource(R.string.home_transfer_to), accounts = biasaAccs.filter { it.id != transferFromId }, selectedId = mutasiToId, onSelect = { mutasiToId = it })
                OutlinedTextField(
                    value = mutasiAmount,
                    onValueChange = { mutasiAmount = formatAmountField(context, it) },
                    label = { Text(stringResource(R.string.home_transfer_amount), color = colors.inkSecondary) },
                    textStyle = LocalTextStyle.current.copy(color = ink),
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(

                        focusedBorderColor = colors.ink,

                        unfocusedBorderColor = colors.border

                    ),
                    singleLine = true
                )
            }
        }, confirmButton = {
            TextButton(onClick = {
                val amt = parseAmountInput(mutasiAmount.text)
                val fromAcc = viewModel.accounts.find { it.id == (mutasiFromId ?: biasaAccs.firstOrNull()?.id) }
                val toAcc = viewModel.accounts.find { it.id == mutasiToId }
                if (amt > 0 && fromAcc != null && toAcc != null && fromAcc.id != toAcc.id) {
                    if (fromAcc.balance >= amt) {
                        viewModel.adjustAccountBalance(fromAcc.id, -amt)
                        viewModel.adjustAccountBalance(toAcc.id, amt)
                        viewModel.addTransaction(Transaction(date = System.currentTimeMillis(), categoryName = "Transfer Saldo", tagName = "Mutasi", note = "Mutasi: ${fromAcc.name} -> ${toAcc.name}", amount = amt, source = fromAcc.name, accountId = fromAcc.id, type = "Mutasi"))
                        showMutasiDialog = false
                        mutasiAmount = TextFieldValue("")
                    } else {
                        Toast.makeText(context, context.getString(R.string.msg_insufficient_balance), Toast.LENGTH_SHORT).show()
                    }
                }
            }) { Text(stringResource(R.string.btn_process), fontWeight = FontWeight.Bold, color = colors.ink) }
        }, dismissButton = {
            TextButton(onClick = { showMutasiDialog = false }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) }
        })
    }
}

/** Skala jarak vertikal minimum; di bawah ini teks antarbaris jadi terlalu rapat. */
private const val MIN_GAP_SCALE = 0.3f

/**
 * Tanda tangan bentuk formulir yang menentukan skala celah: ruang tersedia,
 * total celah, orientasi, dan seksi mana saja yang tampil. Baris chip
 * kategori/akun dan jumlah saran toko mengubah tinggi isi tanpa mengubah
 * total celah, jadi ketiganya harus ikut tanda tangan.
 */
private data class GapSignature(
    val availablePx: Int,
    val totalGapDp: Float,
    val isLandscape: Boolean,
    val hasCategories: Boolean,
    val hasAccounts: Boolean,
    val suggestionCount: Int
)

/** Total celah vertikal formulir yang selalu tampil, pada skala 1 (dp). */
private const val BASE_VERTICAL_GAP_DP = 274f

/** Tambahan celah vertikal saat baris subkategori tampil, pada skala 1 (dp). */
private const val SUBCATEGORY_GAP_DP = 40f

/** Tambahan celah vertikal saat formulir toko baru terbuka, pada skala 1 (dp). */
private const val NEW_STORE_GAP_DP = 16f

/** Selisih skala terkecil yang dianggap perubahan; di bawah ini state tidak ditulis ulang. */
private const val GAP_SCALE_EPSILON = 0.01f

/** Mode ringkas menyala saat skala hasil hitung menyentuh lantai minimum. */
private const val COMPACT_ON_SCALE = 0.31f

/** Mode ringkas baru mati setelah skala pulih jauh di atas lantai (hysteresis). */
private const val COMPACT_OFF_SCALE = 0.45f

/**
 * Skala jarak vertikal yang membuat tumpukan formulir pas mengisi ruang yang
 * tersedia, dihitung sekali dari tinggi alami konten. Tinggi alami terurai
 * jadi bagian tetap dan celah yang diskala: alami = tetap + skala * total
 * celah. Skala target menyelesaikan tetap + skala * total celah = ruang
 * tersedia, dibatasi [MIN_GAP_SCALE]..1. Idempoten: pengukuran ulang pada
 * skala hasil memberi skala yang sama, jadi tidak ada osilasi antar frame.
 */
fun adaptiveGapScale(naturalPx: Float, availablePx: Float, totalGapPx: Float, currentScale: Float): Float {
    if (availablePx <= 0f || totalGapPx <= 0f) return currentScale
    val fixedPx = naturalPx - currentScale * totalGapPx
    return ((availablePx - fixedPx) / totalGapPx).coerceIn(MIN_GAP_SCALE, 1f)
}

/** Tombol trio Record (Transfer / Tanggal / Catatan): ikon + label; aksen brand saat aktif atau terisi. */
@Composable
fun HomeTrioButton(icon: ImageVector, label: String, accent: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.layzeeColors
    Column(
        modifier = modifier
            .background(colors.surface, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = if (accent) colors.brand else colors.inkSecondary
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (accent) colors.brand else colors.inkSecondary,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountPickerRow(label: String, accounts: List<Account>, selectedId: String?, onSelect: (String) -> Unit) {
    val colors = MaterialTheme.layzeeColors
    val surface = colors.surface
    val ink = colors.ink
    var expanded by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val selected = accounts.find { it.id == selectedId } ?: accounts.firstOrNull()
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = colors.inkSecondary)
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
            OutlinedTextField(
                value = selected?.name ?: "",
                onValueChange = {},
                readOnly = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(color = ink),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.ink,
                    unfocusedBorderColor = colors.border
                )
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.background(surface)) {
                accounts.forEach { acc ->
                    DropdownMenuItem(text = { Text("${acc.name} • ${formatMoneyShort(ctx, acc.balance)}", color = ink) }, onClick = {
                        onSelect(acc.id)
                        expanded = false
                    })
                }
            }
        }
    }
}

/**
 * Mesin kalkulator nominal (logika murni, bisa diuji tanpa UI).
 *
 * Perbaikan atas perintah Bang:
 * - Backspace menghapus satu karakter terakhir (digit/operator), tombol C
 *   tetap menghapus semua. Salah ketik satu angka tidak perlu tulis ulang.
 * - "Pakai hasil" mengevaluasi ekspresi yang sedang berjalan dulu:
 *   50000 + 20000 tanpa pencet "=" menghasilkan 70000, bukan angka
 *   terakhir. Ekspresi berakhir operator (belum ada operand kedua)
 *   operator terakhirnya diabaikan, hasilnya nilai sebelum operator.
 */
internal class CalculatorEngine {
    var display by mutableStateOf("0")
        private set
    var history by mutableStateOf("")
        private set
    private var accumulator = 0.0
    private var currentOperator = ""
    private var isNewInput = true

    private fun performCalculation(a: Double, b: Double, op: String): Double = when (op) {
        "+" -> a + b
        "-" -> a - b
        "*" -> a * b
        "/" -> if (b != 0.0) a / b else 0.0
        else -> b
    }

    private fun formatResult(value: Double): String = value.toLong().toString()

    fun press(btn: String) {
        when (btn) {
            "C" -> clear()
            BACKSPACE -> backspace()
            "=" -> equals()
            "+", "-", "*", "/" -> operator(btn)
            else -> digit(btn)
        }
    }

    private fun clear() {
        display = "0"
        history = ""
        accumulator = 0.0
        currentOperator = ""
        isNewInput = true
    }

    /**
     * Hapus satu karakter terakhir. Saat mengetik angka: digit terakhir
     * hilang, sampai kosong jadi "0" dengan aman. Baru saja pencet
     * operator: operatornya yang hilang dan angka sebelumnya bisa
     * diedit lagi. Di hasil akhir: digit terakhir hasil yang hilang.
     */
    private fun backspace() {
        when {
            isNewInput && currentOperator.isNotEmpty() -> {
                currentOperator = ""
                history = history.dropLast(OPERATOR_HISTORY_SUFFIX)
                isNewInput = false
            }

            display.length > 1 && display != "-0" -> {
                display = display.dropLast(1).ifEmpty { "0" }
                if (display == "-") display = "0"
                isNewInput = false
            }

            else -> {
                display = "0"
                isNewInput = true
            }
        }
    }

    private fun equals() {
        if (currentOperator.isEmpty()) return
        accumulator = evaluatedValue()
        display = formatResult(accumulator)
        history = ""
        currentOperator = ""
        isNewInput = true
    }

    private fun operator(btn: String) {
        val currentValue = display.toDoubleOrNull() ?: 0.0
        if (isNewInput && currentOperator.isNotEmpty()) {
            currentOperator = btn
            if (history.length >= OPERATOR_HISTORY_SUFFIX) {
                history = history.dropLast(OPERATOR_HISTORY_SUFFIX) + "$btn "
            }
        } else {
            if (currentOperator.isEmpty()) {
                accumulator = currentValue
            } else {
                accumulator = performCalculation(accumulator, currentValue, currentOperator)
                display = formatResult(accumulator)
            }
            currentOperator = btn
            history += "${formatResult(currentValue)} $btn "
            isNewInput = true
        }
    }

    private fun digit(btn: String) {
        if (isNewInput) {
            display = btn
            isNewInput = false
        } else {
            if (display == "0") display = btn else display += btn
        }
    }

    /**
     * Nilai ekspresi saat ini: operand kedua sudah diketik berarti hitung
     * dulu; berakhir operator berarti operator terakhir diabaikan.
     */
    private fun evaluatedValue(): Double = when {
        currentOperator.isEmpty() -> display.toDoubleOrNull() ?: 0.0

        isNewInput -> accumulator

        else -> performCalculation(
            accumulator,
            display.toDoubleOrNull() ?: 0.0,
            currentOperator
        )
    }

    /** Nilai untuk "Pakai hasil": selalu hasil evaluasi ekspresi berjalan. */
    fun useResult(): String = formatResult(evaluatedValue())

    companion object {
        const val BACKSPACE = "⌫"
        private const val OPERATOR_HISTORY_SUFFIX = 2
    }
}

@Composable
fun CalculatorDialog(onDismiss: () -> Unit, onResult: (String) -> Unit) {
    val colors = MaterialTheme.layzeeColors
    val surface = colors.surface
    val ink = colors.ink
    val engine = remember { CalculatorEngine() }
    val buttons = listOf(
        listOf("7", "8", "9", "/"),
        listOf("4", "5", "6", "*"),
        listOf("1", "2", "3", "-"),
        listOf("C", "0", "=", "+")
    )
    val operatorButtons = listOf("C", "=", "+", "-", "*", "/")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = surface,
        title = {
            Text(
                stringResource(R.string.home_calculator),
                fontWeight = FontWeight.Bold,
                color = ink
            )
        },
        text = {
            Column {
                Text(
                    engine.history,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.inkSecondary,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    textAlign = TextAlign.End,
                    maxLines = 1
                )
                // Tombol hapus di samping display, sejajar angka di kanan
                // atas (opsi mockup yang dipilih Bang); grid keypad 4x4
                // tidak berubah.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        engine.display,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = ink,
                        modifier = Modifier.weight(1f)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        textAlign = TextAlign.End,
                        maxLines = 1
                    )
                    IconButton(onClick = { engine.press(CalculatorEngine.BACKSPACE) }) {
                        Icon(
                            PhosphorIcons.Backspace,
                            contentDescription = stringResource(
                                R.string.home_calculator_backspace
                            ),
                            tint = ink
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                buttons.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        row.forEach { btn ->
                            val isOperator = btn in operatorButtons
                            Button(
                                onClick = { engine.press(btn) },
                                modifier = Modifier.size(56.dp).padding(4.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isOperator) {
                                        colors.ink.copy(alpha = 0.1f)
                                    } else {
                                        surface
                                    },
                                    contentColor = ink
                                ),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text(btn, style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onResult(engine.useResult())
                onDismiss()
            }) {
                Text(
                    stringResource(R.string.home_calculator_use),
                    fontWeight = FontWeight.Bold,
                    color = colors.ink
                )
            }
        }
    )
}
