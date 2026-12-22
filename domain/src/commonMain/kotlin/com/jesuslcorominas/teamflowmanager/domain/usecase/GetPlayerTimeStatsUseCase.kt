package com.jesuslcorominas.teamflowmanager.domain.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.DateRange
import com.jesuslcorominas.teamflowmanager.domain.model.PlayerTimeStats
import kotlinx.coroutines.flow.Flow

interface GetPlayerTimeStatsUseCase {
    operator fun invoke(range: DateRange = DateRange.ALL): Flow<List<PlayerTimeStats>>
}
