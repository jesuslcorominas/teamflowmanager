package com.jesuslcorominas.teamflowmanager.ui.analysis

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import com.jesuslcorominas.teamflowmanager.domain.model.MatchResultsSummary
import com.jesuslcorominas.teamflowmanager.ui.test.ComposeUiTestBase
import com.jesuslcorominas.teamflowmanager.viewmodel.MatchResultsState
import org.jetbrains.compose.resources.stringResource
import teamflowmanager.shared_ui.generated.resources.Res
import teamflowmanager.shared_ui.generated.resources.president_team_stats_draws
import teamflowmanager.shared_ui.generated.resources.president_team_stats_losses
import teamflowmanager.shared_ui.generated.resources.president_team_stats_played
import teamflowmanager.shared_ui.generated.resources.president_team_stats_wins
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class MatchResultsSummaryContentTest : ComposeUiTestBase() {
    private val labels = mutableMapOf<String, String>()

    @Test
    fun `every figure is shown next to its label`() =
        runComposeUiTest {
            setSummary(MatchResultsSummary(wins = 6, draws = 2, losses = 4))

            assertRow("played", 12)
            assertRow("wins", 6)
            assertRow("draws", 2)
            assertRow("losses", 4)
        }

    @Test
    fun `the bar is split in proportion to the results`() =
        runComposeUiTest {
            setSummary(MatchResultsSummary(wins = 6, draws = 2, losses = 4))

            val draws = barWidth(RESULTS_BAR_DRAWS_TAG)
            assertTrue(draws > 0)
            // Weights are rounded to whole pixels.
            assertTrue(abs(barWidth(RESULTS_BAR_WINS_TAG) - draws * 3) <= 3)
            assertTrue(abs(barWidth(RESULTS_BAR_LOSSES_TAG) - draws * 2) <= 3)
        }

    @Test
    fun `a result without matches keeps its row but takes no room in the bar`() =
        runComposeUiTest {
            setSummary(MatchResultsSummary(wins = 3))

            onNodeWithTag(RESULTS_BAR_WINS_TAG).assertIsDisplayed()
            onNodeWithTag(RESULTS_BAR_DRAWS_TAG).assertDoesNotExist()
            onNodeWithTag(RESULTS_BAR_LOSSES_TAG).assertDoesNotExist()
            assertRow("draws", 0)
            assertRow("losses", 0)
        }

    private fun ComposeUiTest.assertRow(
        key: String,
        count: Int,
    ) {
        val label = labels.getValue(key)
        onNodeWithText(label).assertTextEquals(label, count.toString())
    }

    private fun ComposeUiTest.barWidth(tag: String): Int = onNodeWithTag(tag).fetchSemanticsNode().size.width

    private fun ComposeUiTest.setSummary(summary: MatchResultsSummary) {
        setContent {
            // Read the labels from the resources: the locale differs between Android and iOS runs.
            labels["played"] = stringResource(Res.string.president_team_stats_played)
            labels["wins"] = stringResource(Res.string.president_team_stats_wins)
            labels["draws"] = stringResource(Res.string.president_team_stats_draws)
            labels["losses"] = stringResource(Res.string.president_team_stats_losses)
            MatchResultsSummaryContent(MatchResultsState.Ready(summary))
        }
        waitForIdle()
    }
}
