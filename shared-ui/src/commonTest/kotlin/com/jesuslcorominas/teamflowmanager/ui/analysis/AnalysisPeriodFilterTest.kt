package com.jesuslcorominas.teamflowmanager.ui.analysis

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runComposeUiTest
import com.jesuslcorominas.teamflowmanager.domain.model.DateRange
import com.jesuslcorominas.teamflowmanager.ui.test.ComposeUiTestBase
import com.jesuslcorominas.teamflowmanager.ui.util.DateFormatter
import com.jesuslcorominas.teamflowmanager.viewmodel.AnalysisPeriod
import com.jesuslcorominas.teamflowmanager.viewmodel.AnalysisPeriodSelection
import com.jesuslcorominas.teamflowmanager.viewmodel.toDateRange
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import teamflowmanager.shared_ui.generated.resources.Res
import teamflowmanager.shared_ui.generated.resources.analysis_period_all
import teamflowmanager.shared_ui.generated.resources.analysis_period_apply
import teamflowmanager.shared_ui.generated.resources.analysis_period_custom
import teamflowmanager.shared_ui.generated.resources.analysis_period_last_month
import teamflowmanager.shared_ui.generated.resources.cancel
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class AnalysisPeriodFilterTest : ComposeUiTestBase() {
    private var selection by mutableStateOf(AnalysisPeriodSelection())
    private val selectedPeriods = mutableListOf<AnalysisPeriod>()
    private lateinit var labels: Labels

    @Test
    fun `choosing a preset reports it`() =
        runComposeUiTest {
            setFilter()

            onNodeWithText(labels.lastMonth).performClick()

            onNodeWithText(labels.all).assertIsSelected()
            assertEquals(listOf<AnalysisPeriod>(AnalysisPeriod.LastMonth), selectedPeriods)
        }

    @Test
    fun `a custom period cannot be applied without dates and cancelling keeps the current one`() =
        runComposeUiTest {
            setFilter()

            onNodeWithText(labels.custom).performScrollTo().performClick()
            onNodeWithText(labels.apply).assertIsNotEnabled()
            onNodeWithText(labels.cancel).performClick()

            onNodeWithText(labels.apply).assertDoesNotExist()
            onNodeWithText(labels.all).assertIsSelected()
            assertEquals(emptyList(), selectedPeriods)
        }

    @Test
    fun `the days picked in the calendar are the ones applied`() =
        runComposeUiTest {
            setFilter()
            val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
            val firstDay = LocalDate(today.year, today.month, 1)

            onNodeWithText(labels.custom).performScrollTo().performClick()
            val days = onAllNodes(hasClickAction() and hasText(today.year.toString(), substring = true))
            days[0].performClick()
            onNodeWithText(labels.apply).assertIsNotEnabled()
            days[2].performClick()
            onNodeWithText(labels.apply).assertIsEnabled().performClick()

            val expected = AnalysisPeriod.Custom(firstDay.utcMidnight(), firstDay.plus(2, DateTimeUnit.DAY).utcMidnight())
            assertEquals(listOf<AnalysisPeriod>(expected), selectedPeriods)
        }

    @Test
    fun `an applied custom period shows its dates and can be edited`() =
        runComposeUiTest {
            val period = AnalysisPeriod.Custom(DECEMBER_1, DECEMBER_21)
            val dateRange = period.toDateRange(DECEMBER_21, TimeZone.currentSystemDefault())
            selection = AnalysisPeriodSelection(period, dateRange)
            setFilter()

            onNodeWithText(dateRange.dates()).performScrollTo().assertIsDisplayed().assertIsSelected().performClick()
            onNodeWithText(labels.apply).assertIsEnabled().performClick()

            assertEquals(listOf<AnalysisPeriod>(period), selectedPeriods)
        }

    private fun LocalDate.utcMidnight() = atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()

    private fun DateRange.dates() = "${DateFormatter.formatDate(startMillis!!)} - ${DateFormatter.formatDate(endMillis!!)}"

    private fun ComposeUiTest.setFilter() {
        setContent {
            // Read the labels from the resources: the locale differs between Android and iOS runs.
            labels = readLabels()
            AnalysisPeriodFilter(selection = selection, onPeriodSelected = { selectedPeriods += it })
        }
        waitForIdle()
    }

    @Composable
    private fun readLabels() =
        Labels(
            all = stringResource(Res.string.analysis_period_all),
            lastMonth = stringResource(Res.string.analysis_period_last_month),
            custom = stringResource(Res.string.analysis_period_custom),
            apply = stringResource(Res.string.analysis_period_apply),
            cancel = stringResource(Res.string.cancel),
        )

    private data class Labels(
        val all: String,
        val lastMonth: String,
        val custom: String,
        val apply: String,
        val cancel: String,
    )

    private companion object {
        // Midnight UTC of 2026-12-01 and 2026-12-21, as the date picker returns them.
        const val DECEMBER_1 = 1_796_083_200_000L
        const val DECEMBER_21 = 1_797_811_200_000L
    }
}
