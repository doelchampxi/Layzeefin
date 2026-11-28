package com.layzee.finance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.layzee.finance.ui.icons.PhosphorIcons
import com.layzee.finance.ui.theme.LayzeeFinanceTheme
import com.layzee.finance.ui.theme.layzeeColors
import org.junit.Rule
import org.junit.Test

/** Icon sheet for the Phosphor swap checkpoint (Task 3B). */
class IconSheetScreenshotTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    @Composable
    private fun Sheet(icons: List<Pair<String, ImageVector>>, isDark: Boolean) {
        LayzeeFinanceTheme(darkTheme = isDark) {
            val colors = MaterialTheme.layzeeColors
            Column(Modifier.background(colors.background).padding(16.dp)) {
                icons.chunked(6).forEach { rowIcons ->
                    Row {
                        rowIcons.forEach { (label, icon) ->
                            Column(
                                Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = colors.ink,
                                    modifier = Modifier.size(30.dp)
                                )
                                Text(
                                    text = label,
                                    fontSize = 7.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = colors.inkSecondary
                                )
                            }
                        }
                        repeat(6 - rowIcons.size) { Spacer(Modifier.weight(1f)) }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }

    private val utilityIcons: List<Pair<String, ImageVector>> =
        listOf(
            "NAV Catat" to NavIcons.Record,
            "NAV Tabungan" to NavIcons.Savings,
            "NAV Utang" to NavIcons.Debt,
            "NAV Laporan" to NavIcons.Report,
            "NAV Setelan" to NavIcons.Settings,
            "calendar" to PhosphorIcons.CalendarMonth,
            "plus" to PhosphorIcons.Add,
            "minus" to PhosphorIcons.Remove,
            "trash" to PhosphorIcons.Delete,
            "pencil" to PhosphorIcons.Edit,
            "eye" to PhosphorIcons.Visibility,
            "eye-slash" to PhosphorIcons.VisibilityOff,
            "fingerprint" to PhosphorIcons.Fingerprint,
            "caret-down" to PhosphorIcons.ExpandMore,
            "caret-up" to PhosphorIcons.ExpandLess,
            "caret-left" to PhosphorIcons.ChevronLeft,
            "caret-right" to PhosphorIcons.ChevronRight,
            "drag" to PhosphorIcons.DragHandle,
            "x" to PhosphorIcons.Close,
            "check" to PhosphorIcons.Check,
            "search" to PhosphorIcons.Search,
            "restore" to PhosphorIcons.Restore,
            "lock" to PhosphorIcons.Lock,
            "list" to PhosphorIcons.List,
            "translate" to PhosphorIcons.Language,
            "funnel" to PhosphorIcons.FilterList,
            "file-text" to PhosphorIcons.Description,
            "moon" to PhosphorIcons.DarkMode,
            "calculator" to PhosphorIcons.Calculate,
            "database" to PhosphorIcons.Backup,
            "backspace" to PhosphorIcons.Backspace,
            "arrow-down" to PhosphorIcons.ArrowDownward
        )

    @Test
    fun iconSheetCategories_light() {
        paparazzi.snapshot { Sheet(availableCategoryIcons, isDark = false) }
    }

    @Test
    fun iconSheetCategories_dark() {
        paparazzi.snapshot { Sheet(availableCategoryIcons, isDark = true) }
    }

    @Test
    fun iconSheetUtility_light() {
        paparazzi.snapshot { Sheet(utilityIcons, isDark = false) }
    }

    @Test
    fun iconSheetUtility_dark() {
        paparazzi.snapshot { Sheet(utilityIcons, isDark = true) }
    }
}
