package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.ClubMember
import com.jesuslcorominas.teamflowmanager.domain.model.ClubRole
import com.jesuslcorominas.teamflowmanager.domain.model.Team
import com.jesuslcorominas.teamflowmanager.domain.model.TeamType
import com.jesuslcorominas.teamflowmanager.domain.usecase.ArchiveTeamUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetUserClubMembershipUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.TeamRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ArchiveTeamUseCaseTest {
    private lateinit var teamRepository: TeamRepository
    private lateinit var getUserClubMembership: GetUserClubMembershipUseCase
    private lateinit var useCase: ArchiveTeamUseCase

    private val team =
        Team(
            id = "team1",
            name = "Team A",
            coachName = "Coach",
            delegateName = "Delegate",
            teamType = TeamType.FOOTBALL_7,
            coachId = "coach1",
            clubId = "club1",
        )
    private val president =
        ClubMember(
            id = "user1_club1",
            userId = "user1",
            name = "President",
            email = "president@test.com",
            clubId = "club1",
            roles = listOf(ClubRole.PRESIDENT.roleName),
        )

    @Before
    fun setup() {
        teamRepository = mockk(relaxed = true)
        getUserClubMembership = mockk()
        useCase = ArchiveTeamUseCaseImpl(teamRepository, getUserClubMembership)
        coEvery { teamRepository.getTeamById("team1") } returns team
        every { getUserClubMembership() } returns flowOf(president)
    }

    @Test
    fun `president archives the team and its coach is remembered`() = runTest {
        useCase("team1")

        coVerify(exactly = 1) { teamRepository.archiveTeam("team1", "coach1") }
    }

    @Test
    fun `president archives a team without coach`() = runTest {
        coEvery { teamRepository.getTeamById("team1") } returns team.copy(coachId = null)

        useCase("team1")

        coVerify(exactly = 1) { teamRepository.archiveTeam("team1", null) }
    }

    @Test
    fun `a president who also coaches the team can archive it`() = runTest {
        coEvery { teamRepository.getTeamById("team1") } returns team.copy(coachId = "user1")
        every { getUserClubMembership() } returns
            flowOf(president.copy(roles = listOf(ClubRole.COACH.roleName, ClubRole.PRESIDENT.roleName)))

        useCase("team1")

        coVerify(exactly = 1) { teamRepository.archiveTeam("team1", "user1") }
    }

    @Test
    fun `a coach who is not president cannot archive`() = runTest {
        every { getUserClubMembership() } returns flowOf(president.copy(roles = listOf(ClubRole.COACH.roleName)))

        assertFailsWithoutWriting()
    }

    @Test
    fun `the president of another club cannot archive`() = runTest {
        every { getUserClubMembership() } returns flowOf(president.copy(clubId = "club2"))

        assertFailsWithoutWriting()
    }

    @Test
    fun `a user without club cannot archive`() = runTest {
        every { getUserClubMembership() } returns flowOf(null)

        assertFailsWithoutWriting()
    }

    @Test
    fun `an unknown team cannot be archived`() = runTest {
        coEvery { teamRepository.getTeamById("team1") } returns null

        assertFailsWithoutWriting()
    }

    @Test
    fun `archiving twice fails so the remembered coach is not lost`() = runTest {
        coEvery { teamRepository.getTeamById("team1") } returns
            team.copy(coachId = null, archived = true, archivedCoachId = "coach1")

        assertFailsWithoutWriting()
    }

    private suspend fun assertFailsWithoutWriting() {
        assertTrue(runCatching { useCase("team1") }.isFailure)
        coVerify(exactly = 0) { teamRepository.archiveTeam(any(), any()) }
    }
}
