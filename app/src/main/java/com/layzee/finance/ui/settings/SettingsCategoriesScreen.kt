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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.layzee.finance.CategoryConfig
import com.layzee.finance.MainViewModel
import com.layzee.finance.R
import com.layzee.finance.Tag
import com.layzee.finance.availableCategoryIcons
import com.layzee.finance.iconForCategory
import com.layzee.finance.ui.icons.PhosphorIcons
import com.layzee.finance.ui.theme.layzeeColors
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** Jarak dari tepi viewport yang memicu auto-scroll saat drag kategori (px). */
private const val CATEGORY_AUTO_SCROLL_EDGE_PX = 120

/** Langkah auto-scroll per tick saat drag kategori mendekati tepi (px). */
private const val CATEGORY_AUTO_SCROLL_STEP_PX = 28f

/** Jeda antar tick auto-scroll drag kategori (ms). */
private const val CATEGORY_AUTO_SCROLL_DELAY_MS = 16L

/** Jumlah ikon per baris di pemilih ikon kategori. */
private const val CATEGORY_ICONS_PER_ROW = 6

/** Layar Kategori: TabRow Pengeluaran/Pemasukan + daftar kategori drag & drop. */
@Composable
fun SettingsCategoriesScreen(
    viewModel: MainViewModel,
    gateSensitive: (() -> Unit) -> Unit,
    onBack: () -> Unit
) {
    val colors = MaterialTheme.layzeeColors
    val textColor = colors.ink
    val isDark = colors.isDark
    var showEditCatDialog by remember { mutableStateOf<CategoryConfig?>(null) }
    var showAddCatDialog by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var catToDelete by remember { mutableStateOf<CategoryConfig?>(null) }
    // --- Drag & drop urutan kategori: state ---
    val outerListState = rememberLazyListState()
    var draggingCatId by remember { mutableStateOf<String?>(null) }
    var catDragOffsetY by remember { mutableFloatStateOf(0f) }
    var catItemHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val catPitchPx = catItemHeightPx + with(density) { 12.dp.toPx() }
    val selectedType = if (selectedTab == 0) "Pengeluaran" else "Pemasukan"
    val listToShow = viewModel.categoryList.filter { it.type == selectedType }
    val dragList = remember { mutableStateListOf<CategoryConfig>() }
    // Selalu sinkron dengan data terbaru selama tidak sedang drag (tambah/hapus/edit kategori)
    if (draggingCatId == null && dragList != listToShow) {
        dragList.clear()
        dragList.addAll(listToShow)
    }
    CategoryAutoScroll(draggingCatId = draggingCatId, listState = outerListState)
    val dragCallbacks = CategoryDragCallbacks(
        onDragStart = { id ->
            draggingCatId = id
            catDragOffsetY = 0f
        },
        onDrag = { dy ->
            catDragOffsetY = moveDraggedCategory(dragList, draggingCatId, catDragOffsetY + dy, catPitchPx)
        },
        onDragEnd = {
            viewModel.reorderCategories(selectedType, dragList.map { it.id })
            draggingCatId = null
            catDragOffsetY = 0f
        },
        onDragCancel = {
            dragList.clear()
            dragList.addAll(listToShow)
            draggingCatId = null
            catDragOffsetY = 0f
        },
        // Bekukan tinggi baris pada pengukuran pertama yang valid. Tinggi ini
        // hanya dipakai sebagai pitch drag-reorder; menulis ulang tiap ukuran
        // berubah adalah loop layout -> state -> recomposition -> layout yang
        // bikin layar flicker saat keyboard mengubah ukuran jendela.
        onRowHeight = { h ->
            if (h > 0 && catItemHeightPx == 0) {
                catItemHeightPx = h
            }
        }
    )
    val editCallbacks = CategoryEditCallbacks(
        onEdit = { cat -> gateSensitive { showEditCatDialog = cat } },
        onDelete = { cat -> gateSensitive { catToDelete = cat } }
    )
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
        SettingsSubHeader(stringResource(R.string.set_categories), onBack)
        LazyColumn(state = outerListState, userScrollEnabled = draggingCatId == null, modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                SectionHeader(stringResource(R.string.set_categories))
                CategoryTabRow(selectedTab = selectedTab, isDark = isDark, onTabSelected = { selectedTab = it })
            }
            items(dragList, key = { "cat-${it.id}" }) { cat ->
                CategoryDragCard(
                    cat = cat,
                    dragState = CategoryDragVisualState(
                        isDragging = draggingCatId == cat.id,
                        dragOffsetY = catDragOffsetY
                    ),
                    dragCallbacks = dragCallbacks,
                    editCallbacks = editCallbacks,
                    // animateItem hanya tersedia di dalam scope items (LazyItemScope),
                    // jadi dipasang di sini lalu diteruskan sebagai modifier biasa.
                    modifier = Modifier.animateItem()
                )
            }
            item {
                Button(onClick = { gateSensitive { showAddCatDialog = true } }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = colors.surfaceSoft, contentColor = textColor), border = BorderStroke(1.dp, colors.surfaceSoft)) {
                    Icon(PhosphorIcons.Add, null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.set_new_category))
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
    if (catToDelete != null) {
        DeleteCategoryDialog(
            cat = catToDelete!!,
            onConfirm = {
                viewModel.deleteCategory(catToDelete!!)
                catToDelete = null
            },
            onDismiss = { catToDelete = null }
        )
    }
    if (showEditCatDialog != null) {
        EditCategoryDialog(category = showEditCatDialog!!, isNew = false, onDismiss = { showEditCatDialog = null }, onUpdate = { updated -> viewModel.addCategory(updated) })
    }
    if (showAddCatDialog) {
        val newType = if (selectedTab == 0) "Pengeluaran" else "Pemasukan"
        EditCategoryDialog(category = CategoryConfig(name = "", type = newType, tags = listOf()), isNew = true, onDismiss = { showAddCatDialog = false }, onUpdate = { newCat -> viewModel.addCategory(newCat) })
    }
}

