package com.layzee.finance.ui.settings

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.layzee.finance.AutoBackupPasswordStore
import com.layzee.finance.AutoBackupPrefs
import com.layzee.finance.AutoBackupRunner
import com.layzee.finance.AutoBackupScheduler
import com.layzee.finance.AutoBackupStatus
import com.layzee.finance.BackupWriteOutcome
import com.layzee.finance.QuickBackupAction
import com.layzee.finance.R
import com.layzee.finance.decideQuickBackupAction
import com.layzee.finance.deriveFolderTreeUri
import com.layzee.finance.folderDisplayName
import com.layzee.finance.stringRes
import com.layzee.finance.ui.icons.PhosphorIcons
import com.layzee.finance.ui.theme.layzeeColors
import java.io.IOException
import java.security.GeneralSecurityException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Keadaan password tersimpan untuk UI: ada / belum ada / tidak bisa dibaca lagi. */
private enum class SavedPasswordState { SAVED, NOT_SAVED, UNREADABLE }

/** Tujuan pemilihan folder dari pemilih SAF. */
private enum class FolderPickPurpose { NONE, AUTO, QUICK_CHANGE, QUICK_WRITE }

/** Tujuan dialog password tersimpan: setup auto backup atau ganti password. */
private enum class PasswordDialogPurpose { AUTO_SETUP, CHANGE_PASSWORD }

/**
 * Tangkap hanya kegagalan Keystore/prefs yang realistis dari penyimpanan
 * password; galat pemrograman dibiarkan naik supaya terlihat.
 */
private inline fun <T> catchingPasswordStore(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: GeneralSecurityException) {
    Log.w("SettingsScreen", "Penyimpanan password auto backup gagal", e)
    Result.failure(e)
} catch (e: IOException) {
    Log.w("SettingsScreen", "Penyimpanan password auto backup gagal", e)
    Result.failure(e)
} catch (e: SecurityException) {
    Log.w("SettingsScreen", "Penyimpanan password auto backup gagal", e)
    Result.failure(e)
} catch (e: IllegalStateException) {
    Log.w("SettingsScreen", "Penyimpanan password auto backup gagal", e)
    Result.failure(e)
}

/** Baca keadaan password tersimpan; UNREADABLE bila Keystore tidak bisa membukanya. */
private fun loadPasswordState(context: Context): SavedPasswordState {
    val result = catchingPasswordStore { AutoBackupPasswordStore.create(context).load() }
    return when {
        result.isFailure -> SavedPasswordState.UNREADABLE
        result.getOrNull() == null -> SavedPasswordState.NOT_SAVED
        else -> SavedPasswordState.SAVED
    }
}

/**
 * Kait rencana 20 §4.3: backup manual yang berhasil menyimpan password-nya (terenkripsi)
 * + folder asalnya (best-effort) supaya ketukan Backup Cepat berikut langsung menulis.
 */
internal fun rememberManualBackupCredentials(context: Context, password: String, documentUri: Uri) {
    catchingPasswordStore { AutoBackupPasswordStore.create(context).save(password) }
    val treeUri = deriveFolderTreeUri(documentUri) ?: return
    try {
        context.contentResolver.takePersistableUriPermission(
            treeUri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        )
    } catch (e: SecurityException) {
        // Izin folder turunan ini tidak selalu diberikan Android. Kalau
        // ditolak, JANGAN timpa folder auto backup yang sudah berizin,
        // nanti auto backup gagal menulis dan pengguna harus pilih ulang.
        Log.w("SettingsScreen", "Izin folder manual backup ditolak", e)
        return
    }
    AutoBackupPrefs.saveFolderUri(context, treeUri.toString())
}

/** URI awal pemilih folder SAF: folder Documents. */
private fun initialDocumentsUri(): Uri = DocumentsContract.buildDocumentUri(
    "com.android.externalstorage.documents",
    "primary:Documents"
)

/** Teks Toast yang dibaca sekali dari stringResource oleh section. */
private data class AutoBackupUiTexts(
    val backupFailed: String,
    val backupSuccess: String,
    val quickFailed: String,
    val pwLost: String
)

/**
 * Pengendali state + logika Auto Backup / Backup Cepat (rencana 19 + 20).
 * Dipisah dari composable supaya kompleksitas tiap fungsi tetap kecil dan
 * terukur satu per satu.
 */
