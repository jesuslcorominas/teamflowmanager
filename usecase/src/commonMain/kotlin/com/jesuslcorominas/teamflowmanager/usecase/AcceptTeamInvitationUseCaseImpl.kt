package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.Team
import com.jesuslcorominas.teamflowmanager.domain.usecase.AcceptTeamInvitationUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.PendingCoachAssignmentRepository
import com.jesuslcorominas.teamflowmanager.usecase.repository.TeamRepository

/**
 * Accepts the invitation of one team on the server, which checks that the signed-in user's
 * verified email has a pending assignment for it and writes the team and the membership.
 */
internal class AcceptTeamInvitationUseCaseImpl(
    private val pendingCoachAssignmentRepository: PendingCoachAssignmentRepository,
    private val teamRepository: TeamRepository,
) : AcceptTeamInvitationUseCase {
    override suspend fun invoke(teamId: String): Team {
        require(teamId.isNotBlank()) {
            "Team ID cannot be blank"
        }

        val result = pendingCoachAssignmentRepository.acceptInvitations(teamId)
        check(teamId in result.acceptedTeamIds) {
            "The invitation could not be accepted: the team is archived, in another club or already has a coach"
        }

        return teamRepository.getTeamById(teamId)
            ?: throw IllegalStateException("Team not found after accepting the invitation: $teamId")
    }
}
