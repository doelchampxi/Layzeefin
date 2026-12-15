package com.layzee.finance.ui.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.layzee.finance.R
import com.layzee.finance.ui.icons.PhosphorIcons
import com.layzee.finance.ui.theme.layzeeColors

/**
 * Baris tambah subkategori: kolom Tag Baru + tombol tambah. Kolomnya
 * singleLine (perintah Bang): teks panjang bergeser di dalam kolom dan
 * tinggi kolom tidak pernah berubah, jadi isi dialog tidak naik-turun
 * saat mengetik dengan keyboard terbuka. Diekstrak supaya tinggi kolom
 * bisa diuji langsung tanpa jendela AlertDialog.
 */
@Composable
internal fun EditCategoryNewTagRow(
    newTag: String,
    onNewTagChange: (String) -> Unit,
    onAdd: () -> Unit
) {
    val colors = MaterialTheme.layzeeColors
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = newTag,
            onValueChange = onNewTagChange,
            label = { Text(stringResource(R.string.set_new_tag), color = colors.inkSecondary) },
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.brand)
        )
        IconButton(onClick = onAdd) { Icon(PhosphorIcons.Add, null, tint = colors.brand) }
    }
}
