package com.layzee.finance.ui.settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.layzee.finance.Account
import com.layzee.finance.MainViewModel
import com.layzee.finance.R
import com.layzee.finance.formatAmountField
import com.layzee.finance.formatMoney
import com.layzee.finance.formatMoneyPlain
import com.layzee.finance.formatMoneyShort
import com.layzee.finance.parseAmountInput
import com.layzee.finance.ui.icons.PhosphorIcons
import com.layzee.finance.ui.theme.layzeeColors
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** Aksi baris akun selain drag (ketuk = rename, ikon = hapus). */
private class AccountRowActions(
    val onRenameClick: () -> Unit,
    val onDeleteClick: () -> Unit
)

/** Aksi layar Kelola Akun (tambah/rename/hapus). */
private class AccountListActions(
    val onAddClick: () -> Unit,
    val onRenameClick: (Account) -> Unit,
    val onDeleteClick: (Account) -> Unit
)

/** Parameter kartu Reset Saldo di bawah daftar akun. */
private class ResetSectionParams(
    val viewModel: MainViewModel,
    val editBalances: Map<String, TextFieldValue>,
    val onEditBalance: (String, TextFieldValue) -> Unit,
    val onForceUpdate: () -> Unit
)

/**
 * Layar Akun: daftar akun (tahan lalu geser untuk mengatur urutan manual,
 * tersimpan di accounts.sortOrder dan berlaku di semua daftar akun) +
 * Reset Saldo (force update saldo per akun, urutan sama).
 */
@Composable
fun SettingsAccountsScreen(
    viewModel: MainViewModel,
    gateSensitive: (() -> Unit) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    // Editor koreksi saldo per-akun: map accountId -> teks nominal
    var editBalances by remember { mutableStateOf<Map<String, TextFieldValue>>(emptyMap()) }
    LaunchedEffect(viewModel.accounts) {
        val cur = editBalances.toMutableMap()
        viewModel.accounts.forEach { acc ->
            if (!cur.containsKey(acc.id)) cur[acc.id] = TextFieldValue(formatMoneyPlain(context, acc.balance))
        }
        editBalances = cur.filterKeys { id -> viewModel.accounts.any { it.id == id } }
    }
    val dialogState = remember { AccountDialogState() }
    val dragState = remember { AccountDragState() }
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val pitchPx = dragState.itemHeightPx + with(density) { AccountCardSpacing.toPx() }
    // Selalu sinkron dengan data terbaru selama tidak sedang drag (tambah/hapus/rename/saldo)
    if (dragState.draggingId == null && dragState.dragList != viewModel.accounts) {
        dragState.dragList.clear()
        dragState.dragList.addAll(viewModel.accounts)
    }
    AccountAutoScroll(draggingId = dragState.draggingId, listState = listState)
    val dragCallbacks = accountDragCallbacks(
        state = dragState,
        pitchPx = pitchPx,
        currentAccounts = { viewModel.accounts },
        onOrderSaved = { orderedIds -> viewModel.reorderAccounts(orderedIds) }
    )
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
        SettingsSubHeader(stringResource(R.string.set_accounts), onBack)
        AccountList(
            dragState = dragState,
            listState = listState,
            dragCallbacks = dragCallbacks,
            reset = ResetSectionParams(
                viewModel = viewModel,
                editBalances = editBalances,
                onEditBalance = { id, v -> editBalances = editBalances + (id to v) },
                onForceUpdate = { gateSensitive { dialogState.showResetConfirm = true } }
            ),
            actions = AccountListActions(
                onAddClick = { dialogState.showAdd = true },
                onRenameClick = { dialogState.renameTarget = it },
                onDeleteClick = { dialogState.deleteTarget = it }
            )
        )
    }
    AccountScreenDialogs(
        state = dialogState,
        actions = accountDialogActions(
            state = dialogState,
            viewModel = viewModel,
            editBalances = { editBalances }
        )
    )
}

/** Daftar akun + tombol tambah + kartu Reset Saldo (satu LazyColumn). */
@Composable
private fun AccountList(
    dragState: AccountDragState,
    listState: LazyListState,
    dragCallbacks: AccountDragCallbacks,
    reset: ResetSectionParams,
    actions: AccountListActions
) {
    LazyColumn(
        state = listState,
        userScrollEnabled = dragState.draggingId == null,
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(AccountCardSpacing)
    ) {
        item {
            Column {
                SectionHeader(stringResource(R.string.set_accounts))
                Text(
                    stringResource(R.string.set_drag_hint),
                    color = MaterialTheme.layzeeColors.inkSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                )
            }
        }
        items(dragState.dragList, key = { "acc-${it.id}" }) { acc ->
            AccountDragRow(
                acc = acc,
                dragState = AccountDragVisualState(
                    isDragging = dragState.draggingId == acc.id,
                    dragOffsetY = dragState.dragOffsetY
                ),
                dragCallbacks = dragCallbacks,
                actions = AccountRowActions(
                    onRenameClick = { actions.onRenameClick(acc) },
                    onDeleteClick = { actions.onDeleteClick(acc) }
                ),
                // animateItem hanya tersedia di dalam scope items (LazyItemScope),
                // jadi dipasang di sini lalu diteruskan sebagai modifier biasa.
                modifier = Modifier.animateItem()
            )
        }
        item { AccountAddButton(onAddClick = actions.onAddClick) }
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionHeader(stringResource(R.string.set_reset))
        }
        item {
            ResetBalancesCard(
                viewModel = reset.viewModel,
                editBalances = reset.editBalances,
                onEditBalance = reset.onEditBalance,
                onForceUpdate = reset.onForceUpdate
            )
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

/** Tombol tambah akun di bawah daftar. */
@Composable
private fun AccountAddButton(onAddClick: () -> Unit) {
    val colors = MaterialTheme.layzeeColors
    Button(
        onClick = onAddClick,
        modifier = Modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.surfaceSoft,
            contentColor = colors.ink
        ),
        border = BorderStroke(1.dp, colors.surfaceSoft)
    ) {
        Icon(PhosphorIcons.Add, null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.set_add_account))
    }
}

