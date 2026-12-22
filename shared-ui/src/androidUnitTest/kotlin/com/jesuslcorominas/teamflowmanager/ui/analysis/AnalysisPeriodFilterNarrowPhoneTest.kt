package com.jesuslcorominas.teamflowmanager.ui.analysis

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.jesuslcorominas.teamflowmanager.ui.test.ComposeUiTestBase
import com.jesuslcorominas.teamflowmanager.viewmodel.AnalysisPeriodSelection
import org.jetbrains.compose.resources.stringResource
import org.robolectric.annotation.GraphicsMode
import teamflowmanager.shared_ui.generated.resources.Res
import teamflowmanager.shared_ui.generated.resources.analysis_period_custom
import kotlin.test.Test

// Without native graphics Robolectric measures text about one pixel per character and every chip fits.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@OptIn(ExperimentalTestApi::class)
class AnalysisPeriodFilterNarrowPhoneTest : ComposeUiTestBase() {
    @Test
    fun `the last chip can be reached on a narrow phone with large text`() =
        runComposeUiTest {
            var customLabel = ""
            setContent {
                customLabel = stringResource(Res.string.analysis_period_custom)
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                    AnalysisPeriodFilter(
                        selection = AnalysisPeriodSelection(),
                        onPeriodSelected = {},
                        modifier = Modifier.width(320.dp),
                    )
                }
            }
            waitForIdle()

            onNodeWithText(customLabel).assertIsNotDisplayed()
            onNodeWithText(customLabel).performScrollTo().assertIsDisplayed()
        }
}
