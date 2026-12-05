package com.jesuslcorominas.teamflowmanager.ui.club

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasImeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.text.input.ImeAction
import com.jesuslcorominas.teamflowmanager.domain.analytics.AnalyticsTracker
import com.jesuslcorominas.teamflowmanager.domain.model.User
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetCurrentUserUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.IsNotificationPermissionGrantedUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.JoinClubByCodeUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.JoinClubResult
import com.jesuslcorominas.teamflowmanager.domain.usecase.SyncFcmTokenUseCase
import com.jesuslcorominas.teamflowmanager.ui.test.ComposeUiTestBase
import com.jesuslcorominas.teamflowmanager.viewmodel.JoinClubViewModel
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.KoinApplication
import org.koin.dsl.module
import teamflowmanager.shared_ui.generated.resources.Res
import teamflowmanager.shared_ui.generated.resources.invitation_code_label
import teamflowmanager.shared_ui.generated.resources.join_club_button
import kotlin.test.Test

/**
 * Regression test for #557: on iOS a focused invitation-code field reopened the keyboard when the
 * screen switched to Loading, hiding the button's progress and the club-not-found snackbar.
 */
@OptIn(ExperimentalTestApi::class)
class JoinClubScreenFocusTest : ComposeUiTestBase() {
    @Test
    fun `tapping join club clears the invitation code focus`() =
        runComposeUiTest {
            val screen = setJoinClubScreen()

            val codeField = screen.focusedCodeFieldWithCode()
            onNode(hasClickAction() and hasText(screen.joinButtonLabel)).performClick()

            codeField.assertIsNotFocused()
        }

    @Test
    fun `pressing done on the keyboard clears the invitation code focus`() =
        runComposeUiTest {
            val screen = setJoinClubScreen()

            val codeField = screen.focusedCodeFieldWithCode()
            // Enter on a single-line field runs the same KeyboardActions.onDone as the ✓ key.
            // performImeAction() is not usable here: the iOS test host has no native text input
            // session, so it reports that the handler returned false.
            codeField.performKeyInput { pressKey(Key.Enter) }

            codeField.assertIsNotFocused()
        }

    private fun ComposeUiTest.setJoinClubScreen(): JoinClubScreenLabels {
        val labels = JoinClubScreenLabels(this)
        val viewModel =
            JoinClubViewModel(
                joinClubByCodeUseCase = NeverEndingJoinClubByCode,
                getCurrentUser = NoCurrentUser,
                syncFcmTokenUseCase = NoOpSyncFcmToken,
                isNotificationPermissionGranted = NotificationPermissionDenied,
                analyticsTracker = NoOpAnalyticsTracker,
            )
        setContent {
            KoinApplication(application = { modules(module { single<AnalyticsTracker> { NoOpAnalyticsTracker } }) }) {
                // Read the labels from the resources: the locale differs between Android and iOS runs.
                labels.codeFieldLabel = stringResource(Res.string.invitation_code_label)
                labels.joinButtonLabel = stringResource(Res.string.join_club_button)
                JoinClubScreen(onClubJoined = {}, viewModel = viewModel)
            }
        }
        waitForIdle()
        return labels
    }

    private class JoinClubScreenLabels(private val test: ComposeUiTest) {
        var codeFieldLabel = ""
        var joinButtonLabel = ""

        fun focusedCodeFieldWithCode(): SemanticsNodeInteraction {
            // Not hasSetTextAction(): the field turns read-only in Loading and loses that action.
            val codeField = test.onNode(hasImeAction(ImeAction.Done) and hasText(codeFieldLabel))
            codeField.performClick()
            // Without this the test would pass even if the field never got the focus.
            codeField.assertIsFocused()
            codeField.performTextInput(VALID_CODE)
            codeField.assertIsFocused()
            return codeField
        }
    }

    /** Keeps the screen in Loading, the state in which iOS brought the keyboard back. */
    private object NeverEndingJoinClubByCode : JoinClubByCodeUseCase {
        override suspend fun invoke(invitationCode: String): JoinClubResult = awaitCancellation()
    }

    private object NoCurrentUser : GetCurrentUserUseCase {
        override fun invoke(): Flow<User?> = flowOf(null)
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

    private companion object {
        const val VALID_CODE = "ABC123"
    }
}
