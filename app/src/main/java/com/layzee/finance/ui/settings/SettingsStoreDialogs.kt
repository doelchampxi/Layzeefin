package com.layzee.finance.ui.settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.layzee.finance.MainViewModel
import com.layzee.finance.R
import com.layzee.finance.ui.theme.layzeeColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
/** Semua dialog layar Kelola Toko, tampil sesuai state pemanggil. */
@Composable
internal fun StoreScreenDialogs(
    state: StoreDialogState,
    existingNames: List<String>,
    actions: StoreDialogActions
) {
    if (state.showAdd) {
        AddStoreDialog(
            existingNames = existingNames,
            onSave = actions.onAddSave,
            onDismiss = actions.onAddDismiss
        )
    }
    val renameTarget = state.renameTarget
    if (renameTarget != null) {
        RenameStoreDialog(
            store = renameTarget,
            onSave = { clean -> actions.onRenameSave(renameTarget, clean) },
            onDismiss = actions.onRenameDismiss
        )
    }
    val deleteTarget = state.deleteTarget
    if (deleteTarget != null) {
        DeleteStoreDialog(
            store = deleteTarget,
            onConfirm = { actions.onDeleteConfirm(deleteTarget) },
            onDismiss = actions.onDeleteDismiss
        )
    }
}

/** Kesalahan nama toko baru (untuk dialog tambah toko). */
internal enum class StoreNameError { EMPTY, DUPLICATE }

/**
 * Validasi nama toko baru: tidak boleh kosong (sesudah trim) dan tidak boleh
 * duplikat case-insensitive dengan toko yang sudah ada di daftar.
 * Kembalikan null bila nama boleh dipakai.
 */
internal fun validateNewStoreName(name: String, existingNames: List<String>): StoreNameError? {
    val clean = name.trim()
    return when {
        clean.isEmpty() -> StoreNameError.EMPTY
        existingNames.any { it.equals(clean, ignoreCase = true) } -> StoreNameError.DUPLICATE
        else -> null
    }
}

/** State dialog Kelola Toko (satu wadah supaya layar ringkas). */
internal class StoreDialogState {
    var showAdd by mutableStateOf(false)
    var renameTarget by mutableStateOf<String?>(null)
    var deleteTarget by mutableStateOf<String?>(null)
}

/** Aksi dialog Kelola Toko (tambah/rename/hapus). */
internal class StoreDialogActions(
    val onAddSave: (String) -> Unit,
    val onAddDismiss: () -> Unit,
    val onRenameSave: (String, String) -> Unit,
    val onRenameDismiss: () -> Unit,
    val onDeleteConfirm: (String) -> Unit,
    val onDeleteDismiss: () -> Unit
)

/** Bangun aksi dialog toko: tutup dialog, simpan lewat ViewModel, refresh daftar. */
internal fun storeDialogActions(
    state: StoreDialogState,
    viewModel: MainViewModel,
    scope: CoroutineScope,
    refresh: () -> Unit
): StoreDialogActions = StoreDialogActions(
    onAddSave = { clean ->
        state.showAdd = false
        scope.launch {
            viewModel.addStoreFromSettings(clean)
            refresh()
        }
    },
    onAddDismiss = { state.showAdd = false },
    onRenameSave = { old, clean ->
        viewModel.renameStore(old, clean)
        state.renameTarget = null
        refresh()
    },
    onRenameDismiss = { state.renameTarget = null },
    onDeleteConfirm = { name ->
        viewModel.clearStore(name)
        state.deleteTarget = null
        refresh()
    },
    onDeleteDismiss = { state.deleteTarget = null }
)

/** Dialog tambah toko: nama wajib terisi dan tidak duplikat. */
@Composable
private fun AddStoreDialog(
    existingNames: List<String>,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.layzeeColors
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<StoreNameError?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                stringResource(R.string.set_new_store),
                color = colors.ink,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            AddStoreNameField(
                input = input,
                error = error,
                onInputChange = {
                    input = it
                    error = null
                }
            )
        },
        confirmButton = {
            TextButton(onClick = {
                val validation = validateNewStoreName(input, existingNames)
                if (validation == null) {
                    onSave(input.trim())
                } else {
                    error = validation
                }
            }) {
                Text(
                    stringResource(R.string.btn_save),
                    color = colors.brand,
                    fontWeight = FontWeight.Bold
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

/** Field nama toko baru + pesan kesalahan validasi. */
@Composable
private fun AddStoreNameField(
    input: String,
    error: StoreNameError?,
    onInputChange: (String) -> Unit
) {
    val colors = MaterialTheme.layzeeColors
    Column {
        OutlinedTextField(
            value = input,
            onValueChange = onInputChange,
            label = {
                Text(stringResource(R.string.home_store_hint), color = colors.inkSecondary)
            },
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            isError = error != null,
            supportingText = {
                when (error) {
                    StoreNameError.EMPTY -> Text(
                        stringResource(R.string.set_store_name_empty),
                        color = colors.expense
                    )

                    StoreNameError.DUPLICATE -> Text(
                        stringResource(R.string.set_store_duplicate),
                        color = colors.expense
                    )

                    null -> Unit
                }
            },
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.brand)
        )
    }
}

@Composable
private fun RenameStoreDialog(store: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val colors = MaterialTheme.layzeeColors
    var storeRenameInput by remember { mutableStateOf(store) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                stringResource(R.string.set_store_rename),
                color = colors.ink,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            OutlinedTextField(
                value = storeRenameInput,
                onValueChange = { storeRenameInput = it },
                label = {
                    Text(stringResource(R.string.home_store_hint), color = colors.inkSecondary)
                },
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
                shape = RoundedCornerShape(12.dp),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.brand)
            )
        },
        confirmButton = {
            TextButton(onClick = {
                val clean = storeRenameInput.trim()
                if (clean.isNotEmpty() && clean != store) onSave(clean) else onDismiss()
            }) {
                Text(
                    stringResource(R.string.btn_save),
                    color = colors.brand,
                    fontWeight = FontWeight.Bold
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

@Composable
private fun DeleteStoreDialog(store: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val colors = MaterialTheme.layzeeColors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                stringResource(R.string.set_store_delete_title),
                color = colors.ink,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                stringResource(R.string.set_store_delete_msg, store),
                color = colors.ink
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    stringResource(R.string.btn_delete),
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
