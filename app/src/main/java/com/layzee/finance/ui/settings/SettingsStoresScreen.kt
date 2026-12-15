package com.layzee.finance.ui.settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.layzee.finance.MainViewModel
import com.layzee.finance.R
import com.layzee.finance.StoreCount
import com.layzee.finance.ui.icons.PhosphorIcons
import com.layzee.finance.ui.theme.layzeeColors
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Aksi baris toko selain drag (ketuk = rename, ikon = hapus). */
private class StoreRowActions(
    val onRenameClick: () -> Unit,
    val onDeleteClick: () -> Unit
)

/** Aksi layar Kelola Toko (tambah/rename/hapus). */
private class StoreListActions(
    val onAddClick: () -> Unit,
    val onRenameClick: (String) -> Unit,
    val onDeleteClick: (String) -> Unit
)

/**
 * Layar Kelola Toko: daftar toko + jumlah pemakaian, tambah toko baru,
 * rename/hapus, dan tahan-lalu-geser untuk menyusun urutan manual
 * (tersimpan permanen di kolom stores.sortOrder).
 */
@Composable
fun SettingsStoresScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    var storeCounts by remember { mutableStateOf(listOf<StoreCount>()) }
    val dialogState = remember { StoreDialogState() }
    val scope = rememberCoroutineScope()
    fun refreshStoreCounts() {
        scope.launch { storeCounts = withContext(Dispatchers.IO) { viewModel.getStoreCounts() } }
    }
    LaunchedEffect(Unit) { refreshStoreCounts() }
    val dragState = remember { StoreDragState() }
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val pitchPx = dragState.itemHeightPx + with(density) { StoreCardSpacing.toPx() }
    // Selalu sinkron dengan data terbaru selama tidak sedang drag (tambah/hapus/rename)
    if (dragState.draggingName == null && dragState.dragList != storeCounts) {
        dragState.dragList.clear()
        dragState.dragList.addAll(storeCounts)
    }
    StoreAutoScroll(draggingName = dragState.draggingName, listState = listState)
    val dragCallbacks = storeDragCallbacks(
        state = dragState,
        pitchPx = pitchPx,
        currentCounts = { storeCounts },
        onOrderSaved = { orderedNames, newCounts ->
            storeCounts = newCounts
            scope.launch { viewModel.reorderStores(orderedNames) }
        }
    )
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
        SettingsSubHeader(stringResource(R.string.set_stores), onBack)
        StoreList(
            dragState = dragState,
            listState = listState,
            dragCallbacks = dragCallbacks,
            actions = StoreListActions(
                onAddClick = { dialogState.showAdd = true },
                onRenameClick = { dialogState.renameTarget = it },
                onDeleteClick = { dialogState.deleteTarget = it }
            )
        )
    }
    StoreScreenDialogs(
        state = dialogState,
        existingNames = storeCounts.map { it.store },
        actions = storeDialogActions(
            state = dialogState,
            viewModel = viewModel,
            scope = scope,
            refresh = { refreshStoreCounts() }
        )
    )
}

/** Daftar toko (LazyColumn supaya drag & drop + auto-scroll jalan). */
@Composable
private fun StoreList(
    dragState: StoreDragState,
    listState: LazyListState,
    dragCallbacks: StoreDragCallbacks,
    actions: StoreListActions
) {
    LazyColumn(
        state = listState,
        userScrollEnabled = dragState.draggingName == null,
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(StoreCardSpacing)
    ) {
        item { StoreListHeader() }
        if (dragState.dragList.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.set_no_stores),
                    color = MaterialTheme.layzeeColors.inkSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
        }
        items(dragState.dragList, key = { "store-${it.store}" }) { sc ->
            StoreDragRow(
                storeCount = sc,
                dragState = StoreDragVisualState(
                    isDragging = dragState.draggingName == sc.store,
                    dragOffsetY = dragState.dragOffsetY
                ),
                dragCallbacks = dragCallbacks,
                actions = StoreRowActions(
                    onRenameClick = { actions.onRenameClick(sc.store) },
                    onDeleteClick = { actions.onDeleteClick(sc.store) }
                ),
                // animateItem hanya tersedia di dalam scope items (LazyItemScope),
                // jadi dipasang di sini lalu diteruskan sebagai modifier biasa.
                modifier = Modifier.animateItem()
            )
        }
        item { StoreAddButton(onAddClick = actions.onAddClick) }
    }
}

/** Kepala daftar toko: judul seksi + petunjuk tahan-geser. */
@Composable
private fun StoreListHeader() {
    val colors = MaterialTheme.layzeeColors
    Column {
        SectionHeader(stringResource(R.string.set_stores))
        Text(
            stringResource(R.string.set_drag_hint),
            color = colors.inkSecondary,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
        )
    }
}

/** Tombol tambah toko di bawah daftar. */
@Composable
private fun StoreAddButton(onAddClick: () -> Unit) {
    val colors = MaterialTheme.layzeeColors
    Column {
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
            Text(stringResource(R.string.set_new_store))
        }
        Spacer(modifier = Modifier.height(20.dp))
    }
}

/**
 * Satu baris toko: nama, jumlah pemakaian, hapus. Ketuk = rename;
 * tahan lalu geser = atur urutan (tanpa ikon handle, perintah Bang).
 * Saat aktif diseret warna baris berubah + sedikit membesar + haptic.
 */
@Composable
private fun StoreDragRow(
    storeCount: StoreCount,
    dragState: StoreDragVisualState,
    dragCallbacks: StoreDragCallbacks,
    actions: StoreRowActions,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.layzeeColors
    val haptics = LocalHapticFeedback.current
    Card(
        modifier = modifier.storeDragRowModifier(
            dragState = dragState,
            dragCallbacks = dragCallbacks,
            storeName = storeCount.store,
            haptics = haptics,
            onRenameClick = actions.onRenameClick
        ),
        colors = CardDefaults.cardColors(
            containerColor = if (dragState.isDragging) colors.surfaceSoft else colors.surface
        ),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(if (dragState.isDragging) 6.dp else 0.dp)
    ) {
        StoreRowContent(storeCount = storeCount, onDeleteClick = actions.onDeleteClick)
    }
}

/** Modifier baris toko: ukur-beku, offset drag, skala aktif, ketuk, long-press drag. */
private fun Modifier.storeDragRowModifier(
    dragState: StoreDragVisualState,
    dragCallbacks: StoreDragCallbacks,
    storeName: String,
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
        val scale = if (dragState.isDragging) STORE_DRAG_SCALE else 1f
        scaleX = scale
        scaleY = scale
    }
    .clickable(onClick = onRenameClick)
    .pointerInput(storeName) {
        detectDragGesturesAfterLongPress(
            onDragStart = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                dragCallbacks.onDragStart(storeName)
            },
            onDrag = { change, dragAmount ->
                change.consume()
                dragCallbacks.onDrag(dragAmount.y)
            },
            onDragEnd = { dragCallbacks.onDragEnd() },
            onDragCancel = { dragCallbacks.onDragCancel() }
        )
    }

/** Isi baris toko: nama, jumlah pemakaian, tombol hapus. */
@Composable
private fun StoreRowContent(storeCount: StoreCount, onDeleteClick: () -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.layzeeColors
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            storeCount.store,
            fontWeight = FontWeight.Medium,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.ink,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            context.getString(R.string.set_store_count, storeCount.count),
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary
        )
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
