package com.jesuslcorominas.teamflowmanager.viewmodel

import com.jesuslcorominas.teamflowmanager.domain.analytics.AnalyticsTracker
import com.jesuslcorominas.teamflowmanager.domain.analytics.CrashReporter
import com.jesuslcorominas.teamflowmanager.domain.model.DateRange
import com.jesuslcorominas.teamflowmanager.domain.model.ExportData
import com.jesuslcorominas.teamflowmanager.domain.model.MatchResultsSummary
import com.jesuslcorominas.teamflowmanager.domain.model.Player
import com.jesuslcorominas.teamflowmanager.domain.model.PlayerGoalStats
import com.jesuslcorominas.teamflowmanager.domain.model.PlayerTimeStats
import com.jesuslcorominas.teamflowmanager.domain.model.Position
import com.jesuslcorominas.teamflowmanager.domain.model.Team
import com.jesuslcorominas.teamflowmanager.domain.model.TeamType
import com.jesuslcorominas.teamflowmanager.domain.usecase.ExportToPdfUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetExportDataUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetMatchResultsSummaryUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPlayerGoalStatsUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPlayerTimeStatsUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetTeamUseCase
import com.jesuslcorominas.teamflowmanager.domain.utils.TimeProvider
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AnalysisViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var getPlayerTimeStatsUseCase: GetPlayerTimeStatsUseCase
    private lateinit var getPlayerGoalStatsUseCase: GetPlayerGoalStatsUseCase
    private lateinit var getMatchResultsSummaryUseCase: GetMatchResultsSummaryUseCase
    private lateinit var getExportDataUseCase: GetExportDataUseCase
    private lateinit var getTeamUseCase: GetTeamUseCase
    private lateinit var exportToPdfUseCase: ExportToPdfUseCase
    private lateinit var analyticsTracker: AnalyticsTracker
    private lateinit var crashReporter: CrashReporter
    private lateinit var timeProvider: TimeProvider

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        getPlayerTimeStatsUseCase = mockk()
        getPlayerGoalStatsUseCase = mockk()
        getMatchResultsSummaryUseCase = mockk()
        every { getMatchResultsSummaryUseCase.invoke(any()) } returns flowOf(MatchResultsSummary())
        getExportDataUseCase = mockk()
        getTeamUseCase = mockk()
        exportToPdfUseCase = mockk()
        analyticsTracker = mockk(relaxed = true)
        crashReporter = mockk(relaxed = true)
        timeProvider = mockk()
        every { timeProvider.getCurrentTime() } returns NOW
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel() = AnalysisViewModel(
        getPlayerTimeStats = getPlayerTimeStatsUseCase,
        getPlayerGoalStats = getPlayerGoalStatsUseCase,
        getMatchResultsSummary = getMatchResultsSummaryUseCase,
        getExportData = getExportDataUseCase,
        getTeam = getTeamUseCase,
        exportToPdf = exportToPdfUseCase,
        analyticsTracker = analyticsTracker,
        crashReporter = crashReporter,
        timeProvider = timeProvider,
        timeZoneProvider = { TimeZone.UTC },
    )

    private fun makePlayer(id: String) = Player(
        id = id,
        firstName = "Player$id",
        lastName = "Last",
        number = id.toInt(),
        positions = listOf(Position.Forward),
        teamId = "1",
        isCaptain = false,
    )

    @Test
    fun `initial state should be Loading`() {
        // Given
        every { getPlayerTimeStatsUseCase.invoke() } returns flowOf(emptyList())
        every { getPlayerGoalStatsUseCase.invoke() } returns flowOf(emptyList())

        // When
        val viewModel = createViewModel()

        // Then
        assertEquals(AnalysisUiState.Loading, viewModel.uiState.value)
    }

    @Test
    fun `a team without players has empty stats but not an empty period`() = runTest(testDispatcher) {
        // Given
        every { getPlayerTimeStatsUseCase.invoke() } returns flowOf(emptyList())
        every { getPlayerGoalStatsUseCase.invoke() } returns flowOf(emptyList())

        // When
        val viewModel = createViewModel()
        advanceUntilIdle()

        // Then
        val state = viewModel.uiState.value as AnalysisUiState.Success
        assertTrue(state.playerTimeStats.isEmpty())
        assertTrue(state.playerGoalStats.isEmpty())
        assertFalse(state.hasNoTimesInPeriod)
        assertFalse(state.hasNoGoalsInPeriod)
    }

    @Test
    fun `uiState should be Success with time stats when stats are available`() =
        runTest(testDispatcher) {
            // Given
            val player = makePlayer("1")
            val timeStats = listOf(PlayerTimeStats(player = player, totalTimeMinutes = 45.0, matchesPlayed = 1))
            every { getPlayerTimeStatsUseCase.invoke() } returns flowOf(timeStats)
            every { getPlayerGoalStatsUseCase.invoke() } returns flowOf(emptyList())

            // When
            val viewModel = createViewModel()
            advanceUntilIdle()

            // Then
            val state = viewModel.uiState.value
            assert(state is AnalysisUiState.Success)
            assertEquals(timeStats, (state as AnalysisUiState.Success).playerTimeStats)
        }

    @Test
    fun `uiState should include goal stats when both are available`() = runTest(testDispatcher) {
        // Given
        val player = makePlayer("1")
        val timeStats = listOf(PlayerTimeStats(player = player, totalTimeMinutes = 45.0, matchesPlayed = 1))
        val goalStats = listOf(PlayerGoalStats(player = player, totalGoals = 2, matchesWithGoals = 1))
        every { getPlayerTimeStatsUseCase.invoke() } returns flowOf(timeStats)
        every { getPlayerGoalStatsUseCase.invoke() } returns flowOf(goalStats)

        // When
        val viewModel = createViewModel()
        advanceUntilIdle()

        // Then
        val state = viewModel.uiState.value as AnalysisUiState.Success
        assertEquals(timeStats, state.playerTimeStats)
        assertEquals(goalStats, state.playerGoalStats)
    }

    @Test
    fun `selectTab should update selectedTab and log analytics`() = runTest(testDispatcher) {
        // Given
        every { getPlayerTimeStatsUseCase.invoke() } returns flowOf(emptyList())
        every { getPlayerGoalStatsUseCase.invoke() } returns flowOf(emptyList())
        val viewModel = createViewModel()

        // When
        viewModel.selectTab(AnalysisTab.GOALS)

        // Then
        assertEquals(AnalysisTab.GOALS, viewModel.selectedTab.value)
        verify { analyticsTracker.logEvent(any(), any()) }
    }

    @Test
    fun `requestExport should emit Ready state with URI on success`() = runTest(testDispatcher) {
        // Given
        every { getPlayerTimeStatsUseCase.invoke() } returns flowOf(emptyList())
        every { getPlayerGoalStatsUseCase.invoke() } returns flowOf(emptyList())
        val team = Team(
            id = "1",
            name = "My Team",
            coachName = "Coach",
            delegateName = "Delegate",
            teamType = TeamType.FOOTBALL_5,
        )
        val exportData = mockk<ExportData>()
        every { getTeamUseCase.invoke() } returns flowOf(team)
        every { getExportDataUseCase.invoke() } returns flowOf(exportData)
        coEvery { exportToPdfUseCase.invoke(exportData, "My Team") } returns "file://report.pdf"
        val viewModel = createViewModel()
        advanceUntilIdle()

        // When
        viewModel.requestExport()
        advanceUntilIdle()

        // Then
        assertEquals(ExportState.Ready("file://report.pdf"), viewModel.exportState.value)
    }

    @Test
    fun `requestExport should emit Error state when exportToPdf returns null`() =
        runTest(testDispatcher) {
            // Given
            every { getPlayerTimeStatsUseCase.invoke() } returns flowOf(emptyList())
            every { getPlayerGoalStatsUseCase.invoke() } returns flowOf(emptyList())
            val exportData = mockk<ExportData>()
            every { getTeamUseCase.invoke() } returns flowOf(null)
            every { getExportDataUseCase.invoke() } returns flowOf(exportData)
            coEvery { exportToPdfUseCase.invoke(any(), any()) } returns null
            val viewModel = createViewModel()
            advanceUntilIdle()

            // When
            viewModel.requestExport()
            advanceUntilIdle()

            // Then
            assertEquals(ExportState.Error, viewModel.exportState.value)
        }

    @Test
    fun `requestExport should emit Error state on exception`() = runTest(testDispatcher) {
        // Given
        every { getPlayerTimeStatsUseCase.invoke() } returns flowOf(emptyList())
        every { getPlayerGoalStatsUseCase.invoke() } returns flowOf(emptyList())
        every { getTeamUseCase.invoke() } throws RuntimeException("Export failed")
        val viewModel = createViewModel()
        advanceUntilIdle()

        // When
        viewModel.requestExport()
        advanceUntilIdle()

        // Then
        assertEquals(ExportState.Error, viewModel.exportState.value)
    }

    @Test
    fun `exportCompleted should reset exportState to Idle`() = runTest(testDispatcher) {
        // Given
        every { getPlayerTimeStatsUseCase.invoke() } returns flowOf(emptyList())
        every { getPlayerGoalStatsUseCase.invoke() } returns flowOf(emptyList())
        val exportData = mockk<ExportData>()
        every { getTeamUseCase.invoke() } returns flowOf(null)
        every { getExportDataUseCase.invoke() } returns flowOf(exportData)
        coEvery { exportToPdfUseCase.invoke(any(), any()) } returns "file://report.pdf"
        val viewModel = createViewModel()
        viewModel.requestExport()
        advanceUntilIdle()

        // When
        viewModel.exportCompleted()

        // Then
        assertEquals(ExportState.Idle, viewModel.exportState.value)
    }

    @Test
    fun `the results tab goes after the existing ones and times is the initial tab`() {
        every { getPlayerTimeStatsUseCase.invoke() } returns flowOf(emptyList())
        every { getPlayerGoalStatsUseCase.invoke() } returns flowOf(emptyList())

        val viewModel = createViewModel()

        assertEquals(listOf(AnalysisTab.TIMES, AnalysisTab.GOALS, AnalysisTab.RESULTS), AnalysisTab.entries.toList())
        assertEquals(AnalysisTab.TIMES, viewModel.selectedTab.value)
    }

    @Test
    fun `the initial period covers everything`() {
        every { getPlayerTimeStatsUseCase.invoke() } returns flowOf(emptyList())
        every { getPlayerGoalStatsUseCase.invoke() } returns flowOf(emptyList())

        val viewModel = createViewModel()

        assertEquals(AnalysisPeriodSelection(AnalysisPeriod.All, DateRange.ALL), viewModel.periodSelection.value)
    }

    @Test
    fun `selectPeriod should reload times and goals and survive a tab change`() = runTest(testDispatcher) {
        // Given
        givenStats(DateRange.ALL, minutes = 90.0, goals = 4)
        givenStats(LAST_MONTH, minutes = 30.0, goals = 1)
        val viewModel = createViewModel()
        advanceUntilIdle()

        // When
        viewModel.selectPeriod(AnalysisPeriod.LastMonth)
        advanceUntilIdle()
        viewModel.selectTab(AnalysisTab.GOALS)
        advanceUntilIdle()

        // Then
        val state = viewModel.uiState.value as AnalysisUiState.Success
        assertEquals(30.0, state.playerTimeStats.single().totalTimeMinutes, 0.0)
        assertEquals(1, state.playerGoalStats.single().totalGoals)
        assertFalse(state.hasNoTimesInPeriod)
        assertFalse(state.hasNoGoalsInPeriod)
        assertEquals(AnalysisPeriodSelection(AnalysisPeriod.LastMonth, LAST_MONTH), viewModel.periodSelection.value)
    }

    @Test
    fun `each tab reports on its own whether the period is empty`() = runTest(testDispatcher) {
        // Given
        givenStats(DateRange.ALL, minutes = 0.0, goals = 0)
        givenStats(LAST_MONTH, minutes = 30.0, goals = 0)
        val viewModel = createViewModel()
        advanceUntilIdle()
        val unfiltered = viewModel.uiState.value as AnalysisUiState.Success

        // When
        viewModel.selectPeriod(AnalysisPeriod.LastMonth)
        advanceUntilIdle()

        // Then
        assertFalse(unfiltered.hasNoTimesInPeriod)
        assertFalse(unfiltered.hasNoGoalsInPeriod)
        val filtered = viewModel.uiState.value as AnalysisUiState.Success
        assertFalse(filtered.hasNoTimesInPeriod)
        assertTrue(filtered.hasNoGoalsInPeriod)
    }

    @Test
    fun `a period is not empty when only some players have data`() = runTest(testDispatcher) {
        // Given
        givenStats(DateRange.ALL, minutes = 90.0, goals = 4)
        val times = listOf(PlayerTimeStats(makePlayer("1"), 30.0, 1), PlayerTimeStats(makePlayer("2"), 0.0, 0))
        val goals = listOf(PlayerGoalStats(makePlayer("1"), 2, 1), PlayerGoalStats(makePlayer("2"), 0, 0))
        every { getPlayerTimeStatsUseCase.invoke(LAST_MONTH) } returns flowOf(times)
        every { getPlayerGoalStatsUseCase.invoke(LAST_MONTH) } returns flowOf(goals)
        val viewModel = createViewModel()

        // When
        viewModel.selectPeriod(AnalysisPeriod.LastMonth)
        advanceUntilIdle()

        // Then
        val matchResults = MatchResultsState.Ready(MatchResultsSummary(), hasNoMatchesInPeriod = true)
        assertEquals(AnalysisUiState.Success(times, goals, matchResults), viewModel.uiState.value)
    }

    @Test
    fun `the previous figures are hidden while the new period loads`() = runTest(testDispatcher) {
        // Given
        givenStats(DateRange.ALL, minutes = 90.0, goals = 4)
        givenStats(LAST_MONTH, minutes = 30.0, goals = 1)
        every { getPlayerTimeStatsUseCase.invoke(LAST_MONTH) } returns MutableSharedFlow()
        val viewModel = createViewModel()
        advanceUntilIdle()

        // When
        viewModel.selectPeriod(AnalysisPeriod.LastMonth)
        advanceUntilIdle()

        // Then
        assertEquals(AnalysisUiState.Loading, viewModel.uiState.value)
    }

    @Test
    fun `a late result of the previous period is ignored`() = runTest(testDispatcher) {
        // Given
        givenStats(DateRange.ALL, minutes = 90.0, goals = 4)
        val lateTimes = MutableSharedFlow<List<PlayerTimeStats>>()
        every { getPlayerTimeStatsUseCase.invoke(DateRange.ALL) } returns lateTimes
        givenStats(LAST_MONTH, minutes = 30.0, goals = 1)
        val viewModel = createViewModel()
        advanceUntilIdle()

        // When
        viewModel.selectPeriod(AnalysisPeriod.LastMonth)
        advanceUntilIdle()
        lateTimes.emit(listOf(PlayerTimeStats(makePlayer("1"), 90.0, 3)))
        advanceUntilIdle()

        // Then
        val state = viewModel.uiState.value as AnalysisUiState.Success
        assertEquals(30.0, state.playerTimeStats.single().totalTimeMinutes, 0.0)
    }

    @Test
    fun `a failed load shows an error and another period can still be chosen`() = runTest(testDispatcher) {
        // Given
        val failure = IllegalStateException("matches unavailable")
        givenStats(DateRange.ALL, minutes = 90.0, goals = 4)
        givenStats(LAST_MONTH, minutes = 30.0, goals = 1)
        every { getPlayerTimeStatsUseCase.invoke(LAST_MONTH) } returns flow { throw failure }
        val viewModel = createViewModel()
        advanceUntilIdle()

        // When
        viewModel.selectPeriod(AnalysisPeriod.LastMonth)
        advanceUntilIdle()
        val failedState = viewModel.uiState.value
        viewModel.selectPeriod(AnalysisPeriod.All)
        advanceUntilIdle()

        // Then
        assertEquals(AnalysisUiState.Error, failedState)
        verify { crashReporter.recordException(match { it.message == failure.message }) }
        assertTrue(viewModel.uiState.value is AnalysisUiState.Success)
    }

    @Test
    fun `requestExport should export the visible range`() = runTest(testDispatcher) {
        // Given
        givenStats(DateRange.ALL, minutes = 90.0, goals = 4)
        givenStats(LAST_MONTH, minutes = 30.0, goals = 1)
        val exportData = ExportData(emptyList(), emptyList(), emptyList(), LAST_MONTH)
        every { getTeamUseCase.invoke() } returns flowOf(null)
        every { getExportDataUseCase.invoke(LAST_MONTH) } returns flowOf(exportData)
        coEvery { exportToPdfUseCase.invoke(exportData, any()) } returns "file://report.pdf"
        val viewModel = createViewModel()
        viewModel.selectPeriod(AnalysisPeriod.LastMonth)
        every { timeProvider.getCurrentTime() } returns NOW + 24 * 60 * 60 * 1000L

        // When
        viewModel.requestExport()
        advanceUntilIdle()

        // Then
        assertEquals(ExportState.Ready("file://report.pdf"), viewModel.exportState.value)
        verify(exactly = 1) { getExportDataUseCase.invoke(LAST_MONTH) }
    }

    @Test
    fun `times and goals are shown while the results are still loading`() = runTest(testDispatcher) {
        // Given
        givenStats(DateRange.ALL, minutes = 90.0, goals = 4)
        every { getMatchResultsSummaryUseCase.invoke(DateRange.ALL) } returns MutableSharedFlow()

        // When
        val viewModel = createViewModel()
        advanceUntilIdle()

        // Then
        val state = viewModel.uiState.value as AnalysisUiState.Success
        assertEquals(90.0, state.playerTimeStats.single().totalTimeMinutes, 0.0)
        assertEquals(4, state.playerGoalStats.single().totalGoals)
        assertEquals(MatchResultsState.Loading, state.matchResults)
    }

    @Test
    fun `a failure in the results leaves times and goals available and another period recovers`() =
        runTest(testDispatcher) {
            // Given
            val failure = IllegalStateException("matches unavailable")
            val summary = MatchResultsSummary(wins = 1)
            givenStats(DateRange.ALL, minutes = 90.0, goals = 4)
            givenStats(LAST_MONTH, minutes = 30.0, goals = 1)
            every { getMatchResultsSummaryUseCase.invoke(DateRange.ALL) } returns flow { throw failure }
            every { getMatchResultsSummaryUseCase.invoke(LAST_MONTH) } returns flowOf(summary)
            val viewModel = createViewModel()
            advanceUntilIdle()
            val failedState = viewModel.uiState.value as AnalysisUiState.Success

            // When
            viewModel.selectPeriod(AnalysisPeriod.LastMonth)
            advanceUntilIdle()

            // Then
            assertEquals(90.0, failedState.playerTimeStats.single().totalTimeMinutes, 0.0)
            assertEquals(4, failedState.playerGoalStats.single().totalGoals)
            assertEquals(MatchResultsState.Error, failedState.matchResults)
            verify { crashReporter.recordException(match { it.message == failure.message }) }
            val recovered = viewModel.uiState.value as AnalysisUiState.Success
            assertEquals(MatchResultsState.Ready(summary), recovered.matchResults)
        }

    @Test
    fun `the results follow the selected period and survive a tab change`() = runTest(testDispatcher) {
        // Given
        val season = MatchResultsSummary(wins = 5, draws = 2, losses = 3)
        val lastMonth = MatchResultsSummary(wins = 1, losses = 1)
        givenStats(DateRange.ALL, minutes = 90.0, goals = 4)
        givenStats(LAST_MONTH, minutes = 30.0, goals = 1)
        every { getMatchResultsSummaryUseCase.invoke(DateRange.ALL) } returns flowOf(season)
        every { getMatchResultsSummaryUseCase.invoke(LAST_MONTH) } returns flowOf(lastMonth)
        val viewModel = createViewModel()
        advanceUntilIdle()
        val unfiltered = viewModel.uiState.value as AnalysisUiState.Success

        // When
        viewModel.selectPeriod(AnalysisPeriod.LastMonth)
        viewModel.selectTab(AnalysisTab.RESULTS)
        advanceUntilIdle()

        // Then
        assertEquals(MatchResultsState.Ready(season), unfiltered.matchResults)
        val filtered = viewModel.uiState.value as AnalysisUiState.Success
        assertEquals(MatchResultsState.Ready(lastMonth), filtered.matchResults)
        assertEquals(LAST_MONTH, viewModel.periodSelection.value.dateRange)
    }

    @Test
    fun `no finished matches is only an empty period when a range is selected`() = runTest(testDispatcher) {
        // Given
        givenStats(DateRange.ALL, minutes = 90.0, goals = 4)
        givenStats(LAST_MONTH, minutes = 30.0, goals = 1)
        val viewModel = createViewModel()
        advanceUntilIdle()
        val unfiltered = viewModel.uiState.value as AnalysisUiState.Success

        // When
        viewModel.selectPeriod(AnalysisPeriod.LastMonth)
        advanceUntilIdle()

        // Then
        assertEquals(MatchResultsState.Ready(MatchResultsSummary()), unfiltered.matchResults)
        val filtered = viewModel.uiState.value as AnalysisUiState.Success
        assertEquals(MatchResultsState.Ready(MatchResultsSummary(), hasNoMatchesInPeriod = true), filtered.matchResults)
    }

    private fun givenStats(
        dateRange: DateRange,
        minutes: Double,
        goals: Int,
    ) {
        val player = makePlayer("1")
        every { getPlayerTimeStatsUseCase.invoke(dateRange) } returns flowOf(listOf(PlayerTimeStats(player, minutes, 1)))
        every { getPlayerGoalStatsUseCase.invoke(dateRange) } returns flowOf(listOf(PlayerGoalStats(player, goals, 1)))
    }

    private companion object {
        // 2026-12-21T12:00:00Z
        const val NOW = 1_797_854_400_000L
        val LAST_MONTH = AnalysisPeriod.LastMonth.toDateRange(NOW, TimeZone.UTC)
    }
}
