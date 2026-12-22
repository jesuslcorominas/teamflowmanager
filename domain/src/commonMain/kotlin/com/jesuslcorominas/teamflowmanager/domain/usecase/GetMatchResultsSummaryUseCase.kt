package com.jesuslcorominas.teamflowmanager.domain.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.DateRange
import com.jesuslcorominas.teamflowmanager.domain.model.MatchResultsSummary
import kotlinx.coroutines.flow.Flow

interface GetMatchResultsSummaryUseCase {
    operator fun invoke(range: DateRange = DateRange.ALL): Flow<MatchResultsSummary>
}
