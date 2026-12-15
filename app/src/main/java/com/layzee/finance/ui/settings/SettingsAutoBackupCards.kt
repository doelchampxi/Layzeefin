package com.layzee.finance.ui.settings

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.layzee.finance.AutoBackupStatus
import com.layzee.finance.R
import com.layzee.finance.stringRes
import com.layzee.finance.ui.icons.PhosphorIcons
import com.layzee.finance.ui.theme.layzeeColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Format tanggal-jam untuk baris status, mis. "13 Des 2026, 02:00". */
private fun formatBackupTime(millis: Long): String {
    val pattern = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
    return pattern.format(Date(millis))
}

/** Aksi-aksi kartu Auto Backup (dipakai sebagai satu parameter). */
internal data class AutoBackupCardActions(
    val onToggle: (Boolean) -> Unit,
    val onFolderClick: () -> Unit,
    val onPasswordClick: () -> Unit,
    val onBackupNowClick: () -> Unit
)

/**
 * Kartu Auto Backup (rencana 19 §4.8). Baris status di sini adalah SATU baris status
 * bersama dengan Backup Cepat — tidak ada baris status kedua.
 */
@Composable
internal fun AutoBackupCard(
    status: AutoBackupStatus,
    passwordSaved: Boolean,
    folderName: String,
    actions: AutoBackupCardActions,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.layzeeColors
    val surfaceColor = colors.surface
    val passwordSubtitle = if (passwordSaved) {
        stringResource(R.string.set_auto_backup_password_saved)
    } else {
        stringResource(R.string.set_auto_backup_password_none)
    }
    Column(modifier = modifier.fillMaxWidth()) {
        SectionHeader(stringResource(R.string.set_auto_backup))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            elevation = CardDefaults.cardElevation(0.dp),
            colors = CardDefaults.cardColors(containerColor = surfaceColor)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                SettingRow(
                    icon = PhosphorIcons.CalendarMonth,
                    title = stringResource(R.string.set_auto_backup),
                    subtitle = stringResource(R.string.set_auto_backup_sub),
                    control = {
                        Switch(checked = status.enabled, onCheckedChange = actions.onToggle)
                    }
                )
                HorizontalDivider(color = colors.border.copy(alpha = 0.5f))
                SettingNavRow(
                    icon = PhosphorIcons.Description,
                    title = stringResource(R.string.set_auto_backup_folder),
                    subtitle = folderName,
                    onClick = actions.onFolderClick
                )
                HorizontalDivider(color = colors.border.copy(alpha = 0.5f))
                SettingNavRow(
                    icon = PhosphorIcons.Lock,
                    title = stringResource(R.string.set_auto_backup_password),
                    subtitle = passwordSubtitle,
                    onClick = actions.onPasswordClick
                )
                HorizontalDivider(color = colors.border.copy(alpha = 0.5f))
                AutoBackupStatusRow(status = status)
                HorizontalDivider(color = colors.border.copy(alpha = 0.5f))
                AutoBackupNowButton(
                    enabled = status.enabled,
                    onClick = actions.onBackupNowClick
                )
            }
        }
    }
}

