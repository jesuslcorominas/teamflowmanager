package com.jesuslcorominas.teamflowmanager.data.core.repository

import com.jesuslcorominas.teamflowmanager.data.core.datasource.CoachInvitationDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.PendingCoachAssignmentDataSource
import com.jesuslcorominas.teamflowmanager.domain.model.CoachInvitationAcceptance
import com.jesuslcorominas.teamflowmanager.domain.model.PendingCoachAssignment
import com.jesuslcorominas.teamflowmanager.usecase.repository.PendingCoachAssignmentRepository

internal class PendingCoachAssignmentRepositoryImpl(
    private val dataSource: PendingCoachAssignmentDataSource,
    private val coachInvitationDataSource: CoachInvitationDataSource,
) : PendingCoachAssignmentRepository {
    override suspend fun create(
        teamId: String,
        clubId: String,
        email: String,
    ) {
        dataSource.create(teamId, clubId, email)
    }

    override suspend fun delete(teamId: String) {
        dataSource.delete(teamId)
    }

    override suspend fun getByEmail(email: String): List<PendingCoachAssignment> {
        return dataSource.getByEmail(email)
    }

    override suspend fun acceptInvitations(teamId: String?): CoachInvitationAcceptance = coachInvitationDataSource.acceptInvitations(teamId)
}
