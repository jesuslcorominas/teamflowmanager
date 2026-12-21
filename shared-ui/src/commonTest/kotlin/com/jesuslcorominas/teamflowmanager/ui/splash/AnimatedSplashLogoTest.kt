package com.jesuslcorominas.teamflowmanager.ui.splash

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import com.jesuslcorominas.teamflowmanager.ui.test.ComposeUiTestBase
import org.jetbrains.compose.resources.stringResource
import teamflowmanager.shared_ui.generated.resources.Res
import teamflowmanager.shared_ui.generated.resources.app_name
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class AnimatedSplashLogoTest : ComposeUiTestBase() {
    @Test
    fun `the splash is announced as progress and settles once the intro is over`() =
        runComposeUiTest {
            var appName by mutableStateOf("")
            setContent {
                appName = stringResource(Res.string.app_name)
                AnimatedSplashLogo()
            }
            waitForIdle()

            onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertIsDisplayed()
            onNodeWithText(appName.uppercase()).assertIsDisplayed()
        }
}
