package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.ClubMember
import com.jesuslcorominas.teamflowmanager.domain.model.ClubRole
import com.jesuslcorominas.teamflowmanager.domain.model.Team
import com.jesuslcorominas.teamflowmanager.domain.model.TeamType
import com.jesuslcorominas.teamflowmanager.domain.model.User
import com.jesuslcorominas.teamflowmanager.domain.usecase.CreatePendingCoachAssignmentUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetCurrentUserUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.ClubMemberRepository
import com.jesuslcorominas.teamflowmanager.usecase.repository.PendingCoachAssignmentRepository
import com.jesuslcorominas.teamflowmanager.usecase.repository.TeamRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class CreatePendingCoachAssignmentUseCaseTest {
    private lateinit var teamRepository: TeamRepository
    private lateinit var clubMemberRepository: ClubMemberRepository
    private lateinit var pendingRepository: PendingCoachAssignmentRepository
    private lateinit var getCurrentUser: GetCurrentUserUseCase
    private lateinit var useCase: CreatePendingCoachAssignmentUseCase

    private val team =
        Team(
            id = "team1",
            name = "Team A",
            coachName = "",
            delegateName = "",
            teamType = TeamType.FOOTBALL_7,
            clubId = "club1",
        )

    @Before
    fun setup() {
        teamRepository = mockk(relaxed = true)
        clubMemberRepository = mockk()
        pendingRepository = mockk(relaxed = true)
        getCurrentUser = mockk()
        useCase = CreatePendingCoachAssignmentUseCaseImpl(teamRepository, clubMemberRepository, pendingRepository, getCurrentUser)
        every { getCurrentUser() } returns
            flowOf(User(id = "user1", email = "president@test.com", displayName = "President", photoUrl = null))
        every { clubMemberRepository.getClubMemberByUserId("user1") } returns
            flowOf(
                ClubMember(
                    id = "user1_club1",
                    userId = "user1",
                    name = "President",
                    email = "president@test.com",
                    clubId = "club1",
                    roles = listOf(ClubRole.PRESIDENT.roleName),
                ),
            )
    }

    @Test
    fun `a pending assignment is created for an active team`() = runTest {
        coEvery { teamRepository.getTeamById("team1") } returns team

        useCase("team1", "coach@test.com")

        coVerify { pendingRepository.create("team1", "club1", "coach@test.com") }
        coVerify { teamRepository.updateTeamPendingCoachEmail("team1", "coach@test.com") }
    }

    @Test
    fun `the invitation email is stored trimmed and in lower case`() = runTest {
        coEvery { teamRepository.getTeamById("team1") } returns team

        useCase("team1", "  Coach@Test.COM ")

        coVerify { pendingRepository.create("team1", "club1", "coach@test.com") }
        coVerify { teamRepository.updateTeamPendingCoachEmail("team1", "coach@test.com") }
    }

    @Test
    fun `a pending assignment for an archived team fails without writing`() = runTest {
        coEvery { teamRepository.getTeamById("team1") } returns team.copy(archived = true)

        val result = runCatching { useCase("team1", "coach@test.com") }

        assertEquals("Team is archived", result.exceptionOrNull()?.message)
        coVerify(exactly = 0) { pendingRepository.create(any(), any(), any()) }
        coVerify(exactly = 0) { teamRepository.updateTeamPendingCoachEmail(any(), any()) }
    }
}
