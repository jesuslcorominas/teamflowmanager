package com.jesuslcorominas.teamflowmanager.domain.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.Team

/**
 * Use case for accepting a team invitation.
 * The server makes the signed-in user coach of the team when their verified email has a pending
 * invitation for it.
 */
interface AcceptTeamInvitationUseCase {
    /**
     * Accept a team invitation and become the coach of the team.
     *
     * @param teamId The Firestore document ID of the team to accept
     * @return The updated Team with the user assigned as coach
     * @throws IllegalArgumentException if teamId is blank
     * @throws com.jesuslcorominas.teamflowmanager.domain.model.CoachInvitationNotFoundException
     *   if the user's email has no invitation for the team
     * @throws IllegalStateException if the invitation cannot be accepted or the request fails
     */
    suspend operator fun invoke(teamId: String): Team
}
