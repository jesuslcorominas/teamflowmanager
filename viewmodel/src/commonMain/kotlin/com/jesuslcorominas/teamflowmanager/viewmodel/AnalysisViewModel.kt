package com.jesuslcorominas.teamflowmanager.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jesuslcorominas.teamflowmanager.domain.analytics.AnalyticsEvent
import com.jesuslcorominas.teamflowmanager.domain.analytics.AnalyticsParam
import com.jesuslcorominas.teamflowmanager.domain.analytics.AnalyticsTracker
import com.jesuslcorominas.teamflowmanager.domain.analytics.CrashReporter
import com.jesuslcorominas.teamflowmanager.domain.model.DateRange
import com.jesuslcorominas.teamflowmanager.domain.model.MatchResultsSummary
import com.jesuslcorominas.teamflowmanager.domain.model.PlayerGoalStats
import com.jesuslcorominas.teamflowmanager.domain.model.PlayerTimeStats
import com.jesuslcorominas.teamflowmanager.domain.usecase.ExportToPdfUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetExportDataUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetMatchResultsSummaryUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPlayerGoalStatsUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPlayerTimeStatsUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetTeamUseCase
import com.jesuslcorominas.teamflowmanager.domain.utils.TimeProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone

class AnalysisViewModel(
    private val getPlayerTimeStats: GetPlayerTimeStatsUseCase,
    private val getPlayerGoalStats: GetPlayerGoalStatsUseCase,
    private val getMatchResultsSummary: GetMatchResultsSummaryUseCase,
    private val getExportData: GetExportDataUseCase,
    private val getTeam: GetTeamUseCase,
    private val exportToPdf: ExportToPdfUseCase,
    private val analyticsTracker: AnalyticsTracker,
    private val crashReporter: CrashReporter,
    private val timeProvider: TimeProvider,
    private val timeZoneProvider: () -> TimeZone = { TimeZone.currentSystemDefault() },
) : ViewModel() {
    private val _uiState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Loading)
    val uiState: StateFlow<AnalysisUiState> = _uiState.asStateFlow()

    private val _selectedTab = MutableStateFlow(AnalysisTab.TIMES)
    val selectedTab: StateFlow<AnalysisTab> = _selectedTab.asStateFlow()

    private val _periodSelection = MutableStateFlow(AnalysisPeriodSelection())
    val periodSelection: StateFlow<AnalysisPeriodSelection> = _periodSelection.asStateFlow()

    private val _exportState = MutableStateFlow<ExportState>(ExportState.Idle)
    val exportState: StateFlow<ExportState> = _exportState.asStateFlow()

    init {
        loadStats()
    }

    fun selectTab(tab: AnalysisTab) {
        _selectedTab.value = tab

        analyticsTracker.logEvent(
            AnalyticsEvent.TAB_CHANGED,
            mapOf(
                AnalyticsParam.TAB_NAME to tab.name.lowercase(),
                AnalyticsParam.SCREEN_NAME to "analysis",
            ),
        )
    }

    fun selectPeriod(period: AnalysisPeriod) {
        _periodSelection.value =
            AnalysisPeriodSelection(
                period = period,
                dateRange = period.toDateRange(timeProvider.getCurrentTime(), timeZoneProvider()),
            )
    }

    fun requestExport() {
        val dateRange = _periodSelection.value.dateRange
        viewModelScope.launch {
            try {
                crashReporter.log("Requesting player stats export")
                _exportState.value = ExportState.Loading
                val team = getTeam().firstOrNull()
                val teamName = team?.name ?: "Mi Equipo"
                val exportData = getExportData(dateRange).firstOrNull()

                if (exportData != null) {
                    val uri = exportToPdf(exportData, teamName)
                    _exportState.value =
                        if (uri != null) {
                            analyticsTracker.logEvent(
                                AnalyticsEvent.PLAYER_STATS_EXPORTED,
                                mapOf(
                                    AnalyticsParam.EXPORT_TYPE to "pdf",
                                    AnalyticsParam.STATS_TYPE to "player_stats",
                                ),
                            )
                            ExportState.Ready(uri)
                        } else {
                            ExportState.Error
                        }
                } else {
                    _exportState.value = ExportState.Error
                }
            } catch (e: Exception) {
                crashReporter.recordException(e)
                crashReporter.log("Error exporting player stats: ${e.message}")
                _exportState.value = ExportState.Error
            }
        }
    }

    fun exportCompleted() {
        _exportState.value = ExportState.Idle
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun loadStats() {
        viewModelScope.launch {
            _periodSelection
                .flatMapLatest { selection -> statsState(selection.dateRange) }
                .collect { _uiState.value = it }
        }
    }

    private fun statsState(dateRange: DateRange): Flow<AnalysisUiState> =
        combine(
            getPlayerTimeStats(dateRange),
            getPlayerGoalStats(dateRange),
            matchResultsState(dateRange),
        ) { timeStats, goalStats, matchResults ->
            AnalysisUiState.Success(
                playerTimeStats = timeStats,
                playerGoalStats = goalStats,
                matchResults = matchResults,
                hasNoTimesInPeriod = !dateRange.isUnbounded && timeStats.all { it.totalTimeMinutes == 0.0 },
                hasNoGoalsInPeriod = !dateRange.isUnbounded && goalStats.all { it.totalGoals == 0 },
            )
        }.onStart<AnalysisUiState> {
            emit(AnalysisUiState.Loading)
        }.catch { e ->
            crashReporter.recordException(e)
            emit(AnalysisUiState.Error)
        }

    /** Starts as loading and handles its own errors, so the matches never hold back the times and goals. */
    private fun matchResultsState(dateRange: DateRange): Flow<MatchResultsState> =
        getMatchResultsSummary(dateRange)
            .map<MatchResultsSummary, MatchResultsState> { summary ->
                MatchResultsState.Ready(
                    summary = summary,
                    hasNoMatchesInPeriod = !dateRange.isUnbounded && summary.played == 0,
                )
            }.onStart {
                emit(MatchResultsState.Loading)
            }.catch { e ->
                crashReporter.recordException(e)
                emit(MatchResultsState.Error)
            }
}

data class AnalysisPeriodSelection(
    val period: AnalysisPeriod = AnalysisPeriod.All,
    val dateRange: DateRange = DateRange.ALL,
)

enum class AnalysisTab {
    TIMES,
    GOALS,
    RESULTS,
}

sealed interface AnalysisUiState {
    data object Loading : AnalysisUiState

    data object Error : AnalysisUiState

    data class Success(
        val playerTimeStats: List<PlayerTimeStats>,
        val playerGoalStats: List<PlayerGoalStats>,
        val matchResults: MatchResultsState = MatchResultsState.Loading,
        val hasNoTimesInPeriod: Boolean = false,
        val hasNoGoalsInPeriod: Boolean = false,
    ) : AnalysisUiState
}

sealed interface MatchResultsState {
    data object Loading : MatchResultsState

    data object Error : MatchResultsState

    data class Ready(
        val summary: MatchResultsSummary,
        val hasNoMatchesInPeriod: Boolean = false,
    ) : MatchResultsState
}

sealed interface ExportState {
    data object Idle : ExportState

    data object Loading : ExportState

    data class Ready(val uri: String) : ExportState

    data object Error : ExportState
}
