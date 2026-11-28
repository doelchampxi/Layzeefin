package com.layzee.finance.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Layer 2 — SEMANTICS. What a color MEANS in Layzee Finance (Daak-clean
 * layout, Money Manager palette, tap-first soul). Screens and components
 * read these, never raw tokens. The palette's signature: income is the
 * brand blue, expense is red, the quick-add + is coral. Selected states
 * take the brand blue; body text stays ink.
 */
@Immutable
data class LayzeeColors(
    val ink: Color,
    val inkSecondary: Color,
    val background: Color,
    val surface: Color,
    val surfaceSoft: Color,
    val border: Color,
    val brand: Color,
    val fab: Color,
    val expense: Color,
    val expenseSoft: Color,
    val income: Color,
    val incomeSoft: Color,
    val success: Color,
    val selectedBg: Color,
    val selectedFg: Color,
    val isDark: Boolean
)

val LightLayzeeColors =
    LayzeeColors(
        ink = Ink,
        inkSecondary = InkSecondary,
        background = AppBackground,
        surface = Neutral100,
        surfaceSoft = Neutral92,
        border = Neutral90,
        brand = BrandBlue,
        fab = FabRed,
        expense = ExpenseRed,
        expenseSoft = ExpenseTone95,
        income = BrandBlue,
        incomeSoft = IncomeTone95,
        success = SuccessGreen,
        selectedBg = BrandBlue,
        selectedFg = Neutral100,
        isDark = false
    )

val DarkLayzeeColors =
    LayzeeColors(
        ink = Neutral95,
        inkSecondary = Neutral60,
        background = Neutral6,
        surface = Neutral12,
        surfaceSoft = Neutral22,
        border = Neutral24,
        brand = IncomeTone80,
        fab = ExpenseTone80,
        expense = ExpenseTone80,
        expenseSoft = ExpenseTone30,
        income = IncomeTone80,
        incomeSoft = IncomeTone30,
        success = SuccessGreen,
        selectedBg = IncomeTone80,
        selectedFg = Neutral10,
        isDark = true
    )

val LocalLayzeeColors = staticCompositionLocalOf { LightLayzeeColors }

val MaterialTheme.layzeeColors: LayzeeColors
    @Composable
    get() = LocalLayzeeColors.current
