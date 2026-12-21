package com.jesuslcorominas.teamflowmanager.ui.players.wizard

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
import com.jesuslcorominas.teamflowmanager.domain.model.Player
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPlayerByIdUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.ValidatePlayerNumberUseCase
import com.jesuslcorominas.teamflowmanager.ui.test.ComposeUiTestBase
import com.jesuslcorominas.teamflowmanager.viewmodel.PlayerWizardViewModel
import io.mockk.coEvery
import io.mockk.mockk
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.KoinApplication
import org.koin.dsl.module
import org.robolectric.annotation.Config
import teamflowmanager.shared_ui.generated.resources.Res
import teamflowmanager.shared_ui.generated.resources.first_name
import teamflowmanager.shared_ui.generated.resources.next
import teamflowmanager.shared_ui.generated.resources.player_data_step_title
import teamflowmanager.shared_ui.generated.resources.previous
import teamflowmanager.shared_ui.generated.resources.unsaved_changes_title
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Regression test for #563: system back on the first step left the player wizard without warning
 * about the edits the step had not handed to the ViewModel yet.
 */
@OptIn(ExperimentalTestApi::class)
@Config(qualifiers = "w400dp-h900dp")
class PlayerWizardScreenBackTest : ComposeUiTestBase() {
    @Test
    fun `system back with edits in the first step asks before leaving`() =
        runComposeUiTest {
            val screen = setWizardScreen(playerId = "")

            screen.typeFirstName(EDITED_FIRST_NAME)
            screen.pressSystemBack()

            screen.assertAsksBeforeLeaving()
        }

    @Test
    fun `system back with edits while editing asks before leaving`() =
        runComposeUiTest {
            val screen = setWizardScreen(playerId = PLAYER_ID)

            screen.typeFirstName(EDITED_FIRST_NAME)
            screen.pressSystemBack()

            screen.assertAsksBeforeLeaving()
        }

    @Test
    fun `system back without edits while creating leaves`() =
        runComposeUiTest {
            val screen = setWizardScreen(playerId = "")

            screen.pressSystemBack()

            screen.assertLeft(times = 1)
        }

    @Test
    fun `system back without edits while editing leaves`() =
        runComposeUiTest {
            val screen = setWizardScreen(playerId = PLAYER_ID)

            screen.pressSystemBack()

            screen.assertLeft(times = 1)
        }

    @Test
    fun `system back after restoring an edit in a later step leaves`() =
        runComposeUiTest {
            val screen = setWizardScreen(playerId = PLAYER_ID)

            screen.typeFirstName(EDITED_FIRST_NAME)
            screen.goToSecondStep()
            screen.goBackToFirstStep()
            screen.typeFirstName(SAVED_FIRST_NAME)
            screen.goToSecondStep()
            screen.pressSystemBack()

            screen.assertLeft(times = 1)

            screen.goBackToFirstStep()
            screen.pressSystemBack()

            screen.assertLeft(times = 2)
        }

    private fun ComposeUiTest.setWizardScreen(playerId: String): WizardScreen {
        val screen = WizardScreen(this)
        val viewModel = createViewModel(playerId)
        val analyticsTracker = mockk<AnalyticsTracker>(relaxed = true)
        setContent {
            KoinApplication(application = { modules(module { single<AnalyticsTracker> { analyticsTracker } }) }) {
                screen.firstStepTitle = stringResource(Res.string.player_data_step_title)
                screen.firstNameLabel = stringResource(Res.string.first_name)
                screen.nextLabel = stringResource(Res.string.next)
                screen.previousLabel = stringResource(Res.string.previous)
                screen.unsavedChangesTitle = stringResource(Res.string.unsaved_changes_title)
                screen.backDispatcher = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
                PlayerWizardScreen(
                    playerId = playerId,
                    onNavigateBack = { screen.navigations++ },
                    wizardViewModel = viewModel,
                )
            }
        }
        waitForIdle()
        screen.assertOnFirstStep()
        return screen
    }

    private fun createViewModel(playerId: String): PlayerWizardViewModel {
        val getPlayerById = mockk<GetPlayerByIdUseCase> { coEvery { this@mockk.invoke(PLAYER_ID) } returns savedPlayer }
        val validatePlayerNumber =
            mockk<ValidatePlayerNumberUseCase> { coEvery { this@mockk.invoke(any(), any()) } returns null }
        return PlayerWizardViewModel(
            playerId = playerId,
            getPlayerByIdUseCase = getPlayerById,
            addPlayerUseCase = mockk(relaxed = true),
            updatePlayerUseCase = mockk(relaxed = true),
            getCaptainPlayerUseCase = mockk(relaxed = true),
            updateScheduledMatchesCaptainUseCase = mockk(relaxed = true),
            setPlayerAsCaptainUseCase = mockk(relaxed = true),
            removePlayerAsCaptainUseCase = mockk(relaxed = true),
            getScheduledMatchesUseCase = mockk(relaxed = true),
            validatePlayerNumberUseCase = validatePlayerNumber,
            analyticsTracker = mockk(relaxed = true),
            crashReporter = mockk(relaxed = true),
            featureFlags = mockk(relaxed = true),
        )
    }

    private class WizardScreen(private val test: ComposeUiTest) {
        var firstStepTitle = ""
        var firstNameLabel = ""
        var nextLabel = ""
        var previousLabel = ""
        var unsavedChangesTitle = ""
        var navigations = 0
        lateinit var backDispatcher: OnBackPressedDispatcher

        fun typeFirstName(firstName: String) {
            test.onNode(hasSetTextAction() and hasText(firstNameLabel)).performTextReplacement(firstName)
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
        const val PLAYER_ID = "player-1"
        const val SAVED_FIRST_NAME = "Alex"
        const val EDITED_FIRST_NAME = "Sam"

        val savedPlayer =
            Player(
                id = PLAYER_ID,
                firstName = SAVED_FIRST_NAME,
                lastName = "Morgan",
                number = 7,
                positions = emptyList(),
                teamId = "team-1",
                isCaptain = false,
            )
    }
}
