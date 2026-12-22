package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.DateRange
import com.jesuslcorominas.teamflowmanager.domain.model.PlayerTimeStats
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPlayerTimeStatsUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.MatchRepository
import com.jesuslcorominas.teamflowmanager.usecase.repository.PlayerRepository
import com.jesuslcorominas.teamflowmanager.usecase.repository.PlayerTimeHistoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class GetPlayerTimeStatsUseCaseImpl(
    private val playerRepository: PlayerRepository,
    private val playerTimeHistoryRepository: PlayerTimeHistoryRepository,
    private val matchRepository: MatchRepository,
) : GetPlayerTimeStatsUseCase {
    override operator fun invoke(range: DateRange): Flow<List<PlayerTimeStats>> {
        return combine(
            playerRepository.getAllPlayers(),
            playerTimeHistoryRepository.getAllPlayerTimeHistory(),
            matchRepository.matchIdFilter(range),
        ) { players, timeHistory, isInRange ->
            players.map { player ->
                val playerHistory = timeHistory.filter { it.playerId == player.id && isInRange(it.matchId) }
                val totalTime = (playerHistory.sumOf { it.elapsedTimeMillis }.toDouble()) / (60 * 1000)
                val matchesPlayed = playerHistory.distinctBy { it.matchId }.size

                PlayerTimeStats(
                    player = player,
                    totalTimeMinutes = totalTime,
                    matchesPlayed = matchesPlayed,
                )
            }.sortedByDescending { it.totalTimeMinutes }
        }
    }
}
