package com.layzee.finance.ui.settings
import android.content.Context
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.layzee.finance.BackupPasswordPolicy
import com.layzee.finance.CryptoUtils
import com.layzee.finance.LockState
import com.layzee.finance.MainViewModel
import com.layzee.finance.R
import com.layzee.finance.RestoreSnapshot
import com.layzee.finance.SettingsAuth
import com.layzee.finance.generatePdf
import com.layzee.finance.generateXlsx
import com.layzee.finance.readCappedBytes
import com.layzee.finance.restartApp
import com.layzee.finance.shareFile
import com.layzee.finance.ui.icons.PhosphorIcons
import com.layzee.finance.ui.theme.layzeeColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import javax.crypto.AEADBadTagException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val XLSX_MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
private const val PDF_MIME = "application/pdf"

/** Layar Data & Backup: ekspor, backup/restore terenkripsi, undo restore, reset data. */
@Composable
fun SettingsDataScreen(
    viewModel: MainViewModel,
    gateSensitive: (() -> Unit) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var showBackupPwDialog by remember { mutableStateOf(false) }
    var showRestorePwDialog by remember { mutableStateOf(false) }
    var pendingRestoreBytes by remember { mutableStateOf<ByteArray?>(null) }
    var showPlainRestoreWarning by remember { mutableStateOf(false) }
    var pendingPlainRestoreJson by remember { mutableStateOf<String?>(null) }
    var pendingBackupPassword by remember { mutableStateOf("") }
    var showRestoreConfirmDialog by remember { mutableStateOf(false) }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }
    var snapshotAvailable by remember { mutableStateOf(RestoreSnapshot.hasSnapshot(context)) }
    var backupWorking by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var resetWorking by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var exportFileName by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    var credentialsVersion by remember { mutableIntStateOf(0) }
    val backupLauncher = rememberBackupLauncher(
        viewModel = viewModel,
        getPassword = { pendingBackupPassword },
        clearPassword = { pendingBackupPassword = "" },
        setWorking = { backupWorking = it },
        onManualBackupSuccess = { pw, uri ->
            rememberManualBackupCredentials(context, pw, uri)
            scope.launch { credentialsVersion++ }
        }
    )
    val restoreLauncher = rememberRestoreLauncher(
        setWorking = { backupWorking = it },
        onEncryptedBytes = { bytes ->
            pendingRestoreBytes = bytes
            showRestorePwDialog = true
        },
        onPlainJson = { json ->
            pendingPlainRestoreJson = json
            showPlainRestoreWarning = true
        }
    )
    val saveXlsxLauncher = rememberSaveExportLauncher(XLSX_MIME) { exportFileName }
    val savePdfLauncher = rememberSaveExportLauncher(PDF_MIME) { exportFileName }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp)) {
        SettingsSubHeader(stringResource(R.string.set_menu_data_backup), onBack)
        DataCard(
            snapshotAvailable = snapshotAvailable,
            actions = DataCardActions(
                onExportClick = { showExportDialog = true },
                onBackupClick = { showBackupPwDialog = true },
                // Picker restore hanya menampilkan file backup: .lzenc dibuat
                // aplikasi sebagai application/octet-stream, JSON polos untuk
                // backup plaintext. Bukan */* (semua file ikut muncul).
                onRestoreClick = {
                    gateSensitive {
                        safeLaunch(context) {
                            restoreLauncher.launch(
                                arrayOf("application/octet-stream", "application/json")
                            )
                        }
                    }
                },
                onUndoClick = {
                    gateSensitive {
                        undoRestore(
                            context = context,
                            onJsonReady = { json ->
                                pendingRestoreJson = json
                                showRestoreConfirmDialog = true
                            },
                            onNoSnapshot = { snapshotAvailable = false }
                        )
                    }
                },
                onResetDataClick = { gateSensitive { showResetDialog = true } }
            )
        )
        AutoBackupSection(
            backupWorking = backupWorking,
            onWorkingChange = { backupWorking = it },
            credentialsVersion = credentialsVersion,
            onRequestManualBackup = { showBackupPwDialog = true }
        )
    }
    if (backupWorking) {
        WorkingOverlay(color = MaterialTheme.layzeeColors.brand)
    }
    if (resetWorking) {
        WorkingOverlay(color = MaterialTheme.layzeeColors.expense)
    }
    if (showResetDialog) {
        ResetDataDialog(
            viewModel = viewModel,
            onWorkingChange = { resetWorking = it },
            onDismiss = { showResetDialog = false }
        )
    }
    if (showExportDialog) {
        ExportDialog(
            viewModel = viewModel,
            onFileReady = { file, isPdf, toShare ->
                exportFileName = file.name
                showExportDialog = false
                val mime = if (isPdf) PDF_MIME else XLSX_MIME
                if (toShare) {
                    shareFile(context, file, mime)
                } else {
                    (if (isPdf) savePdfLauncher else saveXlsxLauncher).launch(file.name)
                }
            },
            onDismiss = { showExportDialog = false }
        )
    }
    if (showBackupPwDialog) {
        BackupPasswordDialog(
            onPasswordConfirmed = { pw ->
                pendingBackupPassword = pw
                showBackupPwDialog = false
                safeLaunch(context) { backupLauncher.launch("Layzeefin_Backup_${System.currentTimeMillis()}.lzenc") }
            },
            onDismiss = { showBackupPwDialog = false }
        )
    }
    if (showRestorePwDialog) {
        RestorePasswordDialog(
            pendingBytes = pendingRestoreBytes,
            onDecrypted = { json ->
                pendingRestoreBytes = null
                pendingRestoreJson = json
                showRestoreConfirmDialog = true
            },
            onWorkingChange = { backupWorking = it },
            onDismiss = {
                showRestorePwDialog = false
                pendingRestoreBytes = null
            }
        )
    }
    if (showPlainRestoreWarning) {
        PlainRestoreWarningDialog(
            onConfirm = {
                val json = pendingPlainRestoreJson
                showPlainRestoreWarning = false
                pendingPlainRestoreJson = null
                if (json != null) {
                    doRestoreJson(context, viewModel, json) { backupWorking = it }
                }
            },
            onDismiss = {
                showPlainRestoreWarning = false
                pendingPlainRestoreJson = null
            }
        )
    }
    if (showRestoreConfirmDialog) {
        RestoreConfirmDialog(
            onConfirm = {
                val json = pendingRestoreJson
                showRestoreConfirmDialog = false
                pendingRestoreJson = null
                if (json != null) {
                    doRestoreJson(context, viewModel, json) { backupWorking = it }
                }
            },
            onDismiss = {
                showRestoreConfirmDialog = false
                pendingRestoreJson = null
            }
        )
    }
}

