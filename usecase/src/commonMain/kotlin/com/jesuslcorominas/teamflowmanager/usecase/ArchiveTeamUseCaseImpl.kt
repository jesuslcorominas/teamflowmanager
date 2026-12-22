package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.usecase.ArchiveTeamUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetUserClubMembershipUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.TeamRepository

internal class ArchiveTeamUseCaseImpl(
    private val teamRepository: TeamRepository,
    private val getUserClubMembership: GetUserClubMembershipUseCase,
) : ArchiveTeamUseCase {
    override suspend fun invoke(teamId: String) {
        val team = teamRepository.getTeamAsPresident(teamId, getUserClubMembership)
        // Archiving twice would overwrite the remembered coach with null
        require(!team.archived) { "Team is already archived" }

        teamRepository.archiveTeam(teamId, team.coachId)
    }
}
