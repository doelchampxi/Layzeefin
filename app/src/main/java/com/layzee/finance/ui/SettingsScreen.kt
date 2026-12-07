package com.layzee.finance

import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import com.layzee.finance.ui.icons.PhosphorIcons
import com.layzee.finance.ui.theme.layzeeColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import javax.crypto.AEADBadTagException
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// --- LAYAR 5: PENGATURAN & EXPORT ---
/** Baris pengaturan modern: ikon + judul (+subjudul opsional) + kontrol di kanan. */
@Composable
fun SettingRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String? = null, control: @Composable () -> Unit) {
    val colors = MaterialTheme.layzeeColors
    val textColor = colors.ink
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(modifier = Modifier.size(36.dp).background(colors.brand.copy(alpha = 0.12f), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = colors.brand, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = textColor, maxLines = 1)
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary, maxLines = 1)
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        control()
    }
}

/** Judul seksi pengaturan */
@Composable
fun SectionHeader(title: String) {
    val colors = MaterialTheme.layzeeColors
    Text(title, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black, color = colors.inkSecondary, letterSpacing = 1.5.sp, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp, top = 4.dp))
}

/** Baris navigasi: ikon + judul + subjudul + chevron, buka dialog/layar lain */
@Composable
fun SettingNavRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val colors = MaterialTheme.layzeeColors
    val textColor = colors.ink
    Row(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(36.dp).background(colors.brand.copy(alpha = 0.12f), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = colors.brand, modifier = Modifier.size(18.dp))
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = textColor, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary, maxLines = 1)
        }
        Icon(PhosphorIcons.ChevronRight, contentDescription = null, tint = colors.inkSecondary, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun SettingsScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val colors = MaterialTheme.layzeeColors
    val surfaceColor = colors.surface
    val textColor = colors.ink
    val isDark = colors.isDark
    // Editor koreksi saldo per-akun: map accountId -> teks nominal
    var editBalances by remember { mutableStateOf<Map<String, TextFieldValue>>(emptyMap()) }
    LaunchedEffect(viewModel.accounts) {
        val cur = editBalances.toMutableMap()
        viewModel.accounts.forEach { acc ->
            if (!cur.containsKey(acc.id)) cur[acc.id] = TextFieldValue(formatMoneyPlain(context, acc.balance))
        }
        editBalances = cur.filterKeys { id -> viewModel.accounts.any { it.id == id } }
    }
    // Kelola Akun
    var showAddAccount by remember { mutableStateOf(false) }
    var accNameInput by remember { mutableStateOf("") }
    var accKind by remember { mutableStateOf("BIASA") }
    var accLimitInput by remember { mutableStateOf(TextFieldValue("")) }
    var accDueInput by remember { mutableStateOf("") }
    var accToRename by remember { mutableStateOf<Account?>(null) }
    var accRenameInput by remember { mutableStateOf("") }
    var accToDelete by remember { mutableStateOf<Account?>(null) }
    // Kelola Toko
    var storeCounts by remember { mutableStateOf(listOf<StoreCount>()) }
    var storeToRename by remember { mutableStateOf<String?>(null) }
    var storeRenameInput by remember { mutableStateOf("") }
    var storeToDeleteSt by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun refreshStoreCounts() {
        scope.launch { storeCounts = withContext(Dispatchers.IO) { viewModel.getStoreCounts() } }
    }
    LaunchedEffect(Unit) { refreshStoreCounts() }
    var showEditCatDialog by remember { mutableStateOf<CategoryConfig?>(null) }
    var showAddCatDialog by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var pendingAuthAction by remember { mutableStateOf<(() -> Unit)?>(null) }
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
    // Auto-scroll saat kartu yang diseret mendekati tepi viewport
    LaunchedEffect(draggingCatId) {
        val id = draggingCatId ?: return@LaunchedEffect
        while (true) {
            val info = outerListState.layoutInfo
            val item = info.visibleItemsInfo.find { it.key == "cat-$id" }
            if (item != null) {
                val vStart = info.viewportStartOffset
                val vEnd = info.viewportEndOffset
                if (item.offset < vStart + 120) {
                    outerListState.scrollBy(-28f)
                } else if (item.offset + item.size > vEnd - 120) {
                    outerListState.scrollBy(28f)
                }
            }
            delay(16)
        }
    }
    // Gate: ubahan sensitif butuh verifikasi sekali per sesi jika kunci aktif
    fun gateSensitive(action: () -> Unit) {
        if (AppLockHelper.getMode(context) == "none" || SettingsAuth.authed) {
            action()
        } else {
            pendingAuthAction = action
        }
    }
    var catToDelete by remember { mutableStateOf<CategoryConfig?>(null) }
    // Backup terenkripsi: dialog password
    var showBackupPwDialog by remember { mutableStateOf(false) }
    var showRestorePwDialog by remember { mutableStateOf(false) }
    var pendingRestoreBytes by remember { mutableStateOf<ByteArray?>(null) }
    var showPlainRestoreWarning by remember { mutableStateOf(false) }
    var pendingPlainRestoreJson by remember { mutableStateOf<String?>(null) }
    var pendingBackupPassword by remember { mutableStateOf("") }
    // Konfirmasi restore + undo: JSON hasil dekripsi menunggu persetujuan user.
    var showRestoreConfirmDialog by remember { mutableStateOf(false) }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }
    var snapshotAvailable by remember { mutableStateOf(RestoreSnapshot.hasSnapshot(context)) }
    // Teks toast dekripsi di-hoist (lint LocalContextGetResourceValueCall).
    val pwWrongText = stringResource(R.string.set_pw_wrong)
    val formatErrorText = stringResource(R.string.set_restore_format_error)

    // Loading saat backup/restore (kripto PBKDF2 berat — jangan di main thread)
    var backupWorking by remember { mutableStateOf(false) }

    // Reset Data: hapus semua & kembali seperti fresh install
    var showResetDialog by remember { mutableStateOf(false) }
    var resetInput by remember { mutableStateOf("") }
    var resetWorking by remember { mutableStateOf(false) }

    // Pelindung file picker: launch tidak boleh bikin crash — tangkap, log, tampilkan pesan ramah
    fun safeLaunch(launch: () -> Unit) {
        try {
            launch()
        } catch (e: Exception) {
            Log.e("SettingsScreen", "File picker launch gagal", e)
            Toast.makeText(context, context.getString(R.string.msg_filepicker_failed), Toast.LENGTH_LONG).show()
        }
    }

    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        uri?.let {
            val pw = pendingBackupPassword
            pendingBackupPassword = ""
            backupWorking = true
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val encrypted = CryptoUtils.encrypt(viewModel.generateBackupData(), pw)
                    context.contentResolver.openOutputStream(it)?.use { out -> out.write(encrypted) }
                        ?: throw Exception("Tidak bisa membuka file tujuan")
                    withContext(Dispatchers.Main) { Toast.makeText(context, context.getString(R.string.set_backup_success), Toast.LENGTH_SHORT).show() }
                } catch (e: Exception) {
                    Log.e("SettingsScreen", "Backup gagal", e)
                    withContext(Dispatchers.Main) { Toast.makeText(context, context.getString(R.string.msg_backup_failed), Toast.LENGTH_LONG).show() }
                } finally {
                    withContext(Dispatchers.Main) { backupWorking = false }
                }
            }
        } ?: run { pendingBackupPassword = "" }
    }

    // Restore dari JSON — jalan di IO, hasil via callback (tidak ada lagi toast sukses prematur)
    fun doRestoreJson(jsonString: String) {
        backupWorking = true
        viewModel.restoreFromBackupData(jsonString) { ok ->
            backupWorking = false
            if (ok) {
                Toast.makeText(context, context.getString(R.string.set_restore_success), Toast.LENGTH_LONG).show()
                // Pengaturan hasil restore (tema/bahasa/dll) baru terbaca saat aplikasi mulai ulang,
                // sama seperti perubahan pengaturan manual
                restartApp(context)
            } else {
                Toast.makeText(context, context.getString(R.string.set_restore_format_error), Toast.LENGTH_LONG).show()
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            backupWorking = true
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val stream = context.contentResolver.openInputStream(it)
                        ?: throw Exception("Tidak bisa membaca file")
                    val bytes = stream.use { input -> readCappedBytes(input) }
                    if (bytes == null) {
                        withContext(Dispatchers.Main) {
                            backupWorking = false
                            Toast.makeText(
                                context,
                                context.getString(R.string.set_restore_too_large),
                                Toast.LENGTH_LONG
                            ).show()
                        }
                        return@launch
                    }
                    withContext(Dispatchers.Main) {
                        backupWorking = false
                        if (CryptoUtils.isEncryptedBackup(bytes)) {
                            pendingRestoreBytes = bytes
                            showRestorePwDialog = true
                        } else {
                            // Kompatibel mundur: backup JSON lama (tanpa enkripsi).
                            // Tidak lagi langsung di-restore: peringatan keras dulu.
                            pendingPlainRestoreJson = String(bytes, Charsets.UTF_8)
                            showPlainRestoreWarning = true
                        }
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        backupWorking = false
                        Log.e("SettingsScreen", "Restore gagal", e)
                        Toast.makeText(context, context.getString(R.string.msg_restore_failed), Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    // Export Excel: pilih bulan tertentu atau semua transaksi
    var showExportDialog by remember { mutableStateOf(false) }
    var exportFileName by remember { mutableStateOf("") }
    val xlsxMime = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    val pdfMime = "application/pdf"
    val saveXlsxLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(xlsxMime)) { uri ->
        uri?.let {
            try {
                val tempFile = File(context.cacheDir, exportFileName)
                context.contentResolver.openOutputStream(it)?.use { outputStream -> tempFile.inputStream().use { inputStream -> inputStream.copyTo(outputStream) } }
                tempFile.delete()
                Toast.makeText(context, context.getString(R.string.xlsx_saved), Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Log.e("SettingsScreen", "Simpan xlsx gagal", e)
                Toast.makeText(context, context.getString(R.string.xlsx_failed), Toast.LENGTH_LONG).show()
            }
        }
    }
    val savePdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(pdfMime)) { uri ->
        uri?.let {
            try {
                val tempFile = File(context.cacheDir, exportFileName)
                context.contentResolver.openOutputStream(it)?.use { outputStream -> tempFile.inputStream().use { inputStream -> inputStream.copyTo(outputStream) } }
                tempFile.delete()
                Toast.makeText(context, context.getString(R.string.xlsx_saved), Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Log.e("SettingsScreen", "Simpan pdf gagal", e)
                Toast.makeText(context, context.getString(R.string.xlsx_failed), Toast.LENGTH_LONG).show()
            }
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(state = outerListState, userScrollEnabled = draggingCatId == null, modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // --- Preferensi: seksi Tampilan / Keamanan (modern, tidak sesak) ---
            item {
                val ctx = LocalContext.current
                var lang by remember { mutableStateOf(LocaleHelper.getLanguage(ctx)) }
                var lockMode by remember { mutableStateOf(AppLockHelper.getMode(ctx)) }
                var theme by remember { mutableStateOf(ThemeHelper.getTheme(ctx)) }
                var currency by remember { mutableStateOf(CurrencyHelper.getCode(ctx)) }
                var showPinSetup by remember { mutableStateOf(false) }
                var showLangDialog by remember { mutableStateOf(false) }
                var showLockDialog by remember { mutableStateOf(false) }
                var showCurrencyDialog by remember { mutableStateOf(false) }

                val langLabel = when (lang) {
                    "id" -> stringResource(R.string.set_language_id) "en" -> stringResource(R.string.set_language_en) else -> stringResource(R.string.set_language_system)
                }
                val lockLabel = when (lockMode) {
                    "pin" -> stringResource(R.string.set_lock_pin) "biometric" -> stringResource(R.string.set_lock_biometric) else -> stringResource(R.string.set_lock_none)
                }
                val cur = CurrencyHelper.CURRENCIES.find { it.code == currency } ?: CurrencyHelper.CURRENCIES[0]

                // SEKSI: Tampilan
                SectionHeader(stringResource(R.string.set_section_appearance))
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(0.dp), colors = CardDefaults.cardColors(containerColor = surfaceColor)) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        // Tema: chips inline (muat)
                        SettingRow(icon = PhosphorIcons.DarkMode, title = stringResource(R.string.set_theme), subtitle = null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("system" to stringResource(R.string.set_theme_system), "light" to stringResource(R.string.set_theme_light), "dark" to stringResource(R.string.set_theme_dark)).forEach { (v, label) ->
                                    val sel = theme == v
                                    Box(
                                        modifier = Modifier.background(if (sel) colors.brand else colors.surfaceSoft, RoundedCornerShape(999.dp)).clip(RoundedCornerShape(999.dp)).clickable {
                                            theme = v
                                            ThemeHelper.setTheme(ctx, v)
                                            restartApp(ctx)
                                        }.padding(horizontal = 12.dp, vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = if (sel) colors.selectedFg else colors.inkSecondary)
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = colors.border.copy(alpha = 0.5f))
                        // Bahasa -> dialog
                        SettingNavRow(icon = PhosphorIcons.Language, title = stringResource(R.string.set_language), subtitle = langLabel, onClick = { showLangDialog = true })
                        HorizontalDivider(color = colors.border.copy(alpha = 0.5f))
                        // Mata uang -> dialog
                        SettingNavRow(icon = PhosphorIcons.AttachMoney, title = stringResource(R.string.set_currency), subtitle = "${cur.symbol} \u2022 ${cur.name} (${cur.code})", onClick = { showCurrencyDialog = true })
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                // SEKSI: Keamanan
                SectionHeader(stringResource(R.string.set_section_security))
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(0.dp), colors = CardDefaults.cardColors(containerColor = surfaceColor)) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        SettingNavRow(icon = PhosphorIcons.Lock, title = stringResource(R.string.set_lock), subtitle = lockLabel, onClick = { showLockDialog = true })
                    }
                }

                // Dialog: pilih bahasa
                if (showLangDialog) {
                    AlertDialog(
                        onDismissRequest = { showLangDialog = false },
                        containerColor = surfaceColor,
                        title = { Text(stringResource(R.string.set_language_pick), color = textColor, fontWeight = FontWeight.Bold) },
                        text = {
                            Column {
                                listOf("system" to stringResource(R.string.set_language_system), "en" to stringResource(R.string.set_language_en), "id" to stringResource(R.string.set_language_id)).forEach { (v, label) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            lang = v
                                            LocaleHelper.setLanguage(ctx, v)
                                            showLangDialog = false
                                            restartApp(ctx)
                                        }.padding(vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(selected = lang == v, onClick = {
                                            lang = v
                                            LocaleHelper.setLanguage(ctx, v)
                                            showLangDialog = false
                                            restartApp(ctx)
                                        }, colors = RadioButtonDefaults.colors(selectedColor = colors.brand))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(label, color = textColor, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        },
                        confirmButton = {},
                        dismissButton = { TextButton(onClick = { showLangDialog = false }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
                    )
                }
                // Dialog: pilih kunci
                if (showLockDialog) {
                    AlertDialog(
                        onDismissRequest = { showLockDialog = false },
                        containerColor = surfaceColor,
                        title = { Text(stringResource(R.string.set_lock_pick), color = textColor, fontWeight = FontWeight.Bold) },
                        text = {
                            Column {
                                listOf("none" to stringResource(R.string.set_lock_none), "pin" to stringResource(R.string.set_lock_pin), "biometric" to stringResource(R.string.set_lock_biometric)).forEach { (v, label) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            if (v == "none") {
                                                AppLockHelper.setMode(ctx, "none")
                                                lockMode = "none"
                                                showLockDialog = false
                                            } else if (AppLockHelper.hasPin(ctx)) {
                                                AppLockHelper.setMode(ctx, v)
                                                lockMode = v
                                                showLockDialog = false
                                            } else {
                                                lockMode = v
                                                showLockDialog = false
                                                showPinSetup = true
                                            }
                                        }.padding(vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(selected = lockMode == v, onClick = {
                                            if (v == "none") {
                                                AppLockHelper.setMode(ctx, "none")
                                                lockMode = "none"
                                                showLockDialog = false
                                            } else if (AppLockHelper.hasPin(ctx)) {
                                                AppLockHelper.setMode(ctx, v)
                                                lockMode = v
                                                showLockDialog = false
                                            } else {
                                                lockMode = v
                                                showLockDialog = false
                                                showPinSetup = true
                                            }
                                        }, colors = RadioButtonDefaults.colors(selectedColor = colors.brand))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(label, color = textColor, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                if (lockMode != "none") {
                                    TextButton(onClick = {
                                        showLockDialog = false
                                        showPinSetup = true
                                    }, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.set_lock_set_pin), color = colors.brand, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) }
                                }
                            }
                        },
                        confirmButton = {},
                        dismissButton = { TextButton(onClick = { showLockDialog = false }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
                    )
                }
                // Dialog: pilih mata uang
                if (showCurrencyDialog) {
                    AlertDialog(
                        onDismissRequest = { showCurrencyDialog = false },
                        containerColor = surfaceColor,
                        title = { Text(stringResource(R.string.set_currency_pick), color = textColor, fontWeight = FontWeight.Bold) },
                        text = {
                            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                                CurrencyHelper.CURRENCIES.forEach { c ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            currency = c.code
                                            CurrencyHelper.setCode(ctx, c.code)
                                            showCurrencyDialog = false
                                            restartApp(ctx)
                                        }.padding(vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(selected = currency == c.code, onClick = {
                                            currency = c.code
                                            CurrencyHelper.setCode(ctx, c.code)
                                            showCurrencyDialog = false
                                            restartApp(ctx)
                                        }, colors = RadioButtonDefaults.colors(selectedColor = colors.brand))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(c.symbol, color = colors.brand, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Black, modifier = Modifier.width(44.dp))
                                        Text("${c.name} (${c.code})", color = textColor, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        },
                        confirmButton = {},
                        dismissButton = { TextButton(onClick = { showCurrencyDialog = false }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
                    )
                }
                if (showPinSetup) {
                    PinSetupDialog(onDone = { pin ->
                        AppLockHelper.setPin(ctx, pin)
                        val targetMode = if (lockMode == "none" || lockMode.isBlank()) "pin" else lockMode
                        AppLockHelper.setMode(ctx, targetMode)
                        lockMode = targetMode
                        showPinSetup = false
                    }, onDismiss = {
                        showPinSetup = false
                        lockMode = AppLockHelper.getMode(ctx)
                    })
                }
            }

            item {
                SectionHeader(stringResource(R.string.set_accounts))
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), elevation = CardDefaults.cardElevation(0.dp), colors = CardDefaults.cardColors(containerColor = surfaceColor)) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        viewModel.accounts.forEach { acc ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    accToRename = acc
                                    accRenameInput = acc.name
                                }.padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.background(colors.brand.copy(alpha = 0.12f), RoundedCornerShape(12.dp)).size(40.dp), contentAlignment = Alignment.Center) {
                                    Icon(PhosphorIcons.AccountBalanceWallet, null, tint = colors.brand, modifier = Modifier.size(22.dp))
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        acc.name,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = textColor,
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
                                    if (acc.kind == "KARTU_KREDIT") {
                                        Text(stringResource(R.string.set_acc_card_limit, formatMoneyShort(context, acc.creditLimit)), style = MaterialTheme.typography.bodySmall, color = colors.brand)
                                    }
                                    if (acc.kind == "PAYLATER") {
                                        Text(stringResource(R.string.set_acc_paylater_limit, formatMoneyShort(context, acc.creditLimit)), style = MaterialTheme.typography.bodySmall, color = colors.brand)
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                IconButton(onClick = { accToDelete = acc }) { Icon(PhosphorIcons.DeleteOutline, null, tint = colors.expense, modifier = Modifier.size(20.dp)) }
                            }
                            HorizontalDivider(color = colors.border.copy(alpha = 0.5f))
                        }
                        TextButton(onClick = {
                            accNameInput = ""
                            accKind = "BIASA"
                            accLimitInput = TextFieldValue("")
                            accDueInput = ""
                            showAddAccount = true
                        }, modifier = Modifier.fillMaxWidth()) {
                            Icon(PhosphorIcons.Add, null, tint = colors.brand, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.set_add_account), color = colors.brand, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item {
                SectionHeader(stringResource(R.string.set_reset))
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), elevation = CardDefaults.cardElevation(0.dp), colors = CardDefaults.cardColors(containerColor = surfaceColor)) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        viewModel.accounts.forEach { acc ->
                            OutlinedTextField(value = editBalances[acc.id] ?: TextFieldValue(""), onValueChange = { editBalances = editBalances + (acc.id to formatAmountField(context, it)) }, label = { Text(acc.name, color = colors.inkSecondary) }, textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.brand))
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                        Button(onClick = { gateSensitive { showResetConfirm = true } }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = colors.brand, contentColor = colors.selectedFg)) { Text(stringResource(R.string.set_force_update), fontWeight = FontWeight.Bold) }
                    }
                }
            }

            item {
                SectionHeader(stringResource(R.string.set_categories))
                TabRow(selectedTabIndex = selectedTab, containerColor = Color.Transparent, contentColor = textColor, indicator = { TabRowDefaults.SecondaryIndicator(Modifier.tabIndicatorOffset(it[selectedTab]), color = colors.brand) }) {
                    Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(stringResource(R.string.home_expense), color = if (selectedTab == 0 && isDark) colors.brand else textColor, fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal) })
                    Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(stringResource(R.string.home_income), color = if (selectedTab == 1 && isDark) colors.brand else textColor, fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal) })
                }
            }

            items(dragList, key = { "cat-${it.id}" }) { cat ->
                val isDragging = draggingCatId == cat.id
                Card(
                    modifier = Modifier.fillMaxWidth()
                        .onSizeChanged { if (it.height > 0) catItemHeightPx = it.height }
                        .offset { IntOffset(0, if (isDragging) catDragOffsetY.roundToInt() else 0) }
                        .zIndex(if (isDragging) 1f else 0f)
                        .animateItem(),
                    colors = CardDefaults.cardColors(containerColor = surfaceColor),
                    shape = RoundedCornerShape(12.dp),
                    elevation = CardDefaults.cardElevation(if (isDragging) 6.dp else 0.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        // Drag handle: tahan lalu seret untuk menyusun ulang urutan kategori
                        Icon(
                            PhosphorIcons.DragHandle,
                            contentDescription = null,
                            tint = colors.inkSecondary,
                            modifier = Modifier.pointerInput(cat.id) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        draggingCatId = cat.id
                                        catDragOffsetY = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        catDragOffsetY += dragAmount.y
                                        val from = dragList.indexOfFirst { it.id == draggingCatId }
                                        if (from != -1 && catPitchPx > 0) {
                                            val to = (from + (catDragOffsetY / catPitchPx).roundToInt()).coerceIn(0, dragList.size - 1)
                                            if (to != from) {
                                                dragList.add(to, dragList.removeAt(from))
                                                catDragOffsetY -= (to - from) * catPitchPx
                                            }
                                        }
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
                                    }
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
                            IconButton(onClick = { gateSensitive { showEditCatDialog = cat } }) { Icon(PhosphorIcons.Edit, null, tint = colors.inkSecondary) }
                            IconButton(onClick = { gateSensitive { catToDelete = cat } }) { Icon(PhosphorIcons.Delete, null, tint = colors.expense) }
                        }
                    }
                }
            }

            item {
                Button(onClick = { gateSensitive { showAddCatDialog = true } }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = colors.surfaceSoft, contentColor = textColor), border = BorderStroke(1.dp, colors.surfaceSoft)) {
                    Icon(PhosphorIcons.Add, null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.set_new_category))
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            item {
                SectionHeader(stringResource(R.string.set_stores))
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), elevation = CardDefaults.cardElevation(0.dp), colors = CardDefaults.cardColors(containerColor = surfaceColor)) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        if (storeCounts.isEmpty()) {
                            Text(stringResource(R.string.set_no_stores), color = colors.inkSecondary, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 12.dp))
                        } else {
                            storeCounts.forEachIndexed { i, sc ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        storeToRename = sc.store
                                        storeRenameInput = sc.store
                                    }.padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(PhosphorIcons.Store, null, tint = colors.inkSecondary, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        sc.store,
                                        fontWeight = FontWeight.Medium,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = textColor,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(context.getString(R.string.set_store_count, sc.count), style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                                    IconButton(onClick = { storeToDeleteSt = sc.store }) { Icon(PhosphorIcons.DeleteOutline, null, tint = colors.expense, modifier = Modifier.size(20.dp)) }
                                }
                                if (i < storeCounts.lastIndex) HorizontalDivider(color = colors.border.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))

                SectionHeader(stringResource(R.string.set_section_data))
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(0.dp), colors = CardDefaults.cardColors(containerColor = surfaceColor)) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        SettingNavRow(icon = PhosphorIcons.Description, title = stringResource(R.string.set_export_data), subtitle = ".xlsx / .pdf", onClick = { showExportDialog = true })
                        HorizontalDivider(color = colors.border.copy(alpha = 0.5f))
                        SettingNavRow(icon = PhosphorIcons.Backup, title = stringResource(R.string.set_backup), subtitle = stringResource(R.string.set_encrypted_info), onClick = { showBackupPwDialog = true })
                        HorizontalDivider(color = colors.border.copy(alpha = 0.5f))
                        SettingNavRow(icon = PhosphorIcons.Restore, title = stringResource(R.string.set_restore), subtitle = stringResource(R.string.set_restore_info), onClick = { gateSensitive { safeLaunch { restoreLauncher.launch(arrayOf("*/*")) } } })
                        HorizontalDivider(color = colors.border.copy(alpha = 0.5f))
                        // Undo restore terakhir — hanya bila snapshot pengaman tersedia.
                        if (snapshotAvailable) {
                            SettingNavRow(
                                icon = PhosphorIcons.Restore,
                                title = stringResource(R.string.set_restore_undo),
                                subtitle = stringResource(R.string.set_restore_undo_info),
                                onClick = {
                                    gateSensitive {
                                        val json = RestoreSnapshot.loadJson(context)
                                        if (json == null) {
                                            RestoreSnapshot.clear(context)
                                            snapshotAvailable = false
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.msg_restore_failed),
                                                Toast.LENGTH_LONG
                                            ).show()
                                        } else {
                                            pendingRestoreJson = json
                                            showRestoreConfirmDialog = true
                                        }
                                    }
                                }
                            )
                            HorizontalDivider(color = colors.border.copy(alpha = 0.5f))
                        }
                        // RESET DATA — zona merah (lewat gate PIN/sidik jari dulu)
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                gateSensitive {
                                    resetInput = ""
                                    showResetDialog = true
                                }
                            }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(36.dp).background(colors.expense.copy(alpha = 0.12f), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                                Icon(PhosphorIcons.DeleteForever, contentDescription = null, tint = colors.expense, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.set_reset_data), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = colors.expense, maxLines = 1)
                                Text(stringResource(R.string.set_reset_data_sub), style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary, maxLines = 1)
                            }
                            Icon(PhosphorIcons.ChevronRight, contentDescription = null, tint = colors.inkSecondary, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(40.dp))
            }
        }

        // Overlay loading saat backup/restore berjalan di background
        if (backupWorking) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.brand)
            }
        }

        // Overlay loading saat reset berjalan
        if (resetWorking) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.expense)
            }
        }
    }

    if (pendingAuthAction != null) {
        SettingsAuthDialog(
            onAuthed = {
                SettingsAuth.authed = true
                val a = pendingAuthAction
                pendingAuthAction = null
                a?.invoke()
            },
            onDismiss = { pendingAuthAction = null }
        )
    }

    // RESET DATA: warning + ketik frasa konfirmasi (tombol merah aktif hanya jika cocok)
    if (showResetDialog) {
        val phraseOk = resetInput.trim() == stringResource(R.string.reset_confirm)
        AlertDialog(
            onDismissRequest = { if (!resetWorking) showResetDialog = false },
            containerColor = surfaceColor,
            title = { Text(stringResource(R.string.reset_title), color = colors.expense, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(stringResource(R.string.reset_warning), color = textColor, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(stringResource(R.string.reset_list), color = textColor, style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(stringResource(R.string.reset_backup_reminder), color = colors.inkSecondary, style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic)
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(value = resetInput, onValueChange = { resetInput = it }, label = { Text(stringResource(R.string.reset_type_hint), color = colors.inkSecondary) }, textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor), shape = RoundedCornerShape(12.dp), singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.expense))
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        resetWorking = true
                        scope.launch {
                            try {
                                viewModel.resetAllData(context)
                                LockState.locked = false
                                SettingsAuth.authed = false
                                Toast.makeText(context, context.getString(R.string.reset_done), Toast.LENGTH_LONG).show()
                            } catch (e: Exception) {
                                Log.e("SettingsScreen", "Reset gagal", e)
                                Toast.makeText(context, context.getString(R.string.msg_save_failed), Toast.LENGTH_LONG).show()
                            }
                            resetWorking = false
                        }
                    },
                    enabled = phraseOk
                ) { Text(stringResource(R.string.reset_confirm), fontWeight = FontWeight.Bold, color = if (phraseOk) colors.expense else colors.inkSecondary) }
            },
            dismissButton = { TextButton(onClick = { if (!resetWorking) showResetDialog = false }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
        )
    }

    if (showExportDialog) {
        val calNow = remember { Calendar.getInstance() }
        var expYear by remember { mutableIntStateOf(calNow.get(Calendar.YEAR)) }
        var expMonth by remember { mutableIntStateOf(calNow.get(Calendar.MONTH)) }
        var expAll by remember { mutableStateOf(false) }
        var expPdf by remember { mutableStateOf(false) }
        val monthName = remember(expYear, expMonth) {
            SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Calendar.getInstance().apply { set(expYear, expMonth, 1) }.time)
        }
        fun doExport(toShare: Boolean) {
            scope.launch {
                try {
                    // REFACTOR: muat transaksi sekali via DB di IO (tidak lagi dari list global di memori)
                    val txs = viewModel.getAllTransactionsOnce()
                    val m = if (expAll) null else expYear to expMonth
                    val file = withContext(Dispatchers.IO) {
                        if (expPdf) {
                            generatePdf(context, txs, viewModel.savings.toList(), viewModel.debts.toList(), m, viewModel.accounts.toList())
                        } else {
                            generateXlsx(context, txs, viewModel.savings.toList(), viewModel.debts.toList(), m, viewModel.accounts.toList())
                        }
                    }
                    exportFileName = file.name
                    showExportDialog = false
                    val mime = if (expPdf) pdfMime else xlsxMime
                    if (toShare) shareFile(context, file, mime) else (if (expPdf) savePdfLauncher else saveXlsxLauncher).launch(file.name)
                } catch (e: Exception) {
                    Log.e("SettingsScreen", "Export gagal", e)
                    Toast.makeText(context, context.getString(R.string.xlsx_failed), Toast.LENGTH_LONG).show()
                }
            }
        }
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            containerColor = surfaceColor,
            title = { Text(stringResource(R.string.export_title), color = textColor, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Pilihan format: Excel / PDF
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Row(modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { expPdf = false }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = !expPdf, onClick = { expPdf = false }, colors = RadioButtonDefaults.colors(selectedColor = colors.brand))
                            Text(stringResource(R.string.export_format_excel), color = textColor, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                        }
                        Row(modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { expPdf = true }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = expPdf, onClick = { expPdf = true }, colors = RadioButtonDefaults.colors(selectedColor = colors.brand))
                            Text(stringResource(R.string.export_format_pdf), color = textColor, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    // Pilihan: bulan tertentu
                    Row(modifier = Modifier.fillMaxWidth().background(if (!expAll) colors.brand.copy(alpha = 0.12f) else Color.Transparent, RoundedCornerShape(12.dp)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = !expAll, onClick = { expAll = false }, colors = RadioButtonDefaults.colors(selectedColor = colors.brand))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.xlsx_this_month), color = textColor, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = {
                                    val c = Calendar.getInstance().apply {
                                        set(expYear, expMonth, 1)
                                        add(Calendar.MONTH, -1)
                                    }
                                    expYear = c.get(Calendar.YEAR)
                                    expMonth = c.get(Calendar.MONTH)
                                }, enabled = !expAll, modifier = Modifier.size(32.dp)) { Icon(PhosphorIcons.ChevronLeft, null, tint = colors.inkSecondary) }
                                Text(monthName, color = textColor, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                IconButton(onClick = {
                                    val c = Calendar.getInstance().apply {
                                        set(expYear, expMonth, 1)
                                        add(Calendar.MONTH, 1)
                                    }
                                    expYear = c.get(Calendar.YEAR)
                                    expMonth = c.get(Calendar.MONTH)
                                }, enabled = !expAll, modifier = Modifier.size(32.dp)) { Icon(PhosphorIcons.ChevronRight, null, tint = colors.inkSecondary) }
                            }
                        }
                    }
                    // Pilihan: semua
                    Row(modifier = Modifier.fillMaxWidth().background(if (expAll) colors.brand.copy(alpha = 0.12f) else Color.Transparent, RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp)).clickable { expAll = true }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = expAll, onClick = { expAll = true }, colors = RadioButtonDefaults.colors(selectedColor = colors.brand))
                        Text(stringResource(R.string.xlsx_all), color = textColor, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(stringResource(if (expPdf) R.string.pdf_sections_info else R.string.xlsx_sheets_info), style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary)
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { doExport(false) }) { Text(stringResource(R.string.set_save_to_phone), color = colors.brand, fontWeight = FontWeight.Bold) }
                    TextButton(onClick = { doExport(true) }) { Text(stringResource(R.string.set_share), color = colors.brand, fontWeight = FontWeight.Bold) }
                }
            },
            dismissButton = { TextButton(onClick = { showExportDialog = false }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = surfaceColor,
            title = { Text(stringResource(R.string.set_warning), color = colors.expense, fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.set_force_warning), color = textColor) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.forceUpdateBalances(editBalances.mapValues { (_, v) -> parseAmountInput(v.text) })
                    showResetConfirm = false
                }) { Text(stringResource(R.string.set_force_confirm), color = colors.brand, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
        )
    }

    // --- Kelola Akun: tambah ---
    if (showAddAccount) {
        AlertDialog(
            onDismissRequest = { showAddAccount = false },
            containerColor = surfaceColor,
            title = { Text(stringResource(R.string.set_add_account), color = textColor, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    OutlinedTextField(value = accNameInput, onValueChange = { accNameInput = it }, label = { Text(stringResource(R.string.set_account_name), color = colors.inkSecondary) }, textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor), shape = RoundedCornerShape(12.dp), singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.brand))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(stringResource(R.string.set_acc_kind), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = colors.inkSecondary)
                    Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { accKind = "BIASA" }.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = accKind == "BIASA", onClick = { accKind = "BIASA" }, colors = RadioButtonDefaults.colors(selectedColor = colors.brand))
                        Text(stringResource(R.string.set_acc_kind_normal), color = textColor, style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { accKind = "KARTU_KREDIT" }.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = accKind == "KARTU_KREDIT", onClick = { accKind = "KARTU_KREDIT" }, colors = RadioButtonDefaults.colors(selectedColor = colors.brand))
                        Text(stringResource(R.string.set_acc_kind_card), color = textColor, style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { accKind = "PAYLATER" }.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = accKind == "PAYLATER", onClick = { accKind = "PAYLATER" }, colors = RadioButtonDefaults.colors(selectedColor = colors.brand))
                        Text(stringResource(R.string.set_acc_kind_paylater), color = textColor, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (accKind != "BIASA") {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(value = accLimitInput, onValueChange = { accLimitInput = formatAmountField(context, it) }, label = { Text(stringResource(R.string.set_acc_limit), color = colors.inkSecondary) }, textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor), shape = RoundedCornerShape(12.dp), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.brand))
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(value = accDueInput, onValueChange = { v -> accDueInput = v.filter { it.isDigit() }.take(2) }, label = { Text(stringResource(R.string.set_acc_due_day), color = colors.inkSecondary) }, textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor), shape = RoundedCornerShape(12.dp), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.brand))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val clean = accNameInput.trim()
                    val limit = parseAmountInput(accLimitInput.text)
                    val dueDay = accDueInput.toIntOrNull() ?: 0
                    when {
                        clean.isEmpty() -> Toast.makeText(context, context.getString(R.string.set_acc_name_empty), Toast.LENGTH_SHORT).show()

                        accKind != "BIASA" && limit <= 0L -> Toast.makeText(context, context.getString(R.string.set_acc_limit_required), Toast.LENGTH_SHORT).show()

                        accKind != "BIASA" && accDueInput.isNotEmpty() && dueDay !in 1..31 -> Toast.makeText(context, context.getString(R.string.set_acc_due_invalid), Toast.LENGTH_SHORT).show()

                        !viewModel.addAccount(clean, accKind, limit, dueDay) -> Toast.makeText(context, context.getString(R.string.set_acc_name_exists), Toast.LENGTH_SHORT).show()

                        else -> {
                            Toast.makeText(context, context.getString(R.string.set_acc_saved), Toast.LENGTH_SHORT).show()
                            showAddAccount = false
                        }
                    }
                }) { Text(stringResource(R.string.btn_save), color = colors.brand, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showAddAccount = false }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
        )
    }

    // --- Kelola Akun: rename (tap baris akun) ---
    if (accToRename != null) {
        AlertDialog(
            onDismissRequest = { accToRename = null },
            containerColor = surfaceColor,
            title = { Text(stringResource(R.string.set_rename_account), color = textColor, fontWeight = FontWeight.Bold) },
            text = { OutlinedTextField(value = accRenameInput, onValueChange = { accRenameInput = it }, label = { Text(stringResource(R.string.set_account_name), color = colors.inkSecondary) }, textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor), shape = RoundedCornerShape(12.dp), singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.brand)) },
            confirmButton = {
                TextButton(onClick = {
                    val target = accToRename!!
                    val clean = accRenameInput.trim()
                    when {
                        clean.isEmpty() -> Toast.makeText(context, context.getString(R.string.set_acc_name_empty), Toast.LENGTH_SHORT).show()

                        !viewModel.renameAccount(target, clean) -> Toast.makeText(context, context.getString(R.string.set_acc_name_exists), Toast.LENGTH_SHORT).show()

                        else -> {
                            Toast.makeText(context, context.getString(R.string.set_acc_saved), Toast.LENGTH_SHORT).show()
                            accToRename = null
                        }
                    }
                }) { Text(stringResource(R.string.btn_save), color = colors.brand, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { accToRename = null }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
        )
    }

    // --- Kelola Akun: hapus (pesan sesuai hasil) ---
    if (accToDelete != null) {
        val target = accToDelete!!
        AlertDialog(
            onDismissRequest = { accToDelete = null },
            containerColor = surfaceColor,
            title = { Text(stringResource(R.string.set_delete_account_title), color = textColor, fontWeight = FontWeight.Bold) },
            text = { Text(context.getString(R.string.set_delete_account_msg, target.name), color = textColor) },
            confirmButton = {
                TextButton(onClick = {
                    accToDelete = null
                    scope.launch {
                        when (viewModel.deleteAccount(target.id)) {
                            MainViewModel.DeleteAccountResult.SUCCESS -> Toast.makeText(context, context.getString(R.string.set_acc_deleted), Toast.LENGTH_SHORT).show()
                            MainViewModel.DeleteAccountResult.HAS_BALANCE -> Toast.makeText(context, context.getString(R.string.set_acc_has_balance, formatMoney(context, target.balance)), Toast.LENGTH_LONG).show()
                            MainViewModel.DeleteAccountResult.HAS_TRANSACTIONS -> Toast.makeText(context, context.getString(R.string.set_acc_has_tx), Toast.LENGTH_LONG).show()
                        }
                    }
                }) { Text(stringResource(R.string.btn_delete), fontWeight = FontWeight.Bold, color = colors.expense) }
            },
            dismissButton = { TextButton(onClick = { accToDelete = null }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
        )
    }

    // --- Kelola Toko: rename ---
    if (storeToRename != null) {
        AlertDialog(
            onDismissRequest = { storeToRename = null },
            containerColor = surfaceColor,
            title = { Text(stringResource(R.string.set_store_rename), color = textColor, fontWeight = FontWeight.Bold) },
            text = { OutlinedTextField(value = storeRenameInput, onValueChange = { storeRenameInput = it }, label = { Text(stringResource(R.string.home_store_hint), color = colors.inkSecondary) }, textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor), shape = RoundedCornerShape(12.dp), singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.brand)) },
            confirmButton = {
                TextButton(onClick = {
                    val clean = storeRenameInput.trim()
                    if (clean.isNotEmpty() && clean != storeToRename) viewModel.renameStore(storeToRename!!, clean)
                    storeToRename = null
                    refreshStoreCounts()
                }) { Text(stringResource(R.string.btn_save), color = colors.brand, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { storeToRename = null }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
        )
    }

    // --- Kelola Toko: hapus ---
    if (storeToDeleteSt != null) {
        AlertDialog(
            onDismissRequest = { storeToDeleteSt = null },
            containerColor = surfaceColor,
            title = { Text(stringResource(R.string.set_store_delete_title), color = textColor, fontWeight = FontWeight.Bold) },
            text = { Text(context.getString(R.string.set_store_delete_msg, storeToDeleteSt!!), color = textColor) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearStore(storeToDeleteSt!!)
                    storeToDeleteSt = null
                    refreshStoreCounts()
                }) { Text(stringResource(R.string.btn_delete), fontWeight = FontWeight.Bold, color = colors.expense) }
            },
            dismissButton = { TextButton(onClick = { storeToDeleteSt = null }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
        )
    }

    if (catToDelete != null) {
        AlertDialog(
            onDismissRequest = { catToDelete = null },
            containerColor = surfaceColor,
            title = { Text(stringResource(R.string.set_delete_category), color = textColor, fontWeight = FontWeight.Bold) },
            text = { Text(context.getString(R.string.set_delete_category_confirm, catToDelete!!.name), color = textColor) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteCategory(catToDelete!!)
                    catToDelete = null
                }) { Text(stringResource(R.string.btn_delete_caps), color = colors.expense, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { catToDelete = null }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
        )
    }

    if (showEditCatDialog != null) {
        EditCategoryDialog(category = showEditCatDialog!!, isNew = false, onDismiss = { showEditCatDialog = null }, onUpdate = { updated -> viewModel.addCategory(updated) })
    }
    if (showAddCatDialog) {
        val newType = if (selectedTab == 0) "Pengeluaran" else "Pemasukan"
        EditCategoryDialog(category = CategoryConfig(name = "", type = newType, tags = listOf()), isNew = true, onDismiss = { showAddCatDialog = false }, onUpdate = { newCat -> viewModel.addCategory(newCat) })
    }

    if (showBackupPwDialog) {
        var pw1 by remember { mutableStateOf("") }
        var pw2 by remember { mutableStateOf("") }
        var err by remember { mutableStateOf("") }
        var pwVisible by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showBackupPwDialog = false },
            containerColor = surfaceColor,
            title = { Text(stringResource(R.string.set_password_backup), color = textColor, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(stringResource(R.string.set_password_hint), style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = pw1, onValueChange = {
                            pw1 = it
                            err = ""
                        }, label = { Text(stringResource(R.string.set_password), color = colors.inkSecondary) }, textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(), singleLine = true,
                        visualTransformation = if (pwVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = { IconButton(onClick = { pwVisible = !pwVisible }) { Icon(if (pwVisible) PhosphorIcons.VisibilityOff else PhosphorIcons.Visibility, contentDescription = null, tint = colors.inkSecondary) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.brand)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = pw2, onValueChange = {
                            pw2 = it
                            err = ""
                        }, label = { Text(stringResource(R.string.set_password_repeat), color = colors.inkSecondary) }, textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(), singleLine = true,
                        visualTransformation = if (pwVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = { IconButton(onClick = { pwVisible = !pwVisible }) { Icon(if (pwVisible) PhosphorIcons.VisibilityOff else PhosphorIcons.Visibility, contentDescription = null, tint = colors.inkSecondary) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.brand)
                    )
                    if (BackupPasswordPolicy.isAcceptable(pw1) && BackupPasswordPolicy.isWeak(pw1)) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            stringResource(R.string.set_pw_weak),
                            color = colors.expense,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    if (err.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(err, color = colors.expense, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    when {
                        !BackupPasswordPolicy.isAcceptable(pw1) -> err = context.getString(R.string.set_pw_min)

                        pw1 != pw2 -> err = context.getString(R.string.set_pw_mismatch)

                        else -> {
                            pendingBackupPassword = pw1
                            showBackupPwDialog = false
                            safeLaunch { backupLauncher.launch("Layzeefin_Backup_${System.currentTimeMillis()}.lzenc") }
                        }
                    }
                }) { Text(stringResource(R.string.set_encrypt_save), fontWeight = FontWeight.Bold, color = colors.brand) }
            },
            dismissButton = { TextButton(onClick = { showBackupPwDialog = false }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
        )
    }

    if (showRestorePwDialog) {
        var pw by remember { mutableStateOf("") }
        var err by remember { mutableStateOf("") }
        var pwVisible by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = {
                showRestorePwDialog = false
                pendingRestoreBytes = null
            },
            containerColor = surfaceColor,
            title = { Text(stringResource(R.string.set_open_encrypted), color = textColor, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(stringResource(R.string.set_password_enter), style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = pw, onValueChange = {
                            pw = it
                            err = ""
                        }, label = { Text(stringResource(R.string.set_password), color = colors.inkSecondary) }, textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(), singleLine = true,
                        visualTransformation = if (pwVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = { IconButton(onClick = { pwVisible = !pwVisible }) { Icon(if (pwVisible) PhosphorIcons.VisibilityOff else PhosphorIcons.Visibility, contentDescription = null, tint = colors.inkSecondary) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.brand)
                    )
                    if (err.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(err, color = colors.expense, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val bytes = pendingRestoreBytes
                    if (bytes == null) {
                        showRestorePwDialog = false
                        return@TextButton
                    }
                    if (pw.isEmpty()) {
                        err = context.getString(R.string.set_pw_empty)
                        return@TextButton
                    }
                    // File terlalu pendek untuk jadi backup terenkripsi yang sah ->
                    // rusak, bukan password salah.
                    if (bytes.size < CryptoUtils.MIN_ENCRYPTED_SIZE) {
                        err = formatErrorText
                        return@TextButton
                    }
                    showRestorePwDialog = false
                    backupWorking = true
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val json = CryptoUtils.decrypt(bytes, pw)
                            withContext(Dispatchers.Main) {
                                backupWorking = false
                                pendingRestoreBytes = null
                                pendingRestoreJson = json
                                showRestoreConfirmDialog = true
                            }
                        } catch (e: AEADBadTagException) {
                            Log.w("SettingsScreen", "Dekripsi backup gagal: password salah", e)
                            withContext(Dispatchers.Main) {
                                backupWorking = false
                                pendingRestoreBytes = null
                                Toast.makeText(context, pwWrongText, Toast.LENGTH_LONG).show()
                            }
                        } catch (e: Exception) {
                            Log.e("SettingsScreen", "Dekripsi backup gagal", e)
                            withContext(Dispatchers.Main) {
                                backupWorking = false
                                pendingRestoreBytes = null
                                Toast.makeText(
                                    context,
                                    formatErrorText,
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                }) { Text(stringResource(R.string.set_open_restore), fontWeight = FontWeight.Bold, color = colors.brand) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showRestorePwDialog = false
                    pendingRestoreBytes = null
                }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) }
            }
        )
    }

    if (showPlainRestoreWarning) {
        AlertDialog(
            onDismissRequest = {
                showPlainRestoreWarning = false
                pendingPlainRestoreJson = null
            },
            containerColor = surfaceColor,
            title = {
                Text(
                    stringResource(R.string.set_restore_plain_title),
                    color = textColor,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    stringResource(R.string.set_restore_plain_warn),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val json = pendingPlainRestoreJson
                    showPlainRestoreWarning = false
                    pendingPlainRestoreJson = null
                    if (json != null) doRestoreJson(json)
                }) { Text(stringResource(R.string.set_restore_anyway), fontWeight = FontWeight.Bold, color = colors.expense) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showPlainRestoreWarning = false
                    pendingPlainRestoreJson = null
                }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) }
            }
        )
    }

    // Konfirmasi restore: data saat ini akan diganti total; snapshot pengaman
    // sudah disimpan otomatis dan bisa dikembalikan lewat Undo restore terakhir.
    if (showRestoreConfirmDialog) {
        AlertDialog(
            onDismissRequest = {
                showRestoreConfirmDialog = false
                pendingRestoreJson = null
            },
            containerColor = surfaceColor,
            title = {
                Text(
                    stringResource(R.string.set_restore_confirm_title),
                    color = textColor,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    stringResource(R.string.set_restore_confirm_text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val json = pendingRestoreJson
                    showRestoreConfirmDialog = false
                    pendingRestoreJson = null
                    if (json != null) doRestoreJson(json)
                }) {
                    Text(
                        stringResource(R.string.set_restore_confirm),
                        fontWeight = FontWeight.Bold,
                        color = colors.expense
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showRestoreConfirmDialog = false
                    pendingRestoreJson = null
                }) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) }
            }
        )
    }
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
    // Drag & drop urutan subkategori
    var draggingTagId by remember { mutableStateOf<String?>(null) }
    var tagDragOffsetY by remember { mutableFloatStateOf(0f) }
    var tagItemHeightPx by remember { mutableIntStateOf(0) }
    val tagScrollState = rememberScrollState()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = surfaceColor,
        title = { Text(if (isNew) stringResource(R.string.set_add_category) else stringResource(R.string.set_edit_category), color = textColor, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(tagScrollState, enabled = draggingTagId == null)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.set_category_name), color = colors.inkSecondary) }, textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor), shape = RoundedCornerShape(12.dp), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.brand))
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
                    pickerOptions.chunked(6).forEach { rowItems ->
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
                tags.forEach { tag ->
                    key(tag.id) {
                        val isDragging = draggingTagId == tag.id
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                                .onSizeChanged { if (it.height > 0) tagItemHeightPx = it.height }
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
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            tagDragOffsetY += dragAmount.y
                                            val from = tags.indexOfFirst { it.id == draggingTagId }
                                            if (from != -1 && tagItemHeightPx > 0) {
                                                val to = (from + (tagDragOffsetY / tagItemHeightPx).roundToInt()).coerceIn(0, tags.size - 1)
                                                if (to != from) {
                                                    tags.add(to, tags.removeAt(from))
                                                    tagDragOffsetY -= (to - from) * tagItemHeightPx
                                                }
                                            }
                                        },
                                        onDragEnd = {
                                            draggingTagId = null
                                            tagDragOffsetY = 0f
                                        },
                                        onDragCancel = {
                                            draggingTagId = null
                                            tagDragOffsetY = 0f
                                        }
                                    )
                                }
                            )
                            Text(tag.name, modifier = Modifier.weight(1f).padding(start = 4.dp), color = textColor)
                            IconButton(onClick = { tags.remove(tag) }) { Icon(PhosphorIcons.Close, null, tint = colors.expense) }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = newTag, onValueChange = { newTag = it }, label = { Text(stringResource(R.string.set_new_tag), color = colors.inkSecondary) }, textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor), shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.brand))
                    IconButton(onClick = {
                        if (newTag.isNotBlank()) {
                            tags.add(Tag(name = newTag))
                            newTag = ""
                        }
                    }) { Icon(PhosphorIcons.Add, null, tint = colors.brand) }
                }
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