@Composable
private fun WorkingOverlay(color: androidx.compose.ui.graphics.Color) {
    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = color)
    }
}

/** Restore dari JSON — jalan di IO, hasil via callback (tidak ada lagi toast sukses prematur). */
private fun doRestoreJson(
    context: Context,
    viewModel: MainViewModel,
    jsonString: String,
    setWorking: (Boolean) -> Unit
) {
    setWorking(true)
    viewModel.restoreFromBackupData(jsonString) { ok ->
        setWorking(false)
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

/** Undo restore terakhir: muat snapshot pengaman, atau bersihkan bila sudah tidak ada. */
private fun undoRestore(context: Context, onJsonReady: (String) -> Unit, onNoSnapshot: () -> Unit) {
    val json = RestoreSnapshot.loadJson(context)
    if (json == null) {
        RestoreSnapshot.clear(context)
        onNoSnapshot()
        Toast.makeText(context, context.getString(R.string.msg_restore_failed), Toast.LENGTH_LONG).show()
    } else {
        onJsonReady(json)
    }
}

@Composable
private fun rememberBackupLauncher(
    viewModel: MainViewModel,
    getPassword: () -> String,
    clearPassword: () -> Unit,
    setWorking: (Boolean) -> Unit,
    onManualBackupSuccess: (String, Uri) -> Unit
): ManagedActivityResultLauncher<String, Uri?> {
    val context = LocalContext.current
    return rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        uri?.let {
            val pw = getPassword()
            clearPassword()
            setWorking(true)
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val encrypted = CryptoUtils.encrypt(viewModel.generateBackupData(), pw)
                    context.contentResolver.openOutputStream(it)?.use { out -> out.write(encrypted) }
                        ?: throw Exception("Tidak bisa membuka file tujuan")
                    // Kait rencana 20 §4.3: backup manual yang berhasil menyimpan password
                    // + folder untuk ketukan Backup Cepat berikut (best-effort, tidak pernah
                    // menggagalkan backup manual yang sudah selesai).
                    onManualBackupSuccess(pw, it)
                    withContext(Dispatchers.Main) { Toast.makeText(context, context.getString(R.string.set_backup_success), Toast.LENGTH_SHORT).show() }
                } catch (e: Exception) {
                    Log.e("SettingsScreen", "Backup gagal", e)
                    withContext(Dispatchers.Main) { Toast.makeText(context, context.getString(R.string.msg_backup_failed), Toast.LENGTH_LONG).show() }
                } finally {
                    withContext(Dispatchers.Main) { setWorking(false) }
                }
            }
        } ?: run { clearPassword() }
    }
}

