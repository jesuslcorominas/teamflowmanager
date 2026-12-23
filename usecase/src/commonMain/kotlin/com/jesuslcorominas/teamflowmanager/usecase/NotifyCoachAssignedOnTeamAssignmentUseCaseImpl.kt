package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.NotificationRequest
import com.jesuslcorominas.teamflowmanager.domain.usecase.NotifyCoachAssignedOnTeamAssignmentUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.FcmNotificationRepository

internal class NotifyCoachAssignedOnTeamAssignmentUseCaseImpl(
    private val fcmNotificationRepository: FcmNotificationRepository,
) : NotifyCoachAssignedOnTeamAssignmentUseCase {
    override suspend fun invoke(
        coachUserId: String,
        assignedByUserId: String,
        teamId: String,
    ) {
        if (assignedByUserId == coachUserId) return

        fcmNotificationRepository.send(NotificationRequest.CoachAssigned(teamId = teamId))
    }
}
