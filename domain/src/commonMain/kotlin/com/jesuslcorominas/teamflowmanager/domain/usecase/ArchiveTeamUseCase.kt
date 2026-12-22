package com.jesuslcorominas.teamflowmanager.domain.usecase

interface ArchiveTeamUseCase {
    /**
     * Archives a team of the club the current user presides over. Its coach is detached, so they stop
     * seeing it, and remembered, so [UnarchiveTeamUseCase] can give the team back.
     */
    suspend operator fun invoke(teamId: String)
}
