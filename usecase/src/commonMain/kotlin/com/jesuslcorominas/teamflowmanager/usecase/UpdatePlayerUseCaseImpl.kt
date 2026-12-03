package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.InvalidPlayerNumberException
import com.jesuslcorominas.teamflowmanager.domain.model.Player
import com.jesuslcorominas.teamflowmanager.domain.usecase.UpdatePlayerUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.ValidatePlayerNumberUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.PlayerRepository

internal class UpdatePlayerUseCaseImpl(
    private val playerRepository: PlayerRepository,
    private val validatePlayerNumber: ValidatePlayerNumberUseCase,
) : UpdatePlayerUseCase {
    override suspend fun invoke(player: Player) {
        validatePlayerNumber(player.id, player.number)?.let { throw InvalidPlayerNumberException(it) }
        playerRepository.updatePlayer(player)
    }
}
