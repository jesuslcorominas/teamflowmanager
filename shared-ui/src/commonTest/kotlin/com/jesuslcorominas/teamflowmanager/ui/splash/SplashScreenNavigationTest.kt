package com.jesuslcorominas.teamflowmanager.ui.splash

import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import com.jesuslcorominas.teamflowmanager.domain.analytics.AnalyticsTracker
import com.jesuslcorominas.teamflowmanager.domain.model.ActiveViewRole
import com.jesuslcorominas.teamflowmanager.domain.model.ClubMember
import com.jesuslcorominas.teamflowmanager.domain.model.Team
import com.jesuslcorominas.teamflowmanager.domain.model.User
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetActiveViewRoleUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetCurrentUserUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetTeamUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetUserClubMembershipUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.IsNotificationPermissionGrantedUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.RecoverAbandonedMatchesUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.SyncFcmTokenUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.SynchronizeTimeUseCase
import com.jesuslcorominas.teamflowmanager.ui.test.ComposeUiTestBase
import com.jesuslcorominas.teamflowmanager.viewmodel.SplashViewModel
import com.jesuslcorominas.teamflowmanager.viewmodel.utils.createAppCoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import org.koin.compose.KoinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals

/** The splash leaves once, when both the destination is known and the intro is over. */
@OptIn(ExperimentalTestApi::class)
class SplashScreenNavigationTest : ComposeUiTestBase() {
    private val currentUser = MutableSharedFlow<User?>(replay = 1)
    private var navigations = 0

    @Test
    fun `a destination known before the intro ends waits for it`() =
        runComposeUiTest {
            setSplashScreen()

            currentUser.tryEmit(null)
            advance(SPLASH_INTRO_MILLIS - 200L)
            assertEquals(0, navigations)

            advance(400)
            assertEquals(1, navigations)
        }

    @Test
    fun `a destination that arrives after the intro is followed right away`() =
        runComposeUiTest {
            setSplashScreen()

            advance(SPLASH_INTRO_MILLIS + 1000L)
            assertEquals(0, navigations)

            currentUser.tryEmit(null)
            advance(100)
            assertEquals(1, navigations)
        }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun `it navigates only once even if the destination is worked out again`() =
        runComposeUiTest {
            val viewModel = setSplashScreen()
            currentUser.tryEmit(null)
            advance(SPLASH_INTRO_MILLIS + 200L)
            assertEquals(1, navigations)

            // Without the replayed user the state really goes back to Loading before settling again.
            currentUser.resetReplayCache()
            viewModel.refresh()
            advance(100)
            assertEquals(SplashViewModel.UiState.Loading, viewModel.uiState.value)
            currentUser.tryEmit(null)
            advance(5000)

            assertEquals(SplashViewModel.UiState.NotAuthenticated, viewModel.uiState.value)
            assertEquals(1, navigations)
        }

    @Test
    fun `with the system animations off there is nothing to wait for`() =
        runComposeUiTest(effectContext = NoAnimations) {
            setSplashScreen()

            currentUser.tryEmit(null)
            advance(100)

            assertEquals(1, navigations)
        }

    private fun ComposeUiTest.setSplashScreen(): SplashViewModel {
        mainClock.autoAdvance = false
        val viewModel =
            SplashViewModel(
                getTeam = NoTeam,
                getCurrentUser = ControlledCurrentUser(currentUser),
                getUserClubMembership = NoClubMembership,
                synchronizeTimeUseCase = NoOpSynchronizeTime,
                syncFcmTokenUseCase = NoOpSyncFcmToken,
                isNotificationPermissionGranted = NotificationPermissionDenied,
                getActiveViewRole = CoachViewRole,
                recoverAbandonedMatches = NoAbandonedMatches,
                appScope = createAppCoroutineScope(),
            )
        setContent {
            KoinApplication(application = { modules(module { single<AnalyticsTracker> { NoOpAnalyticsTracker } }) }) {
                SplashScreen(
                    viewModel = viewModel,
                    onNavigateToLogin = { navigations++ },
                    onNavigateToClubSelection = {},
                    onNavigateToAwaitTeam = {},
                    onNavigateToTeamList = {},
                    onNavigateToMatches = {},
                )
            }
        }
        return viewModel
    }

    /** Lets the ViewModel, which does not run on the test clock, catch up before and after moving it. */
    private fun ComposeUiTest.advance(millis: Long) {
        waitForIdle()
        mainClock.advanceTimeBy(millis)
        waitForIdle()
    }

    private object NoAnimations : MotionDurationScale {
        override val scaleFactor = 0f
    }

    private class ControlledCurrentUser(private val user: Flow<User?>) : GetCurrentUserUseCase {
        override fun invoke(): Flow<User?> = user
    }

    private object NoTeam : GetTeamUseCase {
        override fun invoke(): Flow<Team?> = flowOf(null)
    }

    private object NoClubMembership : GetUserClubMembershipUseCase {
        override fun invoke(): Flow<ClubMember?> = flowOf(null)
    }

    private object NoOpSynchronizeTime : SynchronizeTimeUseCase {
        override suspend fun invoke() = Unit
    }

    private object NoOpSyncFcmToken : SyncFcmTokenUseCase {
        override suspend fun invoke(
            userId: String,
            platform: String,
            clubRemoteId: String?,
        ) = Unit
    }

    private object NotificationPermissionDenied : IsNotificationPermissionGrantedUseCase {
        override fun invoke(): Boolean = false
    }

    private object CoachViewRole : GetActiveViewRoleUseCase {
        override fun invoke(): ActiveViewRole = ActiveViewRole.Coach
    }

    private object NoAbandonedMatches : RecoverAbandonedMatchesUseCase {
        override suspend fun invoke(): Int = 0
    }

    private object NoOpAnalyticsTracker : AnalyticsTracker {
        override fun logEvent(
            eventName: String,
            params: Map<String, Any>,
        ) = Unit

        override fun logScreenView(
            screenName: String,
            screenClass: String?,
        ) = Unit

        override fun setUserId(userId: String?) = Unit

        override fun setUserProperty(
            key: String,
            value: String?,
        ) = Unit
    }
}
