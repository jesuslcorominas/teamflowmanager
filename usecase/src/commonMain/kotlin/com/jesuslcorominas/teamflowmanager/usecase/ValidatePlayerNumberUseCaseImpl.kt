package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.Player
import com.jesuslcorominas.teamflowmanager.domain.model.PlayerNumber
import com.jesuslcorominas.teamflowmanager.domain.model.PlayerNumberError
import com.jesuslcorominas.teamflowmanager.domain.usecase.ValidatePlayerNumberUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.PlayerRepository
import kotlin.coroutines.cancellation.CancellationException

internal class ValidatePlayerNumberUseCaseImpl(
    private val playerRepository: PlayerRepository,
) : ValidatePlayerNumberUseCase {
    override suspend fun invoke(
        playerId: String,
        number: Int,
    ): PlayerNumberError? {
        // Read from the server and fail closed: an empty or cached list would let a repeated
        // number through, which is the one thing this check exists to stop.
        val teamPlayers: List<Player> =
            try {
                playerRepository.getTeamPlayersFromServer()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                return PlayerNumberError.CHECK_FAILED
            }

        // Numbers saved before the rule existed (three digits, or repeated within the team)
        // are left as they are: the rule only applies when the number changes, so those
        // players can still be edited without being forced to pick a new one.
        val storedNumber = teamPlayers.firstOrNull { it.id == playerId }?.number
        if (playerId.isNotEmpty() && storedNumber == number) return null

        if (number !in PlayerNumber.MIN..PlayerNumber.MAX) return PlayerNumberError.OUT_OF_RANGE

        // The edited player's own entry cannot match here: if it had this number, the check
        // above has already returned.
        val taken = teamPlayers.any { it.number == number }
        return if (taken) PlayerNumberError.ALREADY_TAKEN else null
    }
}
