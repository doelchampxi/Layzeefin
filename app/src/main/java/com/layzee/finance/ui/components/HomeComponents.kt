package com.layzee.finance.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.layzee.finance.R
import com.layzee.finance.ui.icons.PhosphorIcons
import com.layzee.finance.ui.theme.LayzeeRadius
import com.layzee.finance.ui.theme.LayzeeSpacing
import com.layzee.finance.ui.theme.Neutral10
import com.layzee.finance.ui.theme.Neutral100
import com.layzee.finance.ui.theme.layzeeColors

/** Month navigation + plain balance figure (no hero card, Daak-clean). */
@Composable
fun BalanceHeader(
    monthLabel: String,
    balanceText: String,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.layzeeColors
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(monthLabel, style = MaterialTheme.typography.titleMedium, color = colors.ink)
            Row {
                IconButton(onClick = onPrevMonth) {
                    Icon(PhosphorIcons.ChevronLeft, contentDescription = null, tint = colors.inkSecondary)
                }
                IconButton(onClick = onNextMonth) {
                    Icon(PhosphorIcons.ChevronRight, contentDescription = null, tint = colors.inkSecondary)
                }
            }
        }
        Text(
            stringResource(R.string.home_total_balance),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkSecondary
        )
        Spacer(Modifier.height(LayzeeSpacing.xs))
        Text(
            balanceText,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.ExtraBold,
            color = colors.ink
        )
    }
}

@Composable
private fun SummaryBlock(
    label: String,
    amountText: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .background(containerColor, RoundedCornerShape(LayzeeRadius.block))
            .padding(horizontal = LayzeeSpacing.lg, vertical = 14.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor.copy(alpha = 0.85f)
        )
        Spacer(Modifier.height(LayzeeSpacing.xs))
        Text(
            amountText,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            color = contentColor
        )
    }
}

/** The expense/income block pair — the loudest colour in the app, on purpose. */
@Composable
fun SummaryBlocks(
    expenseText: String,
    incomeText: String,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.layzeeColors
    // Dark scheme swaps the blocks to light tones, so their text flips to ink.
    val blockContent = if (colors.isDark) Neutral10 else Neutral100
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LayzeeSpacing.md)) {
        SummaryBlock(
            label = stringResource(R.string.home_expense),
            amountText = expenseText,
            containerColor = colors.expense,
            contentColor = blockContent,
            modifier = Modifier.weight(1f)
        )
        SummaryBlock(
            label = stringResource(R.string.home_income),
            amountText = incomeText,
            containerColor = colors.income,
            contentColor = blockContent,
            modifier = Modifier.weight(1f)
        )
    }
}

/** Display-ready transaction row data (formatting happens at the call site). */
data class TransactionDisplay(
    val categoryName: String,
    val iconKey: String?,
    val title: String,
    val subtitle: String,
    val amountText: String,
    val isIncome: Boolean
)

/**
 * One transaction row: pastel badge, name + meta, semantic amount.
 * Income amounts take the income colour; expense amounts stay ink
 * (red is reserved for the summary block and badges).
 */
@Composable
fun TransactionRow(
    data: TransactionDisplay,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.layzeeColors
    Row(
        modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryIconBadge(categoryName = data.categoryName, iconKey = data.iconKey)
        Spacer(Modifier.width(LayzeeSpacing.md))
        Column(Modifier.weight(1f)) {
            Text(
                data.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                data.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(LayzeeSpacing.md))
        Text(
            data.amountText,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = if (data.isIncome) colors.income else colors.ink
        )
    }
}
