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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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

// --- LAYAR 3: HUTANG & PIUTANG ---
@Composable
fun debtTypeLabel(type: String): String = if (type == "Hutang") stringResource(R.string.debt_type_hutang) else stringResource(R.string.debt_type_piutang)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtScreen(viewModel: MainViewModel) {
    val colors = MaterialTheme.layzeeColors
    val selAccent = colors.brand
    val trackBg = colors.surfaceSoft
    val surfaceColor = colors.surface
    val textColor = colors.ink
    var showPayDialog by remember { mutableStateOf<Debt?>(null) }
    var payAmount by remember { mutableStateOf(TextFieldValue("")) }
    var payAccountId by remember { mutableStateOf<String?>(null) }
    var payDate by remember { mutableStateOf(System.currentTimeMillis()) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var editProfileData by remember { mutableStateOf<Debt?>(null) }
    var debtTab by remember { mutableIntStateOf(0) }
    // FIX: context untuk Toast validasi saldo
    val context = LocalContext.current
    // Warning hapus/edit + Snackbar URUNGKAN
    var debtToDelete by remember { mutableStateOf<Debt?>(null) }
    var debtToEditWarn by remember { mutableStateOf<Debt?>(null) }
    var debtDetail by remember { mutableStateOf<Debt?>(null) }
    // Kartu kredit: dialog bayar tagihan + bayar cicilan
    var cardBillFor by remember { mutableStateOf<Account?>(null) }
    var cardBillAmount by remember { mutableStateOf(TextFieldValue("")) }
    var cardPlanFor by remember { mutableStateOf<CardInstallment?>(null) }
    var cardPayoffFor by remember { mutableStateOf<CardInstallment?>(null) }
    var cardFromId by remember { mutableStateOf<String?>(null) }
    var cardPayDate by remember { mutableStateOf(System.currentTimeMillis()) }
    // Buat cicilan dari pembelian kartu (cicilan dibuat di page ini, bukan di Record)
    var cardInstFor by remember { mutableStateOf<Account?>(null) }
    var instPurchases by remember { mutableStateOf<List<Transaction>>(emptyList()) }
    var instTxId by remember { mutableStateOf<String?>(null) }
    var instTenorInput by remember { mutableStateOf("12") }
    var instPctInput by remember { mutableStateOf("") }
    // Detail kartu kredit: ketuk kartu -> lembar info + cicilan + transaksi kartu
    var cardDetail by remember { mutableStateOf<Account?>(null) }
    var cardDetailTx by remember { mutableStateOf<List<Transaction>>(emptyList()) }
    LaunchedEffect(cardDetail) {
        val card = cardDetail
        cardDetailTx = if (card != null) {
            viewModel.getAllTransactionsOnce().filter { it.accountId == card.id }.sortedByDescending { it.date }
        } else {
            emptyList()
        }
    }
    LaunchedEffect(cardInstFor) {
        val card = cardInstFor
        if (card != null) {
            val plannedIds = viewModel.cardInstallments.map { it.purchaseTxId }.toSet()
            instPurchases = viewModel.getAllTransactionsOnce()
                .filter { it.accountId == card.id && it.type == "Pengeluaran" && it.categoryName != "Bunga Kartu Kredit" && it.categoryName != "Bunga Paylater" && it.id !in plannedIds }
                .sortedByDescending { it.date }
        }
    }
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
        val shownDebts = viewModel.debts.filter { if (debtTab == 0) it.type == "Hutang" else it.type == "Piutang" }
        val totalSisa = shownDebts.sumOf { it.remainingAmount }
        val hasCreditAccounts = viewModel.accounts.any { it.kind == "KARTU_KREDIT" || it.kind == "PAYLATER" }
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
                    stringResource(R.string.debt_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = textColor
                )
            }
            item {
                Text(
                    stringResource(R.string.debt_total_remaining, formatMoneyShort(context, totalSisa)),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
            }
            item {
                Row(modifier = Modifier.fillMaxWidth().background(trackBg, RoundedCornerShape(999.dp)).padding(4.dp)) {
                    listOf(stringResource(R.string.debt_tab_owe), stringResource(R.string.debt_tab_receivable)).forEachIndexed { i, label ->
                        val sel = debtTab == i
                        Box(modifier = Modifier.weight(1f).background(if (sel) textColor else Color.Transparent, RoundedCornerShape(999.dp)).clip(RoundedCornerShape(999.dp)).clickable { debtTab = i }.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = if (sel) surfaceColor else colors.inkSecondary)
                        }
                    }
                }
            }
            // Seksi akun kredit (KARTU KREDIT + PAYLATER): hanya di tab Hutang, per jenis bila ada akunnya
            if (debtTab == 0) {
                listOf("KARTU_KREDIT" to R.string.debt_card_section, "PAYLATER" to R.string.debt_paylater_section).forEach { (kind, titleRes) ->
                    val groupCards = viewModel.accounts.filter { it.kind == kind }
                    if (groupCards.isNotEmpty()) {
                        item {
                            Text(stringResource(titleRes), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = colors.inkSecondary, letterSpacing = 1.5.sp)
                        }
                        items(groupCards) { card ->
                            val outstanding = (-card.balance).coerceAtLeast(0L)
                            val usedPct = if (card.creditLimit > 0) (outstanding.toFloat() / card.creditLimit).coerceIn(0f, 1f) else 0f
                            val plans = viewModel.cardInstallments.filter { it.accountId == card.id }
                            Card(modifier = Modifier.fillMaxWidth().clickable { cardDetail = card }, shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(0.dp), colors = CardDefaults.cardColors(containerColor = surfaceColor)) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Column {
                                        Text(
                                            card.name,
                                            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 20.sp),
                                            fontWeight = FontWeight.Bold,
                                            color = textColor
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(stringResource(R.string.debt_card_bill_is, formatMoneyShort(context, outstanding), formatMoneyShort(context, card.creditLimit)), style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary)
                                        if (card.creditLimit > 0 && outstanding > card.creditLimit) {
                                            Text(stringResource(R.string.debt_card_over_limit), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = colors.expense)
                                        }
                                        if (card.dueDay in 1..31) {
                                            Text(stringResource(R.string.debt_card_due, card.dueDay), style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary)
                                        }
                                    }
                                    LinearProgressIndicator(progress = { usedPct }, modifier = Modifier.fillMaxWidth().height(8.dp), color = colors.expense, trackColor = trackBg, strokeCap = StrokeCap.Round)
                                    plans.forEach { plan ->
                                        val perMonth = CardInstallmentMath.monthlyTotal(plan.principal, plan.monthsTotal, plan.monthsPaid.coerceAtMost(plan.monthsTotal - 1), plan.monthlyInterest)
                                        val progressText = stringResource(
                                            R.string.debt_inst_progress,
                                            plan.monthsPaid,
                                            plan.monthsTotal
                                        )
                                        val perMonthText = stringResource(
                                            R.string.debt_inst_per_month,
                                            formatMoneyShort(context, perMonth)
                                        )
                                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    plan.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = textColor,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    "$progressText • $perMonthText",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.inkSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            if (plan.monthsPaid < plan.monthsTotal) {
                                                Button(onClick = {
                                                    cardPlanFor = plan
                                                    cardFromId = null
                                                    cardPayDate = System.currentTimeMillis()
                                                }, shape = RoundedCornerShape(12.dp), modifier = Modifier.height(38.dp), elevation = ButtonDefaults.buttonElevation(0.dp), colors = ButtonDefaults.buttonColors(containerColor = colors.brand, contentColor = colors.selectedFg)) { Text(stringResource(R.string.debt_inst_pay), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium) }
                                                TextButton(onClick = {
                                                    cardPayoffFor = plan
                                                    cardFromId = null
                                                    cardPayDate = System.currentTimeMillis()
                                                }) { Text(stringResource(R.string.debt_payoff_short), fontWeight = FontWeight.Bold, color = selAccent, style = MaterialTheme.typography.labelMedium) }
                                            } else {
                                                Text(stringResource(R.string.debt_inst_done), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Black, color = colors.success, letterSpacing = 1.sp)
                                            }
                                        }
                                    }
                                    if (outstanding > 0) {
                                        Button(onClick = {
                                            cardBillFor = card
                                            cardBillAmount = TextFieldValue("")
                                            cardFromId = null
                                            cardPayDate = System.currentTimeMillis()
                                        }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(46.dp), elevation = ButtonDefaults.buttonElevation(0.dp), colors = ButtonDefaults.buttonColors(containerColor = colors.brand, contentColor = colors.selectedFg)) { Text(stringResource(R.string.debt_card_pay_bill), fontWeight = FontWeight.Bold) }
                                    }
                                    Button(onClick = {
                                        cardInstFor = card
                                        instTxId = null
                                        instTenorInput = "12"
                                        instPctInput = ""
                                    }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(46.dp), elevation = ButtonDefaults.buttonElevation(0.dp), colors = ButtonDefaults.buttonColors(containerColor = colors.surfaceSoft, contentColor = textColor)) { Text(stringResource(R.string.debt_inst_create), fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }
                }
            }
            if (shownDebts.isEmpty() && (debtTab == 1 || !hasCreditAccounts)) {
                item {
                    val owe = debtTab == 0
                    val emptyTitle =
                        if (owe) R.string.debt_empty_title_owe else R.string.debt_empty_title_recv
                    val emptyDesc =
                        if (owe) R.string.debt_empty_desc_owe else R.string.debt_empty_desc_recv
                    val emptyAction =
                        if (owe) R.string.debt_empty_action_owe else R.string.debt_empty_action_recv
                    EmptyState(
                        icon = PhosphorIcons.Payments,
                        title = stringResource(emptyTitle),
                        subtitle = stringResource(emptyDesc),
                        action =
                            EmptyStateAction(stringResource(emptyAction)) {
                                editProfileData = null
                                showProfileDialog = true
                            }
                    )
                }
            }
            items(shownDebts) { debt ->
                val paidPct = if (debt.totalAmount > 0) ((debt.totalAmount - debt.remainingAmount).toFloat() / debt.totalAmount).coerceIn(0f, 1f) else 0f
                Card(modifier = Modifier.fillMaxWidth().clickable { debtDetail = debt }, shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(0.dp), colors = CardDefaults.cardColors(containerColor = surfaceColor)) {
                    // FIX: spacing tegas, tombol bayar bebas dari garis kartu
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    debt.name,
                                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 20.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = textColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    stringResource(
                                        R.string.debt_remaining,
                                        formatMoneyShort(context, debt.remainingAmount),
                                        formatMoneyShort(context, debt.totalAmount)
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.inkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Row {
                                IconButton(onClick = { debtToEditWarn = debt }, modifier = Modifier.size(36.dp)) { Icon(PhosphorIcons.Edit, null, modifier = Modifier.size(16.dp), tint = colors.inkSecondary) }
                                IconButton(onClick = { debtToDelete = debt }, modifier = Modifier.size(36.dp)) { Icon(PhosphorIcons.DeleteOutline, null, tint = colors.inkSecondary, modifier = Modifier.size(16.dp)) }
                            }
                        }
                        LinearProgressIndicator(progress = { paidPct }, modifier = Modifier.fillMaxWidth().height(8.dp), color = selAccent, trackColor = trackBg, strokeCap = StrokeCap.Round)
                        if (debt.remainingAmount > 0) {
                            Button(onClick = {
                                showPayDialog = debt
                                payDate = System.currentTimeMillis()
                                payAmount = TextFieldValue("")
                            }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(46.dp), elevation = ButtonDefaults.buttonElevation(0.dp), colors = ButtonDefaults.buttonColors(containerColor = colors.brand, contentColor = colors.selectedFg)) { Text(if (debt.type == "Hutang") stringResource(R.string.debt_pay) else stringResource(R.string.debt_receive), fontWeight = FontWeight.Bold) }
                        } else {
                            Box(modifier = Modifier.fillMaxWidth().background(colors.success.copy(alpha = 0.1f), RoundedCornerShape(12.dp)).padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                                Text(stringResource(R.string.debt_paid_off), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Black, color = colors.success, letterSpacing = 1.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPayDialog != null) {
        val payCatOther = stringResource(R.string.cat_other)
        val payTagDebt = stringResource(R.string.tag_debt)
        val payNotePayoff = stringResource(R.string.note_debt_payoff, showPayDialog!!.name)
        val payNoteInstallment = stringResource(R.string.note_debt_installment, showPayDialog!!.name)
        val payNoteRecvPayoff = stringResource(R.string.note_recv_payoff, showPayDialog!!.name)
        val payNoteRecvInstallment = stringResource(R.string.note_recv_installment, showPayDialog!!.name)
        AlertDialog(onDismissRequest = { showPayDialog = null }, containerColor = surfaceColor, title = { Text(stringResource(R.string.debt_pay_title, debtTypeLabel(showPayDialog!!.type)), color = textColor, fontWeight = FontWeight.Bold) }, text = {
            Column {
                Text(stringResource(R.string.debt_remaining_is, formatMoney(context, showPayDialog!!.remainingAmount)), color = textColor)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = payAmount,
                    onValueChange = { payAmount = formatAmountField(context, it) },
                    label = { Text(stringResource(R.string.sav_amount), color = colors.inkSecondary) },
                    textStyle = LocalTextStyle.current.copy(color = textColor),
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = selAccent),
                    singleLine = true
                )
                TextButton(onClick = {
                    val raw = showPayDialog!!.remainingAmount.toString()
                    payAmount = formatAmountField(context, TextFieldValue(raw, TextRange(raw.length)))
                }, modifier = Modifier.align(Alignment.End)) {
                    Text(stringResource(R.string.debt_pay_full, formatMoneyShort(context, showPayDialog!!.remainingAmount)), color = selAccent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                Text(stringResource(R.string.debt_account), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = textColor)
                val payAccId = payAccountId ?: viewModel.selectedAccountId ?: viewModel.accounts.firstOrNull()?.id
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    viewModel.accounts.forEach { acc ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { payAccountId = acc.id }) {
                            RadioButton(selected = payAccId == acc.id, onClick = { payAccountId = acc.id }, colors = RadioButtonDefaults.colors(selectedColor = selAccent))
                            Text("${acc.name} • ${formatMoneyShort(context, acc.balance)}", color = textColor, style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(stringResource(R.string.pick_date), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = textColor)
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(onClick = {
                    val cal = Calendar.getInstance().apply { timeInMillis = payDate }
                    DatePickerDialog(context, { _, y, m, d -> payDate = Calendar.getInstance().apply { set(y, m, d) }.timeInMillis }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                }, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, colors.surfaceSoft), colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surfaceSoft, contentColor = textColor), modifier = Modifier.height(52.dp)) {
                    Icon(PhosphorIcons.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.inkSecondary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(formatDateShort(payDate), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }, confirmButton = {
            TextButton(onClick = {
                val debt = showPayDialog ?: return@TextButton
                val amt = parseAmountInput(payAmount.text)
                val remaining = debt.remainingAmount
                if (amt <= 0) {
                    Toast.makeText(context, context.getString(R.string.debt_err_empty), Toast.LENGTH_SHORT).show()
                    return@TextButton
                }
                if (amt > remaining) {
                    Toast.makeText(context, context.getString(R.string.debt_err_overpay, formatMoney(context, remaining)), Toast.LENGTH_LONG).show()
                    return@TextButton
                }
                val currentDebt = viewModel.debts.find { it.id == debt.id } ?: return@TextButton
                val tType = if (debt.type == "Hutang") "Pengeluaran" else "Pemasukan"
                val pAccId = payAccountId ?: viewModel.selectedAccountId ?: viewModel.accounts.firstOrNull()?.id.orEmpty()
                val pAcc = viewModel.accounts.find { it.id == pAccId } ?: return@TextButton
                // Cek saldo DULU sebelum sisa utang dikurangi — jangan sampai utang berkurang padahal saldo kurang
                if (tType == "Pengeluaran") {
                    if (pAcc.balance < amt) {
                        Toast.makeText(context, context.getString(R.string.msg_insufficient_balance), Toast.LENGTH_SHORT).show()
                        return@TextButton
                    }
                }
                viewModel.addDebt(currentDebt.copy(remainingAmount = currentDebt.remainingAmount - amt))
                viewModel.recordDebtPayment(debt.id, amt, payDate)
                run {
                    val isLunas = (currentDebt.remainingAmount - amt == 0L)
                    val noteText = if (debt.type == "Hutang") {
                        if (isLunas) payNotePayoff else payNoteInstallment
                    } else {
                        if (isLunas) payNoteRecvPayoff else payNoteRecvInstallment
                    }
                    if (tType == "Pengeluaran") {
                        viewModel.adjustAccountBalance(pAcc.id, -amt)
                    } else {
                        viewModel.adjustAccountBalance(pAcc.id, amt)
                    }
                    viewModel.addTransaction(
                        Transaction(
                            date = payDate,
                            categoryName = payCatOther,
                            tagName = payTagDebt,
                            note = noteText,
                            amount = amt,
                            source = pAcc.name,
                            accountId = pAcc.id,
                            type = tType
                        )
                    )
                }
                showPayDialog = null
                payAmount = TextFieldValue("")
            }) { Text(stringResource(R.string.btn_process_caps), fontWeight = FontWeight.Bold, color = selAccent) }
        }, dismissButton = { TextButton(onClick = { showPayDialog = null }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } })
    }

    // BAYAR TAGIHAN KARTU: mutasi dari akun non-kartu ke kartu (pola mutasi Home)
    if (cardBillFor != null) {
        val card = cardBillFor!!
        val outstanding = (-card.balance).coerceAtLeast(0L)
        // Ronde 11: Lunasi di sini menutup semua cicilan aktif; nominal lunasi =
        // tagihan berjalan + bunga pelunasan (paylater penuh, kartu kredit gugur).
        val openPlans = viewModel.cardInstallments.filter { it.accountId == card.id && it.monthsPaid < it.monthsTotal }
        val payoffInterestTotal = openPlans.sumOf { p -> CardInstallmentMath.payoffInterest(p.monthlyInterest, p.monthsTotal, p.monthsPaid, waived = card.kind != "PAYLATER") }
        val payoffTotal = outstanding + payoffInterestTotal
        AlertDialog(onDismissRequest = { cardBillFor = null }, containerColor = surfaceColor, title = { Text(stringResource(R.string.debt_card_pay_bill_title, card.name), color = textColor, fontWeight = FontWeight.Bold) }, text = {
            Column {
                Text(stringResource(R.string.debt_card_outstanding, formatMoney(context, outstanding)), color = textColor)
                if (openPlans.isNotEmpty()) {
                    Text(stringResource(R.string.debt_payoff_bill_note), color = colors.inkSecondary, style = MaterialTheme.typography.bodySmall)
                    if (payoffInterestTotal > 0) {
                        Text(stringResource(R.string.debt_inst_interest) + ": " + formatMoney(context, payoffInterestTotal), color = textColor)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = cardBillAmount,
                    onValueChange = { cardBillAmount = formatAmountField(context, it) },
                    label = { Text(stringResource(R.string.sav_amount), color = colors.inkSecondary) },
                    textStyle = LocalTextStyle.current.copy(color = textColor),
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = selAccent),
                    singleLine = true
                )
                TextButton(onClick = {
                    val raw = payoffTotal.toString()
                    cardBillAmount = formatAmountField(context, TextFieldValue(raw, TextRange(raw.length)))
                }, modifier = Modifier.align(Alignment.End)) {
                    Text(stringResource(R.string.debt_pay_full, formatMoneyShort(context, payoffTotal)), color = selAccent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                Text(stringResource(R.string.debt_from_account), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = textColor)
                val fromId = cardFromId ?: viewModel.accounts.firstOrNull { it.kind == "BIASA" }?.id
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    viewModel.accounts.filter { it.kind == "BIASA" }.forEach { acc ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { cardFromId = acc.id }) {
                            RadioButton(selected = fromId == acc.id, onClick = { cardFromId = acc.id }, colors = RadioButtonDefaults.colors(selectedColor = selAccent))
                            Text("${acc.name} • ${formatMoneyShort(context, acc.balance)}", color = textColor, style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(stringResource(R.string.pick_date), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = textColor)
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(onClick = {
                    val cal = Calendar.getInstance().apply { timeInMillis = cardPayDate }
                    DatePickerDialog(context, { _, y, m, d -> cardPayDate = Calendar.getInstance().apply { set(y, m, d) }.timeInMillis }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                }, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, colors.surfaceSoft), colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surfaceSoft, contentColor = textColor), modifier = Modifier.height(52.dp)) {
                    Icon(PhosphorIcons.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.inkSecondary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(formatDateShort(cardPayDate), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }, confirmButton = {
            TextButton(onClick = {
                val amt = parseAmountInput(cardBillAmount.text)
                if (amt <= 0) {
                    Toast.makeText(context, context.getString(R.string.debt_err_empty), Toast.LENGTH_SHORT).show()
                    return@TextButton
                }
                if (amt > payoffTotal) {
                    Toast.makeText(context, context.getString(R.string.debt_err_overpay, formatMoney(context, payoffTotal)), Toast.LENGTH_LONG).show()
                    return@TextButton
                }
                val from = viewModel.accounts.find { it.id == (cardFromId ?: viewModel.accounts.firstOrNull { a -> a.kind == "BIASA" }?.id) }
                if (from == null) {
                    Toast.makeText(context, context.getString(R.string.debt_err_no_source), Toast.LENGTH_SHORT).show()
                    return@TextButton
                }
                if (from.balance < amt) {
                    Toast.makeText(context, context.getString(R.string.msg_insufficient_balance), Toast.LENGTH_SHORT).show()
                    return@TextButton
                }
                if (openPlans.isNotEmpty() && amt == payoffTotal) {
                    viewModel.payOffCard(card, from, cardPayDate)
                } else {
                    viewModel.payCardBill(card, from, amt, cardPayDate)
                }
                cardBillFor = null
            }) { Text(stringResource(R.string.btn_process_caps), fontWeight = FontWeight.Bold, color = selAccent) }
        }, dismissButton = { TextButton(onClick = { cardBillFor = null }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } })
    }

    // BAYAR CICILAN KARTU: bunga diposting + (pokok + bunga) dibayar sebagai mutasi
    if (cardPlanFor != null) {
        val plan = cardPlanFor!!
        val portion = CardInstallmentMath.principalPortion(plan.principal, plan.monthsTotal, plan.monthsPaid)
        val interest = plan.monthlyInterest
        val total = portion + interest
        AlertDialog(onDismissRequest = { cardPlanFor = null }, containerColor = surfaceColor, title = { Text(stringResource(R.string.debt_inst_pay_title, plan.title), color = textColor, fontWeight = FontWeight.Bold) }, text = {
            Column {
                Text(stringResource(R.string.debt_inst_month_of, plan.monthsPaid + 1, plan.monthsTotal), color = textColor, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Text(stringResource(R.string.debt_inst_principal) + ": " + formatMoney(context, portion), color = textColor)
                if (interest > 0) {
                    Text(stringResource(R.string.debt_inst_interest) + ": " + formatMoney(context, interest), color = textColor)
                }
                Text(stringResource(R.string.debt_inst_total) + ": " + formatMoney(context, total), color = textColor, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(12.dp))
                Text(stringResource(R.string.debt_from_account), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = textColor)
                val fromId = cardFromId ?: viewModel.accounts.firstOrNull { it.kind == "BIASA" }?.id
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    viewModel.accounts.filter { it.kind == "BIASA" }.forEach { acc ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { cardFromId = acc.id }) {
                            RadioButton(selected = fromId == acc.id, onClick = { cardFromId = acc.id }, colors = RadioButtonDefaults.colors(selectedColor = selAccent))
                            Text("${acc.name} • ${formatMoneyShort(context, acc.balance)}", color = textColor, style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(stringResource(R.string.pick_date), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = textColor)
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(onClick = {
                    val cal = Calendar.getInstance().apply { timeInMillis = cardPayDate }
                    DatePickerDialog(context, { _, y, m, d -> cardPayDate = Calendar.getInstance().apply { set(y, m, d) }.timeInMillis }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                }, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, colors.surfaceSoft), colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surfaceSoft, contentColor = textColor), modifier = Modifier.height(52.dp)) {
                    Icon(PhosphorIcons.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.inkSecondary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(formatDateShort(cardPayDate), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }, confirmButton = {
            TextButton(onClick = {
                val from = viewModel.accounts.find { it.id == (cardFromId ?: viewModel.accounts.firstOrNull { a -> a.kind == "BIASA" }?.id) }
                if (from == null) {
                    Toast.makeText(context, context.getString(R.string.debt_err_no_source), Toast.LENGTH_SHORT).show()
                    return@TextButton
                }
                if (from.balance < total) {
                    Toast.makeText(context, context.getString(R.string.msg_insufficient_balance), Toast.LENGTH_SHORT).show()
                    return@TextButton
                }
                viewModel.payCardInstallment(plan, from, cardPayDate)
                cardPlanFor = null
            }) { Text(stringResource(R.string.btn_process_caps), fontWeight = FontWeight.Bold, color = selAccent) }
        }, dismissButton = { TextButton(onClick = { cardPlanFor = null }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } })
    }

    // LUNASI CICILAN KARTU: paylater sisa bunga dibayar penuh, kartu kredit gugur
    if (cardPayoffFor != null) {
        val plan = cardPayoffFor!!
        val planCard = viewModel.accounts.find { it.id == plan.accountId }
        val isPaylater = planCard?.kind == "PAYLATER"
        val remainingPrincipal = CardInstallmentMath.remainingPrincipal(plan.principal, plan.monthsTotal, plan.monthsPaid)
        val rawInterest = CardInstallmentMath.payoffInterest(plan.monthlyInterest, plan.monthsTotal, plan.monthsPaid, waived = false)
        val interestDue = CardInstallmentMath.payoffInterest(plan.monthlyInterest, plan.monthsTotal, plan.monthsPaid, waived = !isPaylater)
        val total = remainingPrincipal + interestDue
        AlertDialog(onDismissRequest = { cardPayoffFor = null }, containerColor = surfaceColor, title = { Text(stringResource(R.string.debt_payoff_title, plan.title), color = textColor, fontWeight = FontWeight.Bold) }, text = {
            Column {
                Text(stringResource(R.string.debt_inst_progress, plan.monthsPaid, plan.monthsTotal), color = textColor, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Text(stringResource(R.string.debt_inst_principal) + ": " + formatMoney(context, remainingPrincipal), color = textColor)
                if (interestDue > 0) {
                    Text(stringResource(R.string.debt_inst_interest) + ": " + formatMoney(context, interestDue), color = textColor)
                }
                if (!isPaylater && rawInterest > 0) {
                    Text(stringResource(R.string.debt_payoff_waived, formatMoney(context, rawInterest)), color = colors.inkSecondary, style = MaterialTheme.typography.bodySmall)
                }
                Text(stringResource(R.string.debt_inst_total) + ": " + formatMoney(context, total), color = textColor, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(12.dp))
                Text(stringResource(R.string.debt_from_account), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = textColor)
                val fromId = cardFromId ?: viewModel.accounts.firstOrNull { it.kind == "BIASA" }?.id
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    viewModel.accounts.filter { it.kind == "BIASA" }.forEach { acc ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { cardFromId = acc.id }) {
                            RadioButton(selected = fromId == acc.id, onClick = { cardFromId = acc.id }, colors = RadioButtonDefaults.colors(selectedColor = selAccent))
                            Text("${acc.name} • ${formatMoneyShort(context, acc.balance)}", color = textColor, style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(stringResource(R.string.pick_date), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = textColor)
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(onClick = {
                    val cal = Calendar.getInstance().apply { timeInMillis = cardPayDate }
                    DatePickerDialog(context, { _, y, m, d -> cardPayDate = Calendar.getInstance().apply { set(y, m, d) }.timeInMillis }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                }, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, colors.surfaceSoft), colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surfaceSoft, contentColor = textColor), modifier = Modifier.height(52.dp)) {
                    Icon(PhosphorIcons.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.inkSecondary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(formatDateShort(cardPayDate), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }, confirmButton = {
            TextButton(onClick = {
                val from = viewModel.accounts.find { it.id == (cardFromId ?: viewModel.accounts.firstOrNull { a -> a.kind == "BIASA" }?.id) }
                if (from == null) {
                    Toast.makeText(context, context.getString(R.string.debt_err_no_source), Toast.LENGTH_SHORT).show()
                    return@TextButton
                }
                if (from.balance < total) {
                    Toast.makeText(context, context.getString(R.string.msg_insufficient_balance), Toast.LENGTH_SHORT).show()
                    return@TextButton
                }
                viewModel.payOffCardInstallment(plan, from, cardPayDate)
                cardPayoffFor = null
            }) { Text(stringResource(R.string.btn_process_caps), fontWeight = FontWeight.Bold, color = selAccent) }
        }, dismissButton = { TextButton(onClick = { cardPayoffFor = null }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } })
    }

    // BUAT CICILAN KARTU: pilih pembelian kartu yang belum dicicilkan, set tenor + bunga
    if (cardInstFor != null) {
        val card = cardInstFor!!
        val selectedTx = instPurchases.find { it.id == instTxId }
        val tenorParsed = instTenorInput.toIntOrNull()?.takeIf { it >= 1 }
        AlertDialog(onDismissRequest = { cardInstFor = null }, containerColor = surfaceColor, title = { Text(stringResource(R.string.debt_inst_create) + " • " + card.name, color = textColor, fontWeight = FontWeight.Bold) }, text = {
            Column {
                Text(stringResource(R.string.debt_inst_pick), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = textColor)
                Spacer(modifier = Modifier.height(8.dp))
                if (instPurchases.isEmpty()) {
                    Text(stringResource(R.string.debt_inst_empty), color = colors.inkSecondary, style = MaterialTheme.typography.bodyMedium)
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                        items(instPurchases) { tx ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { instTxId = tx.id }.padding(vertical = 4.dp)) {
                                RadioButton(selected = instTxId == tx.id, onClick = { instTxId = tx.id }, colors = RadioButtonDefaults.colors(selectedColor = selAccent))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tx.note.ifBlank { if (tx.tagName.isBlank()) tx.categoryName else "${tx.categoryName} - ${tx.tagName}" }, color = textColor, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text(formatDateShort(tx.date) + " • " + formatMoney(context, tx.amount), color = colors.inkSecondary, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    // Tenor diketik bebas seperti bunga : berapa bulan pun sah selama >= 1
                    OutlinedTextField(
                        value = instTenorInput,
                        onValueChange = { v -> instTenorInput = v.filter { it.isDigit() }.take(3) },
                        label = { Text(stringResource(R.string.debt_inst_months_label), color = colors.inkSecondary) },
                        textStyle = LocalTextStyle.current.copy(color = textColor),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = selAccent)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = instPctInput,
                        onValueChange = { v ->
                            instPctInput = v.filter { it.isDigit() || it == '.' || it == ',' }.take(5)
                        },
                        label = { Text(stringResource(R.string.home_installment_rate), color = colors.inkSecondary) },
                        textStyle = LocalTextStyle.current.copy(color = textColor),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = selAccent)
                    )
                    if (selectedTx != null && tenorParsed != null) {
                        val pct = instPctInput.replace(",", ".").toDoubleOrNull() ?: 0.0
                        val perMonth = CardInstallmentMath.monthlyTotal(selectedTx.amount, tenorParsed, 0, CardInstallmentMath.monthlyInterest(selectedTx.amount, pct))
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(stringResource(R.string.home_installment_preview, formatMoney(context, perMonth), tenorParsed), style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                    }
                }
            }
        }, confirmButton = {
            TextButton(enabled = selectedTx != null && tenorParsed != null, onClick = {
                val tx = selectedTx ?: return@TextButton
                val tenor = tenorParsed ?: return@TextButton
                val pct = instPctInput.replace(",", ".").toDoubleOrNull() ?: 0.0
                viewModel.addCardInstallment(
                    CardInstallment(
                        accountId = card.id,
                        title = tx.note.ifBlank { tx.categoryName },
                        principal = tx.amount,
                        monthsTotal = tenor,
                        monthlyInterest = CardInstallmentMath.monthlyInterest(tx.amount, pct),
                        purchaseTxId = tx.id,
                        startDate = tx.date
                    )
                )
                cardInstFor = null
            }) { Text(stringResource(R.string.debt_inst_create), fontWeight = FontWeight.Bold, color = if (selectedTx != null && tenorParsed != null) selAccent else colors.inkSecondary) }
        }, dismissButton = { TextButton(onClick = { cardInstFor = null }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } })
    }

    if (showProfileDialog) {
        var pName by remember { mutableStateOf(editProfileData?.name ?: "") }
        var pTotal by remember { mutableStateOf(TextFieldValue(if (editProfileData != null) formatMoneyPlain(context, editProfileData!!.totalAmount) else "")) }
        var pDate by remember { mutableStateOf(editProfileData?.date?.takeIf { it > 0 } ?: System.currentTimeMillis()) }
        // FIX: default tipe ngikut tab yang lagi aktif (biar piutang ga nyasar ke tab hutang)
        var pType by remember { mutableStateOf(editProfileData?.type ?: if (debtTab == 0) "Hutang" else "Piutang") }
        var pAccountId by remember { mutableStateOf<String?>(null) }
        val newCatOther = stringResource(R.string.cat_other)
        val newTagDebt = stringResource(R.string.tag_debt)
        val newNoteReceived = stringResource(R.string.note_debt_received, pName)
        val newNoteGiven = stringResource(R.string.note_recv_given, pName)

        AlertDialog(onDismissRequest = { showProfileDialog = false }, containerColor = surfaceColor, title = { Text(if (editProfileData == null) stringResource(R.string.debt_new) else stringResource(R.string.debt_edit), color = textColor, fontWeight = FontWeight.Bold) }, text = {
            Column {
                if (editProfileData == null) {
                    Text(stringResource(R.string.debt_affects_balance), style = MaterialTheme.typography.labelSmall, color = selAccent)
                    Spacer(modifier = Modifier.height(12.dp))
                }
                Row {
                    listOf(stringResource(R.string.debt_type_hutang) to "Hutang", stringResource(R.string.debt_type_piutang) to "Piutang").forEach { (label, t) ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { pType = t }) {
                            RadioButton(selected = pType == t, onClick = { pType = t }, colors = RadioButtonDefaults.colors(selectedColor = selAccent))
                            Text(label, style = MaterialTheme.typography.bodyMedium, color = textColor)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = pName,
                    onValueChange = { pName = it },
                    label = { Text(stringResource(R.string.debt_name), color = colors.inkSecondary) },
                    textStyle = LocalTextStyle.current.copy(color = textColor),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = selAccent),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = pTotal,
                    onValueChange = { pTotal = formatAmountField(context, it) },
                    label = { Text(stringResource(R.string.debt_total), color = colors.inkSecondary) },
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
                    val cal = Calendar.getInstance().apply { timeInMillis = pDate }
                    DatePickerDialog(context, { _, y, m, d -> pDate = Calendar.getInstance().apply { set(y, m, d) }.timeInMillis }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                }, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, colors.surfaceSoft), colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surfaceSoft, contentColor = textColor), modifier = Modifier.height(52.dp)) {
                    Icon(PhosphorIcons.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.inkSecondary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(formatDateShort(pDate), style = MaterialTheme.typography.bodyMedium)
                }
                if (editProfileData == null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(if (pType == "Hutang") stringResource(R.string.debt_money_in) else stringResource(R.string.debt_money_out), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = textColor)
                    val pAccId = pAccountId ?: viewModel.selectedAccountId ?: viewModel.accounts.firstOrNull()?.id
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        viewModel.accounts.forEach { acc ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { pAccountId = acc.id }) {
                                RadioButton(selected = pAccId == acc.id, onClick = { pAccountId = acc.id }, colors = RadioButtonDefaults.colors(selectedColor = selAccent))
                                Text(acc.name, style = MaterialTheme.typography.bodyMedium, color = textColor)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                    }
                }
            }
        }, confirmButton = {
            TextButton(onClick = {
                if (pName.isNotBlank()) {
                    val totalL = parseAmountInput(pTotal.text)
                    if (editProfileData == null) {
                        val newAccId = pAccountId ?: viewModel.selectedAccountId ?: viewModel.accounts.firstOrNull()?.id.orEmpty()
                        val newAcc = viewModel.accounts.find { it.id == newAccId } ?: return@TextButton
                        viewModel.addDebt(Debt(name = pName, totalAmount = totalL, remainingAmount = totalL, type = pType, date = pDate))
                        if (pType == "Hutang") {
                            viewModel.adjustAccountBalance(newAcc.id, totalL)
                            viewModel.addTransaction(
                                Transaction(
                                    date = pDate,
                                    categoryName = newCatOther,
                                    tagName = newTagDebt,
                                    note = newNoteReceived,
                                    amount = totalL,
                                    source = newAcc.name,
                                    accountId = newAcc.id,
                                    type = "Pemasukan"
                                )
                            )
                        } else {
                            viewModel.adjustAccountBalance(newAcc.id, -totalL)
                            viewModel.addTransaction(
                                Transaction(
                                    date = pDate,
                                    categoryName = newCatOther,
                                    tagName = newTagDebt,
                                    note = newNoteGiven,
                                    amount = totalL,
                                    source = newAcc.name,
                                    accountId = newAcc.id,
                                    type = "Pengeluaran"
                                )
                            )
                        }
                    } else {
                        val current = viewModel.debts.find { it.id == editProfileData!!.id }
                        if (current != null) {
                            // FIX: total tidak boleh lebih kecil dari sisa agar data konsisten
                            if (totalL < current.remainingAmount) {
                                Toast.makeText(context, context.getString(R.string.msg_total_less_remaining), Toast.LENGTH_SHORT).show()
                                return@TextButton
                            }
                            viewModel.addDebt(current.copy(name = pName, totalAmount = totalL, type = pType, date = pDate))
                        }
                    }
                    // FIX: pindah ke tab yang sesuai biar langsung kelihatan
                    debtTab = if (pType == "Hutang") 0 else 1
                    showProfileDialog = false
                }
            }) { Text(stringResource(R.string.btn_save_caps), fontWeight = FontWeight.Bold, color = selAccent) }
        }, dismissButton = { TextButton(onClick = { showProfileDialog = false }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } })
    }

    // DETAIL KARTU KREDIT: info kartu + rencana cicilan + transaksi yang memakai kartu
    if (cardDetail != null) {
        val card = cardDetail!!
        val outstanding = (-card.balance).coerceAtLeast(0L)
        val usedPct = if (card.creditLimit > 0) (outstanding.toFloat() / card.creditLimit).coerceIn(0f, 1f) else 0f
        val plans = viewModel.cardInstallments.filter { it.accountId == card.id }
        ModalBottomSheet(onDismissRequest = { cardDetail = null }, containerColor = surfaceColor, dragHandle = { BottomSheetDefaults.DragHandle() }) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
                Text(card.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge, color = textColor)
                Spacer(modifier = Modifier.height(6.dp))
                Box(modifier = Modifier.background(colors.expense.copy(alpha = 0.12f), RoundedCornerShape(999.dp)).padding(horizontal = 12.dp, vertical = 4.dp)) {
                    Text(stringResource(if (card.kind == "PAYLATER") R.string.debt_paylater_section else R.string.debt_card_section), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = colors.expense, letterSpacing = 1.sp)
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(stringResource(R.string.debt_card_bill_is, formatMoney(context, outstanding), formatMoney(context, card.creditLimit)), style = MaterialTheme.typography.bodyMedium, color = textColor)
                if (card.creditLimit > 0 && outstanding > card.creditLimit) {
                    Text(stringResource(R.string.debt_card_over_limit), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = colors.expense)
                }
                if (card.dueDay in 1..31) {
                    Text(stringResource(R.string.debt_card_due, card.dueDay), style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                }
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(progress = { usedPct }, modifier = Modifier.fillMaxWidth().height(10.dp), color = colors.expense, trackColor = trackBg, strokeCap = StrokeCap.Round)
                if (plans.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(stringResource(R.string.debt_card_detail_plans), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = colors.inkSecondary, letterSpacing = 1.5.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    plans.forEach { plan ->
                        val perMonth = CardInstallmentMath.monthlyTotal(plan.principal, plan.monthsTotal, plan.monthsPaid.coerceAtMost(plan.monthsTotal - 1), plan.monthlyInterest)
                        val monthsLeft = (plan.monthsTotal - plan.monthsPaid).coerceAtLeast(0)
                        val remaining = (plan.monthsPaid until plan.monthsTotal).sumOf { m -> CardInstallmentMath.principalPortion(plan.principal, plan.monthsTotal, m) } + plan.monthlyInterest * monthsLeft
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(plan.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = textColor, maxLines = 1)
                                Text(stringResource(R.string.debt_inst_progress, plan.monthsPaid, plan.monthsTotal) + " • " + stringResource(R.string.debt_inst_per_month, formatMoneyShort(context, perMonth)), style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary)
                            }
                            if (monthsLeft > 0) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(formatMoneyShort(context, remaining), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = textColor)
                                    Text(stringResource(R.string.debt_inst_remaining, monthsLeft), style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary)
                                }
                            } else {
                                Text(stringResource(R.string.debt_inst_done), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Black, color = colors.success, letterSpacing = 1.sp)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(stringResource(R.string.debt_card_detail_tx), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = colors.inkSecondary, letterSpacing = 1.5.sp)
                Spacer(modifier = Modifier.height(8.dp))
                if (cardDetailTx.isEmpty()) {
                    Text(stringResource(R.string.rep_no_data), color = colors.inkSecondary, style = MaterialTheme.typography.bodyMedium)
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                        items(cardDetailTx, key = { it.id }) { tx ->
                            val txColor = when (tx.type) {
                                "Pemasukan" -> colors.income "Pengeluaran" -> colors.expense else -> colors.inkSecondary
                            }
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(formatDateShort(tx.date), modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = textColor)
                                Column(modifier = Modifier.weight(2f)) {
                                    Text(tx.categoryName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall, color = textColor, maxLines = 1)
                                    val sub = listOf(tx.tagName.takeIf { it.isNotBlank() }, tx.note.takeIf { it.isNotBlank() }).filterNotNull().joinToString(" • ")
                                    if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary, maxLines = 1)
                                }
                                Text(formatMoney(context, tx.amount), modifier = Modifier.weight(1.5f), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Black, color = txColor, textAlign = TextAlign.End, maxLines = 1)
                            }
                            HorizontalDivider(color = colors.inkSecondary.copy(alpha = 0.1f), thickness = 1.dp)
                        }
                    }
                }
            }
        }
    }

    // DETAIL: ketuk kartu -> bottom sheet riwayat pembayaran
    if (debtDetail != null) {
        val debt = debtDetail!!
        val payments by viewModel.debtPayments(debt.id).collectAsState(initial = emptyList())
        val isOwe = debt.type == "Hutang"
        val paid = debt.totalAmount - debt.remainingAmount
        val numbered = payments.sortedBy { it.date }.mapIndexed { i, p -> p to (i + 1) }.sortedByDescending { it.first.date }
        HistoryDetailSheet(
            onDismiss = { debtDetail = null },
            title = debt.name,
            pillText = stringResource(if (isOwe) R.string.detail_pill_debt else R.string.detail_pill_receivable),
            accent = if (isOwe) colors.expense else colors.income,
            totalLabel = stringResource(if (isOwe) R.string.detail_total_debt else R.string.detail_total_receivable),
            totalValue = formatMoney(context, debt.totalAmount),
            progress = if (debt.totalAmount > 0) paid.toFloat() / debt.totalAmount else 0f,
            paidLabel = stringResource(R.string.detail_paid),
            paidValue = formatMoney(context, paid),
            restLabel = stringResource(R.string.detail_remaining),
            restValue = formatMoney(context, debt.remainingAmount),
            historyTitle = stringResource(R.string.detail_history_payment),
            rows = numbered.map { (p, n) -> HistoryRow(n.toString(), context.getString(R.string.detail_installment, n), formatDateShort(p.date), formatMoney(context, p.amount)) }
        )
    }

    // Warning HAPUS utang: jelaskan konsekuensi + Snackbar URUNGKAN
    if (debtToDelete != null) {
        val target = debtToDelete!!
        AlertDialog(
            onDismissRequest = { debtToDelete = null },
            containerColor = surfaceColor,
            title = { Text(stringResource(R.string.debt_delete_title), color = textColor, fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.debt_delete_warning), color = colors.inkSecondary, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = {
                    debtToDelete = null
                    viewModel.deleteDebt(target)
                    scope.launch {
                        val result = snackbarHostState.showSnackbar(
                            message = context.getString(R.string.snack_debt_deleted),
                            actionLabel = context.getString(R.string.snack_undo),
                            duration = SnackbarDuration.Short
                        )
                        if (result == SnackbarResult.ActionPerformed) viewModel.restoreDebt(target)
                    }
                }) { Text(stringResource(R.string.btn_delete), fontWeight = FontWeight.Bold, color = colors.expense) }
            },
            dismissButton = { TextButton(onClick = { debtToDelete = null }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
        )
    }

    // Warning EDIT utang
    if (debtToEditWarn != null) {
        val target = debtToEditWarn!!
        AlertDialog(
            onDismissRequest = { debtToEditWarn = null },
            containerColor = surfaceColor,
            title = { Text(stringResource(R.string.debt_edit_title), color = textColor, fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.debt_edit_warning), color = colors.inkSecondary, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = {
                    debtToEditWarn = null
                    editProfileData = target
                    showProfileDialog = true
                }) { Text(stringResource(R.string.btn_edit), fontWeight = FontWeight.Bold, color = selAccent) }
            },
            dismissButton = { TextButton(onClick = { debtToEditWarn = null }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
        )
    }
}
