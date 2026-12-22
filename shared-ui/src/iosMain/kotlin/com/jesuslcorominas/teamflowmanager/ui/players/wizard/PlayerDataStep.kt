package com.jesuslcorominas.teamflowmanager.ui.players.wizard

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.jesuslcorominas.teamflowmanager.domain.model.PlayerNumberError
import com.jesuslcorominas.teamflowmanager.ui.components.form.AppTextField
import com.jesuslcorominas.teamflowmanager.ui.theme.TFMSpacing
import org.jetbrains.compose.resources.stringResource
import teamflowmanager.shared_ui.generated.resources.Res
import teamflowmanager.shared_ui.generated.resources.cancel
import teamflowmanager.shared_ui.generated.resources.first_name
import teamflowmanager.shared_ui.generated.resources.first_name_required
import teamflowmanager.shared_ui.generated.resources.is_captain
import teamflowmanager.shared_ui.generated.resources.jersey_name
import teamflowmanager.shared_ui.generated.resources.jersey_name_required
import teamflowmanager.shared_ui.generated.resources.last_name
import teamflowmanager.shared_ui.generated.resources.next
import teamflowmanager.shared_ui.generated.resources.number
import teamflowmanager.shared_ui.generated.resources.number_required
import teamflowmanager.shared_ui.generated.resources.player_data_step_title

@Composable
actual fun PlayerDataStep(
    initialFirstName: String,
    initialLastName: String,
    initialJerseyName: String,
    initialNumber: String,
    initialIsCaptain: Boolean,
    numberRuleError: PlayerNumberError?,
    isValidatingNumber: Boolean,
    onNumberEdited: () -> Unit,
    onDataChanged: (firstName: String, lastName: String, jerseyName: String, number: String, isCaptain: Boolean) -> Unit,
    onNext: () -> Unit,
    onCancel: (hasPendingChanges: Boolean) -> Unit,
    onPendingChangesChange: (Boolean) -> Unit,
    modifier: Modifier,
) {
    val focusManager = LocalFocusManager.current

    var firstName by remember(initialFirstName) { mutableStateOf(initialFirstName) }
    var lastName by remember(initialLastName) { mutableStateOf(initialLastName) }
    var jerseyName by remember(initialJerseyName) { mutableStateOf(initialJerseyName) }
    var number by remember(initialNumber) { mutableStateOf(initialNumber) }
    var isCaptain by remember(initialIsCaptain) { mutableStateOf(initialIsCaptain) }

    var firstNameError by remember { mutableStateOf<String?>(null) }
    var jerseyNameError by remember { mutableStateOf<String?>(null) }
    var numberError by remember { mutableStateOf<String?>(null) }

    val firstNameRequired = stringResource(Res.string.first_name_required)
    val jerseyNameRequired = stringResource(Res.string.jersey_name_required)
    val numberRequired = stringResource(Res.string.number_required)
    // The range and duplicate rules are checked by the ViewModel; only "required" stays local.
    val numberRuleMessage = numberRuleError?.let { stringResource(it.message) }
    val shownNumberError = numberError ?: numberRuleMessage

    val validateAndNext = {
        firstName = firstName.trim()
        lastName = lastName.trim()
        jerseyName = jerseyName.trim()
        number = number.trim()

        firstNameError = if (firstName.isBlank()) firstNameRequired else null
        jerseyNameError = if (jerseyName.isBlank()) jerseyNameRequired else null
        numberError = if (number.isBlank()) numberRequired else null

        if (firstNameError == null && jerseyNameError == null && numberError == null) {
            onDataChanged(firstName, lastName, jerseyName, number, isCaptain)
            onNext()
        }
    }

    // These edits only reach the ViewModel on "Next", so the screen needs them for back navigation.
    val hasPendingChanges =
        hasPendingPlayerDataChanges(
            firstName = firstName,
            lastName = lastName,
            jerseyName = jerseyName,
            number = number,
            isCaptain = isCaptain,
            initialFirstName = initialFirstName,
            initialLastName = initialLastName,
            initialJerseyName = initialJerseyName,
            initialNumber = initialNumber,
            initialIsCaptain = initialIsCaptain,
        )
    LaunchedEffect(hasPendingChanges) { onPendingChangesChange(hasPendingChanges) }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                // The iOS number pad has no action key, so ImeAction.Done never fires for the
                // jersey number. Tapping outside the fields dismisses the keyboard instead.
                .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) },
        verticalArrangement = Arrangement.spacedBy(TFMSpacing.spacing03),
    ) {
        // Scrolls when the keyboard leaves less room than the form needs (#539): the wizard
        // shrinks above the keyboard instead of moving up, and the buttons stay below the fields.
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(TFMSpacing.spacing03),
        ) {
            Text(
                text = stringResource(Res.string.player_data_step_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )

            Spacer(modifier = Modifier.height(TFMSpacing.spacing02))

            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier =
                        Modifier
                            .size(120.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        modifier = Modifier.size(60.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(TFMSpacing.spacing02))

            AppTextField(
                modifier = Modifier.fillMaxWidth(),
                value = firstName,
                onValueChange = {
                    firstName = it
                    firstNameError = null
                },
                label = { Text(stringResource(Res.string.first_name)) },
                isError = firstNameError != null,
                supportingText =
                    if (firstNameError != null) {
                        { Text(firstNameError!!) }
                    } else {
                        null
                    },
                keyboardOptions =
                    KeyboardOptions(
                        imeAction = ImeAction.Next,
                        capitalization = KeyboardCapitalization.Words,
                    ),
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
            )

            AppTextField(
                modifier = Modifier.fillMaxWidth(),
                value = lastName,
                onValueChange = {
                    lastName = it
                },
                label = { Text(stringResource(Res.string.last_name)) },
                keyboardOptions =
                    KeyboardOptions(
                        imeAction = ImeAction.Next,
                        capitalization = KeyboardCapitalization.Words,
                    ),
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
            )

            AppTextField(
                modifier = Modifier.fillMaxWidth(),
                value = jerseyName,
                onValueChange = {
                    jerseyName = it
                    jerseyNameError = null
                },
                label = { Text(stringResource(Res.string.jersey_name)) },
                isError = jerseyNameError != null,
                supportingText =
                    if (jerseyNameError != null) {
                        { Text(jerseyNameError!!) }
                    } else {
                        null
                    },
                keyboardOptions =
                    KeyboardOptions(
                        imeAction = ImeAction.Next,
                        capitalization = KeyboardCapitalization.Words,
                    ),
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
            )

            AppTextField(
                modifier = Modifier.fillMaxWidth(),
                value = number,
                onValueChange = {
                        newValue ->
                    if (isAcceptedPlayerNumberInput(newValue)) {
                        number = newValue
                        numberError = null
                        onNumberEdited()
                    }
                },
                label = { Text(stringResource(Res.string.number)) },
                isError = shownNumberError != null,
                supportingText =
                    if (shownNumberError != null) {
                        { Text(shownNumberError) }
                    } else {
                        null
                    },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            )

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = TFMSpacing.spacing01),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(TFMSpacing.spacing01),
            ) {
                Checkbox(checked = isCaptain, onCheckedChange = { isCaptain = it })
                Text(text = stringResource(Res.string.is_captain), style = MaterialTheme.typography.bodyMedium)
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            OutlinedButton(
                onClick = { onCancel(hasPendingChanges) },
            ) { Text(stringResource(Res.string.cancel)) }
            Button(onClick = validateAndNext, enabled = !isValidatingNumber) { Text(stringResource(Res.string.next)) }
        }
    }
}
