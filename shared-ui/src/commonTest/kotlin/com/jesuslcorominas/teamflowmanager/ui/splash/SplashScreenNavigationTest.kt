package com.jesuslcorominas.teamflowmanager.ui.splash

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import com.jesuslcorominas.teamflowmanager.ui.test.ComposeUiTestBase
import com.jesuslcorominas.teamflowmanager.viewmodel.SplashViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlin.test.Test
import kotlin.test.assertEquals

/** The splash leaves once, when both the destination is known and the intro is over. */
@OptIn(ExperimentalTestApi::class)
class SplashScreenNavigationTest : ComposeUiTestBase() {
    private val splash = SplashScreenFixture()

    @Test
    fun `a destination known before the intro ends waits for it`() =
        runComposeUiTest {
            splash.setContent(this)

            splash.currentUser.tryEmit(null)
            splash.advance(this, SPLASH_INTRO_MILLIS - 200L)
            assertEquals(0, splash.navigations)

            splash.advance(this, 400)
            assertEquals(1, splash.navigations)
        }

    @Test
    fun `a destination that arrives after the intro is followed right away`() =
        runComposeUiTest {
            splash.setContent(this)

            splash.advance(this, SPLASH_INTRO_MILLIS + 1000L)
            assertEquals(0, splash.navigations)

            splash.currentUser.tryEmit(null)
            splash.advance(this, 100)
            assertEquals(1, splash.navigations)
        }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun `it navigates only once even if the destination is worked out again`() =
        runComposeUiTest {
            val viewModel = splash.setContent(this)
            splash.currentUser.tryEmit(null)
            splash.advance(this, SPLASH_INTRO_MILLIS + 200L)
            assertEquals(1, splash.navigations)

            // Without the replayed user the state really goes back to Loading before settling again.
            splash.currentUser.resetReplayCache()
            viewModel.refresh()
            splash.advance(this, 100)
            assertEquals(SplashViewModel.UiState.Loading, viewModel.uiState.value)
            splash.currentUser.tryEmit(null)
            splash.advance(this, 5000)

            assertEquals(SplashViewModel.UiState.NotAuthenticated, viewModel.uiState.value)
            assertEquals(1, splash.navigations)
        }
}
