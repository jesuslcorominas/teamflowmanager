package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.DateRange
import com.jesuslcorominas.teamflowmanager.usecase.repository.MatchRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf

/**
 * Emits a filter that tells whether a match id was played within [range]. Archived matches are
 * included because their times and goals still count in the statistics.
 */
internal fun MatchRepository.matchIdFilter(range: DateRange): Flow<(String) -> Boolean> {
    if (range.isUnbounded) return flowOf { true }

    return combine(getAllMatches(), getArchivedMatches()) { active, archived ->
        val matchIds = (active + archived).filter { it.dateTime in range }.mapTo(mutableSetOf()) { it.id }
        matchIds::contains
    }
}
