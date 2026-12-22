package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.PendingCoachAssignment
import com.jesuslcorominas.teamflowmanager.domain.usecase.AssignCoachToTeamUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.PendingCoachAssignmentRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

class ResolvePendingCoachAssignmentsForUserUseCaseTest {
    private val pendingRepository = mockk<PendingCoachAssignmentRepository>(relaxed = true)
    private val assignCoachToTeam = mockk<AssignCoachToTeamUseCase>()
    private val useCase = ResolvePendingCoachAssignmentsForUserUseCaseImpl(pendingRepository, assignCoachToTeam)

    @Test
    fun `the pending assignment of an archived team is kept`() = runTest {
        coEvery { pendingRepository.getByEmail("coach@test.com") } returns
            listOf(PendingCoachAssignment(teamId = "team1", clubId = "club1", email = "coach@test.com"))
        coEvery { assignCoachToTeam("team1", "coach1") } throws IllegalArgumentException("Team is archived")

        useCase("coach1", "coach@test.com")

        coVerify(exactly = 0) { pendingRepository.delete(any()) }
    }
}
