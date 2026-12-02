package com.layzee.finance.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.layzee.finance.R
import com.layzee.finance.ui.components.EmptyState
import com.layzee.finance.ui.icons.PhosphorIcons
import com.layzee.finance.ui.theme.layzeeColors

/** Satu baris label-nilai di sheet detail transaksi. */
@Composable
private fun TxDetailRow(label: String, value: String) {
    val colors = MaterialTheme.layzeeColors
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary, modifier = Modifier.width(96.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = colors.ink, modifier = Modifier.weight(1f))
    }
}

/** Data tampilan sheet detail transaksi (teks sudah diformat pemanggil). */
data class TxDetailData(
    val title: String,
    val amountText: String,
    val amountColor: Color,
    val dateText: String,
    val typeText: String,
    val sourceText: String?,
    val storeText: String?,
    val noteText: String?
)

/**
 * Bottom sheet detail SATU transaksi (dari Report):
 * catatan tampil UTUH tanpa batas baris; Edit/Hapus tersambung ke alur Report.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDetailSheet(
    onDismiss: () -> Unit,
    data: TxDetailData,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = MaterialTheme.layzeeColors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text(data.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge, color = colors.ink)
            Spacer(modifier = Modifier.height(4.dp))
            Text(data.amountText, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, color = data.amountColor)
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = colors.inkSecondary.copy(alpha = 0.2f))
            Spacer(modifier = Modifier.height(6.dp))
            TxDetailRow(stringResource(R.string.txdetail_date), data.dateText)
            TxDetailRow(stringResource(R.string.txdetail_type), data.typeText)
            if (data.sourceText != null) TxDetailRow(stringResource(R.string.txdetail_source), data.sourceText)
            if (data.storeText != null) TxDetailRow(stringResource(R.string.txdetail_store), data.storeText)
            if (data.noteText != null) TxDetailRow(stringResource(R.string.txdetail_note), data.noteText)
            Spacer(modifier = Modifier.height(16.dp))
            // Tinggi tombol mengikuti isi (IntrinsicSize.Max + fillMaxHeight): label panjang yang
            // membungkus dua baris (mis. "Delete Transaction") tidak kepotong dan kedua tombol sama tinggi.
            Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.brand, contentColor = colors.selectedFg)
                ) { Text(stringResource(R.string.rep_edit), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
                Button(
                    onClick = onDelete,
                    modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.expense.copy(alpha = 0.12f), contentColor = colors.expense)
                ) { Text(stringResource(R.string.rep_delete), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
            }
        }
    }
}

/** Satu baris riwayat: nomor urut, label, tanggal, nominal. */
data class HistoryRow(
    val number: String,
    val label: String,
    val date: String,
    val amount: String
)

/**
 * Bottom sheet detail Hutang/Tabungan: ringkasan + progress + riwayat yang bisa di-scroll.
 * Dipakai DebtScreen dan SavingsScreen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryDetailSheet(
    onDismiss: () -> Unit,
    title: String,
    pillText: String,
    accent: Color,
    totalLabel: String,
    totalValue: String,
    progress: Float,
    paidLabel: String,
    paidValue: String,
    restLabel: String,
    restValue: String,
    historyTitle: String,
    rows: List<HistoryRow>
) {
    val colors = MaterialTheme.layzeeColors
    val surfaceColor = colors.surface
    val textColor = colors.ink
    val trackBg = colors.surfaceSoft
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = surfaceColor,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge, color = textColor)
            Spacer(modifier = Modifier.height(6.dp))
            Box(modifier = Modifier.background(accent.copy(alpha = 0.12f), RoundedCornerShape(999.dp)).padding(horizontal = 12.dp, vertical = 4.dp)) {
                Text(pillText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = accent, letterSpacing = 1.sp)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(totalLabel, style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
            Text(totalValue, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, color = textColor)
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(10.dp), color = accent, trackColor = trackBg, strokeCap = StrokeCap.Round)
            Spacer(modifier = Modifier.height(6.dp))
            Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = accent)
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(paidLabel, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                    Text(paidValue, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = textColor)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(restLabel, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                    Text(restValue, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = textColor)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = colors.inkSecondary.copy(alpha = 0.2f))
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(historyTitle, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, color = textColor)
                Text("${rows.size}x", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (rows.isEmpty()) {
                EmptyState(
                    icon = PhosphorIcons.ReceiptLong,
                    title = stringResource(R.string.detail_empty),
                    subtitle = stringResource(R.string.detail_empty_desc)
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(rows) { r ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(30.dp).background(accent.copy(alpha = 0.12f), RoundedCornerShape(999.dp)), contentAlignment = Alignment.Center) {
                                Text(r.number, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = accent)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(r.label, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyMedium, color = textColor)
                                Text(r.date, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                            }
                            Text(r.amount, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, color = textColor)
                        }
                    }
                }
            }
        }
    }
}
