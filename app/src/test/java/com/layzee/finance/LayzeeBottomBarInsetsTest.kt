package com.layzee.finance

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.layzee.finance.ui.components.LayzeeBottomBar
import com.layzee.finance.ui.theme.LayzeeFinanceTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Regression test untuk bottom bar yang ketutup navigation bar sistem di HP
 * navigasi 3 tombol (13 Des 2026): LayzeeBottomBar tidak memakai WindowInsets
 * apa pun, jadi di HP tombol 3 bar sistem menutupi ikon bawah aplikasi.
 * Fix-nya menerapkan windowInsetsPadding(contentWindowInsets) pada bar, jadi
 * tinggi bar bertambah sebesar inset bawah yang diterimanya.
 *
 * Kedua bar dirender berdampingan dalam satu komposisi: satu dengan inset
 * bawah 48dp, satu tanpa inset. Selisih tingginya harus tepat 48dp. Pada
 * kode lama (tanpa windowInsetsPadding) kedua bar sama tinggi, jadi test
 * ini gagal; pada kode baru selisihnya 48dp dan test lulus.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class LayzeeBottomBarInsetsTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun bottomBar_heightGrowsByBottomInset() {
        val labels = listOf("Catat", "Tabung", "Utang", "Laporan", "Setelan")
        composeRule.setContent {
            LayzeeFinanceTheme {
                Column(Modifier.fillMaxWidth()) {
                    LayzeeBottomBar(
                        currentIndex = 0,
                        labels = labels,
                        onSelect = {},
                        modifier = Modifier.testTag("barWithInsets"),
                        contentWindowInsets = WindowInsets(0.dp, 0.dp, 0.dp, 48.dp)
                    )
                    LayzeeBottomBar(
                        currentIndex = 0,
                        labels = labels,
                        onSelect = {},
                        modifier = Modifier.testTag("barWithoutInsets"),
                        contentWindowInsets = WindowInsets(0.dp, 0.dp, 0.dp, 0.dp)
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val withInsets = composeRule.onNodeWithTag("barWithInsets")
            .fetchSemanticsNode().boundsInRoot.height
        val withoutInsets = composeRule.onNodeWithTag("barWithoutInsets")
            .fetchSemanticsNode().boundsInRoot.height
        val expectedDelta = with(composeRule.density) { 48.dp.toPx() }
        assertEquals(
            "Bottom bar with 48dp bottom inset should be 48dp taller than without insets",
            expectedDelta,
            withInsets - withoutInsets,
            1.0f
        )
    }
}
