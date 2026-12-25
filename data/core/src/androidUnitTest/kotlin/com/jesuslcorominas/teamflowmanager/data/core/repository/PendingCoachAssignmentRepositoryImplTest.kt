package com.jesuslcorominas.teamflowmanager.data.core.repository

import com.jesuslcorominas.teamflowmanager.data.core.datasource.CoachInvitationDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.PendingCoachAssignmentDataSource
import com.jesuslcorominas.teamflowmanager.domain.model.CoachInvitationAcceptance
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class PendingCoachAssignmentRepositoryImplTest {
    private val dataSource = mockk<PendingCoachAssignmentDataSource>(relaxed = true)
    private val coachInvitationDataSource = mockk<CoachInvitationDataSource>()
    private val repository = PendingCoachAssignmentRepositoryImpl(dataSource, coachInvitationDataSource)

    @Test
    fun `givenTeamId_whenAcceptInvitations_thenDelegatesToTheFunctionDataSource`() =
        runTest {
            val acceptance = CoachInvitationAcceptance(listOf("team1"), emptyList())
            coEvery { coachInvitationDataSource.acceptInvitations("team1") } returns acceptance

            assertEquals(acceptance, repository.acceptInvitations("team1"))
        }

    @Test
    fun `givenNoTeamId_whenAcceptInvitations_thenDelegatesWithoutTeam`() =
        runTest {
            coEvery { coachInvitationDataSource.acceptInvitations(null) } returns
                CoachInvitationAcceptance(emptyList(), emptyList())

            repository.acceptInvitations(null)

            coVerify(exactly = 1) { coachInvitationDataSource.acceptInvitations(null) }
        }
}
