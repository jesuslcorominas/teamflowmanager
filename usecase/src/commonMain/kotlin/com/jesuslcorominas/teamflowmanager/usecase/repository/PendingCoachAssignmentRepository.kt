package com.jesuslcorominas.teamflowmanager.usecase.repository

import com.jesuslcorominas.teamflowmanager.domain.model.CoachInvitationAcceptance
import com.jesuslcorominas.teamflowmanager.domain.model.PendingCoachAssignment

interface PendingCoachAssignmentRepository {
    suspend fun create(
        teamId: String,
        clubId: String,
        email: String,
    )

    suspend fun delete(teamId: String)

    suspend fun getByEmail(email: String): List<PendingCoachAssignment>

    /**
     * Accepts, on the server, the signed-in user's invitations: the one of [teamId], or all of
     * them when it is null.
     *
     * @throws com.jesuslcorominas.teamflowmanager.domain.model.CoachInvitationNotFoundException
     *   no invitation of [teamId] for the user's email
     */
    suspend fun acceptInvitations(teamId: String?): CoachInvitationAcceptance
}
