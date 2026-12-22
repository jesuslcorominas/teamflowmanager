package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.ClubRole
import com.jesuslcorominas.teamflowmanager.domain.model.Team
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetUserClubMembershipUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.TeamRepository
import kotlinx.coroutines.flow.first

/** Reads a team and fails unless the current user is a President of the club it belongs to. */
internal suspend fun TeamRepository.getTeamAsPresident(
    teamId: String,
    getUserClubMembership: GetUserClubMembershipUseCase,
): Team {
    require(teamId.isNotBlank()) { "Team ID cannot be blank" }
    val team = requireNotNull(getTeamById(teamId)) { "Team not found: $teamId" }
    val membership = checkNotNull(getUserClubMembership().first()) { "User must be a club member" }

    require(membership.hasRole(ClubRole.PRESIDENT)) { "Only club Presidents can archive or unarchive teams" }
    require(membership.clubId == team.clubId) { "User and team must be in the same club" }
    return team
}
