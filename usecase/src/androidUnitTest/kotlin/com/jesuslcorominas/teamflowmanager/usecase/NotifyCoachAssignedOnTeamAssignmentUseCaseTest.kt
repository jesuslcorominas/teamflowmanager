package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.NotificationRequest
import com.jesuslcorominas.teamflowmanager.domain.usecase.NotifyCoachAssignedOnTeamAssignmentUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.FcmNotificationRepository
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class NotifyCoachAssignedOnTeamAssignmentUseCaseTest {
    private lateinit var fcmNotificationRepository: FcmNotificationRepository
    private lateinit var useCase: NotifyCoachAssignedOnTeamAssignmentUseCase

    @Before
    fun setup() {
        fcmNotificationRepository = mockk(relaxed = true)
        useCase = NotifyCoachAssignedOnTeamAssignmentUseCaseImpl(fcmNotificationRepository)
    }

    @Test
    fun `givenDifferentAssignorAndCoach_whenInvoke_thenRequestNamesTheTeamOnly`() = runTest {
        useCase.invoke(
            coachUserId = "coach1",
            assignedByUserId = "president1",
            teamId = "team_fs_1",
        )

        coVerify(exactly = 1) {
            fcmNotificationRepository.send(NotificationRequest.CoachAssigned(teamId = "team_fs_1"))
        }
    }

    @Test
    fun `givenSelfAssignment_whenInvoke_thenNotificationIsNotSent`() = runTest {
        useCase.invoke(
            coachUserId = "president1",
            assignedByUserId = "president1",
            teamId = "team_fs_1",
        )

        coVerify(exactly = 0) { fcmNotificationRepository.send(any()) }
    }
}
