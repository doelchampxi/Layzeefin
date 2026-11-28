package com.layzee.finance.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Daak-clean radii: chips are pills, blocks 14, cards 20, sheets 28. */
val LayzeeShapes =
    Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(20.dp),
        extraLarge = RoundedCornerShape(28.dp)
    )

/** Named radii the scale does not cover. */
object LayzeeRadius {
    val block = 14.dp
    val pill = 999.dp
}
