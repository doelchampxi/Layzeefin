package com.layzee.finance

import android.app.Application
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.layzee.finance.ui.theme.LayzeeFinanceTheme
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
 * Regression test for the squeezed Save button: on a short screen with a
 * large system font (360x800dp, fontScale 1.3) the record form is taller
 * than the available space. The form must compress its vertical spacing so
 * the amount field and the Save button keep their natural heights and stay
 * inside the content area instead of being crushed by the Column.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class HomeScreenSaveButtonRegressionTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun saveButtonKeepsFullHeightOnShortLargeFontScreen() {
        renderForm()
        waitForContent()
        settle()
        val saveNodes = composeRule.onAllNodes(hasClickAction() and hasText("SAVE", substring = true))
            .fetchSemanticsNodes()
        assertTrue("Save button must exist", saveNodes.isNotEmpty())
        val bounds = saveNodes.first().boundsInRoot
        assertEquals("Save button height in px (48dp at density 2.0)", 96.0f, bounds.height, 1.0f)
        assertTrue("Save button must start inside the content area", bounds.top > 0.0f)
        assertTrue("Save button must end inside the content area", bounds.bottom <= 1440.0f)
        val fieldNodes = composeRule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes()
        assertTrue("Amount field must exist", fieldNodes.isNotEmpty())
        assertTrue(
            "Amount field must keep a usable height, was ${fieldNodes.first().boundsInRoot.height}px",
            fieldNodes.first().boundsInRoot.height >= 100.0f
        )
    }

    private fun renderForm() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = MainViewModel(app)
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(2.0f, 1.3f)) {
                LayzeeFinanceTheme {
                    Scaffold(
                        bottomBar = { Box(modifier = Modifier.fillMaxWidth().height(80.dp)) }
                    ) { padding ->
                        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
                            HomeScreen(viewModel)
                        }
                    }
                }
            }
        }
    }

    private fun waitForContent() {
        repeat(60) {
            shadowOf(Looper.getMainLooper()).idle()
            composeRule.waitForIdle()
            val ready = composeRule.onAllNodesWithText("SAVE", substring = true)
                .fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithText("Bills", substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
            if (ready) return
            Thread.sleep(250)
        }
    }

    private fun settle() {
        repeat(30) {
            shadowOf(Looper.getMainLooper()).idle()
            composeRule.waitForIdle()
            Thread.sleep(100)
        }
    }
}
