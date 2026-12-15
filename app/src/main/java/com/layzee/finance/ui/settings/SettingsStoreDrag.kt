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
import com.layzee.finance.StoreCount
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** Jarak dari tepi viewport yang memicu auto-scroll saat drag toko (px). */
internal const val STORE_AUTO_SCROLL_EDGE_PX = 120

/** Langkah auto-scroll per tick saat drag toko mendekati tepi (px). */
internal const val STORE_AUTO_SCROLL_STEP_PX = 28f

/** Jeda antar tick auto-scroll drag toko (ms). */
internal const val STORE_AUTO_SCROLL_DELAY_MS = 16L

/** Spasi antar kartu toko; ikut dihitung sebagai pitch drag. */
internal val StoreCardSpacing = 8.dp

/** Skala baris toko saat aktif diseret (tanda visual long-press drag). */
internal const val STORE_DRAG_SCALE = 1.02f

/** State drag & drop urutan toko (satu wadah supaya layar ringkas). */
internal class StoreDragState {
    var draggingName by mutableStateOf<String?>(null)
    var dragOffsetY by mutableFloatStateOf(0f)
    var itemHeightPx by mutableIntStateOf(0)
    val dragList = mutableStateListOf<StoreCount>()
}

/** Callback drag & drop toko, diteruskan ke baris sebagai satu objek. */
internal class StoreDragCallbacks(
    val onDragStart: (String) -> Unit,
    val onDrag: (Float) -> Unit,
    val onDragEnd: () -> Unit,
    val onDragCancel: () -> Unit,
    val onRowHeight: (Int) -> Unit
)

/** Status visual baris toko saat diseret (dipakai sebagai satu parameter). */
internal data class StoreDragVisualState(val isDragging: Boolean, val dragOffsetY: Float)

/** Bangun callback drag toko dari state + aksi simpan urutan. */
internal fun storeDragCallbacks(
    state: StoreDragState,
    pitchPx: Float,
    currentCounts: () -> List<StoreCount>,
    onOrderSaved: (List<String>, List<StoreCount>) -> Unit
): StoreDragCallbacks = StoreDragCallbacks(
    onDragStart = { name ->
        state.draggingName = name
        state.dragOffsetY = 0f
    },
    onDrag = { dy ->
        state.dragOffsetY = moveDraggedStore(
            state.dragList,
            state.draggingName,
            state.dragOffsetY + dy,
            pitchPx
        )
    },
    onDragEnd = {
        // Urutan baru langsung jadi tampilan; simpan permanen di belakang.
        onOrderSaved(state.dragList.map { it.store }, state.dragList.toList())
        state.draggingName = null
        state.dragOffsetY = 0f
    },
    onDragCancel = {
        state.dragList.clear()
        state.dragList.addAll(currentCounts())
        state.draggingName = null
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

/** Auto-scroll saat baris toko yang diseret mendekati tepi viewport. */
@Composable
internal fun StoreAutoScroll(draggingName: String?, listState: LazyListState) {
    LaunchedEffect(draggingName) {
        val name = draggingName ?: return@LaunchedEffect
        while (true) {
            val info = listState.layoutInfo
            val item = info.visibleItemsInfo.find { it.key == "store-$name" }
            if (item != null) {
                val vStart = info.viewportStartOffset
                val vEnd = info.viewportEndOffset
                if (item.offset < vStart + STORE_AUTO_SCROLL_EDGE_PX) {
                    listState.scrollBy(-STORE_AUTO_SCROLL_STEP_PX)
                } else if (item.offset + item.size > vEnd - STORE_AUTO_SCROLL_EDGE_PX) {
                    listState.scrollBy(STORE_AUTO_SCROLL_STEP_PX)
                }
            }
            delay(STORE_AUTO_SCROLL_DELAY_MS)
        }
    }
}

/**
 * Pindahkan toko yang diseret sejauh [offsetY] dengan pitch [pitchPx]
 * (tinggi satu baris + spasi). Kembalikan sisa offset sesudah pindah.
 */
internal fun moveDraggedStore(
    dragList: SnapshotStateList<StoreCount>,
    draggingName: String?,
    offsetY: Float,
    pitchPx: Float
): Float {
    val from = dragList.indexOfFirst { it.store == draggingName }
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
