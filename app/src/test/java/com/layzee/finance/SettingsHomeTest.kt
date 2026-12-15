package com.layzee.finance

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.layzee.finance.ui.settings.SettingsHomeActions
import com.layzee.finance.ui.settings.SettingsHomeContent
import com.layzee.finance.ui.settings.SettingsHomeState
import com.layzee.finance.ui.settings.SettingsPage
import com.layzee.finance.ui.theme.LayzeeFinanceTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Beranda Settings revisi v2 (mockup disetujui Bang 14 Des 2026): Tampilan
 * dan Keamanan inline, empat baris navigasi tetap page sendiri, baris
 * Ubah PIN hanya tampil saat kunci aktif (slotnya selalu dicadangkan).
 * Beranda adaptif satu layar tanpa geser: semua menu langsung terlihat
 * tanpa performScrollTo.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "in-w360dp-h800dp-xhdpi")
class SettingsHomeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun fakeState(lockMode: String = "none") = SettingsHomeState(
        theme = "system",
        languageLabel = "Indonesia",
        currencyLabel = "Rupiah",
        lockMode = lockMode,
        accountsSummary = "4 akun • total Rp 36.676.000",
        categoriesSummary = "12 kategori • 101 subkategori",
        storesSummary = "31 toko",
        dataSummary = "Backup • Ekspor Data"
    )

    private fun recordingActions(
        themePicks: MutableList<String>,
        lockPicks: MutableList<String>,
        navigations: MutableList<SettingsPage>,
        changePinClicks: MutableList<Boolean>
    ) = SettingsHomeActions(
        onThemePick = { themePicks.add(it) },
        onLanguageClick = {},
        onCurrencyClick = {},
        onLockPick = { lockPicks.add(it) },
        onChangePinClick = { changePinClicks.add(true) },
        onNavigate = { navigations.add(it) }
    )

    @Test
    fun home_inlineControlsAndNavRows_visible() {
        composeRule.setContent {
            LayzeeFinanceTheme {
                SettingsHomeContent(
                    state = fakeState(),
                    actions = recordingActions(
                        mutableListOf(),
                        mutableListOf(),
                        mutableListOf(),
                        mutableListOf()
                    )
                )
            }
        }
        settle()
        // Seksi Tampilan inline
        composeRule.onNodeWithText("Pengaturan").assertIsDisplayed()
        composeRule.onNodeWithText("TAMPILAN").assertIsDisplayed()
        composeRule.onNodeWithText("Tema").assertIsDisplayed()
        composeRule.onNodeWithText("Sistem").assertIsDisplayed()
        composeRule.onNodeWithText("Terang").assertIsDisplayed()
        composeRule.onNodeWithText("Gelap").assertIsDisplayed()
        composeRule.onNodeWithText("Bahasa").assertIsDisplayed()
        composeRule.onNodeWithText("Indonesia").assertIsDisplayed()
        composeRule.onNodeWithText("Mata Uang").assertIsDisplayed()
        composeRule.onNodeWithText("Rupiah").assertIsDisplayed()
        // Seksi Keamanan inline, tanpa kunci = tanpa baris Ubah PIN
        composeRule.onNodeWithText("KEAMANAN").assertIsDisplayed()
        composeRule.onNodeWithText("Kunci Aplikasi").assertIsDisplayed()
        composeRule.onNodeWithText("Tanpa Kunci").assertIsDisplayed()
        composeRule.onNodeWithText("PIN").assertIsDisplayed()
        composeRule.onNodeWithText("Sidik Jari").assertIsDisplayed()
        composeRule.onNodeWithText("Ubah PIN").assertDoesNotExist()
        // Empat baris navigasi + ringkasan; panel footer versi sudah dihapus
        composeRule.onNodeWithText("Kelola Akun").assertIsDisplayed()
        composeRule.onNodeWithText("4 akun • total Rp 36.676.000").assertIsDisplayed()
        composeRule.onNodeWithText("Kategori").assertIsDisplayed()
        composeRule.onNodeWithText("12 kategori • 101 subkategori").assertIsDisplayed()
        composeRule.onNodeWithText("Kelola Toko").assertIsDisplayed()
        composeRule.onNodeWithText("31 toko").assertIsDisplayed()
        composeRule.onNodeWithText("Data & Backup").assertIsDisplayed()
        composeRule.onNodeWithText("Backup • Ekspor Data").assertIsDisplayed()
        composeRule.onNodeWithText("Layzeefin 1.8").assertDoesNotExist()
    }

    @Test
    fun home_changePinRow_visibleWhenLockActive() {
        val changePinClicks = mutableListOf<Boolean>()
        composeRule.setContent {
            LayzeeFinanceTheme {
                SettingsHomeContent(
                    state = fakeState(lockMode = "pin"),
                    actions = recordingActions(
                        mutableListOf(),
                        mutableListOf(),
                        mutableListOf(),
                        changePinClicks
                    )
                )
            }
        }
        settle()
        composeRule.onNodeWithText("Ubah PIN").assertIsDisplayed()
        composeRule.onNodeWithText("Ubah PIN").performClick()
        composeRule.waitForIdle()
        assertEquals(1, changePinClicks.size)
    }

    @Test
    fun home_navRowClick_navigates() {
        val navigations = mutableListOf<SettingsPage>()
        composeRule.setContent {
            LayzeeFinanceTheme {
                SettingsHomeContent(
                    state = fakeState(),
                    actions = recordingActions(
                        mutableListOf(),
                        mutableListOf(),
                        navigations,
                        mutableListOf()
                    )
                )
            }
        }
        settle()
        composeRule.onNodeWithText("Kategori").performClick()
        composeRule.onNodeWithText("Data & Backup").performClick()
        composeRule.waitForIdle()
        assertEquals(
            listOf(SettingsPage.Categories, SettingsPage.Data),
            navigations
        )
    }

    @Test
    fun home_segmentClicks_reportPicks() {
        val themePicks = mutableListOf<String>()
        val lockPicks = mutableListOf<String>()
        composeRule.setContent {
            LayzeeFinanceTheme {
                SettingsHomeContent(
                    state = fakeState(),
                    actions = recordingActions(
                        themePicks,
                        lockPicks,
                        mutableListOf(),
                        mutableListOf()
                    )
                )
            }
        }
        settle()
        composeRule.onNodeWithText("Gelap").performClick()
        composeRule.onNodeWithText("PIN").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("dark"), themePicks)
        assertEquals(listOf("pin"), lockPicks)
    }

    /**
     * Robolectric paused-looper: layout jendela aktivitas tidak jalan hanya
     * dengan waitForIdle; pompa main looper sampai header ter-layout
     * (pola sama dengan HomeScreenSaveButtonRegressionTest).
     */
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
}
