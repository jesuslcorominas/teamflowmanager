package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.DateRange
import com.jesuslcorominas.teamflowmanager.domain.model.MatchResultsSummary
import com.jesuslcorominas.teamflowmanager.domain.model.MatchStatus
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetMatchResultsSummaryUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.MatchRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

internal class GetMatchResultsSummaryUseCaseImpl(
    private val matchRepository: MatchRepository,
) : GetMatchResultsSummaryUseCase {
    override operator fun invoke(range: DateRange): Flow<MatchResultsSummary> =
        combine(matchRepository.getAllMatches(), matchRepository.getArchivedMatches()) { active, archived ->
            // Each list has its own listener, so a match being archived can be in both for a moment.
            val finished =
                (active + archived)
                    .distinctBy { it.id }
                    .filter { it.status == MatchStatus.FINISHED && it.dateTime in range }

            MatchResultsSummary(
                wins = finished.count { it.goals > it.opponentGoals },
                draws = finished.count { it.goals == it.opponentGoals },
                losses = finished.count { it.goals < it.opponentGoals },
            )
        }
}
