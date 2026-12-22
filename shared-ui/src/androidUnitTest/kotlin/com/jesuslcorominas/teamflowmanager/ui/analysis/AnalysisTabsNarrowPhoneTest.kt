package com.jesuslcorominas.teamflowmanager.ui.analysis

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.jesuslcorominas.teamflowmanager.ui.test.ComposeUiTestBase
import com.jesuslcorominas.teamflowmanager.viewmodel.AnalysisTab
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Without native graphics Robolectric measures text about one pixel per character and every label fits.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "es-w360dp-h640dp")
@OptIn(ExperimentalTestApi::class)
class AnalysisTabsNarrowPhoneTest : ComposeUiTestBase() {
    @Test
    fun `every label is whole and reachable on a narrow phone`() = runComposeUiTest { assertLabelsAreWhole(fontScale = 1f) }

    @Test
    fun `every label is whole and reachable with large text`() = runComposeUiTest { assertLabelsAreWhole(fontScale = 2f) }

    private fun ComposeUiTest.assertLabelsAreWhole(fontScale: Float) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                AnalysisTabs(selectedTab = AnalysisTab.TIMES, onTabSelected = {}, modifier = Modifier.width(360.dp))
            }
        }
        waitForIdle()

        listOf("TIEMPOS", "GOLEADORES", "RESULTADOS").forEach { label ->
            onNodeWithText(label).performScrollTo().assertIsDisplayed()
            val layouts = mutableListOf<TextLayoutResult>()
            onNodeWithText(label, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val paragraph = layouts.single().multiParagraph
            assertEquals(1, paragraph.lineCount, label)
            // hasVisualOverflow is always true for text that cannot wrap, so compare the real widths.
            assertTrue(layouts.single().size.width >= paragraph.maxIntrinsicWidth, label)
        }
    }
}
