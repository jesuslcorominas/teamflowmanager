package com.jesuslcorominas.teamflowmanager.ui.analysis

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.jesuslcorominas.teamflowmanager.domain.model.MatchResultsSummary
import com.jesuslcorominas.teamflowmanager.ui.components.EmptyContent
import com.jesuslcorominas.teamflowmanager.ui.components.Loading
import com.jesuslcorominas.teamflowmanager.ui.components.card.AppCard
import com.jesuslcorominas.teamflowmanager.ui.main.LocalContentBottomPadding
import com.jesuslcorominas.teamflowmanager.ui.theme.AccentAffirmative
import com.jesuslcorominas.teamflowmanager.ui.theme.AccentDanger
import com.jesuslcorominas.teamflowmanager.ui.theme.ContentHigh
import com.jesuslcorominas.teamflowmanager.ui.theme.TFMSpacing
import com.jesuslcorominas.teamflowmanager.viewmodel.MatchResultsState
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import teamflowmanager.shared_ui.generated.resources.Res
import teamflowmanager.shared_ui.generated.resources.analysis_no_results_data
import teamflowmanager.shared_ui.generated.resources.analysis_no_results_in_period
import teamflowmanager.shared_ui.generated.resources.analysis_results_error
import teamflowmanager.shared_ui.generated.resources.president_team_stats_draws
import teamflowmanager.shared_ui.generated.resources.president_team_stats_losses
import teamflowmanager.shared_ui.generated.resources.president_team_stats_played
import teamflowmanager.shared_ui.generated.resources.president_team_stats_wins

internal const val RESULTS_BAR_WINS_TAG = "results_bar_wins"
internal const val RESULTS_BAR_DRAWS_TAG = "results_bar_draws"
internal const val RESULTS_BAR_LOSSES_TAG = "results_bar_losses"

private class ResultEntry(
    val label: StringResource,
    val count: Int,
    val color: Color,
    val barTag: String,
)

@Composable
internal fun MatchResultsSummaryContent(state: MatchResultsState) {
    when (state) {
        is MatchResultsState.Loading -> Loading()
        is MatchResultsState.Error -> EmptyContent(stringResource(Res.string.analysis_results_error))
        is MatchResultsState.Ready ->
            if (state.hasNoMatchesInPeriod) {
                EmptyContent(stringResource(Res.string.analysis_no_results_in_period))
            } else if (state.summary.played == 0) {
                EmptyContent(stringResource(Res.string.analysis_no_results_data))
            } else {
                MatchResultsCard(state.summary)
            }
    }
}

@Composable
private fun MatchResultsCard(summary: MatchResultsSummary) {
    val entries =
        listOf(
            ResultEntry(Res.string.president_team_stats_wins, summary.wins, AccentAffirmative, RESULTS_BAR_WINS_TAG),
            ResultEntry(Res.string.president_team_stats_draws, summary.draws, ContentHigh, RESULTS_BAR_DRAWS_TAG),
            ResultEntry(Res.string.president_team_stats_losses, summary.losses, AccentDanger, RESULTS_BAR_LOSSES_TAG),
        )

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(TFMSpacing.spacing04)
                // Room to scroll the last row above the export button.
                .padding(bottom = LocalContentBottomPadding.current + TFMSpacing.spacing13),
    ) {
        AppCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(TFMSpacing.spacing04),
                verticalArrangement = Arrangement.spacedBy(TFMSpacing.spacing04),
            ) {
                ResultRow(label = stringResource(Res.string.president_team_stats_played), count = summary.played)
                ResultsBar(entries)
                entries.forEach { entry ->
                    ResultRow(label = stringResource(entry.label), count = entry.count, color = entry.color)
                }
            }
        }
    }
}

@Composable
private fun ResultsBar(entries: List<ResultEntry>) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(TFMSpacing.spacing06)
                .clip(RoundedCornerShape(TFMSpacing.spacing02)),
    ) {
        entries.filter { it.count > 0 }.forEach { entry ->
            Box(
                modifier =
                    Modifier
                        .weight(entry.count.toFloat())
                        .fillMaxHeight()
                        .background(entry.color)
                        .testTag(entry.barTag),
            )
        }
    }
}

@Composable
private fun ResultRow(
    label: String,
    count: Int,
    color: Color? = null,
) {
    Row(
        // Screen readers announce the label and its figure together.
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(TFMSpacing.spacing02),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (color != null) {
            Box(modifier = Modifier.size(TFMSpacing.spacing03).background(color, CircleShape))
        }
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
    }
}