/** Tombol "Backup sekarang" + warning password tersimpan di kartu Auto Backup. */
@Composable
private fun AutoBackupNowButton(enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.layzeeColors
    Column(modifier = Modifier.fillMaxWidth()) {
        Button(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.brand)
        ) {
            Text(
                stringResource(R.string.set_auto_backup_now),
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
        if (enabled) {
            Text(
                stringResource(R.string.set_auto_backup_warn),
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkSecondary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
    }
}

/** Baris status bersama auto + cepat: terakhir sukses / belum pernah / terakhir gagal. */
@Composable
private fun AutoBackupStatusRow(status: AutoBackupStatus, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.layzeeColors
    val text = when {
        status.lastFailureReason != null ->
            stringResource(
                R.string.set_auto_backup_failed,
                stringResource(status.lastFailureReason.stringRes())
            )

        status.lastSuccessMillis > 0L ->
            stringResource(
                R.string.set_auto_backup_last,
                formatBackupTime(status.lastSuccessMillis) + " • " + status.lastFileName
            )

        else -> stringResource(R.string.set_auto_backup_never)
    }
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(36.dp)
                .background(colors.brand.copy(alpha = 0.12f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                PhosphorIcons.Notifications,
                contentDescription = null,
                tint = colors.brand,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.ink,
            modifier = Modifier.weight(1f)
        )
    }
}

/** Aksi-aksi kartu Backup Cepat (dipakai sebagai satu parameter). */
internal data class QuickBackupCardActions(
    val onQuickBackupClick: () -> Unit,
    val onFolderClick: () -> Unit,
    val onPasswordClick: () -> Unit,
    val onForgetClick: () -> Unit
)

/**
 * Kartu Backup Cepat (rencana 20 §4.6). Status terakhir TIDAK diulang di sini —
 * baris status bersama ada di kartu Auto Backup.
 */
@Composable
internal fun QuickBackupCard(
    passwordSaved: Boolean,
    folderName: String,
    backupWorking: Boolean,
    actions: QuickBackupCardActions,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.layzeeColors
    val surfaceColor = colors.surface
    val passwordSubtitle = if (passwordSaved) {
        stringResource(R.string.set_auto_backup_password_saved)
    } else {
        stringResource(R.string.set_auto_backup_password_none)
    }
    Column(modifier = modifier.fillMaxWidth()) {
        SectionHeader(stringResource(R.string.set_quick_backup))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            elevation = CardDefaults.cardElevation(0.dp),
            colors = CardDefaults.cardColors(containerColor = surfaceColor)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                QuickBackupActionButton(
                    backupWorking = backupWorking,
                    onClick = actions.onQuickBackupClick
                )
                HorizontalDivider(color = colors.border.copy(alpha = 0.5f))
                SettingNavRow(
                    icon = PhosphorIcons.Description,
                    title = stringResource(R.string.set_auto_backup_folder),
                    subtitle = folderName,
                    onClick = actions.onFolderClick
                )
                HorizontalDivider(color = colors.border.copy(alpha = 0.5f))
                SettingNavRow(
                    icon = PhosphorIcons.Lock,
                    title = stringResource(R.string.set_auto_backup_password),
                    subtitle = passwordSubtitle,
                    onClick = actions.onPasswordClick
                )
                Text(
                    stringResource(R.string.set_quick_backup_shared_pw),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkSecondary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                )
                QuickBackupBottomSection(
                    passwordSaved = passwordSaved,
                    onForgetClick = actions.onForgetClick
                )
            }
        }
    }
}

/** Tombol "Backup Cepat" + subjudul di kartu Backup Cepat. */
@Composable
private fun QuickBackupActionButton(backupWorking: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.layzeeColors
    Column(modifier = Modifier.fillMaxWidth()) {
        Button(
            onClick = onClick,
            enabled = !backupWorking,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.brand)
        ) {
            Text(
                stringResource(R.string.set_quick_backup),
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
        Text(
            stringResource(R.string.set_quick_backup_sub),
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkSecondary,
            modifier = Modifier.padding(bottom = 4.dp)
        )
    }
}

/** Bagian bawah kartu Backup Cepat: baris "lupakan" + warning password tersimpan. */
@Composable
private fun QuickBackupBottomSection(
    passwordSaved: Boolean,
    onForgetClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.layzeeColors
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(color = colors.border.copy(alpha = 0.5f))
        Row(
            modifier = Modifier.fillMaxWidth()
                .clickable(onClick = onForgetClick)
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.set_quick_backup_forget),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = colors.expense
            )
        }
        if (passwordSaved) {
            Text(
                stringResource(R.string.set_auto_backup_warn),
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkSecondary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
    }
}

/** Konfirmasi "Lupakan password & folder": file backup lama tetap ada; auto backup ikut mati. */
@Composable
internal fun ForgetSavedCredentialsDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val colors = MaterialTheme.layzeeColors
    val surfaceColor = colors.surface
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = surfaceColor,
        title = {
            Text(
                stringResource(R.string.set_quick_backup_forget),
                color = colors.ink,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                stringResource(R.string.set_quick_backup_forget_confirm),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    stringResource(R.string.set_quick_backup_forget_ok),
                    fontWeight = FontWeight.Bold,
                    color = colors.expense
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary)
            }
        }
    )
}
