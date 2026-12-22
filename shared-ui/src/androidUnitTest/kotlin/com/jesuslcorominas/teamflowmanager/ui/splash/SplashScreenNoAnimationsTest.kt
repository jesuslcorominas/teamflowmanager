package com.jesuslcorominas.teamflowmanager.ui.splash

import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import com.jesuslcorominas.teamflowmanager.ui.test.ComposeUiTestBase
import org.junit.Assert.assertEquals
import org.junit.Test

/** Android only: runComposeUiTest does not support effectContext on iOS in Compose Multiplatform 1.7.3. */
@OptIn(ExperimentalTestApi::class)
class SplashScreenNoAnimationsTest : ComposeUiTestBase() {
    @Test
    fun `with the system animations off there is nothing to wait for`() =
        runComposeUiTest(effectContext = NoAnimations) {
            val splash = SplashScreenFixture()
            splash.setContent(this)

            splash.currentUser.tryEmit(null)
            splash.advance(this, 100)

            assertEquals(1, splash.navigations)
        }

    private object NoAnimations : MotionDurationScale {
        override val scaleFactor = 0f
    }
}
