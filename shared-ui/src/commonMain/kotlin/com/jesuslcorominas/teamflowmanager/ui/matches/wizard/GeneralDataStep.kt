package com.jesuslcorominas.teamflowmanager.ui.matches.wizard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.jesuslcorominas.teamflowmanager.domain.model.computeIsHomeDefault
import com.jesuslcorominas.teamflowmanager.ui.components.form.AppTextField
import com.jesuslcorominas.teamflowmanager.ui.theme.TFMSpacing
import com.jesuslcorominas.teamflowmanager.ui.util.DateFormatter
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import teamflowmanager.shared_ui.generated.resources.Res
import teamflowmanager.shared_ui.generated.resources.cancel
import teamflowmanager.shared_ui.generated.resources.fixed_period_format
import teamflowmanager.shared_ui.generated.resources.four_quarters
import teamflowmanager.shared_ui.generated.resources.location
import teamflowmanager.shared_ui.generated.resources.location_required
import teamflowmanager.shared_ui.generated.resources.match_away
import teamflowmanager.shared_ui.generated.resources.match_date
import teamflowmanager.shared_ui.generated.resources.match_date_required
import teamflowmanager.shared_ui.generated.resources.match_home
import teamflowmanager.shared_ui.generated.resources.match_time
import teamflowmanager.shared_ui.generated.resources.match_time_required
import teamflowmanager.shared_ui.generated.resources.next
import teamflowmanager.shared_ui.generated.resources.number_of_periods
import teamflowmanager.shared_ui.generated.resources.opponent
import teamflowmanager.shared_ui.generated.resources.opponent_required
import teamflowmanager.shared_ui.generated.resources.save
import teamflowmanager.shared_ui.generated.resources.two_halves
import teamflowmanager.shared_ui.generated.resources.wizard_step_general_data

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeneralDataStep(
    initialOpponent: String,
    initialLocation: String,
    initialDate: Long?,
    initialTime: Long?,
    initialNumberOfPeriods: Int,
    onDataChanged: (String, String, Long?, Long?, Int) -> Unit,
    onNext: () -> Unit,
    onCancel: (hasPendingChanges: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    homeGround: String? = null,
    periodTypeSelectable: Boolean = true,
    periodDurationMinutes: Int = 25,
    initialIsHome: Boolean = true,
    initialIsHomeManuallySet: Boolean = false,
    onIsHomeChanged: (Boolean) -> Unit = {},
) {
    val focusManager = LocalFocusManager.current

    // Smart defaults: next Saturday and next quarter-hour (only used for new matches)
    val defaultDateMillis =
        remember {
            val now = Clock.System.now()
            val localDate: LocalDate = now.toLocalDateTime(TimeZone.currentSystemDefault()).date
            // DayOfWeek ordinal: Mon=0, Tue=1, Wed=2, Thu=3, Fri=4, Sat=5, Sun=6. Returns 0 when today is Saturday.
            val ordinal = localDate.dayOfWeek.ordinal
            val daysUntilSaturday = (5 - ordinal + 7) % 7
            localDate.plus(daysUntilSaturday, DateTimeUnit.DAY)
                .atStartOfDayIn(TimeZone.UTC)
                .toEpochMilliseconds()
        }

    val defaultTimeMillis =
        remember {
            val now = Clock.System.now()
            val localTime = now.toLocalDateTime(TimeZone.currentSystemDefault()).time
            val totalMinutes = localTime.hour * 60 + localTime.minute
            val nextQuarterMinutes = ((totalMinutes / 15) + 1) * 15
            val hours = (nextQuarterMinutes / 60) % 24
            val minutes = nextQuarterMinutes % 60
            (hours * 60L * 60 * 1000) + (minutes * 60L * 1000)
        }

    var opponent by remember { mutableStateOf(initialOpponent) }
    var location by remember { mutableStateOf(initialLocation) }
    var selectedDateMillis by remember { mutableLongStateOf(initialDate ?: defaultDateMillis) }
    var selectedTimeMillis by remember { mutableStateOf<Long?>(initialTime ?: defaultTimeMillis) }
    var numberOfPeriods by remember { mutableIntStateOf(initialNumberOfPeriods) }
    var opponentError by remember { mutableStateOf<String?>(null) }
    var locationError by remember { mutableStateOf<String?>(null) }
    var dateError by remember { mutableStateOf<String?>(null) }
    var timeError by remember { mutableStateOf<String?>(null) }

    var isHome by remember { mutableStateOf(initialIsHome) }
    // True once the user explicitly taps a chip (or the value was loaded from a saved match).
    // Prevents location changes from overriding the choice.
    var isHomeManuallySet by remember { mutableStateOf(initialIsHomeManuallySet) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val formattedDate =
        remember(selectedDateMillis) {
            if (selectedDateMillis == 0L) "" else DateFormatter.formatDate(selectedDateMillis)
        }

    val formattedTime =
        remember(selectedTimeMillis) {
            selectedTimeMillis?.let { DateFormatter.formatTimeOfDay(it) } ?: ""
        }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(TFMSpacing.spacing03),
    ) {
        // Scrolls when the keyboard leaves less room than the form needs (#560): on iOS the wizard
        // shrinks above the keyboard (#539), and the buttons stay below the fields at full size.
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(TFMSpacing.spacing03),
        ) {
            Text(
                text = stringResource(Res.string.wizard_step_general_data),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )

            Spacer(modifier = Modifier.height(TFMSpacing.spacing02))

            AppTextField(
                modifier = Modifier.fillMaxWidth(),
                value = opponent,
                onValueChange = {
                    opponent = it
                    opponentError = null
                },
                label = { Text(stringResource(Res.string.opponent)) },
                isError = opponentError != null,
                supportingText =
                    if (opponentError != null) {
                        { Text(opponentError!!) }
                    } else {
                        null
                    },
                keyboardOptions =
                    KeyboardOptions(
                        imeAction = ImeAction.Next,
                        capitalization = KeyboardCapitalization.Words,
                    ),
                keyboardActions =
                    KeyboardActions(onNext = {
                        focusManager.moveFocus(FocusDirection.Down)
                    }),
            )

            AppTextField(
                modifier = Modifier.fillMaxWidth(),
                value = location,
                onValueChange = {
                    location = it
                    locationError = null
                    if (!isHomeManuallySet) {
                        isHome = computeIsHomeDefault(it, homeGround)
                    }
                },
                label = { Text(stringResource(Res.string.location)) },
                isError = locationError != null,
                supportingText =
                    if (locationError != null) {
                        { Text(locationError!!) }
                    } else {
                        null
                    },
                keyboardOptions =
                    KeyboardOptions(
                        imeAction = ImeAction.Done,
                        capitalization = KeyboardCapitalization.Words,
                    ),
                keyboardActions = KeyboardActions(onNext = { focusManager.clearFocus() }),
            )

            if (homeGround != null) {
                SuggestionChip(
                    onClick = {
                        location = homeGround
                        locationError = null
                        focusManager.clearFocus()
                        if (!isHomeManuallySet) {
                            isHome = computeIsHomeDefault(homeGround, homeGround)
                        }
                    },
                    label = { Text(homeGround) },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(TFMSpacing.spacing02),
            ) {
                FilterChip(
                    selected = isHome,
                    onClick = {
                        isHome = true
                        isHomeManuallySet = true
                        onIsHomeChanged(true)
                    },
                    label = { Text(stringResource(Res.string.match_home)) },
                    modifier = Modifier.weight(1f),
                )
                FilterChip(
                    selected = !isHome,
                    onClick = {
                        isHome = false
                        isHomeManuallySet = true
                        onIsHomeChanged(false)
                    },
                    label = { Text(stringResource(Res.string.match_away)) },
                    modifier = Modifier.weight(1f),
                )
            }

            // Date Picker
            OutlinedTextField(
                value = formattedDate,
                onValueChange = {},
                label = { Text(stringResource(Res.string.match_date)) },
                readOnly = true,
                isError = dateError != null,
                supportingText =
                    if (dateError != null) {
                        { Text(dateError!!) }
                    } else {
                        null
                    },
                trailingIcon = {
                    IconButton(onClick = { showDatePicker = true }) {
                        Icon(Icons.Default.DateRange, contentDescription = null)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                interactionSource =
                    remember { MutableInteractionSource() }
                        .also { interactionSource ->
                            LaunchedEffect(interactionSource) {
                                interactionSource.interactions.collect {
                                    if (it is PressInteraction.Release) {
                                        showDatePicker = true
                                    }
                                }
                            }
                        },
            )

            // Time Picker
            OutlinedTextField(
                value = formattedTime,
                onValueChange = {},
                label = { Text(stringResource(Res.string.match_time)) },
                readOnly = true,
                isError = timeError != null,
                supportingText =
                    if (timeError != null) {
                        { Text(timeError!!) }
                    } else {
                        null
                    },
                trailingIcon = {
                    IconButton(onClick = { showTimePicker = true }) {
                        Icon(Icons.Default.AccessTime, contentDescription = null)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                interactionSource =
                    remember { MutableInteractionSource() }
                        .also { interactionSource ->
                            LaunchedEffect(interactionSource) {
                                interactionSource.interactions.collect {
                                    if (it is PressInteraction.Release) {
                                        showTimePicker = true
                                    }
                                }
                            }
                        },
            )

            // Number of Periods - Radio Buttons
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(Res.string.number_of_periods),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                if (periodTypeSelectable) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        // 2 Halves
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .clickable { numberOfPeriods = 2 },
                        ) {
                            RadioButton(
                                selected = numberOfPeriods == 2,
                                onClick = { numberOfPeriods = 2 },
                            )
                            Text(
                                text = stringResource(Res.string.two_halves),
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }

                        // 4 Quarters
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .clickable { numberOfPeriods = 4 },
                        ) {
                            RadioButton(
                                selected = numberOfPeriods == 4,
                                onClick = { numberOfPeriods = 4 },
                            )
                            Text(
                                text = stringResource(Res.string.four_quarters),
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                } else {
                    Text(
                        text = stringResource(Res.string.fixed_period_format, periodDurationMinutes),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(TFMSpacing.spacing02),
        ) {
            Button(
                onClick = {
                    onCancel(
                        hasPendingGeneralDataChanges(
                            opponent = opponent,
                            location = location,
                            dateMillis = selectedDateMillis,
                            timeMillis = selectedTimeMillis,
                            numberOfPeriods = numberOfPeriods,
                            isHome = isHome,
                            initialOpponent = initialOpponent,
                            initialLocation = initialLocation,
                            initialDate = initialDate,
                            initialTime = initialTime,
                            initialNumberOfPeriods = initialNumberOfPeriods,
                            initialIsHome = initialIsHome,
                            defaultDateMillis = defaultDateMillis,
                            defaultTimeMillis = defaultTimeMillis,
                        ),
                    )
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(Res.string.cancel))
            }

            val opponentRequired = stringResource(Res.string.opponent_required)
            val locationRequired = stringResource(Res.string.location_required)
            val timeRequired = stringResource(Res.string.match_time_required)
            val dateRequired = stringResource(Res.string.match_date_required)

            Button(
                onClick = {
                    var hasError = false
                    if (opponent.isBlank()) {
                        opponentError = opponentRequired
                        hasError = true
                    }
                    if (location.isBlank()) {
                        locationError = locationRequired
                        hasError = true
                    }
                    if (selectedTimeMillis == null) {
                        timeError = timeRequired
                        hasError = true
                    }
                    if (selectedDateMillis == 0L) {
                        dateError = dateRequired
                        hasError = true
                    }

                    if (!hasError) {
                        onDataChanged(
                            opponent.trimEnd(),
                            location.trimEnd(),
                            selectedDateMillis,
                            selectedTimeMillis,
                            numberOfPeriods,
                        )
                        onNext()
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(Res.string.next))
            }
        }
    }

    // Date Picker Dialog
    if (showDatePicker) {
        val datePickerState =
            rememberDatePickerState(
                initialSelectedDateMillis = if (selectedDateMillis == 0L) null else selectedDateMillis,
            )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let {
                            selectedDateMillis = it
                            dateError = null
                        }
                        showDatePicker = false
                    },
                ) {
                    Text(stringResource(Res.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(Res.string.cancel))
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // Time Picker Dialog
    if (showTimePicker) {
        val initialHour =
            selectedTimeMillis?.let {
                ((it / (60 * 60 * 1000)) % 24).toInt()
            } ?: 0
        val initialMinute =
            selectedTimeMillis?.let {
                ((it / (60 * 1000)) % 60).toInt()
            } ?: 0
        val timePickerState =
            rememberTimePickerState(
                initialHour = initialHour,
                initialMinute = initialMinute,
            )

        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(stringResource(Res.string.match_time)) },
            text = {
                TimePicker(state = timePickerState)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val timeInMillis =
                            (timePickerState.hour * 60 * 60 * 1000) +
                                (timePickerState.minute * 60 * 1000)
                        selectedTimeMillis = timeInMillis.toLong()
                        timeError = null
                        showTimePicker = false
                    },
                ) {
                    Text(stringResource(Res.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(stringResource(Res.string.cancel))
                }
            },
        )
    }
}
