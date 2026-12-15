package com.layzee.finance.ui.settings
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.unit.dp
import com.layzee.finance.Account
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** Jarak dari tepi viewport yang memicu auto-scroll saat drag akun (px). */
internal const val ACCOUNT_AUTO_SCROLL_EDGE_PX = 120

/** Langkah auto-scroll per tick saat drag akun mendekati tepi (px). */
internal const val ACCOUNT_AUTO_SCROLL_STEP_PX = 28f

/** Jeda antar tick auto-scroll drag akun (ms). */
internal const val ACCOUNT_AUTO_SCROLL_DELAY_MS = 16L

/** Spasi antar kartu akun; ikut dihitung sebagai pitch drag. */
internal val AccountCardSpacing = 8.dp

/** Skala baris akun saat aktif diseret (tanda visual long-press drag). */
internal const val ACCOUNT_DRAG_SCALE = 1.02f

/** State drag & drop urutan akun (satu wadah supaya layar ringkas). */
internal class AccountDragState {
    var draggingId by mutableStateOf<String?>(null)
    var dragOffsetY by mutableFloatStateOf(0f)
    var itemHeightPx by mutableIntStateOf(0)
    val dragList = mutableStateListOf<Account>()
}

/** Callback drag & drop akun, diteruskan ke baris sebagai satu objek. */
internal class AccountDragCallbacks(
    val onDragStart: (String) -> Unit,
    val onDrag: (Float) -> Unit,
    val onDragEnd: () -> Unit,
    val onDragCancel: () -> Unit,
    val onRowHeight: (Int) -> Unit
)

/** Status visual baris akun saat diseret (dipakai sebagai satu parameter). */
internal data class AccountDragVisualState(val isDragging: Boolean, val dragOffsetY: Float)

/** Bangun callback drag akun dari state + aksi simpan urutan. */
internal fun accountDragCallbacks(
    state: AccountDragState,
    pitchPx: Float,
    currentAccounts: () -> List<Account>,
    onOrderSaved: (List<String>) -> Unit
): AccountDragCallbacks = AccountDragCallbacks(
    onDragStart = { id ->
        state.draggingId = id
        state.dragOffsetY = 0f
    },
    onDrag = { dy ->
        state.dragOffsetY = moveDraggedAccount(
            state.dragList,
            state.draggingId,
            state.dragOffsetY + dy,
            pitchPx
        )
    },
    onDragEnd = {
        onOrderSaved(state.dragList.map { it.id })
        state.draggingId = null
        state.dragOffsetY = 0f
    },
    onDragCancel = {
        state.dragList.clear()
        state.dragList.addAll(currentAccounts())
        state.draggingId = null
        state.dragOffsetY = 0f
    },
    // Bekukan tinggi baris pada pengukuran pertama yang valid. Tinggi ini
    // hanya dipakai sebagai pitch drag-reorder; menulis ulang tiap ukuran
    // berubah adalah loop layout -> state -> recomposition -> layout yang
    // bikin layar flicker saat keyboard mengubah ukuran jendela.
    onRowHeight = { h ->
        if (h > 0 && state.itemHeightPx == 0) {
            state.itemHeightPx = h
        }
    }
)

/** Auto-scroll saat baris akun yang diseret mendekati tepi viewport. */
@Composable
internal fun AccountAutoScroll(draggingId: String?, listState: LazyListState) {
    LaunchedEffect(draggingId) {
        val id = draggingId ?: return@LaunchedEffect
        while (true) {
            val info = listState.layoutInfo
            val item = info.visibleItemsInfo.find { it.key == "acc-$id" }
            if (item != null) {
                val vStart = info.viewportStartOffset
                val vEnd = info.viewportEndOffset
                if (item.offset < vStart + ACCOUNT_AUTO_SCROLL_EDGE_PX) {
                    listState.scrollBy(-ACCOUNT_AUTO_SCROLL_STEP_PX)
                } else if (item.offset + item.size > vEnd - ACCOUNT_AUTO_SCROLL_EDGE_PX) {
                    listState.scrollBy(ACCOUNT_AUTO_SCROLL_STEP_PX)
                }
            }
            delay(ACCOUNT_AUTO_SCROLL_DELAY_MS)
        }
    }
}

/**
 * Pindahkan akun yang diseret sejauh [offsetY] dengan pitch [pitchPx]
 * (tinggi satu baris + spasi). Kembalikan sisa offset sesudah pindah.
 */
internal fun moveDraggedAccount(
    dragList: SnapshotStateList<Account>,
    draggingId: String?,
    offsetY: Float,
    pitchPx: Float
): Float {
    val from = dragList.indexOfFirst { it.id == draggingId }
    val to = if (from == -1 || pitchPx <= 0f) {
        -1
    } else {
        (from + (offsetY / pitchPx).roundToInt()).coerceIn(0, dragList.size - 1)
    }
    return if (to == -1 || to == from) {
        offsetY
    } else {
        dragList.add(to, dragList.removeAt(from))
        offsetY - (to - from) * pitchPx
    }
}