private class AutoBackupUiController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val notificationPermissionLauncher: ManagedActivityResultLauncher<String, Boolean>,
    private val texts: AutoBackupUiTexts
) {
    var status by mutableStateOf(AutoBackupPrefs.load(context))
        private set
    var pwState by mutableStateOf(loadPasswordState(context))
        private set
    var folderPickPurpose by mutableStateOf(FolderPickPurpose.NONE)
        private set
    var pendingAutoSetup by mutableStateOf(false)
        private set
    var passwordDialogPurpose by mutableStateOf<PasswordDialogPurpose?>(null)
        private set
    var showForgetDialog by mutableStateOf(false)

    var onWorkingChange: (Boolean) -> Unit = {}
    var onRequestManualBackup: () -> Unit = {}

    fun refresh() {
        status = AutoBackupPrefs.load(context)
        pwState = loadPasswordState(context)
    }

    fun finishAutoEnable() {
        AutoBackupPrefs.saveEnabled(context, true)
        AutoBackupScheduler.schedule(context)
        refresh()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun runQuickWrite() {
        onWorkingChange(true)
        scope.launch(Dispatchers.IO) {
            val outcome = AutoBackupRunner.run(context)
            withContext(Dispatchers.Main) {
                onWorkingChange(false)
                refresh()
                if (outcome is BackupWriteOutcome.Success) {
                    Toast.makeText(context, texts.backupSuccess, Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, texts.quickFailed, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun openFolderPicker(
        purpose: FolderPickPurpose,
        picker: ManagedActivityResultLauncher<Uri?, Uri?>
    ) {
        folderPickPurpose = purpose
        safeLaunch(context) { picker.launch(initialDocumentsUri()) }
    }

    fun onFolderPicked(uri: Uri?) {
        val purpose = folderPickPurpose
        folderPickPurpose = FolderPickPurpose.NONE
        if (uri == null) {
            pendingAutoSetup = false
            return
        }
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        } catch (e: SecurityException) {
            Log.w("SettingsScreen", "Izin folder auto backup ditolak", e)
        }
        AutoBackupPrefs.saveFolderUri(context, uri.toString())
        refresh()
        if (purpose == FolderPickPurpose.AUTO && pendingAutoSetup) {
            pendingAutoSetup = false
            finishAutoEnable()
        } else if (purpose == FolderPickPurpose.QUICK_WRITE) {
            runQuickWrite()
        }
    }

    fun onAutoToggle(
        enabled: Boolean,
        picker: ManagedActivityResultLauncher<Uri?, Uri?>
    ) {
        if (!enabled) {
            // Toggle OFF hanya mematikan jadwal; password tersimpan tetap ada
            // supaya Backup Cepat tetap bisa dipakai.
            AutoBackupScheduler.cancel(context)
            AutoBackupPrefs.saveEnabled(context, false)
            refresh()
            return
        }
        pendingAutoSetup = true
        if (pwState != SavedPasswordState.SAVED) {
            passwordDialogPurpose = PasswordDialogPurpose.AUTO_SETUP
        } else if (status.folderUri.isBlank()) {
            openFolderPicker(FolderPickPurpose.AUTO, picker)
        } else {
            pendingAutoSetup = false
            finishAutoEnable()
        }
    }

    fun onQuickBackupTap(picker: ManagedActivityResultLauncher<Uri?, Uri?>) {
        val action = decideQuickBackupAction(
            hasPassword = pwState == SavedPasswordState.SAVED,
            hasFolder = status.folderUri.isNotBlank(),
            passwordReadable = pwState != SavedPasswordState.UNREADABLE
        )
        when (action) {
            QuickBackupAction.WRITE_DIRECT -> runQuickWrite()

            QuickBackupAction.PICK_FOLDER ->
                openFolderPicker(FolderPickPurpose.QUICK_WRITE, picker)

            QuickBackupAction.FALL_TO_MANUAL -> onRequestManualBackup()

            QuickBackupAction.STOP_UNREADABLE -> {
                Toast.makeText(context, texts.pwLost, Toast.LENGTH_LONG).show()
                onRequestManualBackup()
            }
        }
    }

    fun onPasswordDialogConfirmed(
        pw: String,
        picker: ManagedActivityResultLauncher<Uri?, Uri?>
    ) {
        val purpose = passwordDialogPurpose
        passwordDialogPurpose = null
        val saved = catchingPasswordStore { AutoBackupPasswordStore.create(context).save(pw) }
        if (saved.isFailure) {
            Toast.makeText(context, texts.backupFailed, Toast.LENGTH_LONG).show()
            pendingAutoSetup = false
            return
        }
        refresh()
        if (purpose != PasswordDialogPurpose.AUTO_SETUP) return
        if (status.folderUri.isBlank()) {
            openFolderPicker(FolderPickPurpose.AUTO, picker)
        } else {
            pendingAutoSetup = false
            finishAutoEnable()
        }
    }

    fun setPasswordDialog(purpose: PasswordDialogPurpose?) {
        passwordDialogPurpose = purpose
        if (purpose == null) pendingAutoSetup = false
    }

    fun onForgetConfirmed() {
        showForgetDialog = false
        catchingPasswordStore { AutoBackupPasswordStore.create(context).clear() }
        AutoBackupPrefs.saveFolderUri(context, "")
        AutoBackupScheduler.cancel(context)
        AutoBackupPrefs.saveEnabled(context, false)
        refresh()
    }
}

/** Bagian Auto Backup + Backup Cepat di layar Data & Backup (rencana 19 + 20). */
@Composable
fun AutoBackupSection(
    backupWorking: Boolean,
    onWorkingChange: (Boolean) -> Unit,
    credentialsVersion: Int,
    onRequestManualBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* hasil izin hanya pelengkap; status gagal tetap tampil di layar */ }
    val texts = AutoBackupUiTexts(
        backupFailed = stringResource(R.string.msg_backup_failed),
        backupSuccess = stringResource(R.string.set_backup_success),
        quickFailed = stringResource(R.string.set_quick_backup_failed),
        pwLost = stringResource(R.string.set_auto_backup_pw_lost)
    )
    val controller = remember {
        AutoBackupUiController(context, scope, notificationPermissionLauncher, texts)
    }
    controller.onWorkingChange = onWorkingChange
    controller.onRequestManualBackup = onRequestManualBackup
    val folderPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> controller.onFolderPicked(uri) }
    LaunchedEffect(credentialsVersion) {
        if (credentialsVersion > 0) controller.refresh()
    }
    val pwChangeNoteText = stringResource(R.string.set_auto_backup_password_note)
    AutoBackupCards(
        controller = controller,
        backupWorking = backupWorking,
        folderPickerLauncher = folderPickerLauncher,
        modifier = modifier
    )
    AutoBackupDialogs(
        controller = controller,
        folderPickerLauncher = folderPickerLauncher,
        pwChangeNoteText = pwChangeNoteText
    )
}

/** Kedua kartu (Auto Backup + Backup Cepat) beserta aksinya. */
@Composable
private fun AutoBackupCards(
    controller: AutoBackupUiController,
    backupWorking: Boolean,
    folderPickerLauncher: ManagedActivityResultLauncher<Uri?, Uri?>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val status = controller.status
    val passwordSaved = controller.pwState == SavedPasswordState.SAVED
    val folderNoneText = stringResource(R.string.set_auto_backup_folder_none)
    val folderName = if (status.folderUri.isBlank()) {
        folderNoneText
    } else {
        folderDisplayName(status.folderUri)
    }
    val autoNowStartedText = stringResource(R.string.set_auto_backup_now_started)
    Column(modifier = modifier.fillMaxWidth()) {
        AutoBackupCard(
            status = status,
            passwordSaved = passwordSaved,
            folderName = folderName,
            actions = AutoBackupCardActions(
                onToggle = { controller.onAutoToggle(it, folderPickerLauncher) },
                onFolderClick = {
                    controller.openFolderPicker(FolderPickPurpose.AUTO, folderPickerLauncher)
                },
                onPasswordClick = {
                    controller.setPasswordDialog(PasswordDialogPurpose.CHANGE_PASSWORD)
                },
                onBackupNowClick = {
                    AutoBackupScheduler.runNow(context)
                    Toast.makeText(context, autoNowStartedText, Toast.LENGTH_SHORT).show()
                }
            )
        )
        QuickBackupCard(
            passwordSaved = passwordSaved,
            folderName = folderName,
            backupWorking = backupWorking,
            actions = QuickBackupCardActions(
                onQuickBackupClick = { controller.onQuickBackupTap(folderPickerLauncher) },
                onFolderClick = {
                    controller.openFolderPicker(FolderPickPurpose.QUICK_CHANGE, folderPickerLauncher)
                },
                onPasswordClick = {
                    controller.setPasswordDialog(PasswordDialogPurpose.CHANGE_PASSWORD)
                },
                onForgetClick = { controller.showForgetDialog = true }
            )
        )
    }
}

/** Dialog-dialog section: ganti password + konfirmasi lupakan kredensial. */
@Composable
private fun AutoBackupDialogs(
    controller: AutoBackupUiController,
    folderPickerLauncher: ManagedActivityResultLauncher<Uri?, Uri?>,
    pwChangeNoteText: String
) {
    if (controller.passwordDialogPurpose != null) {
        BackupPasswordDialog(
            onPasswordConfirmed = { pw ->
                controller.onPasswordDialogConfirmed(pw, folderPickerLauncher)
            },
            onDismiss = { controller.setPasswordDialog(null) },
            note = pwChangeNoteText
        )
    }
    if (controller.showForgetDialog) {
        ForgetSavedCredentialsDialog(
            onConfirm = { controller.onForgetConfirmed() },
            onDismiss = { controller.showForgetDialog = false }
        )
    }
}