@Composable
private fun rememberRestoreLauncher(
    setWorking: (Boolean) -> Unit,
    onEncryptedBytes: (ByteArray) -> Unit,
    onPlainJson: (String) -> Unit
): ManagedActivityResultLauncher<Array<String>, Uri?> {
    val context = LocalContext.current
    return rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            setWorking(true)
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val stream = context.contentResolver.openInputStream(it)
                        ?: throw Exception("Tidak bisa membaca file")
                    val bytes = stream.use { input -> readCappedBytes(input) }
                    if (bytes == null) {
                        withContext(Dispatchers.Main) {
                            setWorking(false)
                            Toast.makeText(
                                context,
                                context.getString(R.string.set_restore_too_large),
                                Toast.LENGTH_LONG
                            ).show()
                        }
                        return@launch
                    }
                    withContext(Dispatchers.Main) {
                        setWorking(false)
                        if (CryptoUtils.isEncryptedBackup(bytes)) {
                            onEncryptedBytes(bytes)
                        } else {
                            // Kompatibel mundur: backup JSON lama (tanpa enkripsi).
                            // Tidak lagi langsung di-restore: peringatan keras dulu.
                            onPlainJson(String(bytes, Charsets.UTF_8))
                        }
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        setWorking(false)
                        Log.e("SettingsScreen", "Restore gagal", e)
                        Toast.makeText(context, context.getString(R.string.msg_restore_failed), Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberSaveExportLauncher(
    mime: String,
    getExportFileName: () -> String
): ManagedActivityResultLauncher<String, Uri?> {
    val context = LocalContext.current
    return rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mime)) { uri ->
        uri?.let {
            try {
                val tempFile = File(context.cacheDir, getExportFileName())
                context.contentResolver.openOutputStream(it)?.use { outputStream -> tempFile.inputStream().use { inputStream -> inputStream.copyTo(outputStream) } }
                tempFile.delete()
                Toast.makeText(context, context.getString(R.string.xlsx_saved), Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Log.e("SettingsScreen", "Simpan xlsx gagal", e)
                Toast.makeText(context, context.getString(R.string.xlsx_failed), Toast.LENGTH_LONG).show()
            }
        }
    }
}

/** Aksi-aksi kartu Data & Backup (dipakai sebagai satu parameter). */
private data class DataCardActions(
    val onExportClick: () -> Unit,
    val onBackupClick: () -> Unit,
    val onRestoreClick: () -> Unit,
    val onUndoClick: () -> Unit,
    val onResetDataClick: () -> Unit
)

@Composable
private fun DataCard(
    snapshotAvailable: Boolean,
    actions: DataCardActions
) {
    val colors = MaterialTheme.layzeeColors
    val surfaceColor = colors.surface
    SectionHeader(stringResource(R.string.set_section_data))
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(0.dp), colors = CardDefaults.cardColors(containerColor = surfaceColor)) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            SettingNavRow(icon = PhosphorIcons.Description, title = stringResource(R.string.set_export_data), subtitle = ".xlsx / .pdf", onClick = actions.onExportClick)
            HorizontalDivider(color = colors.border.copy(alpha = 0.5f))
            SettingNavRow(icon = PhosphorIcons.Backup, title = stringResource(R.string.set_backup), subtitle = stringResource(R.string.set_encrypted_info), onClick = actions.onBackupClick)
            HorizontalDivider(color = colors.border.copy(alpha = 0.5f))
            SettingNavRow(icon = PhosphorIcons.Restore, title = stringResource(R.string.set_restore), subtitle = stringResource(R.string.set_restore_info), onClick = actions.onRestoreClick)
            HorizontalDivider(color = colors.border.copy(alpha = 0.5f))
            // Undo restore terakhir — hanya bila snapshot pengaman tersedia.
            if (snapshotAvailable) {
                SettingNavRow(
                    icon = PhosphorIcons.Restore,
                    title = stringResource(R.string.set_restore_undo),
                    subtitle = stringResource(R.string.set_restore_undo_info),
                    onClick = actions.onUndoClick
                )
                HorizontalDivider(color = colors.border.copy(alpha = 0.5f))
            }
            // RESET DATA — zona merah (lewat gate PIN/sidik jari dulu)
            Row(
                modifier = Modifier.fillMaxWidth().clickable(onClick = actions.onResetDataClick).padding(vertical = 10.dp),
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
}

/** RESET DATA: warning + ketik frasa konfirmasi (tombol merah aktif hanya jika cocok). */
@Composable
private fun ResetDataDialog(
    viewModel: MainViewModel,
    onWorkingChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.layzeeColors
    val surfaceColor = colors.surface
    val textColor = colors.ink
    var resetInput by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val phraseOk = resetInput.trim() == stringResource(R.string.reset_confirm)
    AlertDialog(
        onDismissRequest = onDismiss,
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
                OutlinedTextField(
                    value = resetInput,
                    onValueChange = { resetInput = it },
                    label = { Text(stringResource(R.string.reset_type_hint), color = colors.inkSecondary) },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.expense)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    onWorkingChange(true)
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
                        onWorkingChange(false)
                    }
                },
                enabled = phraseOk
            ) { Text(stringResource(R.string.reset_confirm), fontWeight = FontWeight.Bold, color = if (phraseOk) colors.expense else colors.inkSecondary) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
    )
}