/**
 * Satu baris akun: ikon, nama, saldo, hapus. Ketuk = rename; tahan lalu
 * geser = atur urutan (tanpa ikon handle, perintah Bang). Saat aktif
 * diseret warna baris berubah + sedikit membesar + haptic.
 */
@Composable
private fun AccountDragRow(
    acc: Account,
    dragState: AccountDragVisualState,
    dragCallbacks: AccountDragCallbacks,
    actions: AccountRowActions,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.layzeeColors
    val haptics = LocalHapticFeedback.current
    Card(
        modifier = modifier.accountDragRowModifier(
            dragState = dragState,
            dragCallbacks = dragCallbacks,
            accountId = acc.id,
            haptics = haptics,
            onRenameClick = actions.onRenameClick
        ),
        colors = CardDefaults.cardColors(
            containerColor = if (dragState.isDragging) colors.surfaceSoft else colors.surface
        ),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(if (dragState.isDragging) 6.dp else 0.dp)
    ) {
        AccountRowContent(acc = acc, onDeleteClick = actions.onDeleteClick)
    }
}

/** Modifier baris akun: ukur-beku, offset drag, skala aktif, ketuk, long-press drag. */
private fun Modifier.accountDragRowModifier(
    dragState: AccountDragVisualState,
    dragCallbacks: AccountDragCallbacks,
    accountId: String,
    haptics: HapticFeedback,
    onRenameClick: () -> Unit
): Modifier = this
    .fillMaxWidth()
    .onSizeChanged { dragCallbacks.onRowHeight(it.height) }
    .offset {
        IntOffset(0, if (dragState.isDragging) dragState.dragOffsetY.roundToInt() else 0)
    }
    .zIndex(if (dragState.isDragging) 1f else 0f)
    .graphicsLayer {
        val scale = if (dragState.isDragging) ACCOUNT_DRAG_SCALE else 1f
        scaleX = scale
        scaleY = scale
    }
    .clickable(onClick = onRenameClick)
    .pointerInput(accountId) {
        detectDragGesturesAfterLongPress(
            onDragStart = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                dragCallbacks.onDragStart(accountId)
            },
            onDrag = { change, dragAmount ->
                change.consume()
                dragCallbacks.onDrag(dragAmount.y)
            },
            onDragEnd = { dragCallbacks.onDragEnd() },
            onDragCancel = { dragCallbacks.onDragCancel() }
        )
    }

/** Isi baris akun: ikon dompet, nama, saldo, limit kartu/paylater, hapus. */
@Composable
private fun AccountRowContent(acc: Account, onDeleteClick: () -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.layzeeColors
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.background(colors.brand.copy(alpha = 0.12f), RoundedCornerShape(12.dp)).size(40.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                PhosphorIcons.AccountBalanceWallet,
                null,
                tint = colors.brand,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                acc.name,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                formatMoney(context, acc.balance),
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            AccountLimitText(acc = acc)
        }
        Spacer(modifier = Modifier.width(8.dp))
        IconButton(onClick = onDeleteClick) {
            Icon(
                PhosphorIcons.DeleteOutline,
                null,
                tint = colors.expense,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Kartu Reset Saldo: field saldo per akun + tombol force update.
 * Urutan field mengikuti viewModel.accounts (ORDER BY sortOrder), sama
 * dengan urutan manual hasil drag di daftar akun di atasnya.
 */
@Composable
private fun ResetBalancesCard(
    viewModel: MainViewModel,
    editBalances: Map<String, TextFieldValue>,
    onEditBalance: (String, TextFieldValue) -> Unit,
    onForceUpdate: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.layzeeColors
    val surfaceColor = colors.surface
    val textColor = colors.ink
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), elevation = CardDefaults.cardElevation(0.dp), colors = CardDefaults.cardColors(containerColor = surfaceColor)) {
        Column(modifier = Modifier.padding(20.dp)) {
            viewModel.accounts.forEach { acc ->
                OutlinedTextField(
                    value = editBalances[acc.id] ?: TextFieldValue(""),
                    onValueChange = { onEditBalance(acc.id, formatAmountField(context, it)) },
                    label = { Text(acc.name, color = colors.inkSecondary) },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.brand),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
            Button(onClick = onForceUpdate, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = colors.brand, contentColor = colors.selectedFg)) { Text(stringResource(R.string.set_force_update), fontWeight = FontWeight.Bold) }
        }
    }
}

/** Baris limit untuk akun kartu kredit / paylater (akun biasa: tidak tampil). */
@Composable
private fun AccountLimitText(acc: Account) {
    val context = LocalContext.current
    val colors = MaterialTheme.layzeeColors
    val limitRes = when (acc.kind) {
        "KARTU_KREDIT" -> R.string.set_acc_card_limit
        "PAYLATER" -> R.string.set_acc_paylater_limit
        else -> null
    }
    if (limitRes != null) {
        Text(
            stringResource(limitRes, formatMoneyShort(context, acc.creditLimit)),
            style = MaterialTheme.typography.bodySmall,
            color = colors.brand
        )
    }
}
