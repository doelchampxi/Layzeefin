package com.layzee.finance

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.layzee.finance.ui.settings.SettingsHomeActions
import com.layzee.finance.ui.settings.SettingsHomeContent
import com.layzee.finance.ui.settings.SettingsHomeState
import com.layzee.finance.ui.theme.LayzeeFinanceTheme
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Beranda Settings adaptif satu layar (perintah Bang): tidak bisa digeser,
 * jarak vertikal diskala mengikuti tinggi layar, slot Ubah PIN selalu
 * dicadangkan sehingga layout tidak bergeser saat PIN dihidup-matikan.
 * Geser hanya cadangan di keadaan ekstrem (landscape sangat pendek).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "in-w360dp-h800dp-xhdpi")
class SettingsHomeAdaptiveTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun fakeState(lockMode: String) = SettingsHomeState(
        theme = "system",
        languageLabel = "Indonesia",
        currencyLabel = "Rupiah",
        lockMode = lockMode,
        accountsSummary = "4 akun • total Rp 36.676.000",
        categoriesSummary = "12 kategori • 101 subkategori",
        storesSummary = "31 toko",
        dataSummary = "Backup • Ekspor Data"
    )

    private fun actions(onLockPick: (String) -> Unit = {}) = SettingsHomeActions(
        onThemePick = {},
        onLanguageClick = {},
        onCurrencyClick = {},
        onLockPick = onLockPick,
        onChangePinClick = {},
        onNavigate = {}
    )

    @Composable
    private fun SizedHome(
        widthDp: Int,
        heightDp: Int,
        fontScale: Float,
        lockMode: String,
        onLockPick: (String) -> Unit = {}
    ) {
        CompositionLocalProvider(
            LocalDensity provides Density(density = DENSITY, fontScale = fontScale)
        ) {
            Box(Modifier.size(widthDp.dp, heightDp.dp)) {
                SettingsHomeContent(
                    state = fakeState(lockMode),
                    actions = actions(onLockPick)
                )
            }
        }
    }

    @Test
    fun friendGeometry_largeFont_fitsOneScreen_lockOff() {
        composeRule.setContent {
            LayzeeFinanceTheme {
                SizedHome(
                    widthDp = 360,
                    heightDp = 800,
                    fontScale = 1.3f,
                    lockMode = "none"
                )
            }
        }
        settle()
        // Tanpa geser: baris terakhir langsung terlihat dan di dalam layar.
        composeRule.onNodeWithText("Data & Backup").assertIsDisplayed()
        assertBottomWithin("Data & Backup", 800)
        assertBottomWithin("Backup • Ekspor Data", 800)
        composeRule.onNodeWithText("Ubah PIN").assertDoesNotExist()
    }

    @Test
    fun friendGeometry_largeFont_fitsOneScreen_lockOn() {
        composeRule.setContent {
            LayzeeFinanceTheme {
                SizedHome(
                    widthDp = 360,
                    heightDp = 800,
                    fontScale = 1.3f,
                    lockMode = "pin"
                )
            }
        }
        settle()
        composeRule.onNodeWithText("Ubah PIN").assertIsDisplayed()
        composeRule.onNodeWithText("Data & Backup").assertIsDisplayed()
        assertBottomWithin("Data & Backup", 800)
        assertBottomWithin("Backup • Ekspor Data", 800)
    }

    @Test
    fun changePinSlotReserved_navPositionsDoNotShiftWhenLockToggled() {
        composeRule.setContent {
            LayzeeFinanceTheme {
                var lockMode by remember { mutableStateOf("none") }
                SizedHome(
                    widthDp = 360,
                    heightDp = 800,
                    fontScale = 1.3f,
                    lockMode = lockMode,
                    onLockPick = { lockMode = it }
                )
            }
        }
        settle()
        val accountsTopBefore = top("Kelola Akun")
        val dataTopBefore = top("Data & Backup")
        composeRule.onNodeWithText("Ubah PIN").assertDoesNotExist()

        composeRule.onNodeWithText("PIN").performClick()
        settle()

        composeRule.onNodeWithText("Ubah PIN").assertIsDisplayed()
        assertEquals(accountsTopBefore, top("Kelola Akun"), POSITION_TOLERANCE_PX)
        assertEquals(dataTopBefore, top("Data & Backup"), POSITION_TOLERANCE_PX)
        assertBottomWithin("Data & Backup", 800)
    }

    @Test
    fun tallScreen_fitsOneScreen() {
        composeRule.setContent {
            LayzeeFinanceTheme {
                SizedHome(
                    widthDp = 412,
                    heightDp = 915,
                    fontScale = 1.0f,
                    lockMode = "pin"
                )
            }
        }
        settle()
        assertBottomWithin("Data & Backup", 915)
        assertBottomWithin("Backup • Ekspor Data", 915)
        assertTrue(top("Pengaturan") >= 0f)
    }

    @Test
    fun tallScreen_lockOff_reservedSlotHoleIsReasonableAndDoesNotShift() {
        composeRule.setContent {
            LayzeeFinanceTheme {
                var lockMode by remember { mutableStateOf("none") }
                SizedHome(
                    widthDp = 412,
                    heightDp = 915,
                    fontScale = 1.0f,
                    lockMode = lockMode,
                    onLockPick = { lockMode = it }
                )
            }
        }
        settle()
        // Lubang slot permanen saat kunci mati: jarak bawah segmented
        // Kunci Aplikasi ke judul Kelola Akun, diukur dari teks segmen
        // terpilih (termasuk padding segmen di bawah teks). Harus terasa
        // seperti jarak seksi wajar, bukan kekosongan besar.
        val holeDp = (top("Kelola Akun") - bottom("Tanpa Kunci")) / DENSITY
        println("PIN_SLOT_HOLE_DP=$holeDp")
        assertTrue(
            "lubang slot Ubah PIN $holeDp dp melebihi ambang $MAX_HOLE_DP dp",
            holeDp <= MAX_HOLE_DP
        )
        assertBottomWithin("Data & Backup", 915)
        val accountsTopBefore = top("Kelola Akun")
        val dataTopBefore = top("Data & Backup")

        composeRule.onNodeWithText("PIN").performClick()
        settle()

        composeRule.onNodeWithText("Ubah PIN").assertIsDisplayed()
        assertEquals(accountsTopBefore, top("Kelola Akun"), POSITION_TOLERANCE_PX)
        assertEquals(dataTopBefore, top("Data & Backup"), POSITION_TOLERANCE_PX)
        assertBottomWithin("Data & Backup", 915)
    }

    @Test
    fun extremeShortLandscape_scrollFallbackOnly() {
        composeRule.setContent {
            LayzeeFinanceTheme {
                SizedHome(
                    widthDp = 800,
                    heightDp = 360,
                    fontScale = 1.0f,
                    lockMode = "none"
                )
            }
        }
        settle()
        // Keadaan ekstrem: isi memang tidak muat satu layar (baris
        // terakhir di bawah lipatan), cadangan geser aktif dan baris
        // terakhir bisa dicapai dengan menggeser.
        composeRule.onNodeWithText("Data & Backup").assertIsNotDisplayed()
        composeRule.onNodeWithText("Data & Backup")
            .performScrollTo()
            .assertIsDisplayed()
    }

    private fun top(text: String): Float = composeRule.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    private fun bottom(text: String): Float = composeRule.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.bottom

    private fun assertBottomWithin(text: String, heightDp: Int) {
        val bottom = bottom(text)
        assertTrue(
            "$text bottom $bottom px exceeds ${heightDp}dp screen",
            bottom <= heightDp * DENSITY + POSITION_TOLERANCE_PX
        )
        assertTrue(abs(bottom) > 0f)
    }

    /** Pompa main looper Robolectric sampai header ter-layout (pola SettingsHomeTest). */
    private fun settle() {
        repeat(30) {
            shadowOf(Looper.getMainLooper()).idle()
            composeRule.waitForIdle()
            val ready = composeRule.onAllNodesWithText("Pengaturan")
                .fetchSemanticsNodes().any { it.boundsInRoot.height > 0f }
            if (ready) return
            Thread.sleep(100)
        }
    }

    private companion object {
        const val DENSITY = 2f
        const val POSITION_TOLERANCE_PX = 1f

        /** Ambang lubang slot Ubah PIN di layar tinggi (dp, dari teks segmen). */
        const val MAX_HOLE_DP = 75f
    }
}