/** Pilihan ekspor: tahun/bulan tertentu atau semua transaksi, format Excel/PDF. */
private data class ExportSpec(
    val year: Int,
    val month: Int,
    val all: Boolean,
    val pdf: Boolean
)

/** Bangun file ekspor (.xlsx/.pdf) di IO. null bila gagal (toast sudah tampil). */
private suspend fun buildExportFile(
    context: Context,
    viewModel: MainViewModel,
    spec: ExportSpec
): File? = try {
    val txs = viewModel.getAllTransactionsOnce()
    val m = if (spec.all) null else spec.year to spec.month
    withContext(Dispatchers.IO) {
        if (spec.pdf) {
            generatePdf(context, txs, viewModel.savings.toList(), viewModel.debts.toList(), m, viewModel.accounts.toList())
        } else {
            generateXlsx(context, txs, viewModel.savings.toList(), viewModel.debts.toList(), m, viewModel.accounts.toList())
        }
    }
} catch (e: Exception) {
    Log.e("SettingsScreen", "Export gagal", e)
    Toast.makeText(context, context.getString(R.string.xlsx_failed), Toast.LENGTH_LONG).show()
    null
}

/** Dialog ekspor: format Excel/PDF + bulan tertentu atau semua transaksi. */
@Composable
private fun ExportDialog(
    viewModel: MainViewModel,
    onFileReady: (File, Boolean, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.layzeeColors
    val surfaceColor = colors.surface
    val textColor = colors.ink
    val scope = rememberCoroutineScope()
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
            val file = buildExportFile(context, viewModel, ExportSpec(expYear, expMonth, expAll, expPdf))
            if (file != null) onFileReady(file, expPdf, toShare)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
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
                ExportMonthRow(expAll = expAll, monthName = monthName, onMonthChange = { y, m ->
                    expYear = y
                    expMonth = m
                }, onSelectMonth = { expAll = false })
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
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
    )
}

/** Baris pilih bulan tertentu di dialog ekspor (dengan tombol bulan sebelum/sesudah). */
@Composable
private fun ExportMonthRow(
    expAll: Boolean,
    monthName: String,
    onMonthChange: (Int, Int) -> Unit,
    onSelectMonth: () -> Unit
) {
    val colors = MaterialTheme.layzeeColors
    val textColor = colors.ink
    Row(modifier = Modifier.fillMaxWidth().background(if (!expAll) colors.brand.copy(alpha = 0.12f) else Color.Transparent, RoundedCornerShape(12.dp)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = !expAll, onClick = onSelectMonth, colors = RadioButtonDefaults.colors(selectedColor = colors.brand))
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.xlsx_this_month), color = textColor, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    val c = Calendar.getInstance().apply {
                        set(Calendar.getInstance().get(Calendar.YEAR), Calendar.getInstance().get(Calendar.MONTH), 1)
                        add(Calendar.MONTH, -1)
                    }
                    onMonthChange(c.get(Calendar.YEAR), c.get(Calendar.MONTH))
                }, enabled = !expAll, modifier = Modifier.size(32.dp)) { Icon(PhosphorIcons.ChevronLeft, null, tint = colors.inkSecondary) }
                Text(monthName, color = textColor, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                IconButton(onClick = {
                    val c = Calendar.getInstance().apply {
                        set(Calendar.getInstance().get(Calendar.YEAR), Calendar.getInstance().get(Calendar.MONTH), 1)
                        add(Calendar.MONTH, 1)
                    }
                    onMonthChange(c.get(Calendar.YEAR), c.get(Calendar.MONTH))
                }, enabled = !expAll, modifier = Modifier.size(32.dp)) { Icon(PhosphorIcons.ChevronRight, null, tint = colors.inkSecondary) }
            }
        }
    }
}

