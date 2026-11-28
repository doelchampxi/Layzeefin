@file:Suppress("MagicNumber") // Type scale: size/line-height literals ARE the definition.

package com.layzee.finance.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.layzee.finance.R

/** Plus Jakarta Sans (OFL), bundled static weights 400/500/600/700/800. */
val PlusJakartaSans =
    FontFamily(
        Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
        Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
        Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
        Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold),
        Font(R.font.plus_jakarta_sans_extrabold, FontWeight.ExtraBold)
    )

private fun style(weight: FontWeight, size: Int, lineHeight: Int, spacing: Float = 0f) = TextStyle(
    fontFamily = PlusJakartaSans,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = spacing.sp
)

/** Full 15-role Material 3 type scale on Plus Jakarta Sans. */
val Typography =
    Typography(
        displayLarge = style(FontWeight.ExtraBold, 57, 64, -0.25f),
        displayMedium = style(FontWeight.ExtraBold, 45, 52),
        displaySmall = style(FontWeight.Bold, 36, 44),
        headlineLarge = style(FontWeight.Bold, 32, 40),
        headlineMedium = style(FontWeight.Bold, 28, 36),
        headlineSmall = style(FontWeight.SemiBold, 24, 32),
        titleLarge = style(FontWeight.SemiBold, 22, 28),
        titleMedium = style(FontWeight.SemiBold, 16, 24, 0.15f),
        titleSmall = style(FontWeight.SemiBold, 14, 20, 0.1f),
        bodyLarge = style(FontWeight.Normal, 16, 24, 0.5f),
        bodyMedium = style(FontWeight.Normal, 14, 20, 0.25f),
        bodySmall = style(FontWeight.Normal, 12, 16, 0.4f),
        labelLarge = style(FontWeight.SemiBold, 14, 20, 0.1f),
        labelMedium = style(FontWeight.Medium, 12, 16, 0.5f),
        labelSmall = style(FontWeight.Medium, 11, 16, 0.5f)
    )
