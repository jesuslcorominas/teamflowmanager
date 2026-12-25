package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.CoachInvitationAcceptance
import com.jesuslcorominas.teamflowmanager.domain.model.CoachInvitationNotFoundException
import com.jesuslcorominas.teamflowmanager.domain.model.Team
import com.jesuslcorominas.teamflowmanager.domain.model.TeamType
import com.jesuslcorominas.teamflowmanager.domain.usecase.AcceptTeamInvitationUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.PendingCoachAssignmentRepository
import com.jesuslcorominas.teamflowmanager.usecase.repository.TeamRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class AcceptTeamInvitationUseCaseTest {
    private lateinit var pendingRepository: PendingCoachAssignmentRepository
    private lateinit var teamRepository: TeamRepository
    private lateinit var useCase: AcceptTeamInvitationUseCase

    private val acceptedTeam =
        Team(
            id = "team_fs_1",
            name = "Team A",
            coachName = "",
            delegateName = "Del",
            teamType = TeamType.FOOTBALL_7,
            clubId = "club_fs_1",
            coachId = "coach1",
        )

    @Before
    fun setup() {
        pendingRepository = mockk(relaxed = true)
        teamRepository = mockk(relaxed = true)
        useCase = AcceptTeamInvitationUseCaseImpl(pendingRepository, teamRepository)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `givenBlankTeamId_whenInvoke_thenThrowsWithoutCallingTheServer`() =
        runTest {
            try {
                useCase.invoke(" ")
            } finally {
                coVerify(exactly = 0) { pendingRepository.acceptInvitations(any()) }
            }
        }

    @Test
    fun `givenAcceptedInvitation_whenInvoke_thenReturnsTheTeamReadAfterwards`() =
        runTest {
            coEvery { pendingRepository.acceptInvitations("team_fs_1") } returns
                CoachInvitationAcceptance(listOf("team_fs_1"), emptyList())
            coEvery { teamRepository.getTeamById("team_fs_1") } returns acceptedTeam

            val result = useCase.invoke("team_fs_1")

            assertEquals(acceptedTeam, result)
            coVerify(exactly = 0) { teamRepository.updateTeamCoachId(any(), any()) }
        }

    @Test(expected = IllegalStateException::class)
    fun `givenSkippedInvitation_whenInvoke_thenThrowsIllegalState`() =
        runTest {
            coEvery { pendingRepository.acceptInvitations("team_fs_1") } returns
                CoachInvitationAcceptance(emptyList(), listOf("team_fs_1"))

            useCase.invoke("team_fs_1")
        }

    @Test(expected = CoachInvitationNotFoundException::class)
    fun `givenNoInvitation_whenInvoke_thenPropagatesCoachInvitationNotFound`() =
        runTest {
            coEvery { pendingRepository.acceptInvitations("team_fs_1") } throws
                CoachInvitationNotFoundException("team_fs_1")

            useCase.invoke("team_fs_1")
        }

    @Test(expected = IllegalStateException::class)
    fun `givenTeamNotReadableAfterAccepting_whenInvoke_thenThrowsIllegalState`() =
        runTest {
            coEvery { pendingRepository.acceptInvitations("team_fs_1") } returns
                CoachInvitationAcceptance(listOf("team_fs_1"), emptyList())
            coEvery { teamRepository.getTeamById("team_fs_1") } returns null

            useCase.invoke("team_fs_1")
        }
}