/**
 * Dialog password backup (minta 2x). Dipakai ulang lewat callback
 * [onPasswordConfirmed]: alur manual meneruskan "luncurkan CreateDocument",
 * baris ganti password nanti meneruskan "simpan terenkripsi".
 */
@Composable
fun BackupPasswordDialog(
    onPasswordConfirmed: (String) -> Unit,
    onDismiss: () -> Unit,
    note: String? = null
) {
    val context = LocalContext.current
    val colors = MaterialTheme.layzeeColors
    val surfaceColor = colors.surface
    val textColor = colors.ink
    var pw1 by remember { mutableStateOf("") }
    var pw2 by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    var pwVisible by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = surfaceColor,
        title = { Text(stringResource(R.string.set_password_backup), color = textColor, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                BackupPasswordIntro(note = note)
                Spacer(modifier = Modifier.height(12.dp))
                BackupPasswordField(
                    value = pw1,
                    onValueChange = {
                        pw1 = it
                        err = ""
                    },
                    label = stringResource(R.string.set_password),
                    visible = pwVisible,
                    onVisibilityToggle = { pwVisible = !pwVisible }
                )
                Spacer(modifier = Modifier.height(8.dp))
                BackupPasswordField(
                    value = pw2,
                    onValueChange = {
                        pw2 = it
                        err = ""
                    },
                    label = stringResource(R.string.set_password_repeat),
                    visible = pwVisible,
                    onVisibilityToggle = { pwVisible = !pwVisible }
                )
                BackupPasswordFeedback(pw1 = pw1, err = err)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    !BackupPasswordPolicy.isAcceptable(pw1) -> err = context.getString(R.string.set_pw_min)
                    pw1 != pw2 -> err = context.getString(R.string.set_pw_mismatch)
                    else -> onPasswordConfirmed(pw1)
                }
            }) { Text(stringResource(R.string.set_encrypt_save), fontWeight = FontWeight.Bold, color = colors.brand) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
    )
}

/** Dialog password restore: dekripsi file terenkripsi di IO, hasil via callback. */
@Composable
private fun RestorePasswordDialog(
    pendingBytes: ByteArray?,
    onDecrypted: (String) -> Unit,
    onWorkingChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.layzeeColors
    val surfaceColor = colors.surface
    val textColor = colors.ink
    var pw by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    var pwVisible by remember { mutableStateOf(false) }
    val pwWrongText = stringResource(R.string.set_pw_wrong)
    val formatErrorText = stringResource(R.string.set_restore_format_error)
    AlertDialog(
        onDismissRequest = onDismiss,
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
                val bytes = pendingBytes
                if (bytes == null) {
                    onDismiss()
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
                onDismiss()
                onWorkingChange(true)
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val json = CryptoUtils.decrypt(bytes, pw)
                        withContext(Dispatchers.Main) {
                            onWorkingChange(false)
                            onDecrypted(json)
                        }
                    } catch (e: AEADBadTagException) {
                        Log.w("SettingsScreen", "Dekripsi backup gagal: password salah", e)
                        withContext(Dispatchers.Main) {
                            onWorkingChange(false)
                            Toast.makeText(context, pwWrongText, Toast.LENGTH_LONG).show()
                        }
                    } catch (e: Exception) {
                        Log.e("SettingsScreen", "Dekripsi backup gagal", e)
                        withContext(Dispatchers.Main) {
                            onWorkingChange(false)
                            Toast.makeText(context, formatErrorText, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }) { Text(stringResource(R.string.set_open_restore), fontWeight = FontWeight.Bold, color = colors.brand) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
    )
}

/** Peringatan keras sebelum restore file plaintext (tanpa enkripsi). */
@Composable
private fun PlainRestoreWarningDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val colors = MaterialTheme.layzeeColors
    val surfaceColor = colors.surface
    val textColor = colors.ink
    AlertDialog(
        onDismissRequest = onDismiss,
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
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.set_restore_anyway), fontWeight = FontWeight.Bold, color = colors.expense) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
    )
}

/** Konfirmasi restore: data saat ini akan diganti total; snapshot pengaman sudah disimpan. */
@Composable
private fun RestoreConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val colors = MaterialTheme.layzeeColors
    val surfaceColor = colors.surface
    val textColor = colors.ink
    AlertDialog(
        onDismissRequest = onDismiss,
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
            TextButton(onClick = onConfirm) {
                Text(
                    stringResource(R.string.set_restore_confirm),
                    fontWeight = FontWeight.Bold,
                    color = colors.expense
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) } }
    )
}
