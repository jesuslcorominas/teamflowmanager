package com.jesuslcorominas.teamflowmanager.ui.matches.wizard

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.runComposeUiTest
import com.jesuslcorominas.teamflowmanager.domain.analytics.AnalyticsTracker
import com.jesuslcorominas.teamflowmanager.domain.model.Match
import com.jesuslcorominas.teamflowmanager.domain.model.PeriodType
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetMatchByIdUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPlayersUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetTeamUseCase
import com.jesuslcorominas.teamflowmanager.ui.test.ComposeUiTestBase
import com.jesuslcorominas.teamflowmanager.viewmodel.MatchCreationWizardViewModel
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.KoinApplication
import org.koin.dsl.module
import org.robolectric.annotation.Config
import teamflowmanager.shared_ui.generated.resources.Res
import teamflowmanager.shared_ui.generated.resources.next
import teamflowmanager.shared_ui.generated.resources.opponent
import teamflowmanager.shared_ui.generated.resources.previous
import teamflowmanager.shared_ui.generated.resources.unsaved_changes_title
import teamflowmanager.shared_ui.generated.resources.wizard_step_general_data
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Regression test for #563: system back on the first step left the match wizard without warning
 * about the edits the step had not handed to the ViewModel yet.
 */
@OptIn(ExperimentalTestApi::class)
@Config(qualifiers = "w400dp-h900dp")
class MatchCreationWizardScreenBackTest : ComposeUiTestBase() {
    @Test
    fun `system back with edits in the first step asks before leaving`() =
        runComposeUiTest {
            val screen = setWizardScreen(matchId = "")

            screen.typeOpponent(EDITED_OPPONENT)
            screen.pressSystemBack()

            screen.assertAsksBeforeLeaving()
        }

    @Test
    fun `system back with edits while editing asks before leaving`() =
        runComposeUiTest {
            val screen = setWizardScreen(matchId = MATCH_ID)

            screen.typeOpponent(EDITED_OPPONENT)
            screen.pressSystemBack()

            screen.assertAsksBeforeLeaving()
        }

    @Test
    fun `system back without edits while creating leaves`() =
        runComposeUiTest {
            val screen = setWizardScreen(matchId = "")

            screen.pressSystemBack()

            screen.assertLeft(times = 1)
        }

    @Test
    fun `system back without edits while editing leaves`() =
        runComposeUiTest {
            val screen = setWizardScreen(matchId = MATCH_ID)

            screen.pressSystemBack()

            screen.assertLeft(times = 1)
        }

    @Test
    fun `system back after restoring an edit in a later step leaves`() =
        runComposeUiTest {
            val screen = setWizardScreen(matchId = MATCH_ID)

            screen.typeOpponent(EDITED_OPPONENT)
            screen.goToSecondStep()
            screen.goBackToFirstStep()
            screen.typeOpponent(SAVED_OPPONENT)
            screen.goToSecondStep()
            screen.pressSystemBack()

            screen.assertLeft(times = 1)

            screen.goBackToFirstStep()
            screen.pressSystemBack()

            screen.assertLeft(times = 2)
        }

    private fun ComposeUiTest.setWizardScreen(matchId: String): WizardScreen {
        val screen = WizardScreen(this)
        val viewModel = createViewModel(matchId)
        val analyticsTracker = mockk<AnalyticsTracker>(relaxed = true)
        setContent {
            KoinApplication(application = { modules(module { single<AnalyticsTracker> { analyticsTracker } }) }) {
                screen.firstStepTitle = stringResource(Res.string.wizard_step_general_data)
                screen.opponentLabel = stringResource(Res.string.opponent)
                screen.nextLabel = stringResource(Res.string.next)
                screen.previousLabel = stringResource(Res.string.previous)
                screen.unsavedChangesTitle = stringResource(Res.string.unsaved_changes_title)
                screen.backDispatcher = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
                MatchCreationWizardScreen(
                    matchId = matchId,
                    onNavigateBack = { screen.navigations++ },
                    wizardViewModel = viewModel,
                )
            }
        }
        waitForIdle()
        screen.assertOnFirstStep()
        return screen
    }

    private fun createViewModel(matchId: String): MatchCreationWizardViewModel {
        val getPlayers = mockk<GetPlayersUseCase> { every { this@mockk.invoke() } returns flowOf(emptyList()) }
        val getTeam = mockk<GetTeamUseCase> { every { this@mockk.invoke() } returns flowOf(null) }
        val getMatchById =
            mockk<GetMatchByIdUseCase> { every { this@mockk.invoke(MATCH_ID) } returns flowOf(savedAwayMatch) }
        return MatchCreationWizardViewModel(
            matchId = matchId,
            getPlayersUseCase = getPlayers,
            getDefaultCaptainUseCase = mockk(relaxed = true),
            getPreviousCaptainsUseCase = mockk(relaxed = true),
            saveDefaultCaptainUseCase = mockk(relaxed = true),
            getCaptainPlayerUseCase = mockk(relaxed = true),
            getTeamUseCase = getTeam,
            getClubByIdUseCase = mockk(relaxed = true),
            createMatch = mockk(relaxed = true),
            getMatchByIdUseCase = getMatchById,
            updateMatchUseCase = mockk(relaxed = true),
            analyticsTracker = mockk(relaxed = true),
            crashReporter = mockk(relaxed = true),
        )
    }

    private class WizardScreen(private val test: ComposeUiTest) {
        var firstStepTitle = ""
        var opponentLabel = ""
        var nextLabel = ""
        var previousLabel = ""
        var unsavedChangesTitle = ""
        var navigations = 0
        lateinit var backDispatcher: OnBackPressedDispatcher

        fun typeOpponent(opponent: String) {
            test.onNode(hasSetTextAction() and hasText(opponentLabel)).performTextReplacement(opponent)
            test.waitForIdle()
        }

        fun pressSystemBack() {
            test.runOnUiThread { backDispatcher.onBackPressed() }
            test.waitForIdle()
        }

        fun goToSecondStep() {
            test.onNodeWithText(nextLabel).performClick()
            test.waitForIdle()
            test.onNodeWithText(firstStepTitle).assertDoesNotExist()
            test.onNodeWithText(previousLabel).assertExists()
        }

        fun goBackToFirstStep() {
            test.onNodeWithText(previousLabel).performClick()
            test.waitForIdle()
            assertOnFirstStep()
        }

        fun assertOnFirstStep() {
            test.onNodeWithText(firstStepTitle).assertExists()
        }

        fun assertAsksBeforeLeaving() {
            test.onNodeWithText(unsavedChangesTitle).assertExists()
            assertEquals(0, navigations)
        }

        fun assertLeft(times: Int) {
            test.onNodeWithText(unsavedChangesTitle).assertDoesNotExist()
            assertEquals(times, navigations)
        }
    }

    private companion object {
        const val MATCH_ID = "match-1"
        const val SAVED_OPPONENT = "Rival FC"
        const val EDITED_OPPONENT = "Another FC"

        val savedAwayMatch =
            Match(
                id = MATCH_ID,
                teamName = "My Team",
                opponent = SAVED_OPPONENT,
                location = "Municipal Stadium",
                dateTime = 1_800_000_000_000L,
                periodType = PeriodType.HALF_TIME,
                isHome = false,
            )
    }
}
