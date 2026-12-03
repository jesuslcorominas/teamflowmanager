package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.InvalidPlayerNumberException
import com.jesuslcorominas.teamflowmanager.domain.model.Player
import com.jesuslcorominas.teamflowmanager.domain.usecase.AddPlayerUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.ValidatePlayerNumberUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.PlayerRepository

internal class AddPlayerUseCaseImpl(
    private val playerRepository: PlayerRepository,
    private val validatePlayerNumber: ValidatePlayerNumberUseCase,
) : AddPlayerUseCase {
    override suspend fun invoke(player: Player) {
        validatePlayerNumber(player.id, player.number)?.let { throw InvalidPlayerNumberException(it) }
        playerRepository.addPlayer(player)
    }
}
