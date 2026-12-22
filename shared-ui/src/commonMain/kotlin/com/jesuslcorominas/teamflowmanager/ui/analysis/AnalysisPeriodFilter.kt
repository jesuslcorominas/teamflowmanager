package com.jesuslcorominas.teamflowmanager.ui.analysis

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DateRangePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.jesuslcorominas.teamflowmanager.domain.model.DateRange
import com.jesuslcorominas.teamflowmanager.ui.theme.TFMSpacing
import com.jesuslcorominas.teamflowmanager.ui.util.DateFormatter
import com.jesuslcorominas.teamflowmanager.viewmodel.AnalysisPeriod
import com.jesuslcorominas.teamflowmanager.viewmodel.AnalysisPeriodSelection
import org.jetbrains.compose.resources.stringResource
import teamflowmanager.shared_ui.generated.resources.Res
import teamflowmanager.shared_ui.generated.resources.analysis_period_all
import teamflowmanager.shared_ui.generated.resources.analysis_period_apply
import teamflowmanager.shared_ui.generated.resources.analysis_period_custom
import teamflowmanager.shared_ui.generated.resources.analysis_period_dates
import teamflowmanager.shared_ui.generated.resources.analysis_period_last_month
import teamflowmanager.shared_ui.generated.resources.analysis_period_last_three_months
import teamflowmanager.shared_ui.generated.resources.cancel

@Composable
fun AnalysisPeriodFilter(
    selection: AnalysisPeriodSelection,
    onPeriodSelected: (AnalysisPeriod) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    val customPeriod = selection.period as? AnalysisPeriod.Custom

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = TFMSpacing.spacing04),
        horizontalArrangement = Arrangement.spacedBy(TFMSpacing.spacing02),
    ) {
        PeriodChip(
            label = stringResource(Res.string.analysis_period_all),
            selected = selection.period == AnalysisPeriod.All,
            onClick = { onPeriodSelected(AnalysisPeriod.All) },
        )
        PeriodChip(
            label = stringResource(Res.string.analysis_period_last_month),
            selected = selection.period == AnalysisPeriod.LastMonth,
            onClick = { onPeriodSelected(AnalysisPeriod.LastMonth) },
        )
        PeriodChip(
            label = stringResource(Res.string.analysis_period_last_three_months),
            selected = selection.period == AnalysisPeriod.LastThreeMonths,
            onClick = { onPeriodSelected(AnalysisPeriod.LastThreeMonths) },
        )
        PeriodChip(
            label =
                customPeriod?.let { selection.dateRange.formatDates() }
                    ?: stringResource(Res.string.analysis_period_custom),
            selected = customPeriod != null,
            onClick = { showDatePicker = true },
        )
    }

    if (showDatePicker) {
        PeriodPickerDialog(
            initialPeriod = customPeriod,
            onConfirm = { period ->
                showDatePicker = false
                onPeriodSelected(period)
            },
            onDismiss = { showDatePicker = false },
        )
    }
}

@Composable
private fun DateRange.formatDates(): String? {
    val start = startMillis ?: return null
    val end = endMillis ?: return null
    return stringResource(Res.string.analysis_period_dates, DateFormatter.formatDate(start), DateFormatter.formatDate(end))
}

@Composable
private fun PeriodChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text = label, maxLines = 1) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeriodPickerDialog(
    initialPeriod: AnalysisPeriod.Custom?,
    onConfirm: (AnalysisPeriod.Custom) -> Unit,
    onDismiss: () -> Unit,
) {
    val pickerState =
        rememberDateRangePickerState(
            initialSelectedStartDateMillis = initialPeriod?.startDateMillis,
            initialSelectedEndDateMillis = initialPeriod?.endDateMillis,
        )
    val dateFormatter = remember { DatePickerDefaults.dateFormatter() }
    val startDateMillis = pickerState.selectedStartDateMillis
    val endDateMillis = pickerState.selectedEndDateMillis

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = startDateMillis != null && endDateMillis != null,
                onClick = {
                    if (startDateMillis != null && endDateMillis != null) {
                        onConfirm(AnalysisPeriod.Custom(startDateMillis, endDateMillis))
                    }
                },
            ) {
                Text(stringResource(Res.string.analysis_period_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.cancel))
            }
        },
    ) {
        DateRangePicker(
            state = pickerState,
            title = {
                DateRangePickerDefaults.DateRangePickerTitle(
                    displayMode = pickerState.displayMode,
                    modifier = Modifier.padding(start = TFMSpacing.spacing06, top = TFMSpacing.spacing04),
                )
            },
            headline = {
                // The default size leaves the end date one syllable per line in Spanish.
                ProvideTextStyle(MaterialTheme.typography.titleMedium) {
                    DateRangePickerDefaults.DateRangePickerHeadline(
                        selectedStartDateMillis = startDateMillis,
                        selectedEndDateMillis = endDateMillis,
                        displayMode = pickerState.displayMode,
                        dateFormatter = dateFormatter,
                        modifier = Modifier.padding(start = TFMSpacing.spacing06, bottom = TFMSpacing.spacing03),
                    )
                }
            },
        )
    }
}
