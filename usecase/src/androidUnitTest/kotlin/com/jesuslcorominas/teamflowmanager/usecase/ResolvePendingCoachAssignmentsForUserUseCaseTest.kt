package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.CoachInvitationAcceptance
import com.jesuslcorominas.teamflowmanager.usecase.repository.PendingCoachAssignmentRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Test

class ResolvePendingCoachAssignmentsForUserUseCaseTest {
    private val pendingRepository = mockk<PendingCoachAssignmentRepository>(relaxed = true)
    private val useCase = ResolvePendingCoachAssignmentsForUserUseCaseImpl(pendingRepository)

    @Test
    fun `givenSignedInUser_whenInvoke_thenAcceptsEveryInvitationOnTheServer`() =
        runTest {
            coEvery { pendingRepository.acceptInvitations(null) } returns
                CoachInvitationAcceptance(listOf("team1"), listOf("team2"))

            useCase("coach1", "coach@test.com")

            coVerify(exactly = 1) { pendingRepository.acceptInvitations(null) }
            coVerify(exactly = 0) { pendingRepository.delete(any()) }
            coVerify(exactly = 0) { pendingRepository.getByEmail(any()) }
        }

    @Test
    fun `givenServerFailure_whenInvoke_thenSignInGoesOn`() =
        runTest {
            coEvery { pendingRepository.acceptInvitations(null) } throws IllegalStateException("offline")

            useCase("coach1", "coach@test.com")
        }

    @Test(expected = CancellationException::class)
    fun `givenCancellation_whenInvoke_thenItIsRethrown`() =
        runTest {
            coEvery { pendingRepository.acceptInvitations(null) } throws CancellationException("cancelled")

            useCase("coach1", "coach@test.com")
        }
}
