package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.PlayerNumber
import com.jesuslcorominas.teamflowmanager.domain.model.PlayerNumberError
import com.jesuslcorominas.teamflowmanager.domain.usecase.ValidatePlayerNumberUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.PlayerRepository
import kotlinx.coroutines.flow.first

internal class ValidatePlayerNumberUseCaseImpl(
    private val playerRepository: PlayerRepository,
) : ValidatePlayerNumberUseCase {
    override suspend fun invoke(
        playerId: String,
        number: Int,
    ): PlayerNumberError? {
        // Numbers saved before the rule existed (three digits, or repeated within the team)
        // are left as they are: the rule only applies when the number changes, so those
        // players can still be edited without being forced to pick a new one.
        if (playerId.isNotEmpty() && playerRepository.getPlayerById(playerId)?.number == number) {
            return null
        }

        if (number !in PlayerNumber.MIN..PlayerNumber.MAX) return PlayerNumberError.OUT_OF_RANGE

        // getAllPlayers() is scoped to the current team and already leaves deleted players out.
        val takenByTeammate =
            playerRepository.getAllPlayers().first().any { it.id != playerId && it.number == number }

        return if (takenByTeammate) PlayerNumberError.ALREADY_TAKEN else null
    }
}
