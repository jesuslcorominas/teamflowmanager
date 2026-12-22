package com.jesuslcorominas.teamflowmanager.ui.splash

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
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
import com.jesuslcorominas.teamflowmanager.viewmodel.SplashViewModel
import com.jesuslcorominas.teamflowmanager.viewmodel.utils.createAppCoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import org.koin.compose.KoinApplication
import org.koin.dsl.module

/** A [SplashScreen] whose destination is worked out when the test emits a [currentUser]: no user leads to the login. */
@OptIn(ExperimentalTestApi::class)
internal class SplashScreenFixture {
    val currentUser = MutableSharedFlow<User?>(replay = 1)
    var navigations = 0
        private set

    fun setContent(test: ComposeUiTest): SplashViewModel {
        test.mainClock.autoAdvance = false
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
        test.setContent {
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
    fun advance(
        test: ComposeUiTest,
        millis: Long,
    ) {
        test.waitForIdle()
        test.mainClock.advanceTimeBy(millis)
        test.waitForIdle()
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