/** Callback drag & drop kategori, diteruskan ke kartu sebagai satu objek. */
private class CategoryDragCallbacks(
    val onDragStart: (String) -> Unit,
    val onDrag: (Float) -> Unit,
    val onDragEnd: () -> Unit,
    val onDragCancel: () -> Unit,
    val onRowHeight: (Int) -> Unit
)

/** Callback edit/hapus kategori per kartu. */
private class CategoryEditCallbacks(
    val onEdit: (CategoryConfig) -> Unit,
    val onDelete: (CategoryConfig) -> Unit
)

/** Auto-scroll saat kartu yang diseret mendekati tepi viewport. */
@Composable
private fun CategoryAutoScroll(draggingCatId: String?, listState: LazyListState) {
    LaunchedEffect(draggingCatId) {
        val id = draggingCatId ?: return@LaunchedEffect
        while (true) {
            val info = listState.layoutInfo
            val item = info.visibleItemsInfo.find { it.key == "cat-$id" }
            if (item != null) {
                val vStart = info.viewportStartOffset
                val vEnd = info.viewportEndOffset
                if (item.offset < vStart + CATEGORY_AUTO_SCROLL_EDGE_PX) {
                    listState.scrollBy(-CATEGORY_AUTO_SCROLL_STEP_PX)
                } else if (item.offset + item.size > vEnd - CATEGORY_AUTO_SCROLL_EDGE_PX) {
                    listState.scrollBy(CATEGORY_AUTO_SCROLL_STEP_PX)
                }
            }
            delay(CATEGORY_AUTO_SCROLL_DELAY_MS)
        }
    }
}

@Composable
private fun CategoryTabRow(selectedTab: Int, isDark: Boolean, onTabSelected: (Int) -> Unit) {
    val colors = MaterialTheme.layzeeColors
    val textColor = colors.ink
    TabRow(selectedTabIndex = selectedTab, containerColor = Color.Transparent, contentColor = textColor, indicator = { TabRowDefaults.SecondaryIndicator(Modifier.tabIndicatorOffset(it[selectedTab]), color = colors.brand) }) {
        Tab(selected = selectedTab == 0, onClick = { onTabSelected(0) }, text = { Text(stringResource(R.string.home_expense), color = if (selectedTab == 0 && isDark) colors.brand else textColor, fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal) })
        Tab(selected = selectedTab == 1, onClick = { onTabSelected(1) }, text = { Text(stringResource(R.string.home_income), color = if (selectedTab == 1 && isDark) colors.brand else textColor, fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal) })
    }
}

