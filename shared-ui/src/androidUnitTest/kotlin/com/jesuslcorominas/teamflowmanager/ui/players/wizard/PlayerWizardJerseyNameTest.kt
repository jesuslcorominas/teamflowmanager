package com.jesuslcorominas.teamflowmanager.ui.players.wizard

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.runComposeUiTest
import com.jesuslcorominas.teamflowmanager.domain.analytics.AnalyticsTracker
import com.jesuslcorominas.teamflowmanager.domain.model.Player
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetCaptainPlayerUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPlayerByIdUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.UpdatePlayerUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.ValidatePlayerNumberUseCase
import com.jesuslcorominas.teamflowmanager.ui.test.ComposeUiTestBase
import com.jesuslcorominas.teamflowmanager.viewmodel.PlayerWizardViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.KoinApplication
import org.koin.dsl.module
import org.robolectric.annotation.Config
import teamflowmanager.shared_ui.generated.resources.Res
import teamflowmanager.shared_ui.generated.resources.cancel
import teamflowmanager.shared_ui.generated.resources.first_name
import teamflowmanager.shared_ui.generated.resources.is_captain
import teamflowmanager.shared_ui.generated.resources.jersey_name
import teamflowmanager.shared_ui.generated.resources.jersey_name_required
import teamflowmanager.shared_ui.generated.resources.last_name
import teamflowmanager.shared_ui.generated.resources.next
import teamflowmanager.shared_ui.generated.resources.number
import teamflowmanager.shared_ui.generated.resources.player_data_step_title
import teamflowmanager.shared_ui.generated.resources.save
import teamflowmanager.shared_ui.generated.resources.unsaved_changes_title
import kotlin.test.Test
import kotlin.test.assertEquals

/** The shirt name in the player wizard, above all for players saved before the field existed. */
@OptIn(ExperimentalTestApi::class)
@Config(qualifiers = "w400dp-h900dp")
class PlayerWizardJerseyNameTest : ComposeUiTestBase() {
    private val updatePlayer = mockk<UpdatePlayerUseCase>(relaxed = true)
    private val labels = mutableMapOf<String, String>()
    private var navigations = 0
    private lateinit var backDispatcher: OnBackPressedDispatcher

    @Test
    fun `a player without shirt name shows the real names and the first name as suggestion`() =
        runComposeUiTest {
            setWizardScreen(PLAYER_ID)

            field(FIRST_NAME).assertTextContains("Alex")
            field(LAST_NAME).assertTextContains("Morgan")
            field(JERSEY_NAME).assertTextContains("Alex")
        }

    @Test
    fun `leaving a player without shirt name untouched does not warn`() =
        runComposeUiTest {
            setWizardScreen(PLAYER_ID)

            click(CANCEL)
            assertLeft(times = 1)

            pressSystemBack()
            assertLeft(times = 2)
        }

    @Test
    fun `cancelling after changing only the shirt name warns`() =
        runComposeUiTest {
            setWizardScreen(PLAYER_ID)

            field(JERSEY_NAME).performTextReplacement("Lex")
            click(CANCEL)

            assertAsksBeforeLeaving()
        }

    @Test
    fun `system back after changing only the shirt name warns`() =
        runComposeUiTest {
            setWizardScreen(PLAYER_ID)

            field(JERSEY_NAME).performTextReplacement("Lex")
            waitForIdle()
            pressSystemBack()

            assertAsksBeforeLeaving()
        }

    @Test
    fun `saving a player without shirt name untouched stores the suggestion`() =
        runComposeUiTest {
            setWizardScreen(PLAYER_ID)

            click(NEXT)
            click(SAVE)

            coVerify(exactly = 1) { updatePlayer.invoke(match { it.jerseyName == "Alex" }) }
            assertLeft(times = 1)
        }

    @Test
    fun `a new player cannot go on without a shirt name`() =
        runComposeUiTest {
            setWizardScreen(playerId = "")
            field(FIRST_NAME).performTextReplacement("Alex")
            field(NUMBER).performTextReplacement("7")

            click(NEXT)

            onNodeWithText(labels.getValue(JERSEY_NAME_REQUIRED)).assertExists()
            onNodeWithText(labels.getValue(STEP_TITLE)).assertExists()

            field(JERSEY_NAME).performTextReplacement("Lex")
            click(NEXT)

            onNodeWithText(labels.getValue(STEP_TITLE)).assertDoesNotExist()
        }

