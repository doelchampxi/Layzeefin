package com.layzee.finance.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.layzee.finance.BackupPasswordPolicy
import com.layzee.finance.R
import com.layzee.finance.ui.icons.PhosphorIcons
import com.layzee.finance.ui.theme.layzeeColors

/** Luncurkan pemilih file; bila tidak ada aplikasi pemilih, beri tahu user. */
internal fun safeLaunch(context: Context, launch: () -> Unit) {
    try {
        launch()
    } catch (e: ActivityNotFoundException) {
        Log.e("SettingsScreen", "File picker launch gagal", e)
        Toast.makeText(context, context.getString(R.string.msg_filepicker_failed), Toast.LENGTH_LONG).show()
    } catch (e: SecurityException) {
        Log.e("SettingsScreen", "File picker launch gagal", e)
        Toast.makeText(context, context.getString(R.string.msg_filepicker_failed), Toast.LENGTH_LONG).show()
    } catch (e: IllegalStateException) {
        Log.e("SettingsScreen", "File picker launch gagal", e)
        Toast.makeText(context, context.getString(R.string.msg_filepicker_failed), Toast.LENGTH_LONG).show()
    }
}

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

/** Header sub-screen: tombol kembali + judul, gaya mengikuti SectionHeader. */
@Composable
fun SettingsSubHeader(title: String, onBack: () -> Unit) {
    val colors = MaterialTheme.layzeeColors
    Row(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
            Icon(PhosphorIcons.ChevronLeft, contentDescription = null, tint = colors.ink)
        }
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = colors.ink)
    }
}

/** Satu kolom password di dialog backup (dipakai dua kali: password + ulangi). */
@Composable
internal fun BackupPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    visible: Boolean,
    onVisibilityToggle: () -> Unit
) {
    val colors = MaterialTheme.layzeeColors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = colors.inkSecondary) },
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        visualTransformation = if (visible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        trailingIcon = {
            IconButton(onClick = onVisibilityToggle) {
                Icon(
                    if (visible) PhosphorIcons.VisibilityOff else PhosphorIcons.Visibility,
                    contentDescription = null,
                    tint = colors.inkSecondary
                )
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.brand)
    )
}

/** Hint dialog password + catatan tambahan (mis. password lama tetap berlaku). */
@Composable
internal fun BackupPasswordIntro(note: String?) {
    val colors = MaterialTheme.layzeeColors
    Text(
        stringResource(R.string.set_password_hint),
        style = MaterialTheme.typography.bodyMedium,
        color = colors.inkSecondary
    )
    if (note != null) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(note, style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
    }
}

/** Peringatan password lemah + pesan galat di dialog password. */
@Composable
internal fun BackupPasswordFeedback(pw1: String, err: String) {
    val colors = MaterialTheme.layzeeColors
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
