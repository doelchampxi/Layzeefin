@file:Suppress("MagicNumber") // Token file: hex literals ARE the content by definition.

package com.layzee.finance.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Layer 1 — PRIMITIVES. Generated offline by tools/generate_palette.py with
 * Material Color Utilities from the locked anchor seeds; do not hand-edit
 * values here without re-running the generator. Anchors are the exact hexes
 * locked by the Daak-clean spec; scales are HCT tones of those seeds.
 */

// Anchors: Daak-clean layout, Money Manager palette (owner direction
// 2026-11-25; sampled from that app's own store screenshots, not guessed)
val Ink = Color(0xFF26282D)
val InkSecondary = Color(0xFF8A919C)
val AppBackground = Color(0xFFF7F8FA)
val ExpenseRed = Color(0xFFF23B2B)
val BrandBlue = Color(0xFF1899FC)
val FabRed = Color(0xFFFD6153)

// Success/paid green (legacy product colour, kept as an anchor)
val SuccessGreen = Color(0xFF16A34A)

// Neutral scale (seed: ink #191C22)
val Neutral0 = Color(0xFF000000)
val Neutral4 = Color(0xFF0C0E13)
val Neutral6 = Color(0xFF111318)
val Neutral10 = Color(0xFF191C20)
val Neutral12 = Color(0xFF1E2024)
val Neutral17 = Color(0xFF282A2F)
val Neutral22 = Color(0xFF33353A)
val Neutral24 = Color(0xFF37393E)
val Neutral30 = Color(0xFF45474C)
val Neutral40 = Color(0xFF5D5E64)
val Neutral50 = Color(0xFF75777D)
val Neutral60 = Color(0xFF8F9096)
val Neutral70 = Color(0xFFAAABB1)
val Neutral80 = Color(0xFFC5C6CD)
val Neutral90 = Color(0xFFE2E2E9)
val Neutral92 = Color(0xFFE7E8EE)
val Neutral95 = Color(0xFFF0F0F7)
val Neutral98 = Color(0xFFF9F9FF)
val Neutral99 = Color(0xFFFDFBFF)
val Neutral100 = Color(0xFFFFFFFF)

// Expense family (seed: #E14B4B)
val ExpenseTone30 = Color(0xFF930001)
val ExpenseTone40 = Color(0xFFBE0E09)
val ExpenseTone50 = Color(0xFFE22F22)
val ExpenseTone80 = Color(0xFFFFB4A8)
val ExpenseTone90 = Color(0xFFFFDAD5)
val ExpenseTone95 = Color(0xFFFFEDEA)

// Income family (seed: #3F9E4D)
val IncomeTone30 = Color(0xFF00497E)
val IncomeTone40 = Color(0xFF0061A5)
val IncomeTone50 = Color(0xFF007ACD)
val IncomeTone80 = Color(0xFF9FCAFF)
val IncomeTone90 = Color(0xFFD2E4FF)
val IncomeTone95 = Color(0xFFEAF1FF)

// Category badge pastels (muted: chroma capped at 35% in the generator)
val BadgeRedBg = Color(0xFFFFDAD5)
val BadgeRedFg = Color(0xFF7D4239)
val BadgeOrangeBg = Color(0xFFFFDBC9)
val BadgeOrangeFg = Color(0xFF6B4B39)
val BadgeAmberBg = Color(0xFFF7DFBD)
val BadgeAmberFg = Color(0xFF605036)
val BadgeGreenBg = Color(0xFFD0EACB)
val BadgeGreenFg = Color(0xFF425841)
val BadgeTealBg = Color(0xFFD2E7E3)
val BadgeTealFg = Color(0xFF435653)
val BadgeBlueBg = Color(0xFFD2E4FF)
val BadgeBlueFg = Color(0xFF41546C)
val BadgeIndigoBg = Color(0xFFE2DFFF)
val BadgeIndigoFg = Color(0xFF50506E)
val BadgeVioletBg = Color(0xFFEDDCFB)
val BadgeVioletFg = Color(0xFF594E66)
val BadgePinkBg = Color(0xFFFFD9E2)
val BadgePinkFg = Color(0xFF6B4953)
val BadgeBrownBg = Color(0xFFF6DED0)
val BadgeBrownFg = Color(0xFF604F44)

// Pie slices: palet vivid DISAMPEL dari pie chart Money Manager di screenshot resmi
// Play Store-nya (27 Nov 2026, urutan mengikuti peringkat irisan di screenshot itu).
val PieSalmon = Color(0xFFFD6F63)
val PieOrange = Color(0xFFFF9750)
val PieGold = Color(0xFFFFD042)
val PieYellow = Color(0xFFFEE800)
val PieLime = Color(0xFFC1E746)
val PieGreen = Color(0xFF72D36C)
val PieCyan = Color(0xFF66E9DB)
val PieBlue = Color(0xFF73B8E2)
val PiePurple = Color(0xFFA589D6)
val PiePink = Color(0xFFEB7CDB)

// Urutan warna irisan pie Laporan: kategori terbesar dapat warna pertama, dst.
val PieChartColors =
    listOf(
        PieSalmon, PieOrange, PieGold, PieYellow, PieLime,
        PieGreen, PieCyan, PieBlue, PiePurple, PiePink
    )
