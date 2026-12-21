package com.jesuslcorominas.teamflowmanager.ui.players.wizard

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.jesuslcorominas.teamflowmanager.domain.model.PlayerNumberError

@Composable
expect fun PlayerDataStep(
    initialFirstName: String,
    initialLastName: String,
    initialNumber: String,
    initialIsCaptain: Boolean,
    initialImageUri: String?,
    isImageUploadEnabled: Boolean,
    numberRuleError: PlayerNumberError?,
    isValidatingNumber: Boolean,
    onNumberEdited: () -> Unit,
    onDataChanged: (String, String, String, Boolean, String?) -> Unit,
    onNext: () -> Unit,
    onCancel: (hasPendingChanges: Boolean) -> Unit,
    onPendingChangesChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
)
