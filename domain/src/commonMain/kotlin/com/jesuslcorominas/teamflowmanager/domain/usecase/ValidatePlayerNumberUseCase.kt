package com.jesuslcorominas.teamflowmanager.domain.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.PlayerNumberError

interface ValidatePlayerNumberUseCase {
    /**
     * Checks [number] for the player [playerId] (empty when the player is new).
     *
     * Returns null when the number can be saved.
     */
    suspend operator fun invoke(
        playerId: String,
        number: Int,
    ): PlayerNumberError?
}