/**
 * Pindahkan kategori yang diseret sejauh [offsetY] dengan pitch [pitchPx]
 * (tinggi satu baris + spasi). Kembalikan sisa offset sesudah pindah.
 */
private fun moveDraggedCategory(
    dragList: SnapshotStateList<CategoryConfig>,
    draggingCatId: String?,
    offsetY: Float,
    pitchPx: Float
): Float {
    val from = dragList.indexOfFirst { it.id == draggingCatId }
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

/** Status visual kartu kategori saat diseret (dipakai sebagai satu parameter). */
private data class CategoryDragVisualState(val isDragging: Boolean, val dragOffsetY: Float)

@Composable
private fun CategoryDragCard(
    cat: CategoryConfig,
    dragState: CategoryDragVisualState,
    dragCallbacks: CategoryDragCallbacks,
    editCallbacks: CategoryEditCallbacks,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.layzeeColors
    val surfaceColor = colors.surface
    val textColor = colors.ink
    Card(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { dragCallbacks.onRowHeight(it.height) }
            .offset { IntOffset(0, if (dragState.isDragging) dragState.dragOffsetY.roundToInt() else 0) }
            .zIndex(if (dragState.isDragging) 1f else 0f),
        colors = CardDefaults.cardColors(containerColor = surfaceColor),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(if (dragState.isDragging) 6.dp else 0.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            // Drag handle: tahan lalu seret untuk menyusun ulang urutan kategori
            Icon(
                PhosphorIcons.DragHandle,
                contentDescription = null,
                tint = colors.inkSecondary,
                modifier = Modifier.pointerInput(cat.id) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { dragCallbacks.onDragStart(cat.id) },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            dragCallbacks.onDrag(dragAmount.y)
                        },
                        onDragEnd = { dragCallbacks.onDragEnd() },
                        onDragCancel = { dragCallbacks.onDragCancel() }
                    )
                }
            )
            Text(
                cat.name,
                color = textColor,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = 4.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Row {
                IconButton(onClick = { editCallbacks.onEdit(cat) }) { Icon(PhosphorIcons.Edit, null, tint = colors.inkSecondary) }
                IconButton(onClick = { editCallbacks.onDelete(cat) }) { Icon(PhosphorIcons.Delete, null, tint = colors.expense) }
            }
        }
    }
}

@Composable
private fun DeleteCategoryDialog(cat: CategoryConfig, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val colors = MaterialTheme.layzeeColors
    val surfaceColor = colors.surface
    val textColor = colors.ink
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = surfaceColor,
        title = { Text(stringResource(R.string.set_delete_category), color = textColor, fontWeight = FontWeight.Bold) },
        text = { Text(LocalContext.current.getString(R.string.set_delete_category_confirm, cat.name), color = textColor) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.btn_delete_caps), color = colors.expense, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
    )
}

/** Ikon kategori: pilihan user (iconKey) diutamakan, fallback ke pemetaan nama otomatis. */
fun iconForCategoryConfig(cat: CategoryConfig): androidx.compose.ui.graphics.vector.ImageVector = iconForCategory(cat.name, cat.iconKey)

