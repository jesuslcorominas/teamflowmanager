package com.jesuslcorominas.teamflowmanager.ui.splash

import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import com.jesuslcorominas.teamflowmanager.ui.components.ORBIT_PERIOD_MILLIS
import com.jesuslcorominas.teamflowmanager.ui.test.ComposeUiTestBase
import org.jetbrains.compose.resources.stringResource
import teamflowmanager.shared_ui.generated.resources.Res
import teamflowmanager.shared_ui.generated.resources.app_name
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class AnimatedSplashLogoTest : ComposeUiTestBase() {
    @Test
    fun `the intro runs to its end by itself`() =
        runComposeUiTest {
            lateinit var frame: State<SplashFrame>
            setContent { frame = rememberSplashFrame() }
            waitForIdle()

            assertEquals(splashFrame(SPLASH_INTRO_MILLIS.toFloat()), frame.value)
        }

    @Test
    fun `the orbit clock takes over from the intro where it ended`() =
        runComposeUiTest {
            // The test harness cancels infinite animations, so the orbit is driven by hand.
            val orbitMillis = mutableFloatStateOf(0f)
            lateinit var frame: State<SplashFrame>
            setContent { frame = rememberSplashFrame(orbitMillis = { orbitMillis }) }
            waitForIdle()
            assertEquals(0f, frame.value.arrowsAngle)

            orbitMillis.floatValue = ORBIT_PERIOD_MILLIS / 4f
            waitForIdle()

            assertEquals(90f, frame.value.arrowsAngle)
        }

    @Test
    fun `the splash is announced as progress and shows the app name`() =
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
