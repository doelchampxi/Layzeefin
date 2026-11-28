package com.layzee.finance.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

/**
 * Daak-clean layout with the Money Manager palette: white-first surfaces,
 * ink text, brand blue for actions/selection/income, red for expense,
 * coral for the quick-add +. Dynamic color stays OFF so the identity is
 * identical on every device.
 */
private val LightColorScheme =
    lightColorScheme(
        primary = BrandBlue,
        onPrimary = Neutral100,
        primaryContainer = Neutral92,
        onPrimaryContainer = Ink,
        inversePrimary = Neutral80,
        secondary = Neutral30,
        onSecondary = Neutral100,
        secondaryContainer = Neutral92,
        onSecondaryContainer = Neutral17,
        tertiary = Neutral50,
        onTertiary = Neutral100,
        tertiaryContainer = Neutral92,
        onTertiaryContainer = Neutral17,
        background = AppBackground,
        onBackground = Ink,
        surface = Neutral100,
        onSurface = Ink,
        surfaceVariant = Neutral92,
        onSurfaceVariant = InkSecondary,
        surfaceTint = Ink,
        inverseSurface = Neutral10,
        inverseOnSurface = Neutral95,
        error = ExpenseRed,
        onError = Neutral100,
        errorContainer = ExpenseTone90,
        onErrorContainer = ExpenseTone30,
        outline = Neutral90,
        outlineVariant = Neutral92,
        scrim = Neutral0
    )

private val DarkColorScheme =
    darkColorScheme(
        primary = IncomeTone80,
        onPrimary = Neutral10,
        primaryContainer = Neutral24,
        onPrimaryContainer = Neutral90,
        inversePrimary = Neutral40,
        secondary = Neutral80,
        onSecondary = Neutral17,
        secondaryContainer = Neutral24,
        onSecondaryContainer = Neutral90,
        tertiary = Neutral70,
        onTertiary = Neutral17,
        tertiaryContainer = Neutral24,
        onTertiaryContainer = Neutral90,
        background = Neutral6,
        onBackground = Neutral95,
        surface = Neutral12,
        onSurface = Neutral95,
        surfaceVariant = Neutral22,
        onSurfaceVariant = Neutral60,
        surfaceTint = Neutral95,
        inverseSurface = Neutral90,
        inverseOnSurface = Neutral17,
        error = ExpenseTone80,
        onError = ExpenseTone30,
        errorContainer = ExpenseTone30,
        onErrorContainer = ExpenseTone90,
        outline = Neutral30,
        outlineVariant = Neutral24,
        scrim = Neutral0
    )

@Composable
fun LayzeeFinanceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val layzeeColors = if (darkTheme) DarkLayzeeColors else LightLayzeeColors

    CompositionLocalProvider(LocalLayzeeColors provides layzeeColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = LayzeeShapes,
            content = content
        )
    }
}