@Composable
fun EditCategoryDialog(category: CategoryConfig, isNew: Boolean, onDismiss: () -> Unit, onUpdate: (CategoryConfig) -> Unit) {
    var name by remember { mutableStateOf(category.name) }
    var newTag by remember { mutableStateOf("") }
    var selectedIconKey by remember { mutableStateOf(category.iconKey) }
    var showIconPicker by remember { mutableStateOf(false) }
    val tags = remember { mutableStateListOf<Tag>().apply { addAll(category.tags) } }
    val colors = MaterialTheme.layzeeColors
    val surfaceColor = colors.surface
    val textColor = colors.ink
    // Drag & drop urutan subkategori: state drag-nya hidup di EditCategoryTagRows;
    // dialog hanya perlu tahu sedang drag atau tidak (untuk matikan scroll).
    var tagDragging by remember { mutableStateOf(false) }
    val tagScrollState = rememberScrollState()

    AlertDialog(
        onDismissRequest = onDismiss,
        // Jendela dialog jangan ikut menyusut mengikuti keyboard: tiap
        // ketikan ukuran jendela berubah dan seluruh isi dialog memantul.
        // Dialog digambar penuh layar, jarak keyboard ditangani imePadding.
        modifier = Modifier.imePadding(),
        properties = DialogProperties(decorFitsSystemWindows = false),
        containerColor = surfaceColor,
        title = { Text(if (isNew) stringResource(R.string.set_add_category) else stringResource(R.string.set_edit_category), color = textColor, fontWeight = FontWeight.Bold) },
        text = {
            // Baris Tag Baru dipaku di bawah area scroll: kalau kolom yang
            // sedang fokus ikut tergulir dan mepet keyboard, tiap ketikan
            // memicu gulir-ke-kursor yang mentok batas scroll lalu balik,
            // isi dialog jadi naik-turun mengikuti huruf.
            Column {
                Column(
                    modifier =
                        Modifier.weight(1f, fill = false)
                            .verticalScroll(tagScrollState, enabled = !tagDragging),
                ) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.set_category_name), color = colors.inkSecondary) },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.brand),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    // Pemilih ikon kategori (flat) — collapsible: grid hanya muncul saat baris diketuk
                    Text(stringResource(R.string.set_icon_title), fontWeight = FontWeight.Bold, color = textColor)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showIconPicker = !showIconPicker }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(52.dp).background(colors.brand.copy(alpha = 0.12f), RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                            Icon(iconForCategoryConfig(CategoryConfig(name = name.ifBlank { "-" }, type = "", tags = listOf(), iconKey = selectedIconKey)), contentDescription = null, tint = colors.brand, modifier = Modifier.size(28.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            if (selectedIconKey == null) stringResource(R.string.set_icon_auto) else selectedIconKey!!,
                            modifier = Modifier.weight(1f),
                            color = if (selectedIconKey == null) colors.inkSecondary else textColor,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Icon(if (showIconPicker) PhosphorIcons.ExpandLess else PhosphorIcons.ExpandMore, contentDescription = null, tint = colors.inkSecondary)
                    }
                    if (showIconPicker) {
                        Spacer(modifier = Modifier.height(4.dp))
                        // Tile pertama = opsi Auto (kembali ke ikon otomatis dari nama)
                        val pickerOptions = listOf(null to iconForCategory(name.ifBlank { "-" }, null)) +
                            availableCategoryIcons.map { (key, icon) -> Pair<String?, androidx.compose.ui.graphics.vector.ImageVector>(key, icon) }
                        pickerOptions.chunked(CATEGORY_ICONS_PER_ROW).forEach { rowItems ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                rowItems.forEach { (key, icon) ->
                                    val sel = selectedIconKey == key
                                    IconButton(
                                        onClick = { selectedIconKey = key },
                                        modifier = Modifier.size(44.dp)
                                            .background(if (sel) colors.brand.copy(alpha = 0.15f) else Color.Transparent, RoundedCornerShape(12.dp))

                                    ) {
                                        Icon(icon, contentDescription = key ?: "auto", tint = if (sel) colors.brand else colors.inkSecondary, modifier = Modifier.size(22.dp))
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(stringResource(R.string.set_subcategory), fontWeight = FontWeight.Bold, color = textColor)
                    EditCategoryTagRows(tags = tags, onDraggingActiveChange = { tagDragging = it })
                }
                Spacer(modifier = Modifier.height(8.dp))
                EditCategoryNewTagRow(
                    newTag = newTag,
                    onNewTagChange = { newTag = it },
                    onAdd = {
                        if (newTag.isNotBlank()) {
                            tags.add(Tag(name = newTag))
                            newTag = ""
                        }
                    }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isNotBlank()) {
                    onUpdate(category.copy(name = name, tags = tags.toList(), iconKey = selectedIconKey))
                    onDismiss()
                }
            }) { Text(stringResource(R.string.btn_save_caps), fontWeight = FontWeight.Bold, color = colors.brand) }
        }
    )
}

