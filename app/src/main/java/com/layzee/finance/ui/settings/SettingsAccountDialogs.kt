package com.layzee.finance.ui.settings
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.layzee.finance.Account
import com.layzee.finance.MainViewModel
import com.layzee.finance.R
import com.layzee.finance.formatAmountField
import com.layzee.finance.formatMoney
import com.layzee.finance.parseAmountInput
import com.layzee.finance.ui.theme.layzeeColors
import kotlinx.coroutines.launch
/** Semua dialog layar Kelola Akun, tampil sesuai state pemanggil. */
@Composable
internal fun AccountScreenDialogs(
    state: AccountDialogState,
    actions: AccountDialogActions
) {
    if (state.showResetConfirm) {
        ResetConfirmDialog(
            onConfirm = actions.onResetConfirm,
            onDismiss = { state.showResetConfirm = false }
        )
    }
    if (state.showAdd) {
        AddAccountDialog(onAttemptAdd = actions.onAttemptAdd, onDismiss = { state.showAdd = false })
    }
    val renameTarget = state.renameTarget
    if (renameTarget != null) {
        RenameAccountDialog(
            account = renameTarget,
            onRenameAccount = actions.onRenameAccount,
            onDismiss = { state.renameTarget = null }
        )
    }
    val deleteTarget = state.deleteTarget
    if (deleteTarget != null) {
        DeleteAccountDialog(
            account = deleteTarget,
            onDeleteAccount = actions.onDeleteAccount,
            onDismiss = { state.deleteTarget = null }
        )
    }
}

/** State dialog Kelola Akun (satu wadah supaya layar ringkas). */
internal class AccountDialogState {
    var showAdd by mutableStateOf(false)
    var renameTarget by mutableStateOf<Account?>(null)
    var deleteTarget by mutableStateOf<Account?>(null)
    var showResetConfirm by mutableStateOf(false)
}

/** Aksi dialog Kelola Akun (reset saldo/tambah/rename/hapus). */
internal class AccountDialogActions(
    val onResetConfirm: () -> Unit,
    val onAttemptAdd: (Context, NewAccountInput) -> Boolean,
    val onRenameAccount: (Account, String) -> Boolean,
    val onDeleteAccount: suspend (Account) -> MainViewModel.DeleteAccountResult
)

/** Bangun aksi dialog akun: tutup dialog + terapkan reset saldo bila dikonfirmasi. */
internal fun accountDialogActions(
    state: AccountDialogState,
    viewModel: MainViewModel,
    editBalances: () -> Map<String, TextFieldValue>
): AccountDialogActions = AccountDialogActions(
    onResetConfirm = {
        viewModel.forceUpdateBalances(
            editBalances().mapValues { (_, v) -> parseAmountInput(v.text) }
        )
        state.showResetConfirm = false
    },
    onAttemptAdd = { context, input -> attemptAddAccount(context, viewModel, input) },
    onRenameAccount = { account, clean -> viewModel.renameAccount(account, clean) },
    onDeleteAccount = { account -> viewModel.deleteAccount(account.id) }
)

@Composable
private fun ResetConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val colors = MaterialTheme.layzeeColors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                stringResource(R.string.set_warning),
                color = colors.expense,
                fontWeight = FontWeight.Bold
            )
        },
        text = { Text(stringResource(R.string.set_force_warning), color = colors.ink) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    stringResource(R.string.set_force_confirm),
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

/** Hari jatuh tempo maksimum yang sah untuk akun kartu/paylater. */
private const val MAX_DUE_DAY = 31

/** Input akun baru dari dialog tambah akun (dipakai sebagai satu parameter). */
internal data class NewAccountInput(
    val name: String,
    val kind: String,
    val limitText: String,
    val dueDayText: String
)

/** Validasi + simpan akun baru. true bila tersimpan (pemanggil menutup dialog). */
private fun attemptAddAccount(
    context: Context,
    viewModel: MainViewModel,
    input: NewAccountInput
): Boolean {
    val clean = input.name.trim()
    val limit = parseAmountInput(input.limitText)
    val dueDay = input.dueDayText.toIntOrNull() ?: 0
    return when {
        clean.isEmpty() -> {
            Toast.makeText(context, context.getString(R.string.set_acc_name_empty), Toast.LENGTH_SHORT).show()
            false
        }

        input.kind != "BIASA" && limit <= 0L -> {
            Toast.makeText(context, context.getString(R.string.set_acc_limit_required), Toast.LENGTH_SHORT).show()
            false
        }

        input.kind != "BIASA" && input.dueDayText.isNotEmpty() && dueDay !in 1..MAX_DUE_DAY -> {
            Toast.makeText(context, context.getString(R.string.set_acc_due_invalid), Toast.LENGTH_SHORT).show()
            false
        }

        !viewModel.addAccount(clean, input.kind, limit, dueDay) -> {
            Toast.makeText(context, context.getString(R.string.set_acc_name_exists), Toast.LENGTH_SHORT).show()
            false
        }

        else -> {
            Toast.makeText(context, context.getString(R.string.set_acc_saved), Toast.LENGTH_SHORT).show()
            true
        }
    }
}

/** State form dialog tambah akun (satu wadah supaya dialog ringkas). */
private class NewAccountFormState {
    var name by mutableStateOf("")
    var kind by mutableStateOf("BIASA")
    var limit by mutableStateOf(TextFieldValue(""))
    var due by mutableStateOf("")
}

@Composable
private fun AddAccountDialog(
    onAttemptAdd: (Context, NewAccountInput) -> Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.layzeeColors
    val form = remember { NewAccountFormState() }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                stringResource(R.string.set_add_account),
                color = colors.ink,
                fontWeight = FontWeight.Bold
            )
        },
        text = { AddAccountFields(form = form) },
        confirmButton = {
            TextButton(onClick = {
                val input = NewAccountInput(form.name, form.kind, form.limit.text, form.due)
                if (onAttemptAdd(context, input)) onDismiss()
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

/** Isi form dialog tambah akun: nama, jenis, limit/jatuh tempo bila kartu. */
@Composable
private fun AddAccountFields(form: NewAccountFormState) {
    val colors = MaterialTheme.layzeeColors
    Column {
        OutlinedTextField(
            value = form.name,
            onValueChange = { form.name = it },
            label = {
                Text(
                    stringResource(R.string.set_account_name),
                    color = colors.inkSecondary
                )
            },
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.brand)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            stringResource(R.string.set_acc_kind),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = colors.inkSecondary
        )
        AccountKindOption(
            labelRes = R.string.set_acc_kind_normal,
            selected = form.kind == "BIASA",
            onClick = { form.kind = "BIASA" }
        )
        AccountKindOption(
            labelRes = R.string.set_acc_kind_card,
            selected = form.kind == "KARTU_KREDIT",
            onClick = { form.kind = "KARTU_KREDIT" }
        )
        AccountKindOption(
            labelRes = R.string.set_acc_kind_paylater,
            selected = form.kind == "PAYLATER",
            onClick = { form.kind = "PAYLATER" }
        )
        if (form.kind != "BIASA") {
            AccountCreditFields(
                limitInput = form.limit,
                onLimitChange = { form.limit = it },
                dueInput = form.due,
                onDueChange = { form.due = it }
            )
        }
    }
}

/** Satu opsi jenis akun (radio) di dialog tambah akun. */
@Composable
private fun AccountKindOption(labelRes: Int, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.layzeeColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = colors.brand)
        )
        Text(
            stringResource(labelRes),
            color = colors.ink,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

/** Field limit + tanggal jatuh tempo untuk akun kartu/paylater. */
@Composable
private fun AccountCreditFields(
    limitInput: TextFieldValue,
    onLimitChange: (TextFieldValue) -> Unit,
    dueInput: String,
    onDueChange: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.layzeeColors
    Column {
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = limitInput,
            onValueChange = { onLimitChange(formatAmountField(context, it)) },
            label = { Text(stringResource(R.string.set_acc_limit), color = colors.inkSecondary) },
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.brand)
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = dueInput,
            onValueChange = { v -> onDueChange(v.filter { it.isDigit() }.take(2)) },
            label = { Text(stringResource(R.string.set_acc_due_day), color = colors.inkSecondary) },
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.brand)
        )
    }
}

