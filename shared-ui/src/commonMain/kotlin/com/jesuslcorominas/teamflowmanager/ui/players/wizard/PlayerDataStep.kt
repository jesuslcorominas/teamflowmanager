package com.jesuslcorominas.teamflowmanager.ui.players.wizard

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.jesuslcorominas.teamflowmanager.domain.model.PlayerNumberError

@Composable
expect fun PlayerDataStep(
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
    modifier: Modifier = Modifier,
)
