package com.layzee.finance

import android.app.Application
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.layzee.finance.ui.settings.EditCategoryTagRows
import com.layzee.finance.ui.theme.LayzeeFinanceTheme
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Regression test untuk flicker Settings (13 Des 2026): tinggi baris kategori
 * dan subkategori ditulis ke state dari onSizeChanged pada tiap layout pass.
 * Saat keyboard mengubah ukuran jendela, baris diukur ulang, tulisannya
 * menjadwalkan recomposition, dan layar flicker. Fix-nya membekukan tiap
 * tinggi baris pada pengukuran pertama yang valid, jadi state tidak bisa
 * berubah lagi dan loop itu mustahil di HP mana pun, berapa pun ukuran layar
 * dan fontnya. Dirender pada geometri HP yang flicker (360x800dp, xhdpi,
 * fontScale 1.3), sama seperti HomeScreenSaveButtonRegressionTest.
 *
 * Catatan test: baris subkategori diuji lewat EditCategoryTagRows yang
 * diekstrak dari EditCategoryDialog, bukan lewat dialognya langsung. Di
 * Robolectric, text field dialog yang ter-fokus membuat waitForIdle tidak
 * pernah kembali (kursor berkedip adalah animasi tak berujung), jadi dialog
 * tidak bisa diuji lewat compose test; baris-barisnya sendiri tidak punya
 * masalah itu dan logika freeze + drag-nya identik.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class SettingsFlickerRegressionTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun editCategoryTagRows_rowHeightFrozen_dragPitchDoesNotFollowTallRow() {
        val tags = mutableStateListOf<Tag>().apply {
            addAll(shortTags(32))
            add(Tag(name = longTagName))
        }
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(2.0f, 1.3f)) {
                LayzeeFinanceTheme {
                    Column(modifier = Modifier.fillMaxSize()) {
                        EditCategoryTagRows(tags = tags, onDraggingActiveChange = {})
                    }
                }
            }
        }
        composeRule.waitForIdle()
        // Seret "Sub 02" ke bawah sejauh satu tinggi baris pendek (96px =
        // 48dp tombol sentuh x density 2.0). Dengan pitch beku 96px, seretan
        // ini genap satu baris, jadi tag pindah satu posisi. Tanpa freeze,
        // pitch mengikuti baris panjang (~900px) dan seretan 96px tidak
        // cukup untuk pindah satu baris pun.
        dragRowHandleDown("Sub 02", NORMAL_ROW_HEIGHT_PX)
        composeRule.waitForIdle()
        assertEquals(
            "Sub 03 should move up after Sub 02 is dragged down one row",
            "Sub 03",
            tags[1].name
        )
        assertEquals("Sub 02 should move down one row", "Sub 02", tags[2].name)
    }

    @Test
    fun settingsCategoryList_dragReorderStillWorksOnShortLargeFontScreen() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = MainViewModel(app)
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(2.0f, 1.3f)) {
                LayzeeFinanceTheme { SettingsScreen(viewModel) }
            }
        }
        viewModel.addCategory(CategoryConfig(name = "Makanan", type = "Pengeluaran", tags = listOf(Tag(name = "Nasi"))))
        viewModel.addCategory(
            CategoryConfig(name = "Transportasi", type = "Pengeluaran", tags = listOf(Tag(name = "Bensin")))
        )
        viewModel.addCategory(
            CategoryConfig(name = "Belanja", type = "Pengeluaran", tags = listOf(Tag(name = "Sayur")))
        )
        // Settings kini beranda menu dulu (plan 18): buka layar Kategori
        // sebelum mencari kartu kategori.
        composeRule.onNodeWithText(app.getString(R.string.set_categories)).performClick()
        composeRule.waitForIdle()
        // Kartu kategori ada di bawah lipatan; gulir dulu sampai kelihatan.
        scrollToText("Makanan")
        centerTextInViewport("Makanan")
        composeRule.waitForIdle()
        // Pitch kartu kategori = tinggi kartu (~112px) + jarak 12dp (24px).
        // Drag sintetis di Robolectric kadang tidak terdaftar di mesin CI
        // yang lambat, jadi ulangi sekali kalau kartunya belum berpindah.
        var moved = false
        repeat(2) {
            if (!moved) {
                dragRowHandleDown("Makanan", CATEGORY_PITCH_PX)
                composeRule.waitForIdle()
                moved = runCatching {
                    composeRule.waitUntil(TIMEOUT_MS) {
                        val transport =
                            composeRule.onAllNodesWithText("Transportasi").fetchSemanticsNodes()
                        val makanan =
                            composeRule.onAllNodesWithText("Makanan").fetchSemanticsNodes()
                        transport.isNotEmpty() && makanan.isNotEmpty() &&
                            transport.first().boundsInRoot.top <
                            makanan.first().boundsInRoot.top
                    }
                }.isSuccess
            }
        }
        check(moved) { "Category card did not move after dragging its handle down" }
    }

    private fun shortTags(count: Int): List<Tag> = (1..count).map { number ->
        Tag(name = "Sub " + number.toString().padStart(2, '0'))
    }

    /**
     * Seret handle baris ke bawah sejauh [distancePx]. Long-press dilakukan
     * bertahap: tekan dulu (di-flush ke detector), majukan jam utama melewati
     * timeout long-press 400ms supaya onDragStart jalan, baru geser dan
     * lepas. Geseran di blok terpisah tetap melanjutkan pointer yang sama
     * karena pelacak pointer hidup di dispatcher, bukan di scope blok.
     * Perhatian: di Robolectric, timeout long-press berjalan di main looper,
     * bukan di jam test Compose; mainClock.advanceTimeBy saja tidak
     * memicunya, jadi jam looper harus dimajukan juga (idleFor).
     */
    private fun dragRowHandleDown(rowText: String, distancePx: Float) {
        val bounds = composeRule.onNodeWithText(rowText).fetchSemanticsNode().boundsInRoot
        // Drag handle ada di kiri baris: 32px di kiri teksnya. Posisi ini
        // dalam koordinat root, jadi injeksi harus lewat onRoot (down memakai
        // koordinat lokal node tempat performTouchInput dipanggil).
        val handle = Offset(bounds.left - 32f, bounds.center.y)
        composeRule.onRoot().performTouchInput { down(handle) }
        // Beri waktu long-press timeout (400ms) berlalu supaya
        // detectDragGesturesAfterLongPress mengenali tahan-lama.
        composeRule.mainClock.advanceTimeBy(LONG_PRESS_HOLD_MS)
        shadowOf(Looper.getMainLooper()).idleFor(LONG_PRESS_HOLD_MS, TimeUnit.MILLISECONDS)
        composeRule.onRoot().performTouchInput {
            moveBy(Offset(0f, distancePx))
            advanceEventTime(100)
            up()
        }
    }

    /** Gulir daftar sampai node bertulisan [text] ter-compose dan terlihat. */
    private fun scrollToText(text: String) {
        repeat(20) {
            val nodes = composeRule.onAllNodesWithText(text).fetchSemanticsNodes()
            val root = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
            if (nodes.isNotEmpty()) {
                val centerY = nodes.first().boundsInRoot.center.y
                // Sudah terlihat (di dalam viewport): berhenti.
                if (centerY in root.top..root.bottom) return
                // Ter-compose tapi di atas viewport (kelewat gulir): gulir turun.
                if (centerY < root.top) {
                    swipeSlowly(root.center.x, root.height * 0.35f, root.height * 0.65f)
                    return@repeat
                }
            }
            // Belum ada / masih di bawah viewport: gulir naik perlahan.
            swipeSlowly(root.center.x, root.height * 0.65f, root.height * 0.35f)
        }
    }

    /** Geser perlahan (tanpa fling) dari [fromY] ke [toY] di posisi [x]. */
    private fun swipeSlowly(x: Float, fromY: Float, toY: Float) {
        composeRule.onRoot().performTouchInput {
            swipe(start = Offset(x, fromY), end = Offset(x, toY), durationMillis = 800)
        }
        shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()
    }

    /** Geser perlahan supaya node tepat di tengah viewport (tanpa fling). */
    private fun centerTextInViewport(text: String) {
        val nodeBounds = composeRule.onNodeWithText(text).fetchSemanticsNode().boundsInRoot
        val rootBounds = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        // Jarak dari tengah node ke tengah viewport; positif = node di atas.
        val delta = rootBounds.center.y - nodeBounds.center.y
        if (kotlin.math.abs(delta) < 1f) return
        swipeSlowly(rootBounds.center.x, nodeBounds.center.y, nodeBounds.center.y + delta)
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
        const val LONG_PRESS_HOLD_MS = 600L
        const val NORMAL_ROW_HEIGHT_PX = 96f
        const val CATEGORY_PITCH_PX = 136f
        val longTagName = "SubkategoriYangSangatPanjang ".repeat(12).trim()
    }
}