/**
 * Baris-baris subkategori beserta drag & drop urutannya. Diekstrak dari
 * EditCategoryDialog supaya bisa diuji langsung tanpa jendela AlertDialog:
 * di Robolectric, text field dialog yang ter-fokus membuat waitForIdle tidak
 * pernah kembali (kursor berkedip adalah animasi tak berujung), jadi dialog
 * tidak bisa diuji lewat compose test; baris-barisnya sendiri tidak punya
 * masalah itu.
 *
 * Tinggi baris dibekukan pada pengukuran pertama yang valid. Tinggi ini hanya
 * dipakai sebagai pitch drag-reorder, jadi tidak perlu diperbarui. Menulis
 * ulang state di sini tiap kali ukuran berubah adalah loop layout -> state ->
 * recomposition -> layout yang bikin layar flicker saat keyboard mengubah
 * ukuran jendela; freeze membuat loop itu mustahil di HP mana pun, berapa pun
 * ukuran layar dan fontnya.
 */
@Composable
internal fun EditCategoryTagRows(
    tags: SnapshotStateList<Tag>,
    onDraggingActiveChange: (Boolean) -> Unit
) {
    var draggingTagId by remember { mutableStateOf<String?>(null) }
    var tagDragOffsetY by remember { mutableFloatStateOf(0f) }
    var tagItemHeightPx by remember { mutableIntStateOf(0) }
    val colors = MaterialTheme.layzeeColors
    val textColor = colors.ink
    tags.forEach { tag ->
        key(tag.id) {
            val isDragging = draggingTagId == tag.id
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
                    .onSizeChanged {
                        if (it.height > 0 && tagItemHeightPx == 0) {
                            tagItemHeightPx = it.height
                        }
                    }
                    .offset { IntOffset(0, if (isDragging) tagDragOffsetY.roundToInt() else 0) }
                    .zIndex(if (isDragging) 1f else 0f)
            ) {
                // Drag handle: tahan lalu seret untuk menyusun ulang subkategori
                Icon(
                    PhosphorIcons.DragHandle,
                    contentDescription = null,
                    tint = colors.inkSecondary,
                    modifier = Modifier.pointerInput(tag.id) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                draggingTagId = tag.id
                                tagDragOffsetY = 0f
                                onDraggingActiveChange(true)
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                tagDragOffsetY = moveDraggedTag(
                                    tags,
                                    draggingTagId,
                                    tagDragOffsetY + dragAmount.y,
                                    tagItemHeightPx
                                )
                            },
                            onDragEnd = {
                                draggingTagId = null
                                tagDragOffsetY = 0f
                                onDraggingActiveChange(false)
                            },
                            onDragCancel = {
                                draggingTagId = null
                                tagDragOffsetY = 0f
                                onDraggingActiveChange(false)
                            }
                        )
                    }
                )
                Text(tag.name, modifier = Modifier.weight(1f).padding(start = 4.dp), color = textColor)
                IconButton(onClick = { tags.remove(tag) }) { Icon(PhosphorIcons.Close, null, tint = colors.expense) }
            }
        }
    }
}

/**
 * Pindahkan tag yang diseret sejauh [offsetY] dengan pitch [pitchPx]
 * (tinggi satu baris beku). Kembalikan sisa offset sesudah pindah, supaya
 * seretan berikutnya dihitung dari posisi baru.
 */
private fun moveDraggedTag(
    tags: SnapshotStateList<Tag>,
    draggingTagId: String?,
    offsetY: Float,
    pitchPx: Int
): Float {
    val from = tags.indexOfFirst { it.id == draggingTagId }
    val to = if (from == -1 || pitchPx <= 0) {
        -1
    } else {
        (from + (offsetY / pitchPx).roundToInt()).coerceIn(0, tags.size - 1)
    }
    return if (to == -1 || to == from) {
        offsetY
    } else {
        tags.add(to, tags.removeAt(from))
        offsetY - (to - from) * pitchPx
    }
}
