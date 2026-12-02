package com.layzee.finance.ui.components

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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.layzee.finance.iconForCategory
import com.layzee.finance.ui.theme.BadgeBlueBg
import com.layzee.finance.ui.theme.BadgeBlueFg
import com.layzee.finance.ui.theme.LayzeeSpacing
import com.layzee.finance.ui.theme.layzeeColors

/** Icon glyph size as a fraction of the badge box. */
private const val BADGE_ICON_RATIO = 0.52f

/** Semua kategori memakai pasangan warna badge yang sama biar rapi. */
fun categoryBadgeColors(): Pair<Color, Color> = BadgeBlueBg to BadgeBlueFg

/** Category icon in its pastel tint container (one of the 3 colour places). */
@Composable
fun CategoryIconBadge(
    categoryName: String,
    iconKey: String?,
    modifier: Modifier = Modifier,
    size: Int = 44
) {
    val (bg, fg) = categoryBadgeColors()
    Box(
        modifier
            .size(size.dp)
            .background(bg, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            iconForCategory(categoryName, iconKey),
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size((size * BADGE_ICON_RATIO).dp)
        )
    }
}

/** Section title row with an optional trailing text action. */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null
) {
    val colors = MaterialTheme.layzeeColors
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = colors.ink)
        if (actionText != null && onAction != null) {
            Text(
                actionText,
                style = MaterialTheme.typography.labelLarge,
                color = colors.inkSecondary,
                modifier = Modifier.clickable { onAction() }
            )
        }
    }
}

/** Pill account chip; selected = ink background (status, not brand colour). */
@Composable
fun AccountChip(
    name: String,
    balanceText: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.layzeeColors
    val bg = if (selected) colors.selectedBg else colors.surfaceSoft
    val fg = if (selected) colors.selectedFg else colors.ink
    Row(
        modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(name, style = MaterialTheme.typography.labelLarge, color = fg)
        Spacer(Modifier.width(LayzeeSpacing.sm))
        Text(balanceText, style = MaterialTheme.typography.labelMedium, color = fg.copy(alpha = 0.75f))
    }
}

/** The one primary action style: ink pill, generous height for thumbs. */
@Composable
fun LayzeePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = MaterialTheme.layzeeColors
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(16.dp),
        elevation = ButtonDefaults.buttonElevation(0.dp),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = colors.selectedBg,
                contentColor = colors.selectedFg,
                disabledContainerColor = colors.surfaceSoft,
                disabledContentColor = colors.inkSecondary
            )
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** Optional call-to-action rendered under an [EmptyState]. */
data class EmptyStateAction(val text: String, val onClick: () -> Unit)

/** Calm empty state: soft circle icon, title, one-line hint, optional action. */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    action: EmptyStateAction? = null
) {
    val colors = MaterialTheme.layzeeColors
    Column(
        modifier.fillMaxWidth().padding(vertical = LayzeeSpacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(72.dp)
                .background(colors.surfaceSoft, RoundedCornerShape(999.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = colors.inkSecondary, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(LayzeeSpacing.lg))
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.ink,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(LayzeeSpacing.xs))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkSecondary,
            textAlign = TextAlign.Center
        )
        if (action != null) {
            Spacer(Modifier.height(LayzeeSpacing.lg))
            Button(
                onClick = action.onClick,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(46.dp),
                elevation = ButtonDefaults.buttonElevation(0.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.brand, contentColor = colors.selectedFg)
            ) {
                Text(action.text, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
