package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.DateRange
import com.jesuslcorominas.teamflowmanager.domain.model.PlayerGoalStats
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPlayerGoalStatsUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.GoalRepository
import com.jesuslcorominas.teamflowmanager.usecase.repository.MatchRepository
import com.jesuslcorominas.teamflowmanager.usecase.repository.PlayerRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

internal class GetPlayerGoalStatsUseCaseImpl(
    private val playerRepository: PlayerRepository,
    private val goalRepository: GoalRepository,
    private val matchRepository: MatchRepository,
) : GetPlayerGoalStatsUseCase {
    override operator fun invoke(range: DateRange): Flow<List<PlayerGoalStats>> {
        return combine(
            playerRepository.getAllPlayers(),
            goalRepository.getAllTeamGoals(),
            matchRepository.matchIdFilter(range),
        ) { players, goals, isInRange ->
            players.map { player ->
                val playerGoals = goals.filter { it.scorerId == player.id && isInRange(it.matchId) }
                val totalGoals = playerGoals.size

                val matchesWithGoals = playerGoals.distinctBy { it.matchId }.size
                PlayerGoalStats(
                    player = player,
                    totalGoals = totalGoals,
                    matchesWithGoals = matchesWithGoals,
                )
            }.sortedByDescending { it.totalGoals }
        }
    }
}
