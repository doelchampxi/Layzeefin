package com.layzee.finance.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.layzee.finance.NavIcons
import com.layzee.finance.ui.theme.LayzeeSpacing
import com.layzee.finance.ui.theme.layzeeColors

private data class NavDest(val label: String, val icon: ImageVector)

/**
 * Plain bottom navigation over the five top-level destinations.
 * Recording happens only through the Home form (back-to-nature brief,
 * 26 Nov 2026): no center +, no quick-add entry point here.
 */
@Composable
fun LayzeeBottomBar(
    currentIndex: Int,
    labels: List<String>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    contentWindowInsets: WindowInsets = WindowInsets.navigationBars
) {
    val colors = MaterialTheme.layzeeColors
    val icons =
        listOf(NavIcons.Record, NavIcons.Savings, NavIcons.Debt, NavIcons.Report, NavIcons.Settings)
    val dests = labels.mapIndexed { i, label -> NavDest(label, icons[i]) }
    Surface(color = colors.surface, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(contentWindowInsets)
                .padding(horizontal = LayzeeSpacing.sm, vertical = LayzeeSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            dests.forEachIndexed { i, dest ->
                NavItem(
                    dest,
                    selected = currentIndex == i,
                    onClick = { onSelect(i) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun NavItem(
    dest: NavDest,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.layzeeColors
    val tint = if (selected) colors.selectedBg else colors.inkSecondary
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(dest.icon, contentDescription = dest.label, tint = tint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(2.dp))
        Text(
            dest.label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}
