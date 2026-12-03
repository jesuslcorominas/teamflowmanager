package com.jesuslcorominas.teamflowmanager.ui.players.wizard

import com.jesuslcorominas.teamflowmanager.domain.model.PlayerNumber
import com.jesuslcorominas.teamflowmanager.domain.model.PlayerNumberError
import org.jetbrains.compose.resources.StringResource
import teamflowmanager.shared_ui.generated.resources.Res
import teamflowmanager.shared_ui.generated.resources.number_already_taken
import teamflowmanager.shared_ui.generated.resources.number_check_failed
import teamflowmanager.shared_ui.generated.resources.number_out_of_range

/** Message shown under the jersey number field for each rule it can break. */
internal val PlayerNumberError.message: StringResource
    get() =
        when (this) {
            PlayerNumberError.OUT_OF_RANGE -> Res.string.number_out_of_range
            PlayerNumberError.ALREADY_TAKEN -> Res.string.number_already_taken
            PlayerNumberError.CHECK_FAILED -> Res.string.number_check_failed
        }

/** Digits only, and no more than the highest allowed number has. */
internal fun isAcceptedPlayerNumberInput(value: String): Boolean = value.length <= PlayerNumber.MAX_DIGITS && value.all { it.isDigit() }