    @Test
    @Config(qualifiers = "w320dp-h480dp")
    fun `every field and button can be reached on a small screen`() =
        runComposeUiTest {
            setWizardScreen(PLAYER_ID)

            onNodeWithText(labels.getValue(NEXT)).assertIsDisplayed()
            onNodeWithText(labels.getValue(CANCEL)).assertIsDisplayed()
            field(JERSEY_NAME).performScrollTo().assertIsDisplayed()
            field(NUMBER).performScrollTo().assertIsDisplayed()
            onNodeWithText(labels.getValue(IS_CAPTAIN)).performScrollTo().assertIsDisplayed()
            onNodeWithText(labels.getValue(NEXT)).assertIsDisplayed()
        }

    private fun ComposeUiTest.setWizardScreen(playerId: String) {
        val viewModel = createViewModel(playerId)
        val analyticsTracker = mockk<AnalyticsTracker>(relaxed = true)
        setContent {
            KoinApplication(application = { modules(module { single<AnalyticsTracker> { analyticsTracker } }) }) {
                labels[STEP_TITLE] = stringResource(Res.string.player_data_step_title)
                labels[FIRST_NAME] = stringResource(Res.string.first_name)
                labels[LAST_NAME] = stringResource(Res.string.last_name)
                labels[JERSEY_NAME] = stringResource(Res.string.jersey_name)
                labels[JERSEY_NAME_REQUIRED] = stringResource(Res.string.jersey_name_required)
                labels[NUMBER] = stringResource(Res.string.number)
                labels[IS_CAPTAIN] = stringResource(Res.string.is_captain)
                labels[CANCEL] = stringResource(Res.string.cancel)
                labels[NEXT] = stringResource(Res.string.next)
                labels[SAVE] = stringResource(Res.string.save)
                labels[UNSAVED_CHANGES] = stringResource(Res.string.unsaved_changes_title)
                backDispatcher = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
                PlayerWizardScreen(
                    playerId = playerId,
                    onNavigateBack = { navigations++ },
                    wizardViewModel = viewModel,
                )
            }
        }
        waitForIdle()
        onNodeWithText(labels.getValue(STEP_TITLE)).assertExists()
    }

    private fun createViewModel(playerId: String): PlayerWizardViewModel {
        val getPlayerById = mockk<GetPlayerByIdUseCase> { coEvery { this@mockk.invoke(PLAYER_ID) } returns savedPlayer }
        val getCaptain = mockk<GetCaptainPlayerUseCase> { coEvery { this@mockk.invoke() } returns null }
        val validatePlayerNumber =
            mockk<ValidatePlayerNumberUseCase> { coEvery { this@mockk.invoke(any(), any()) } returns null }
        return PlayerWizardViewModel(
            playerId = playerId,
            getPlayerByIdUseCase = getPlayerById,
            addPlayerUseCase = mockk(relaxed = true),
            updatePlayerUseCase = updatePlayer,
            getCaptainPlayerUseCase = getCaptain,
            updateScheduledMatchesCaptainUseCase = mockk(relaxed = true),
            setPlayerAsCaptainUseCase = mockk(relaxed = true),
            removePlayerAsCaptainUseCase = mockk(relaxed = true),
            getScheduledMatchesUseCase = mockk(relaxed = true),
            validatePlayerNumberUseCase = validatePlayerNumber,
            analyticsTracker = mockk(relaxed = true),
            crashReporter = mockk(relaxed = true),
        )
    }

    private fun ComposeUiTest.field(label: String): SemanticsNodeInteraction =
        onNode(hasSetTextAction() and hasText(labels.getValue(label)))

    private fun ComposeUiTest.click(label: String) {
        onNodeWithText(labels.getValue(label)).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.pressSystemBack() {
        runOnUiThread { backDispatcher.onBackPressed() }
        waitForIdle()
    }

    private fun ComposeUiTest.assertAsksBeforeLeaving() {
        onNodeWithText(labels.getValue(UNSAVED_CHANGES)).assertExists()
        assertEquals(0, navigations)
    }

    private fun ComposeUiTest.assertLeft(times: Int) {
        onNodeWithText(labels.getValue(UNSAVED_CHANGES)).assertDoesNotExist()
        assertEquals(times, navigations)
    }

    private companion object {
        const val PLAYER_ID = "player-1"

        const val STEP_TITLE = "stepTitle"
        const val FIRST_NAME = "firstName"
        const val LAST_NAME = "lastName"
        const val JERSEY_NAME = "jerseyName"
        const val JERSEY_NAME_REQUIRED = "jerseyNameRequired"
        const val NUMBER = "number"
        const val IS_CAPTAIN = "isCaptain"
        const val CANCEL = "cancel"
        const val NEXT = "next"
        const val SAVE = "save"
        const val UNSAVED_CHANGES = "unsavedChanges"

        val savedPlayer =
            Player(
                id = PLAYER_ID,
                firstName = "Alex",
                lastName = "Morgan",
                number = 7,
                positions = emptyList(),
                teamId = "team-1",
                isCaptain = false,
            )
    }
}
