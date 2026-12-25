package com.jesuslcorominas.teamflowmanager.data.core.datasource

import com.jesuslcorominas.teamflowmanager.domain.model.CoachInvitationAcceptance

/**
 * Accepts coach invitations through the `acceptCoachInvitation` Cloud Function, which matches
 * the signed-in user's verified email with the pending assignments and writes the team and the
 * membership on the server.
 */
interface CoachInvitationDataSource {
    /**
     * @param teamId the invitation of this team only; null for every invitation of the user
     * @throws com.jesuslcorominas.teamflowmanager.domain.model.CoachInvitationNotFoundException
     *   no invitation of [teamId] for the user's email
     * @throws IllegalStateException any other failure
     */
    suspend fun acceptInvitations(teamId: String?): CoachInvitationAcceptance
}
