package com.layzee.finance

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.unit.dp
import com.layzee.finance.ui.settings.EditCategoryNewTagRow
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
 * Regresi flicker dialog Edit Kategori saat mengetik (video Bang):
 * kolom Tag Baru singleLine, jadi teks panjang tidak membungkus dan
 * tinggi kolom tidak berubah; isi dialog tidak naik-turun di atas
 * keyboard.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "in-w360dp-h800dp-xhdpi")
class EditCategoryNewTagRowTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun newTagField_heightUnchangedWithLongText() {
        var setText: (String) -> Unit = {}
        composeRule.setContent {
            LayzeeFinanceTheme {
                var newTag by remember { mutableStateOf("Kopi") }
                setText = { newTag = it }
                Box(Modifier.width(320.dp)) {
                    EditCategoryNewTagRow(
                        newTag = newTag,
                        onNewTagChange = { newTag = it },
                        onAdd = {}
                    )
                }
            }
        }
        settle()
        val shortHeight = fieldHeight()

        composeRule.runOnIdle {
            setText(
                "Subkategori dengan nama yang sangat panjang sekali sampai " +
                    "pasti membungkus jadi beberapa baris kalau kolomnya multi-line"
            )
        }
        settle()

        assertEquals(shortHeight, fieldHeight(), HEIGHT_TOLERANCE_PX)
    }

    private fun fieldHeight(): Float = composeRule.onNode(hasSetTextAction()).fetchSemanticsNode().boundsInRoot.height

    /** Pompa main looper Robolectric sampai kolom ter-layout. */
    private fun settle() {
        repeat(30) {
            shadowOf(Looper.getMainLooper()).idle()
            composeRule.waitForIdle()
            val ready = composeRule.onAllNodesWithText("Tag Baru")
                .fetchSemanticsNodes().any { it.boundsInRoot.height > 0f }
            if (ready) return
            Thread.sleep(100)
        }
    }

    private companion object {
        const val HEIGHT_TOLERANCE_PX = 1f
    }
}