@Composable
private fun RenameAccountDialog(
    account: Account,
    onRenameAccount: (Account, String) -> Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.layzeeColors
    val nameEmptyMsg = stringResource(R.string.set_acc_name_empty)
    val nameExistsMsg = stringResource(R.string.set_acc_name_exists)
    val savedMsg = stringResource(R.string.set_acc_saved)
    var accRenameInput by remember { mutableStateOf(account.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(stringResource(R.string.set_rename_account), color = colors.ink, fontWeight = FontWeight.Bold)
        },
        text = {
            OutlinedTextField(
                value = accRenameInput,
                onValueChange = { accRenameInput = it },
                label = {
                    Text(
                        stringResource(R.string.set_account_name),
                        color = colors.inkSecondary
                    )
                },
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
                shape = RoundedCornerShape(12.dp),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.brand)
            )
        },
        confirmButton = {
            TextButton(onClick = {
                val clean = accRenameInput.trim()
                when {
                    clean.isEmpty() -> Toast.makeText(
                        context,
                        nameEmptyMsg,
                        Toast.LENGTH_SHORT
                    ).show()

                    !onRenameAccount(account, clean) ->
                        Toast.makeText(
                            context,
                            nameExistsMsg,
                            Toast.LENGTH_SHORT
                        ).show()

                    else -> {
                        Toast.makeText(context, savedMsg, Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }
                }
            }) {
                Text(
                    stringResource(R.string.btn_save),
                    color = colors.brand,
                    fontWeight = FontWeight.Bold
                )
            }
        }

    )
}

@Composable
private fun DeleteAccountDialog(
    account: Account,
    onDeleteAccount: suspend (Account) -> MainViewModel.DeleteAccountResult,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.layzeeColors
    val scope = rememberCoroutineScope()
    val deleteMsg = stringResource(R.string.set_delete_account_msg, account.name)
    val deletedMsg = stringResource(R.string.set_acc_deleted)
    val hasBalanceMsg = stringResource(
        R.string.set_acc_has_balance,
        formatMoney(context, account.balance)
    )
    val hasTxMsg = stringResource(R.string.set_acc_has_tx)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(stringResource(R.string.set_delete_account_title), color = colors.ink, fontWeight = FontWeight.Bold)
        },
        text = {
            Text(
                deleteMsg,
                color = colors.ink
            )
        },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                scope.launch {
                    when (onDeleteAccount(account)) {
                        MainViewModel.DeleteAccountResult.SUCCESS ->
                            Toast.makeText(
                                context,
                                deletedMsg,
                                Toast.LENGTH_SHORT
                            ).show()

                        MainViewModel.DeleteAccountResult.HAS_BALANCE -> Toast.makeText(
                            context,
                            hasBalanceMsg,
                            Toast.LENGTH_LONG
                        ).show()

                        MainViewModel.DeleteAccountResult.HAS_TRANSACTIONS -> Toast.makeText(
                            context,
                            hasTxMsg,
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }) {
                Text(
                    stringResource(R.string.btn_delete),
                    fontWeight = FontWeight.Bold,
                    color = colors.expense
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel), color = colors.inkSecondary) }
        }
    )
}
