package com.layzee.finance

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.layzee.finance.ui.HistoryDetailSheet
import com.layzee.finance.ui.HistoryRow
import com.layzee.finance.ui.components.EmptyState
import com.layzee.finance.ui.components.EmptyStateAction
import com.layzee.finance.ui.icons.PhosphorIcons
import com.layzee.finance.ui.theme.layzeeColors
import java.util.*
import kotlinx.coroutines.launch

// --- LAYAR 2: TABUNGAN ---
@Composable
fun SavingsScreen(viewModel: MainViewModel) {
    val colors = MaterialTheme.layzeeColors
    val selAccent = colors.brand
    val trackBg = colors.surfaceSoft
    val surfaceColor = colors.surface
    val textColor = colors.ink
    val context = LocalContext.current
    var showTxDialog by remember { mutableStateOf(false) }
    var activeTarget by remember { mutableStateOf<SavingTarget?>(null) }
    var inputAmount by remember { mutableStateOf(TextFieldValue("")) }
    var moveAccountId by remember { mutableStateOf<String?>(null) }
    var isAdding by remember { mutableStateOf(true) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var editProfileData by remember { mutableStateOf<SavingTarget?>(null) }
    // Warning hapus/edit + Snackbar URUNGKAN + date picker
    var savToDelete by remember { mutableStateOf<SavingTarget?>(null) }
    var savToEditWarn by remember { mutableStateOf<SavingTarget?>(null) }
    var savingDetail by remember { mutableStateOf<SavingTarget?>(null) }
    var txDate by remember { mutableStateOf(System.currentTimeMillis()) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Insets jendela dikosongkan: Scaffold utama sudah menanganinya, supaya
    // padding di sini tidak menggandakan jarak atas dan bawah page.
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                editProfileData = null
                showProfileDialog = true
            }, containerColor = colors.fab, contentColor = colors.selectedFg) { Icon(PhosphorIcons.Add, null) }
        }
    ) { padding ->
        // Satu LazyColumn buat seluruh page (header jadi item), supaya di
        // landscape semua bisa digeser dan tidak ada scroll di dalam scroll.
        LazyColumn(
            // Jarak page sebagai contentPadding (bukan modifier) supaya tepi
            // scroll mentok persis ke tepi layar, sama seperti page Report.
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    stringResource(R.string.sav_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = textColor
                )
            }
            item {
                Text(
                    stringResource(R.string.sav_active, viewModel.savings.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
            }
            if (viewModel.savings.isEmpty()) {
                item {
                    EmptyState(
                        icon = PhosphorIcons.Savings,
                        title = stringResource(R.string.sav_empty_title),
                        subtitle = stringResource(R.string.sav_empty_desc),
                        action =
                            EmptyStateAction(stringResource(R.string.sav_empty_action)) {
                                editProfileData = null
                                showProfileDialog = true
                            }
                    )
                }
            }
            items(viewModel.savings) { target ->
                val pct = if (target.targetAmount > 0) (target.currentAmount * 100 / target.targetAmount).toInt() else 0
                Card(modifier = Modifier.fillMaxWidth().clickable { savingDetail = target }, shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(0.dp), colors = CardDefaults.cardColors(containerColor = surfaceColor)) {
                    // FIX: spacing tegas antar seksi, tombol bebas dari garis kartu
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(modifier = Modifier.background(colors.surfaceSoft, RoundedCornerShape(12.dp)).size(40.dp), contentAlignment = Alignment.Center) {
                                    Icon(PhosphorIcons.Savings, null, tint = selAccent, modifier = Modifier.size(22.dp))
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    // Judul diringkas line height-nya (bawaan bodyLarge 24sp bikin
                                    // nama 2 baris renggang), lalu jeda tetap 4dp ke teks angka.
                                    Text(
                                        target.name,
                                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 20.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = textColor
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("${formatMoneyShort(context, target.currentAmount)} / ${formatMoneyShort(context, target.targetAmount)}", style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary)
                                }
                            }
                            Text("$pct%", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Black, color = if (pct >= 100) colors.success else textColor)
                            IconButton(onClick = { savToEditWarn = target }, modifier = Modifier.size(40.dp)) { Icon(PhosphorIcons.Edit, null, modifier = Modifier.size(18.dp), tint = colors.inkSecondary) }
                            IconButton(onClick = { savToDelete = target }, modifier = Modifier.size(40.dp)) { Icon(PhosphorIcons.DeleteOutline, null, modifier = Modifier.size(18.dp), tint = colors.inkSecondary) }
                        }
                        val progress = if (target.targetAmount > 0) target.currentAmount.toFloat() / target.targetAmount else 0f
                        LinearProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(8.dp), color = if (pct >= 100) colors.success else selAccent, trackColor = trackBg, strokeCap = StrokeCap.Round)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = {
                                activeTarget = target
                                isAdding = true
                                txDate = System.currentTimeMillis()
                                inputAmount = TextFieldValue("")
                                showTxDialog = true
                            }, modifier = Modifier.weight(1f).height(46.dp), shape = RoundedCornerShape(12.dp), elevation = ButtonDefaults.buttonElevation(0.dp), colors = ButtonDefaults.buttonColors(containerColor = colors.brand, contentColor = colors.selectedFg)) { Text(stringResource(R.string.sav_add), fontWeight = FontWeight.Bold) }
                            Button(onClick = {
                                activeTarget = target
                                isAdding = false
                                txDate = System.currentTimeMillis()
                                inputAmount = TextFieldValue("")
                                showTxDialog = true
                            }, modifier = Modifier.weight(1f).height(46.dp), shape = RoundedCornerShape(12.dp), elevation = ButtonDefaults.buttonElevation(0.dp), colors = ButtonDefaults.buttonColors(containerColor = colors.surfaceSoft, contentColor = textColor)) { Text(stringResource(R.string.sav_withdraw), fontWeight = FontWeight.Medium) }
                        }
                    }
                }
            }
        }
    }

    if (showTxDialog && activeTarget != null) {
        // Nabung/tarik hanya dari/ke akun BIASA: KARTU_KREDIT & PAYLATER
        // dikeluarkan, sama seperti dialog Transfer. Nabung bukan cara membayar kartu,
        // dan menarik tabungan bukan cara memakai limit paylater.
        val biasaAccs = viewModel.accounts.filter { it.kind == "BIASA" }
        val savCat = stringResource(R.string.cat_savings)
        val savNoteAdd = stringResource(R.string.note_savings_add)
        val savNoteWithdraw = stringResource(R.string.note_savings_withdraw)
        AlertDialog(onDismissRequest = { showTxDialog = false }, containerColor = surfaceColor, title = { Text(if (isAdding) stringResource(R.string.sav_add_dialog) else stringResource(R.string.sav_withdraw_dialog), color = textColor, fontWeight = FontWeight.Bold) }, text = {
            Column {
                OutlinedTextField(
                    value = inputAmount,
                    onValueChange = { inputAmount = formatAmountField(context, it) },
                    label = { Text(stringResource(R.string.sav_amount), color = colors.inkSecondary) },
                    textStyle = LocalTextStyle.current.copy(color = textColor),
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = selAccent),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(stringResource(R.string.sav_use_account), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = textColor)
                val moveAccId = biasaAccs.firstOrNull { it.id == (moveAccountId ?: viewModel.selectedAccountId) }?.id ?: biasaAccs.firstOrNull()?.id
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    biasaAccs.forEach { acc ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { moveAccountId = acc.id }) {
                            RadioButton(selected = moveAccId == acc.id, onClick = { moveAccountId = acc.id }, colors = RadioButtonDefaults.colors(selectedColor = selAccent))
                            Text("${acc.name} • ${formatMoneyShort(context, acc.balance)}", color = textColor, style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(stringResource(R.string.pick_date), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = textColor)
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(onClick = {
                    val cal = Calendar.getInstance().apply { timeInMillis = txDate }
                    DatePickerDialog(context, { _, y, m, d -> txDate = Calendar.getInstance().apply { set(y, m, d) }.timeInMillis }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                }, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, colors.surfaceSoft), colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surfaceSoft, contentColor = textColor), modifier = Modifier.height(52.dp)) {
                    Icon(PhosphorIcons.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.inkSecondary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(formatDateShort(txDate), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }, confirmButton = {
            TextButton(onClick = {
                val amt = parseAmountInput(inputAmount.text)
                if (amt > 0) {
                    val idx = viewModel.savings.indexOfFirst { it.id == activeTarget!!.id }
                    val currentSaving = viewModel.savings[idx]
                    val accId = biasaAccs.firstOrNull { it.id == (moveAccountId ?: viewModel.selectedAccountId) }?.id ?: biasaAccs.firstOrNull()?.id.orEmpty()
                    val acc = viewModel.accounts.find { it.id == accId }
                    if (acc == null) return@TextButton
                    if (isAdding) {
                        if (acc.balance >= amt) {
                            viewModel.addSaving(currentSaving.copy(currentAmount = currentSaving.currentAmount + amt))
                            viewModel.recordSavingDeposit(activeTarget!!.id, amt, txDate)
                            viewModel.adjustAccountBalance(acc.id, -amt)
                            viewModel.addTransaction(
                                Transaction(
                                    date = txDate,
                                    categoryName = savCat,
                                    tagName = activeTarget!!.name,
                                    note = savNoteAdd,
                                    amount = amt,
                                    source = acc.name,
                                    accountId = acc.id,
                                    type = "Pengeluaran"
                                )
                            )
                        } else {
                            Toast.makeText(context, context.getString(R.string.msg_insufficient_balance), Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        if (currentSaving.currentAmount >= amt) {
                            viewModel.addSaving(currentSaving.copy(currentAmount = currentSaving.currentAmount - amt))
                            viewModel.recordSavingDeposit(activeTarget!!.id, -amt, txDate)
                            viewModel.adjustAccountBalance(acc.id, amt)
                            viewModel.addTransaction(
                                Transaction(
                                    date = txDate,
                                    categoryName = savCat,
                                    tagName = activeTarget!!.name,
                                    note = savNoteWithdraw,
                                    amount = amt,
                                    source = acc.name,
                                    accountId = acc.id,
                                    type = "Pemasukan"
                                )
                            )
                        }
                    }
                }
                showTxDialog = false
                inputAmount = TextFieldValue("")
            }) { Text(stringResource(R.string.btn_confirm_caps), color = selAccent, fontWeight = FontWeight.Bold) }
        }, dismissButton = { TextButton(onClick = { showTxDialog = false }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } })
    }

    if (showProfileDialog) {
        var pName by remember { mutableStateOf(editProfileData?.name ?: "") }
        var pTarget by remember { mutableStateOf(TextFieldValue(if (editProfileData != null) formatMoneyPlain(context, editProfileData!!.targetAmount) else "")) }
        var pDateSav by remember { mutableStateOf(editProfileData?.date?.takeIf { it > 0 } ?: System.currentTimeMillis()) }

        AlertDialog(onDismissRequest = { showProfileDialog = false }, containerColor = surfaceColor, title = { Text(if (editProfileData == null) stringResource(R.string.sav_new) else stringResource(R.string.sav_edit), color = textColor, fontWeight = FontWeight.Bold) }, text = {
            Column {
                OutlinedTextField(
                    value = pName,
                    onValueChange = { pName = it },
                    label = { Text(stringResource(R.string.sav_name), color = colors.inkSecondary) },
                    textStyle = LocalTextStyle.current.copy(color = textColor),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = selAccent),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = pTarget,
                    onValueChange = { pTarget = formatAmountField(context, it) },
                    label = { Text(stringResource(R.string.sav_target), color = colors.inkSecondary) },
                    textStyle = LocalTextStyle.current.copy(color = textColor),
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = selAccent),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(stringResource(R.string.pick_date), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = textColor)
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(onClick = {
                    val cal = Calendar.getInstance().apply { timeInMillis = pDateSav }
                    DatePickerDialog(context, { _, y, m, d -> pDateSav = Calendar.getInstance().apply { set(y, m, d) }.timeInMillis }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                }, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, colors.surfaceSoft), colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surfaceSoft, contentColor = textColor), modifier = Modifier.height(52.dp)) {
                    Icon(PhosphorIcons.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.inkSecondary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(formatDateShort(pDateSav), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }, confirmButton = {
            TextButton(onClick = {
                if (pName.isNotBlank()) {
                    val targetL = parseAmountInput(pTarget.text)
                    if (editProfileData == null) {
                        viewModel.addSaving(SavingTarget(name = pName, targetAmount = targetL, currentAmount = 0L, date = pDateSav))
                    } else {
                        val current = viewModel.savings.find { it.id == editProfileData!!.id }
                        if (current != null) viewModel.addSaving(current.copy(name = pName, targetAmount = targetL, date = pDateSav))
                    }
                    showProfileDialog = false
                }
            }) { Text(stringResource(R.string.btn_save_caps), fontWeight = FontWeight.Bold, color = selAccent) }
        }, dismissButton = { TextButton(onClick = { showProfileDialog = false }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } })
    }

    // Warning HAPUS tabungan: jelaskan konsekuensi + Snackbar URUNGKAN
    if (savToDelete != null) {
        val target = savToDelete!!
        AlertDialog(
            onDismissRequest = { savToDelete = null },
            containerColor = surfaceColor,
            title = { Text(stringResource(R.string.sav_delete_title), color = textColor, fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.sav_delete_warning), color = colors.inkSecondary, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = {
                    savToDelete = null
                    viewModel.deleteSaving(target)
                    scope.launch {
                        val result = snackbarHostState.showSnackbar(
                            message = context.getString(R.string.snack_sav_deleted),
                            actionLabel = context.getString(R.string.snack_undo),
                            duration = SnackbarDuration.Short
                        )
                        if (result == SnackbarResult.ActionPerformed) viewModel.restoreSaving(target)
                    }
                }) { Text(stringResource(R.string.btn_delete), fontWeight = FontWeight.Bold, color = colors.expense) }
            },
            dismissButton = { TextButton(onClick = { savToDelete = null }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
        )
    }

    // Warning EDIT tabungan
    if (savToEditWarn != null) {
        val target = savToEditWarn!!
        AlertDialog(
            onDismissRequest = { savToEditWarn = null },
            containerColor = surfaceColor,
            title = { Text(stringResource(R.string.sav_edit_title), color = textColor, fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.sav_edit_warning), color = colors.inkSecondary, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = {
                    savToEditWarn = null
                    editProfileData = target
                    showProfileDialog = true
                }) { Text(stringResource(R.string.btn_edit), fontWeight = FontWeight.Bold, color = selAccent) }
            },
            dismissButton = { TextButton(onClick = { savToEditWarn = null }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
        )
    }

    // DETAIL: ketuk kartu -> bottom sheet riwayat setor/tarik
    if (savingDetail != null) {
        val target = savingDetail!!
        val deposits by viewModel.savingDeposits(target.id).collectAsState(initial = emptyList())
        // Nomor urut kronologis; setoran & penarikan dihitung terpisah, tampil terbaru dulu
        var depN = 0
        var wdN = 0
        val rows = deposits.sortedBy { it.date }.map { d ->
            val n: Int
            val lbl: String
            if (d.amount >= 0) {
                depN++
                n = depN
                lbl = context.getString(R.string.detail_deposit, n)
            } else {
                wdN++
                n = wdN
                lbl = context.getString(R.string.detail_withdraw, n)
            }
            HistoryRow(n.toString(), lbl, formatDateShort(d.date), formatMoney(context, d.amount))
        }.reversed()
        HistoryDetailSheet(
            onDismiss = { savingDetail = null },
            title = target.name,
            pillText = stringResource(R.string.detail_pill_saving),
            accent = colors.income,
            totalLabel = stringResource(R.string.detail_target),
            totalValue = formatMoney(context, target.targetAmount),
            progress = if (target.targetAmount > 0) target.currentAmount.toFloat() / target.targetAmount else 0f,
            paidLabel = stringResource(R.string.detail_collected),
            paidValue = formatMoney(context, target.currentAmount),
            restLabel = stringResource(R.string.detail_remaining),
            restValue = formatMoney(context, (target.targetAmount - target.currentAmount).coerceAtLeast(0L)),
            historyTitle = stringResource(R.string.detail_history_saving),
            rows = rows
        )
    }
}
