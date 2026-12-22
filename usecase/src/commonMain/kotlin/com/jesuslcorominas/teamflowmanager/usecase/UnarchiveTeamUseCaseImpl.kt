package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.Team
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetUserClubMembershipUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.UnarchiveTeamUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.ClubMemberRepository
import com.jesuslcorominas.teamflowmanager.usecase.repository.TeamRepository
import kotlinx.coroutines.flow.first

internal class UnarchiveTeamUseCaseImpl(
    private val teamRepository: TeamRepository,
    private val clubMemberRepository: ClubMemberRepository,
    private val getUserClubMembership: GetUserClubMembershipUseCase,
) : UnarchiveTeamUseCase {
    override suspend fun invoke(teamId: String) {
        val team = teamRepository.getTeamAsPresident(teamId, getUserClubMembership)
        require(team.archived) { "Team is not archived" }

        teamRepository.unarchiveTeam(teamId, coachToRestore(team))
    }

    private suspend fun coachToRestore(team: Team): String? {
        val coachId = team.archivedCoachId ?: return null
        val clubId = team.clubId ?: return null

        val isStillMember = clubMemberRepository.getClubMemberByUserIdAndClub(coachId, clubId) != null
        val clubTeams = teamRepository.getTeamsByClub(clubId).first()
        // A failed read arrives as an empty list; going on would forget the coach or give them two teams
        check(clubTeams.any { it.id == team.id }) { "Could not read the teams of the club" }
        // The app resolves a coach to a single team, so they cannot get this one back on top of another
        val coachesAnotherTeam = clubTeams.any { it.id != team.id && it.coachId == coachId }

        return coachId.takeIf { isStillMember && !coachesAnotherTeam }
    }
}
