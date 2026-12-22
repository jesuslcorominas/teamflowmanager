package com.jesuslcorominas.teamflowmanager.domain.usecase

interface UnarchiveTeamUseCase {
    /**
     * Brings an archived team back. The coach it had returns with it only while they are still a
     * member of the club and do not coach another active team; otherwise it comes back without one.
     */
    suspend operator fun invoke(teamId: String)
}
