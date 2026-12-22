package com.jesuslcorominas.teamflowmanager.ui.analysis

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runComposeUiTest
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
import com.jesuslcorominas.teamflowmanager.domain.usecase.ExportToPdfUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetExportDataUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetMatchResultsSummaryUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPlayerGoalStatsUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPlayerTimeStatsUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetTeamUseCase
import com.jesuslcorominas.teamflowmanager.domain.utils.TimeProvider
import com.jesuslcorominas.teamflowmanager.ui.test.ComposeUiTestBase
import com.jesuslcorominas.teamflowmanager.viewmodel.AnalysisViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.KoinApplication
import org.koin.dsl.module
import teamflowmanager.shared_ui.generated.resources.Res
import teamflowmanager.shared_ui.generated.resources.analysis_error
import teamflowmanager.shared_ui.generated.resources.analysis_goals_tab
import teamflowmanager.shared_ui.generated.resources.analysis_no_data
import teamflowmanager.shared_ui.generated.resources.analysis_no_data_in_period
import teamflowmanager.shared_ui.generated.resources.analysis_no_goals_data
import teamflowmanager.shared_ui.generated.resources.analysis_no_goals_in_period
import teamflowmanager.shared_ui.generated.resources.analysis_no_results_data
import teamflowmanager.shared_ui.generated.resources.analysis_no_results_in_period
import teamflowmanager.shared_ui.generated.resources.analysis_period_all
import teamflowmanager.shared_ui.generated.resources.analysis_period_last_month
import teamflowmanager.shared_ui.generated.resources.analysis_results_error
import teamflowmanager.shared_ui.generated.resources.analysis_results_tab
import teamflowmanager.shared_ui.generated.resources.president_team_stats_wins
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class AnalysisScreenPeriodTest : ComposeUiTestBase() {
    private val labels = mutableMapOf<String, String>()

    @Test
    fun `an empty period shows its message and keeps the filter usable`() =
        runComposeUiTest {
            setAnalysisScreen(players = listOf(PLAYER))
            onNodeWithText(PLAYER.displayName).assertIsDisplayed()

            onNodeWithText(label("lastMonth")).performClick()
            onNodeWithText(label("noTimesInPeriod")).assertIsDisplayed()
            onNodeWithText(label("goalsTab")).performClick()
            onNodeWithText(label("noGoalsInPeriod")).assertIsDisplayed()

            onNodeWithText(label("all")).performClick()
            onNodeWithText(PLAYER.displayName).assertIsDisplayed()
        }

    @Test
    fun `a team without players keeps the general message`() =
        runComposeUiTest {
            setAnalysisScreen(players = emptyList())

            onNodeWithText(label("noTimes")).assertIsDisplayed()
            onNodeWithText(label("goalsTab")).performClick()
            onNodeWithText(label("noGoals")).assertIsDisplayed()
        }

    @Test
    fun `a failed period shows the error and keeps the filter usable`() =
        runComposeUiTest {
            setAnalysisScreen(players = listOf(PLAYER), periodsFail = true)

            onNodeWithText(label("lastMonth")).performClick()
            onNodeWithText(label("error")).assertIsDisplayed()

            onNodeWithText(label("all")).performClick()
            onNodeWithText(PLAYER.displayName).assertIsDisplayed()
        }

    @Test
    fun `the filter is visible while the statistics load`() =
        runComposeUiTest {
            setAnalysisScreen(players = null)

            onNodeWithText(label("all")).assertIsDisplayed()
            onNodeWithText(label("lastMonth")).assertIsDisplayed()
        }

    @Test
    fun `the results tab follows the period and keeps the filter usable`() =
        runComposeUiTest {
            setAnalysisScreen(players = listOf(PLAYER))

            onNodeWithText(label("resultsTab")).performScrollTo().performClick()
            onNodeWithText(label("wins")).assertIsDisplayed()

            onNodeWithText(label("lastMonth")).performClick()
            onNodeWithText(label("noResultsInPeriod")).assertIsDisplayed()

            onNodeWithText(label("all")).performClick()
            onNodeWithText(label("wins")).assertIsDisplayed()
        }

    @Test
    fun `a team without finished matches keeps the general message`() =
        runComposeUiTest {
            setAnalysisScreen(players = listOf(PLAYER), results = Results { flowOf(MatchResultsSummary()) })

            onNodeWithText(label("resultsTab")).performScrollTo().performClick()
            onNodeWithText(label("noResults")).assertIsDisplayed()
        }

    @Test
    fun `a failure in the results is only shown in their tab`() =
        runComposeUiTest {
            setAnalysisScreen(players = listOf(PLAYER), results = Results { flow { error("matches unavailable") } })
            onNodeWithText(PLAYER.displayName).assertIsDisplayed()

            onNodeWithText(label("goalsTab")).performClick()
            onNodeWithText(PLAYER.displayName).assertIsDisplayed()

            onNodeWithText(label("resultsTab")).performScrollTo().performClick()
            onNodeWithText(label("resultsError")).assertIsDisplayed()
        }

    private fun label(key: String) = labels.getValue(key)

    /** Null [players] keep the screen loading. */
    private fun ComposeUiTest.setAnalysisScreen(
        players: List<Player>?,
        periodsFail: Boolean = false,
        results: GetMatchResultsSummaryUseCase = ResultsOutsideAnyPeriod,
    ) {
        val viewModel =
            AnalysisViewModel(
                getPlayerTimeStats = if (periodsFail) FailingPeriods(TimesOutsideAnyPeriod(players)) else TimesOutsideAnyPeriod(players),
                getPlayerGoalStats = GoalsOutsideAnyPeriod(players),
                getMatchResultsSummary = results,
                getExportData = NoExportData,
                getTeam = NoTeam,
                exportToPdf = NoPdf,
                analyticsTracker = NoOpAnalyticsTracker,
                crashReporter = NoOpCrashReporter,
                timeProvider = FixedTime,
            )
        setContent {
            KoinApplication(application = { modules(module { single<AnalyticsTracker> { NoOpAnalyticsTracker } }) }) {
                // Read the labels from the resources: the locale differs between Android and iOS runs.
                labels["all"] = stringResource(Res.string.analysis_period_all)
                labels["lastMonth"] = stringResource(Res.string.analysis_period_last_month)
                labels["error"] = stringResource(Res.string.analysis_error)
                labels["goalsTab"] = stringResource(Res.string.analysis_goals_tab)
                labels["noTimes"] = stringResource(Res.string.analysis_no_data)
                labels["noGoals"] = stringResource(Res.string.analysis_no_goals_data)
                labels["noTimesInPeriod"] = stringResource(Res.string.analysis_no_data_in_period)
                labels["noGoalsInPeriod"] = stringResource(Res.string.analysis_no_goals_in_period)
                labels["resultsTab"] = stringResource(Res.string.analysis_results_tab)
                labels["wins"] = stringResource(Res.string.president_team_stats_wins)
                labels["noResults"] = stringResource(Res.string.analysis_no_results_data)
                labels["noResultsInPeriod"] = stringResource(Res.string.analysis_no_results_in_period)
                labels["resultsError"] = stringResource(Res.string.analysis_results_error)
                AnalysisScreen(viewModel = viewModel)
            }
        }
    }

    private class TimesOutsideAnyPeriod(private val players: List<Player>?) : GetPlayerTimeStatsUseCase {
        override fun invoke(range: DateRange): Flow<List<PlayerTimeStats>> =
            players?.let { flowOf(it.map { player -> PlayerTimeStats(player, if (range.isUnbounded) 30.0 else 0.0, 1) }) } ?: emptyFlow()
    }

    private class FailingPeriods(private val unfiltered: GetPlayerTimeStatsUseCase) : GetPlayerTimeStatsUseCase {
        override fun invoke(range: DateRange): Flow<List<PlayerTimeStats>> =
            if (range.isUnbounded) unfiltered(range) else flow { error("matches unavailable") }
    }

    private class GoalsOutsideAnyPeriod(private val players: List<Player>?) : GetPlayerGoalStatsUseCase {
        override fun invoke(range: DateRange): Flow<List<PlayerGoalStats>> =
            players?.let { flowOf(it.map { player -> PlayerGoalStats(player, if (range.isUnbounded) 2 else 0, 1) }) } ?: emptyFlow()
    }

    private class Results(private val results: (DateRange) -> Flow<MatchResultsSummary>) : GetMatchResultsSummaryUseCase {
        override fun invoke(range: DateRange): Flow<MatchResultsSummary> = results(range)
    }

    private object NoExportData : GetExportDataUseCase {
        override fun invoke(range: DateRange): Flow<ExportData> = emptyFlow()
    }

    private object NoTeam : GetTeamUseCase {
        override fun invoke(): Flow<Team?> = flowOf(null)
    }

    private object NoPdf : ExportToPdfUseCase {
        override suspend fun invoke(
            exportData: ExportData,
            teamName: String,
        ): String? = null
    }

    private object FixedTime : TimeProvider {
        override fun getCurrentTime(): Long = 1_797_854_400_000L

        override suspend fun synchronize() = Unit

        override fun getOffset(): Long = 0L
    }

    private object NoOpCrashReporter : CrashReporter {
        override fun recordException(throwable: Throwable) = Unit

        override fun log(message: String) = Unit

        override fun setCustomKey(
            key: String,
            value: String,
        ) = Unit

        override fun setCustomKey(
            key: String,
            value: Int,
        ) = Unit

        override fun setCustomKey(
            key: String,
            value: Boolean,
        ) = Unit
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
        val ResultsOutsideAnyPeriod =
            Results { range -> flowOf(if (range.isUnbounded) MatchResultsSummary(wins = 3, draws = 1, losses = 2) else MatchResultsSummary()) }
        val PLAYER =
            Player(
                id = "1",
                firstName = "Lucía",
                lastName = "Pérez",
                number = 7,
                positions = listOf(Position.Forward),
                teamId = "1",
                isCaptain = false,
            )
    }
}
