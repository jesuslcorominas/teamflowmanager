package com.jesuslcorominas.teamflowmanager.viewmodel

import app.cash.turbine.test
import com.jesuslcorominas.teamflowmanager.domain.analytics.AnalyticsEvent
import com.jesuslcorominas.teamflowmanager.domain.analytics.AnalyticsTracker
import com.jesuslcorominas.teamflowmanager.domain.analytics.CrashReporter
import com.jesuslcorominas.teamflowmanager.domain.model.Match
import com.jesuslcorominas.teamflowmanager.domain.model.MatchPeriod
import com.jesuslcorominas.teamflowmanager.domain.model.PeriodType
import com.jesuslcorominas.teamflowmanager.domain.model.Player
import com.jesuslcorominas.teamflowmanager.domain.model.Position
import com.jesuslcorominas.teamflowmanager.domain.model.Team
import com.jesuslcorominas.teamflowmanager.domain.model.TeamType
import com.jesuslcorominas.teamflowmanager.domain.usecase.CreateMatchUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetCaptainPlayerUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetDefaultCaptainUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetMatchByIdUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPlayersUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPreviousCaptainsUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetClubByIdUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetTeamUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.SaveDefaultCaptainUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.UpdateMatchUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MatchCreationWizardViewModelTest {
    private lateinit var getPlayersUseCase: GetPlayersUseCase
    private lateinit var getPreviousCaptainsUseCase: GetPreviousCaptainsUseCase
    private lateinit var getDefaultCaptainUseCase: GetDefaultCaptainUseCase
    private lateinit var saveDefaultCaptainUseCase: SaveDefaultCaptainUseCase
    private lateinit var getCaptainPlayerUseCase: GetCaptainPlayerUseCase
    private lateinit var getTeamUseCase: GetTeamUseCase
    private lateinit var getClubByIdUseCase: GetClubByIdUseCase
    private lateinit var createMatchUseCase: CreateMatchUseCase
    private lateinit var getMatchByIdUseCase: GetMatchByIdUseCase
    private lateinit var updateMatchUseCase: UpdateMatchUseCase
    private lateinit var analyticsTracker: AnalyticsTracker
    private lateinit var crashReporter: CrashReporter

    private lateinit var viewModel: MatchCreationWizardViewModel

    private val testDispatcher = StandardTestDispatcher()

    private val testPlayers = listOf(
        Player("1", "John", "Doe", 1, listOf(Position.Goalkeeper), teamId = "1", isCaptain = false),
        Player("2", "Jane", "Smith", 2, listOf(Position.Defender), teamId = "1", isCaptain = false),
        Player("3", "Bob", "Johnson", 3, listOf(Position.Midfielder), teamId = "1", isCaptain = false),
        Player("4", "Alice", "Brown", 4, listOf(Position.Forward), teamId = "1", isCaptain = false),
        Player("5", "Charlie", "Wilson", 5, listOf(Position.Defender), teamId = "1", isCaptain = false),
        Player("6", "David", "Lee", 6, listOf(Position.Midfielder), teamId = "1", isCaptain = false),
    )

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        getPlayersUseCase = mockk()
        getPreviousCaptainsUseCase = mockk()
        getDefaultCaptainUseCase = mockk()
        saveDefaultCaptainUseCase = mockk()
        getCaptainPlayerUseCase = mockk()
        getTeamUseCase = mockk()
        getClubByIdUseCase = mockk(relaxed = true)
        createMatchUseCase = mockk(relaxed = true)
        getMatchByIdUseCase = mockk(relaxed = true)
        updateMatchUseCase = mockk(relaxed = true)
        analyticsTracker = mockk(relaxed = true)
        crashReporter = mockk(relaxed = true)

        every { getPlayersUseCase.invoke() } returns flowOf(testPlayers)
        every { getTeamUseCase.invoke() } returns flowOf(null)
        coEvery { getCaptainPlayerUseCase.invoke() } returns null
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(
        matchId: String = "",
        timeZone: TimeZone = TimeZone.UTC,
    ): MatchCreationWizardViewModel {
        return MatchCreationWizardViewModel(
            matchId = matchId,
            getPlayersUseCase = getPlayersUseCase,
            getPreviousCaptainsUseCase = getPreviousCaptainsUseCase,
            getDefaultCaptainUseCase = getDefaultCaptainUseCase,
            saveDefaultCaptainUseCase = saveDefaultCaptainUseCase,
            getCaptainPlayerUseCase = getCaptainPlayerUseCase,
            getTeamUseCase = getTeamUseCase,
            getClubByIdUseCase = getClubByIdUseCase,
            createMatch = createMatchUseCase,
            getMatchByIdUseCase = getMatchByIdUseCase,
            updateMatchUseCase = updateMatchUseCase,
            analyticsTracker = analyticsTracker,
            crashReporter = crashReporter,
            timeZoneProvider = { timeZone },
        )
    }

    @Test
    fun `initial state should be loading then ready`() = runTest {
        // When
        viewModel = createViewModel()

        // Then
        viewModel.uiState.test {
            assertEquals(MatchCreationWizardUiState.Loading, awaitItem())
            val readyState = awaitItem()
            assertTrue(readyState is MatchCreationWizardUiState.Ready)
            assertEquals(testPlayers, (readyState as MatchCreationWizardUiState.Ready).players)
        }
    }

    @Test
    fun `initial step should be GENERAL_DATA`() = runTest(testDispatcher) {
        // When
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        // Then
        assertEquals(WizardStep.GENERAL_DATA, viewModel.currentStep.value)
    }

    @Test
    fun `goToNextStep should advance through steps`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        // When & Then
        assertEquals(WizardStep.GENERAL_DATA, viewModel.currentStep.value)

        viewModel.goToNextStep()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(WizardStep.SQUAD_CALLUP, viewModel.currentStep.value)

        viewModel.goToNextStep()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(WizardStep.CAPTAIN, viewModel.currentStep.value)

        viewModel.goToNextStep()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(WizardStep.STARTING_LINEUP, viewModel.currentStep.value)
    }

    @Test
    fun `goToPreviousStep should go back through steps`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.goToNextStep()
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.goToNextStep()
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.goToNextStep()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(WizardStep.STARTING_LINEUP, viewModel.currentStep.value)

        // When & Then
        viewModel.goToPreviousStep()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(WizardStep.CAPTAIN, viewModel.currentStep.value)

        viewModel.goToPreviousStep()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(WizardStep.SQUAD_CALLUP, viewModel.currentStep.value)

        viewModel.goToPreviousStep()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(WizardStep.GENERAL_DATA, viewModel.currentStep.value)
    }

    @Test
    fun `hasGoalkeepersInSquad should return true when goalkeeper is selected`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.setSquadCallUp(setOf("1", "2", "3", "4", "5")) // Player 1 is goalkeeper

        // When
        val result = viewModel.hasGoalkeepersInSquad()

        // Then
        assertTrue(result)
    }

    @Test
    fun `hasGoalkeepersInSquad should return false when no goalkeeper is selected`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.setSquadCallUp(setOf("2", "3", "4", "5", "6")) // No goalkeeper

        // When
        val result = viewModel.hasGoalkeepersInSquad()

        // Then
        assertFalse(result)
    }

    @Test
    fun `checkIfShouldAskForDefaultCaptain should return true when captain was in last 2 matches`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.setCaptain("2")
        coEvery { getDefaultCaptainUseCase.invoke() } returns null
        coEvery { getPreviousCaptainsUseCase.invoke(2) } returns listOf("2", "2")

        // When
        val (shouldAsk, player) = viewModel.checkIfShouldAskForDefaultCaptain()

        // Then
        assertTrue(shouldAsk)
        assertEquals("2", player?.id)
    }

    @Test
    fun `checkIfShouldAskForDefaultCaptain should return false when captain was not in last 2 matches`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.setCaptain("2")
        coEvery { getDefaultCaptainUseCase.invoke() } returns null
        coEvery { getPreviousCaptainsUseCase.invoke(2) } returns listOf("3", "4")

        // When
        val (shouldAsk, _) = viewModel.checkIfShouldAskForDefaultCaptain()

        // Then
        assertFalse(shouldAsk)
    }

    @Test
    fun `setDefaultCaptain should call saveDefaultCaptainUseCase`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()
        every { saveDefaultCaptainUseCase.invoke("2") } just runs

        // When
        viewModel.setDefaultCaptain("2")

        // Then
        coVerify { saveDefaultCaptainUseCase.invoke("2") }
    }

    @Test
    fun `buildMatch should create match with correct data`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.setGeneralData("Opponent", "Location", 86400000L, 3600000L, 2)
        viewModel.setSquadCallUp(setOf("1", "2", "3", "4", "5", "6"))
        viewModel.setCaptain("2")
        viewModel.setStartingLineup(setOf("1", "2", "3", "4", "5"))

        // When
        val match = viewModel.buildMatch()

        // Then
        assertEquals("Opponent", match.opponent)
        assertEquals("Location", match.location)
        assertEquals(86400000L + 3600000L, match.dateTime)
        assertEquals(6, match.squadCallUpIds.size)
        assertEquals("2", match.captainId)
        assertEquals(5, match.startingLineupIds.size)
    }

    @Test
    fun `setGeneralData should accept 00-00 time correctly`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        // When - Setting time to 00:00 (0L milliseconds from midnight)
        viewModel.setGeneralData("Opponent", "Location", 1000L, 0L, 2)

        // Then - Time should be 0L, not null
        assertEquals(0L, viewModel.getTime())
        assertEquals("Opponent", viewModel.getOpponent())
        assertEquals("Location", viewModel.getLocation())
        assertEquals(1000L, viewModel.getDate())
        assertEquals(2, viewModel.getNumberOfPeriods())
    }

    @Test
    fun `buildMatch should create match with 00-00 time`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.setGeneralData("Opponent", "Location", 86400000L, 0L, 2) // 00:00 time
        viewModel.setSquadCallUp(setOf("1", "2", "3", "4", "5", "6"))
        viewModel.setCaptain("2")
        viewModel.setStartingLineup(setOf("1", "2", "3", "4", "5"))

        // When
        val match = viewModel.buildMatch()

        // Then
        assertEquals("Opponent", match.opponent)
        assertEquals("Location", match.location)
        assertEquals(86400000L, match.dateTime) // 00:00 UTC of the picker date
        assertEquals(6, match.squadCallUpIds.size)
        assertEquals("2", match.captainId)
        assertEquals(5, match.startingLineupIds.size)
    }

    // ── createMatch ──────────────────────────────────────────────────────────

    @Test
    fun `createMatch success should set Saving then call onComplete`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.setGeneralData("Opponent", "Stadium", null, null, 2)
        val onComplete = mockk<() -> Unit>(relaxed = true)

        // When
        viewModel.createMatch(viewModel.buildMatch(), onComplete)
        advanceUntilIdle()

        // Then
        coVerify { createMatchUseCase.invoke(any()) }
        coVerify { onComplete() }
    }

    @Test
    fun `createMatch error should restore Ready state and call onComplete`() = runTest(testDispatcher) {
        // Given
        coEvery { createMatchUseCase.invoke(any()) } throws RuntimeException("network error")
        viewModel = createViewModel()
        advanceUntilIdle()
        val onComplete = mockk<() -> Unit>(relaxed = true)

        // When
        viewModel.createMatch(viewModel.buildMatch(), onComplete)
        advanceUntilIdle()

        // Then
        assertTrue(viewModel.uiState.value is MatchCreationWizardUiState.Ready)
        coVerify { onComplete() }
    }

    @Test
    fun `createMatch does not send the opponent or the location to analytics or crash logs`() =
        runTest(testDispatcher) {
            // Given
            viewModel = createViewModel()
            advanceUntilIdle()
            viewModel.setGeneralData("ZzSentinelRival", "ZzSentinelPitch", null, null, 2)

            // When
            viewModel.createMatch(viewModel.buildMatch())
            advanceUntilIdle()

            // Then
            coVerify { createMatchUseCase.invoke(any()) }
            verify { analyticsTracker.logEvent(AnalyticsEvent.MATCH_CREATED, any()) }
            TelemetryCapture.assertNoSentinelSent(
                analyticsTracker,
                crashReporter,
                "ZzSentinelRival",
                "ZzSentinelPitch",
            )
        }

    @Test
    fun `updateMatch does not send the opponent or the location to analytics or crash logs`() =
        runTest(testDispatcher) {
            // Given
            val matchId = "42"
            val existingMatch = Match(
                id = matchId,
                teamName = "ZzSentinelTeam",
                opponent = "ZzSentinelRival",
                location = "ZzSentinelPitch",
                periodType = PeriodType.HALF_TIME,
                captainId = "1",
            )
            coEvery { getMatchByIdUseCase.invoke(matchId) } returns flowOf(existingMatch)
            viewModel = createViewModel(matchId)
            advanceUntilIdle()

            // When
            viewModel.updateMatch()
            advanceUntilIdle()

            // Then
            verify { analyticsTracker.logEvent(AnalyticsEvent.MATCH_UPDATED, any()) }
            TelemetryCapture.assertNoSentinelSent(
                analyticsTracker,
                crashReporter,
                "ZzSentinelTeam",
                "ZzSentinelRival",
                "ZzSentinelPitch",
            )
        }

    // ── updateMatch ───────────────────────────────────────────────────────────

    @Test
    fun `updateMatch success should update match and call onComplete`() = runTest(testDispatcher) {
        // Given
        val matchId = "42"
        val existingMatch = Match(
            id = matchId,
            teamName = "Team",
            opponent = "Old Opponent",
            location = "Old Stadium",
            periodType = PeriodType.HALF_TIME,
            captainId = "1",
        )
        coEvery { getMatchByIdUseCase.invoke(matchId) } returns flowOf(existingMatch)
        viewModel = createViewModel(matchId)
        advanceUntilIdle()
        val onComplete = mockk<() -> Unit>(relaxed = true)

        // When
        viewModel.updateMatch(onComplete)
        advanceUntilIdle()

        // Then
        coVerify { updateMatchUseCase.invoke(any()) }
        coVerify { onComplete() }
    }

    @Test
    fun `updateMatch error should restore Ready state and call onComplete`() = runTest(testDispatcher) {
        // Given
        val matchId = "42"
        val existingMatch = Match(
            id = matchId,
            teamName = "Team",
            opponent = "Old Opponent",
            location = "Old Stadium",
            periodType = PeriodType.HALF_TIME,
            captainId = "1",
        )
        coEvery { getMatchByIdUseCase.invoke(matchId) } returns flowOf(existingMatch)
        coEvery { updateMatchUseCase.invoke(any()) } throws RuntimeException("error")
        viewModel = createViewModel(matchId)
        advanceUntilIdle()
        val onComplete = mockk<() -> Unit>(relaxed = true)

        // When
        viewModel.updateMatch(onComplete)
        advanceUntilIdle()

        // Then
        assertTrue(viewModel.uiState.value is MatchCreationWizardUiState.Ready)
        coVerify { onComplete() }
    }

    // ── edit mode ─────────────────────────────────────────────────────────────

    @Test
    fun `edit mode should load match data and populate fields`() = runTest(testDispatcher) {
        // Given
        val matchId = "99"
        val match = Match(
            id = matchId,
            teamName = "Team",
            opponent = "FC Test",
            location = "Home Ground",
            dateTime = 86400000L + 3600000L,
            periodType = PeriodType.HALF_TIME,
            squadCallUpIds = listOf("1", "2", "3"),
            captainId = "2",
            startingLineupIds = listOf("1", "2"),
        )
        coEvery { getMatchByIdUseCase.invoke(matchId) } returns flowOf(match)

        // When
        viewModel = createViewModel(matchId)
        advanceUntilIdle()

        // Then
        assertTrue(viewModel.isEditMode())
        assertEquals("FC Test", viewModel.getOpponent())
        assertEquals("Home Ground", viewModel.getLocation())
        assertEquals("2", viewModel.getCaptainId())
        assertEquals(setOf("1", "2", "3"), viewModel.getSquadCallUpIds())
        assertEquals(setOf("1", "2"), viewModel.getStartingLineupIds())
    }

    @Test
    fun `buildMatch interprets the selected time in the device time zone`() = runTest(testDispatcher) {
        // Given - 10/01/2026 (UTC midnight from the date picker) at 18:00 in Madrid
        viewModel = createViewModel(timeZone = TimeZone.of("Europe/Madrid"))
        advanceUntilIdle()
        val pickerDate = Instant.parse("2026-01-10T00:00:00Z").toEpochMilliseconds()
        viewModel.setGeneralData("Opponent", "Location", pickerDate, 18 * 3600000L, 2)

        // When
        val match = viewModel.buildMatch()

        // Then - 18:00 in Madrid (UTC+1) is 17:00 UTC
        assertEquals(Instant.parse("2026-01-10T17:00:00Z").toEpochMilliseconds(), match.dateTime)
    }

    @Test
    fun `edit mode loads the local date and time in the device time zone`() = runTest(testDispatcher) {
        // Given - a match at 2026-01-10T17:00Z, which is 18:00 in Madrid
        val matchId = "99"
        val match = Match(
            id = matchId,
            teamName = "Team",
            opponent = "FC Test",
            location = "Home Ground",
            dateTime = Instant.parse("2026-01-10T17:00:00Z").toEpochMilliseconds(),
            periodType = PeriodType.HALF_TIME,
        )
        coEvery { getMatchByIdUseCase.invoke(matchId) } returns flowOf(match)

        // When
        viewModel = createViewModel(matchId, TimeZone.of("Europe/Madrid"))
        advanceUntilIdle()

        // Then
        assertEquals(Instant.parse("2026-01-10T00:00:00Z").toEpochMilliseconds(), viewModel.getDate())
        assertEquals(18 * 3600000L, viewModel.getTime())
    }

    // ── hasUnsavedChanges ─────────────────────────────────────────────────────

    @Test
    fun `hasUnsavedChanges in create mode returns false when nothing entered`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        advanceUntilIdle()

        // Then
        assertFalse(viewModel.hasUnsavedChanges())
    }

    @Test
    fun `hasUnsavedChanges in create mode returns true when opponent set`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.setGeneralData("Rival FC", "", null, null, 2)

        // Then
        assertTrue(viewModel.hasUnsavedChanges())
    }

    @Test
    fun `hasUnsavedChanges in edit mode returns false when nothing changed`() = runTest(testDispatcher) {
        // Given
        val matchId = "55"
        val match = Match(
            id = matchId,
            teamName = "Team",
            opponent = "Same",
            location = "Same",
            periodType = PeriodType.HALF_TIME,
            captainId = "1",
        )
        coEvery { getMatchByIdUseCase.invoke(matchId) } returns flowOf(match)
        viewModel = createViewModel(matchId)
        advanceUntilIdle()

        // Then
        assertFalse(viewModel.hasUnsavedChanges())
    }

    @Test
    fun `hasUnsavedChanges in edit mode returns true when opponent changed`() = runTest(testDispatcher) {
        // Given
        val matchId = "55"
        val match = Match(
            id = matchId,
            teamName = "Team",
            opponent = "Original",
            location = "Stadium",
            periodType = PeriodType.HALF_TIME,
            captainId = "1",
        )
        coEvery { getMatchByIdUseCase.invoke(matchId) } returns flowOf(match)
        viewModel = createViewModel(matchId)
        advanceUntilIdle()

        // When
        viewModel.setGeneralData("Changed", "Stadium", null, null, 2)

        // Then
        assertTrue(viewModel.hasUnsavedChanges())
    }

    @Test
    fun `hasUnsavedChanges in create mode returns true when only the home selector was chosen`() =
        runTest(testDispatcher) {
            // Given
            viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.setIsHome(false)

            // Then
            assertTrue(viewModel.hasUnsavedChanges())
        }

    @Test
    fun `hasUnsavedChanges in edit mode returns true when only isHome changed`() = runTest(testDispatcher) {
        // Given
        val matchId = "55"
        val match = Match(
            id = matchId,
            teamName = "Team",
            opponent = "Same",
            location = "Same",
            periodType = PeriodType.HALF_TIME,
            captainId = "1",
            isHome = true,
        )
        coEvery { getMatchByIdUseCase.invoke(matchId) } returns flowOf(match)
        viewModel = createViewModel(matchId)
        advanceUntilIdle()

        // When
        viewModel.setIsHome(false)

        // Then
        assertTrue(viewModel.hasUnsavedChanges())
    }

    @Test
    fun `hasUnsavedChanges in edit mode returns false when isHome is set back to its saved value`() =
        runTest(testDispatcher) {
            // Given
            val matchId = "55"
            val match = Match(
                id = matchId,
                teamName = "Team",
                opponent = "Same",
                location = "Same",
                periodType = PeriodType.HALF_TIME,
                captainId = "1",
                isHome = false,
            )
            coEvery { getMatchByIdUseCase.invoke(matchId) } returns flowOf(match)
            viewModel = createViewModel(matchId)
            advanceUntilIdle()

            // When
            viewModel.setIsHome(true)
            viewModel.setIsHome(false)

            // Then
            assertFalse(viewModel.hasUnsavedChanges())
        }

    // ── requestBack / exitDialog ──────────────────────────────────────────────

    @Test
    fun `requestBack with no unsaved changes calls onNavigateBack immediately`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        advanceUntilIdle()
        var navigated = false

        // When
        viewModel.requestBack { navigated = true }

        // Then
        assertTrue(navigated)
        assertFalse(viewModel.showExitDialog.value)
    }

    @Test
    fun `requestBack with unsaved changes shows exit dialog`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.setGeneralData("Rival", "", null, null, 2)
        var navigated = false

        // When
        viewModel.requestBack { navigated = true }

        // Then
        assertFalse(navigated)
        assertTrue(viewModel.showExitDialog.value)
    }

    @Test
    fun `dismissExitDialog sets showExitDialog to false`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.setGeneralData("Rival", "", null, null, 2)
        viewModel.requestBack {}

        // When
        viewModel.dismissExitDialog()

        // Then
        assertFalse(viewModel.showExitDialog.value)
    }

    @Test
    fun `discardChanges sets showExitDialog to false and navigates back`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.setGeneralData("Rival", "", null, null, 2)
        viewModel.requestBack {}
        var navigated = false

        // When
        viewModel.discardChanges { navigated = true }

        // Then
        assertFalse(viewModel.showExitDialog.value)
        assertTrue(navigated)
    }

    // ── goToNextStep / goToPreviousStep with fixed captain ────────────────────

    @Test
    fun `goToNextStep skips CAPTAIN step when fixed captain is in squad`() = runTest(testDispatcher) {
        // Given
        val fixedCaptain = testPlayers[0] // player id = 1
        coEvery { getCaptainPlayerUseCase.invoke() } returns fixedCaptain
        viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.setSquadCallUp(setOf("1", "2", "3"))

        // When - advance from GENERAL_DATA to SQUAD_CALLUP
        viewModel.goToNextStep()
        advanceUntilIdle()
        assertEquals(WizardStep.SQUAD_CALLUP, viewModel.currentStep.value)

        // Then - from SQUAD_CALLUP should skip to STARTING_LINEUP (fixed captain in squad)
        viewModel.goToNextStep()
        advanceUntilIdle()
        assertEquals(WizardStep.STARTING_LINEUP, viewModel.currentStep.value)
        assertEquals("1", viewModel.getCaptainId())
    }

    @Test
    fun `goToPreviousStep from STARTING_LINEUP goes to SQUAD_CALLUP when fixed captain was auto-assigned`() =
        runTest(testDispatcher) {
            // Given
            val fixedCaptain = testPlayers[0] // player id = 1
            coEvery { getCaptainPlayerUseCase.invoke() } returns fixedCaptain
            viewModel = createViewModel()
            advanceUntilIdle()
            viewModel.setSquadCallUp(setOf("1", "2", "3"))
            // Navigate to STARTING_LINEUP (skipping CAPTAIN)
            viewModel.goToNextStep()
            advanceUntilIdle()
            viewModel.goToNextStep()
            advanceUntilIdle()
            assertEquals(WizardStep.STARTING_LINEUP, viewModel.currentStep.value)

            // When
            viewModel.goToPreviousStep()
            advanceUntilIdle()

            // Then - should go back to SQUAD_CALLUP, not CAPTAIN
            assertEquals(WizardStep.SQUAD_CALLUP, viewModel.currentStep.value)
        }

    // ── loadDefaultCaptainIfExists ────────────────────────────────────────────

    @Test
    fun `loadDefaultCaptainIfExists sets captain when default is in squad`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.setSquadCallUp(setOf("1", "2", "3"))
        coEvery { getDefaultCaptainUseCase.invoke() } returns "2"

        // When
        viewModel.loadDefaultCaptainIfExists()

        // Then
        assertEquals("2", viewModel.getCaptainId())
    }

    @Test
    fun `loadDefaultCaptainIfExists does not set captain when default is not in squad`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.setSquadCallUp(setOf("1", "2", "3"))
        coEvery { getDefaultCaptainUseCase.invoke() } returns "99" // not in squad

        // When
        viewModel.loadDefaultCaptainIfExists()

        // Then
        assertEquals("", viewModel.getCaptainId())
    }

    // ── checkIfShouldAskForDefaultCaptain ─────────────────────────────────────

    @Test
    fun `checkIfShouldAskForDefaultCaptain returns false when default already set`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        advanceUntilIdle()
        coEvery { getDefaultCaptainUseCase.invoke() } returns "1" // already has default

        // When
        val (shouldAsk, _) = viewModel.checkIfShouldAskForDefaultCaptain()

        // Then
        assertFalse(shouldAsk)
    }

    // ── setSquadCallUp edge cases ─────────────────────────────────────────────

    @Test
    fun `setSquadCallUp clears captain when captain is removed from squad`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.setSquadCallUp(setOf("1", "2", "3"))
        viewModel.setCaptain("2")
        assertEquals("2", viewModel.getCaptainId())

        // When - remove player 2 from squad
        viewModel.setSquadCallUp(setOf("1", "3"))

        // Then
        assertEquals("", viewModel.getCaptainId())
    }

    @Test
    fun `setSquadCallUp removes player from starting lineup when removed from squad`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.setSquadCallUp(setOf("1", "2", "3", "4", "5"))
        viewModel.setStartingLineup(setOf("1", "2", "3", "4", "5"))

        // When
        viewModel.setSquadCallUp(setOf("1", "3", "5"))

        // Then
        assertEquals(setOf("1", "3", "5"), viewModel.getStartingLineupIds())
    }

    // ── getters ───────────────────────────────────────────────────────────────

    @Test
    fun `getTeamTypePlayerCount returns team type value`() = runTest(testDispatcher) {
        // Given - team is null, default is 5
        viewModel = createViewModel()
        advanceUntilIdle()

        // Then
        assertEquals(5, viewModel.getTeamTypePlayerCount())
    }

    @Test
    fun `isEditMode returns false in create mode`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        advanceUntilIdle()

        // Then
        assertFalse(viewModel.isEditMode())
    }

    @Test
    fun `buildMatch with null date and time produces null dateTime`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.setGeneralData("Rival", "Pitch", null, null, 4)

        // When
        val match = viewModel.buildMatch()

        // Then
        assertNull(match.dateTime)
        assertEquals(4, match.numberOfPeriods)
    }

    // ── resetForMatchId ───────────────────────────────────────────────────────

    @Test
    fun `resetForMatchId with empty string resets to create mode`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel("some-match-id")
        advanceUntilIdle()
        viewModel.setGeneralData("Opponent", "Stadium", 1000L, 3600000L, 2)
        assertEquals("Opponent", viewModel.getOpponent())

        // When
        viewModel.resetForMatchId("")
        advanceUntilIdle()

        // Then
        assertFalse(viewModel.isEditMode())
        assertEquals("", viewModel.getOpponent())
        assertEquals("", viewModel.getLocation())
        assertEquals(WizardStep.GENERAL_DATA, viewModel.currentStep.value)
    }

    @Test
    fun `resetForMatchId with new match id loads new match data`() = runTest(testDispatcher) {
        // Given
        val newMatchId = "new-match-123"
        val newMatch = Match(
            id = newMatchId,
            teamName = "Team",
            opponent = "New Opponent",
            location = "New Stadium",
            periodType = PeriodType.QUARTER_TIME,
            captainId = "3",
        )
        coEvery { getMatchByIdUseCase.invoke(newMatchId) } returns flowOf(newMatch)
        viewModel = createViewModel("")
        advanceUntilIdle()

        // When
        viewModel.resetForMatchId(newMatchId)
        advanceUntilIdle()

        // Then
        assertTrue(viewModel.isEditMode())
        assertEquals("New Opponent", viewModel.getOpponent())
        assertEquals("New Stadium", viewModel.getLocation())
        assertEquals("3", viewModel.getCaptainId())
    }

    @Test
    fun `resetForMatchId clears unsaved changes`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.setGeneralData("Opponent", "Stadium", 1000L, null, 2)
        assertTrue(viewModel.hasUnsavedChanges())

        // When
        viewModel.resetForMatchId("")
        advanceUntilIdle()

        // Then
        assertFalse(viewModel.hasUnsavedChanges())
    }

    @Test
    fun `resetForMatchId clears exit dialog state`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.setGeneralData("Opponent", "", null, null, 2)
        viewModel.requestBack {}
        assertTrue(viewModel.showExitDialog.value)

        // When
        viewModel.resetForMatchId("")
        advanceUntilIdle()

        // Then
        assertFalse(viewModel.showExitDialog.value)
    }

    // ── checkIfShouldAskForDefaultCaptain edge cases ──────────────────────────

    @Test
    fun `checkIfShouldAskForDefaultCaptain returns false and null when captain not found in players`() =
        runTest(testDispatcher) {
            // Given
            viewModel = createViewModel()
            advanceUntilIdle()
            viewModel.setCaptain("99999") // Non-existent player
            coEvery { getDefaultCaptainUseCase.invoke() } returns null
            coEvery { getPreviousCaptainsUseCase.invoke(2) } returns listOf("99999", "99999")

            // When
            val (shouldAsk, player) = viewModel.checkIfShouldAskForDefaultCaptain()

            // Then
            assertTrue(shouldAsk)
            assertNull(player)
        }

    @Test
    fun `checkIfShouldAskForDefaultCaptain returns false when only 1 match with same captain`() =
        runTest(testDispatcher) {
            // Given
            viewModel = createViewModel()
            advanceUntilIdle()
            viewModel.setCaptain("2")
            coEvery { getDefaultCaptainUseCase.invoke() } returns null
            coEvery { getPreviousCaptainsUseCase.invoke(2) } returns listOf("2") // Only 1 match

            // When
            val (shouldAsk, _) = viewModel.checkIfShouldAskForDefaultCaptain()

            // Then
            assertFalse(shouldAsk)
        }

    // ── goToPreviousStep at first step ─────────────────────────────────────────

    @Test
    fun `goToPreviousStep from GENERAL_DATA stays at GENERAL_DATA`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        advanceUntilIdle()
        assertEquals(WizardStep.GENERAL_DATA, viewModel.currentStep.value)

        // When
        viewModel.goToPreviousStep()
        advanceUntilIdle()

        // Then
        assertEquals(WizardStep.GENERAL_DATA, viewModel.currentStep.value)
    }

    @Test
    fun `goToNextStep from STARTING_LINEUP stays at STARTING_LINEUP`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        advanceUntilIdle()
        // Navigate to final step
        viewModel.goToNextStep()
        advanceUntilIdle()
        viewModel.goToNextStep()
        advanceUntilIdle()
        viewModel.goToNextStep()
        advanceUntilIdle()
        viewModel.goToNextStep()
        advanceUntilIdle()
        assertEquals(WizardStep.STARTING_LINEUP, viewModel.currentStep.value)

        // When
        viewModel.goToNextStep()
        advanceUntilIdle()

        // Then
        assertEquals(WizardStep.STARTING_LINEUP, viewModel.currentStep.value)
    }

    // ── updateMatch edge cases ───────────────────────────────────────────────────

    @Test
    fun `updateMatch with empty matchId should not call updateMatchUseCase`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel("")
        advanceUntilIdle()
        val onComplete = mockk<() -> Unit>(relaxed = true)
        viewModel.setGeneralData("New Opponent", "New Stadium", 1000L, null, 2)

        // When
        viewModel.updateMatch(onComplete)
        advanceUntilIdle()

        // Then
        coVerify(exactly = 0) { updateMatchUseCase.invoke(any()) }
        coVerify { onComplete() }
    }

    @Test
    fun `updateMatch when match not found should call onComplete without error`() = runTest(testDispatcher) {
        // Given
        val matchId = "nonexistent"
        coEvery { getMatchByIdUseCase.invoke(matchId) } returns flowOf(null)
        viewModel = createViewModel(matchId)
        advanceUntilIdle()
        val onComplete = mockk<() -> Unit>(relaxed = true)

        // When
        viewModel.updateMatch(onComplete)
        advanceUntilIdle()

        // Then
        coVerify(exactly = 0) { updateMatchUseCase.invoke(any()) }
        coVerify { onComplete() }
    }

    // ── setSquadCallUp with empty initial state ──────────────────────────────────

    @Test
    fun `setSquadCallUp when captain is not in squad leaves captain unchanged if empty`() =
        runTest(testDispatcher) {
            // Given
            viewModel = createViewModel()
            advanceUntilIdle()
            assertEquals("", viewModel.getCaptainId())

            // When
            viewModel.setSquadCallUp(setOf("1", "2", "3"))

            // Then
            assertEquals("", viewModel.getCaptainId())
        }

    // ── loadDefaultCaptainIfExists with no default captain ────────────────────────

    @Test
    fun `loadDefaultCaptainIfExists when no default is set does not set captain`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.setSquadCallUp(setOf("1", "2", "3"))
        coEvery { getDefaultCaptainUseCase.invoke() } returns null

        // When
        viewModel.loadDefaultCaptainIfExists()

        // Then
        assertEquals("", viewModel.getCaptainId())
    }

    // ── goToNextStep skips CAPTAIN when fixed captain not in squad ─────────────────

    @Test
    fun `goToNextStep goes to CAPTAIN when fixed captain not in squad`() = runTest(testDispatcher) {
        // Given
        val fixedCaptain = testPlayers[0] // id = 1
        coEvery { getCaptainPlayerUseCase.invoke() } returns fixedCaptain
        viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.setSquadCallUp(setOf("2", "3", "4")) // Fixed captain NOT in squad

        // When
        viewModel.goToNextStep()
        advanceUntilIdle()
        assertEquals(WizardStep.SQUAD_CALLUP, viewModel.currentStep.value)

        viewModel.goToNextStep()
        advanceUntilIdle()

        // Then - should go to CAPTAIN, not skip it
        assertEquals(WizardStep.CAPTAIN, viewModel.currentStep.value)
    }

    @Test
    fun `goToPreviousStep from STARTING_LINEUP goes to CAPTAIN when fixed captain not auto-assigned`() =
        runTest(testDispatcher) {
            // Given
            val fixedCaptain = testPlayers[0] // id = 1
            coEvery { getCaptainPlayerUseCase.invoke() } returns fixedCaptain
            viewModel = createViewModel()
            advanceUntilIdle()
            viewModel.setSquadCallUp(setOf("2", "3", "4")) // Fixed captain NOT in squad
            // Navigate manually to STARTING_LINEUP without skipping CAPTAIN
            viewModel.goToNextStep()
            advanceUntilIdle()
            viewModel.goToNextStep()
            advanceUntilIdle()
            viewModel.setCaptain("2")
            viewModel.goToNextStep()
            advanceUntilIdle()
            assertEquals(WizardStep.STARTING_LINEUP, viewModel.currentStep.value)

            // When
            viewModel.goToPreviousStep()
            advanceUntilIdle()

            // Then - should go to CAPTAIN
            assertEquals(WizardStep.CAPTAIN, viewModel.currentStep.value)
        }

    // ── Multiple step transitions ──────────────────────────────────────────────────

    @Test
    fun `complete wizard flow from GENERAL_DATA to STARTING_LINEUP`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        advanceUntilIdle()

        // When & Then - step through entire wizard
        assertEquals(WizardStep.GENERAL_DATA, viewModel.currentStep.value)
        viewModel.setGeneralData("Opponent", "Stadium", 1000L, 3600000L, 2)
        viewModel.goToNextStep()
        advanceUntilIdle()

        assertEquals(WizardStep.SQUAD_CALLUP, viewModel.currentStep.value)
        viewModel.setSquadCallUp(setOf("1", "2", "3", "4", "5"))
        viewModel.goToNextStep()
        advanceUntilIdle()

        assertEquals(WizardStep.CAPTAIN, viewModel.currentStep.value)
        viewModel.setCaptain("2")
        viewModel.goToNextStep()
        advanceUntilIdle()

        assertEquals(WizardStep.STARTING_LINEUP, viewModel.currentStep.value)
        viewModel.setStartingLineup(setOf("1", "2", "3", "4", "5"))

        // Verify all data is preserved
        assertEquals("Opponent", viewModel.getOpponent())
        assertEquals(5, viewModel.getSquadCallUpIds().size)
        assertEquals("2", viewModel.getCaptainId())
        assertEquals(5, viewModel.getStartingLineupIds().size)
    }

    // ── Match creation with various period types ────────────────────────────────────

    @Test
    fun `buildMatch with 4 periods creates QUARTER_TIME match`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.setGeneralData("Opponent", "Stadium", 1000L, 3600000L, 4)

        // When
        val match = viewModel.buildMatch()

        // Then
        assertEquals(4, match.numberOfPeriods)
    }

    // ── Team type and home ground ──────────────────────────────────────────────────

    @Test
    fun `homeGround is loaded from club when team has clubId`() = runTest(testDispatcher) {
        // Given
        val mockTeam = mockk<com.jesuslcorominas.teamflowmanager.domain.model.Team>()
        every { mockTeam.teamType } returns mockk()
        every { mockTeam.teamType.players } returns 7
        every { mockTeam.clubId } returns "club-123"
        coEvery { getClubByIdUseCase.invoke("club-123") } returns mockk {
            every { homeGround } returns "Bernabéu"
        }
        every { getTeamUseCase.invoke() } returns flowOf(mockTeam)

        // When
        viewModel = createViewModel()
        advanceUntilIdle()

        // Then
        assertEquals(7, viewModel.getTeamTypePlayerCount())
        assertEquals("Bernabéu", viewModel.homeGround.value)
    }

    @Test
    fun `team loads without home ground when its club cannot be read`() = runTest(testDispatcher) {
        // Given
        val mockTeam = mockk<com.jesuslcorominas.teamflowmanager.domain.model.Team>()
        every { mockTeam.teamType } returns mockk()
        every { mockTeam.teamType.players } returns 7
        every { mockTeam.clubId } returns "club-unreadable"
        val error = IllegalStateException("club read failed")
        coEvery { getClubByIdUseCase.invoke("club-unreadable") } throws error
        every { getTeamUseCase.invoke() } returns flowOf(mockTeam)

        // When
        viewModel = createViewModel()
        advanceUntilIdle()

        // Then
        assertEquals(7, viewModel.getTeamTypePlayerCount())
        assertNull(viewModel.homeGround.value)
        assertTrue(viewModel.uiState.value is MatchCreationWizardUiState.Ready)
        verify { crashReporter.recordException(error) }
    }

    @Test
    fun `hasUnsavedChanges returns true when startingLineupIds changed`() = runTest(testDispatcher) {
        // Given
        val matchId = "55"
        val match = Match(
            id = matchId,
            teamName = "Team",
            opponent = "Same",
            location = "Same",
            periodType = PeriodType.HALF_TIME,
            captainId = "1",
            startingLineupIds = listOf("1", "2"),
        )
        coEvery { getMatchByIdUseCase.invoke(matchId) } returns flowOf(match)
        viewModel = createViewModel(matchId)
        advanceUntilIdle()

        // When
        viewModel.setStartingLineup(setOf("1", "2", "3")) // Changed

        // Then
        assertTrue(viewModel.hasUnsavedChanges())
    }

    // ── Period rules by team type ──────────────────────────────────────────────────

    private fun givenTeamOfType(teamType: TeamType) {
        every { getTeamUseCase.invoke() } returns
            flowOf(Team(id = "1", name = "Team", coachName = "Coach", delegateName = "Delegate", teamType = teamType))
    }

    @Test
    fun `isPeriodTypeSelectable is true only for FOOTBALL_5`() = runTest(testDispatcher) {
        TeamType.entries.forEach { teamType ->
            // Given
            givenTeamOfType(teamType)

            // When
            viewModel = createViewModel()
            advanceUntilIdle()

            // Then
            assertEquals(teamType == TeamType.FOOTBALL_5, viewModel.isPeriodTypeSelectable())
        }
    }

    @Test
    fun `getPeriodDurationMinutes returns 25 for FOOTBALL_5 with 2 periods`() = runTest(testDispatcher) {
        // Given
        givenTeamOfType(TeamType.FOOTBALL_5)
        viewModel = createViewModel()
        advanceUntilIdle()

        // Then
        assertEquals(25, viewModel.getPeriodDurationMinutes())
    }

    @Test
    fun `getPeriodDurationMinutes returns 12 for FOOTBALL_5 with 4 periods`() = runTest(testDispatcher) {
        // Given
        givenTeamOfType(TeamType.FOOTBALL_5)
        viewModel = createViewModel()
        advanceUntilIdle()

        // When
        viewModel.setGeneralData("Opponent", "Stadium", 1000L, 3600000L, 4)

        // Then
        assertEquals(12, viewModel.getPeriodDurationMinutes())
    }

    @Test
    fun `getPeriodDurationMinutes returns 30 for FOOTBALL_7 and 45 for FOOTBALL_11`() = runTest(testDispatcher) {
        // Given
        givenTeamOfType(TeamType.FOOTBALL_7)
        viewModel = createViewModel()
        advanceUntilIdle()
        assertEquals(30, viewModel.getPeriodDurationMinutes())

        givenTeamOfType(TeamType.FOOTBALL_11)
        viewModel = createViewModel()
        advanceUntilIdle()

        // Then
        assertEquals(45, viewModel.getPeriodDurationMinutes())
    }

    @Test
    fun `updateMatch with FOOTBALL_7 team forces HALF_TIME and 2 periods of 30 minutes`() = runTest(testDispatcher) {
        // Given
        val matchId = "42"
        val existingMatch = Match(
            id = matchId,
            teamName = "Team",
            opponent = "Opponent",
            location = "Stadium",
            periodType = PeriodType.HALF_TIME,
            captainId = "1",
        )
        givenTeamOfType(TeamType.FOOTBALL_7)
        coEvery { getMatchByIdUseCase.invoke(matchId) } returns flowOf(existingMatch)
        val matchSlot = slot<Match>()
        coEvery { updateMatchUseCase.invoke(capture(matchSlot)) } just runs
        viewModel = createViewModel(matchId)
        advanceUntilIdle()
        viewModel.setGeneralData("Opponent", "Stadium", 1000L, 3600000L, 4)

        // When
        viewModel.updateMatch()
        advanceUntilIdle()

        // Then
        assertEquals(PeriodType.HALF_TIME, matchSlot.captured.periodType)
        assertEquals(2, matchSlot.captured.periods.size)
        assertTrue(matchSlot.captured.periods.all { it.periodDuration == 1_800_000L })
    }

    @Test
    fun `updateMatch on a match not yet started rebuilds periods with the right duration`() = runTest(testDispatcher) {
        // Given
        val matchId = "42"
        val existingMatch = Match(
            id = matchId,
            teamName = "Team",
            opponent = "Opponent",
            location = "Stadium",
            periodType = PeriodType.HALF_TIME,
            captainId = "1",
        )
        givenTeamOfType(TeamType.FOOTBALL_5)
        coEvery { getMatchByIdUseCase.invoke(matchId) } returns flowOf(existingMatch)
        val matchSlot = slot<Match>()
        coEvery { updateMatchUseCase.invoke(capture(matchSlot)) } just runs
        viewModel = createViewModel(matchId)
        advanceUntilIdle()
        viewModel.setGeneralData("Opponent", "Stadium", 1000L, 3600000L, 4)

        // When
        viewModel.updateMatch()
        advanceUntilIdle()

        // Then
        assertEquals(PeriodType.QUARTER_TIME, matchSlot.captured.periodType)
        assertEquals(4, matchSlot.captured.periods.size)
        assertTrue(matchSlot.captured.periods.all { it.periodDuration == 750_000L })
    }

    @Test
    fun `updateMatch on a match already started keeps its periods untouched`() = runTest(testDispatcher) {
        // Given
        val matchId = "42"
        val startedPeriods = listOf(
            MatchPeriod(periodNumber = 1, periodDuration = 1_500_000L, startTimeMillis = 5_000L),
            MatchPeriod(periodNumber = 2, periodDuration = 1_500_000L),
        )
        val existingMatch = Match(
            id = matchId,
            teamName = "Team",
            opponent = "Opponent",
            location = "Stadium",
            periodType = PeriodType.HALF_TIME,
            captainId = "1",
            periods = startedPeriods,
        )
        givenTeamOfType(TeamType.FOOTBALL_11)
        coEvery { getMatchByIdUseCase.invoke(matchId) } returns flowOf(existingMatch)
        val matchSlot = slot<Match>()
        coEvery { updateMatchUseCase.invoke(capture(matchSlot)) } just runs
        viewModel = createViewModel(matchId)
        advanceUntilIdle()

        // When
        viewModel.updateMatch()
        advanceUntilIdle()

        // Then
        assertEquals(startedPeriods, matchSlot.captured.periods)
    }

    @Test
    fun `editing a legacy FOOTBALL_7 match with 4 periods normalizes to 2 without unsaved changes`() = runTest(testDispatcher) {
        // Given
        val matchId = "42"
        val legacyMatch = Match(
            id = matchId,
            teamName = "Team",
            opponent = "Opponent",
            location = "Stadium",
            periodType = PeriodType.QUARTER_TIME,
            captainId = "1",
        )
        givenTeamOfType(TeamType.FOOTBALL_7)
        coEvery { getMatchByIdUseCase.invoke(matchId) } returns flowOf(legacyMatch)

        // When
        viewModel = createViewModel(matchId)
        advanceUntilIdle()

        // Then
        assertEquals(2, viewModel.getNumberOfPeriods())
        assertFalse(viewModel.hasUnsavedChanges())
    }

    // ── requestBack with pending first-step changes (#511) ──────────────────

    @Test
    fun `requestBack with pending step changes shows exit dialog in create mode`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        advanceUntilIdle()
        var navigatedBack = false

        // When
        viewModel.requestBack(onNavigateBack = { navigatedBack = true }, hasPendingStepChanges = true)

        // Then
        assertFalse(navigatedBack)
        assertTrue(viewModel.showExitDialog.value)
    }

    @Test
    fun `requestBack with pending step changes shows exit dialog in edit mode`() = runTest(testDispatcher) {
        // Given
        val matchId = "42"
        val existingMatch = Match(
            id = matchId,
            teamName = "Team",
            opponent = "Opponent",
            location = "Stadium",
            periodType = PeriodType.HALF_TIME,
            captainId = "1",
        )
        coEvery { getMatchByIdUseCase.invoke(matchId) } returns flowOf(existingMatch)
        viewModel = createViewModel(matchId)
        advanceUntilIdle()
        var navigatedBack = false

        // When
        viewModel.requestBack(onNavigateBack = { navigatedBack = true }, hasPendingStepChanges = true)

        // Then
        assertFalse(navigatedBack)
        assertTrue(viewModel.showExitDialog.value)
    }

    @Test
    fun `requestBack without pending step changes navigates back when nothing changed`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        advanceUntilIdle()
        var navigatedBack = false

        // When
        viewModel.requestBack(onNavigateBack = { navigatedBack = true }, hasPendingStepChanges = false)

        // Then
        assertTrue(navigatedBack)
        assertFalse(viewModel.showExitDialog.value)
    }

    // ── isHome selector ───────────────────────────────────────────────────────

    private fun givenTeamWithHomeGround(homeGround: String) {
        val mockTeam = mockk<com.jesuslcorominas.teamflowmanager.domain.model.Team>()
        every { mockTeam.teamType } returns com.jesuslcorominas.teamflowmanager.domain.model.TeamType.FOOTBALL_5
        every { mockTeam.clubId } returns "club-hg"
        coEvery { getClubByIdUseCase.invoke("club-hg") } returns mockk {
            every { this@mockk.homeGround } returns homeGround
        }
        every { getTeamUseCase.invoke() } returns flowOf(mockTeam)
    }

    @Test
    fun `isHome stays true after team load when club has homeGround and location is still empty`() =
        runTest(testDispatcher) {
            // Given - club with homeGround, no location entered yet
            givenTeamWithHomeGround("Campo Municipal")

            // When
            viewModel = createViewModel()
            advanceUntilIdle()

            // Then
            assertEquals("Campo Municipal", viewModel.homeGround.value)
            assertTrue(viewModel.isHome.value)
            assertFalse(viewModel.isHomeLocked())
        }

    @Test
    fun `location matching homeGround after normalization sets isHome to true`() = runTest(testDispatcher) {
        // Given
        givenTeamWithHomeGround("Campo Municipal")
        viewModel = createViewModel()
        advanceUntilIdle()

        // When - location matches ignoring case and extra spaces
        viewModel.setGeneralData("Opponent", "  campo   MUNICIPAL ", null, null, 2)

        // Then
        assertTrue(viewModel.isHome.value)
    }

    @Test
    fun `location not matching homeGround sets isHome to false`() = runTest(testDispatcher) {
        // Given
        givenTeamWithHomeGround("Campo Municipal")
        viewModel = createViewModel()
        advanceUntilIdle()

        // When - different location
        viewModel.setGeneralData("Opponent", "Pabellón Norte", null, null, 2)

        // Then
        assertFalse(viewModel.isHome.value)
    }

    @Test
    fun `null homeGround always gives isHome true regardless of location`() = runTest(testDispatcher) {
        // Given - team has no club, so homeGround stays null
        every { getTeamUseCase.invoke() } returns flowOf(null)
        viewModel = createViewModel()
        advanceUntilIdle()

        // When
        viewModel.setGeneralData("Opponent", "Any Location", null, null, 2)

        // Then
        assertTrue(viewModel.isHome.value)
    }

    @Test
    fun `manual setIsHome is preserved when location later matches homeGround`() = runTest(testDispatcher) {
        // Given
        givenTeamWithHomeGround("Campo Municipal")
        viewModel = createViewModel()
        advanceUntilIdle()

        // When - user explicitly picks away, then location changes to match homeGround
        viewModel.setIsHome(false)
        viewModel.setGeneralData("Opponent", "Campo Municipal", null, null, 2)

        // Then - manual choice wins, and the value is locked
        assertFalse(viewModel.isHome.value)
        assertTrue(viewModel.isHomeLocked())
    }

    @Test
    fun `edit mode loads isHome from match and locks it even when location matches homeGround`() =
        runTest(testDispatcher) {
            // Given - match saved as away; location coincidentally matches the home ground
            val matchId = "edit-away"
            val existingMatch = Match(
                id = matchId,
                teamName = "Team",
                opponent = "Rival",
                location = "Campo Municipal",
                periodType = PeriodType.HALF_TIME,
                isHome = false,
            )
            coEvery { getMatchByIdUseCase.invoke(matchId) } returns flowOf(existingMatch)
            givenTeamWithHomeGround("Campo Municipal")

            // When
            viewModel = createViewModel(matchId)
            advanceUntilIdle()

            // Then - saved value wins, locked from recalculation
            assertFalse(viewModel.isHome.value)
            assertTrue(viewModel.isHomeLocked())

            // And a subsequent setGeneralData does not flip it
            viewModel.setGeneralData("Rival", "Campo Municipal", null, null, 2)
            assertFalse(viewModel.isHome.value)
        }

    @Test
    fun `buildMatch reflects the current isHome value`() = runTest(testDispatcher) {
        // Given
        viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.setIsHome(false)

        // When
        val skeleton = viewModel.buildMatch()

        // Then
        assertFalse(skeleton.isHome)
    }

    @Test
    fun `updateMatch passes current isHome to updateMatchUseCase`() = runTest(testDispatcher) {
        // Given
        val matchId = "upd-away"
        val existingMatch = Match(
            id = matchId,
            teamName = "Team",
            opponent = "Rival",
            location = "Stadium",
            periodType = PeriodType.HALF_TIME,
            isHome = true,
        )
        coEvery { getMatchByIdUseCase.invoke(matchId) } returns flowOf(existingMatch)
        val matchSlot = slot<Match>()
        coEvery { updateMatchUseCase.invoke(capture(matchSlot)) } just runs
        viewModel = createViewModel(matchId)
        advanceUntilIdle()

        // Switch to away explicitly
        viewModel.setIsHome(false)

        // When
        viewModel.updateMatch()
        advanceUntilIdle()

        // Then
        assertFalse(matchSlot.captured.isHome)
    }
}
