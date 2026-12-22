package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.ClubMember
import com.jesuslcorominas.teamflowmanager.domain.model.ClubRole
import com.jesuslcorominas.teamflowmanager.domain.model.Team
import com.jesuslcorominas.teamflowmanager.domain.model.TeamType
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetUserClubMembershipUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.UnarchiveTeamUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.ClubMemberRepository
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

class UnarchiveTeamUseCaseTest {
    private lateinit var teamRepository: TeamRepository
    private lateinit var clubMemberRepository: ClubMemberRepository
    private lateinit var getUserClubMembership: GetUserClubMembershipUseCase
    private lateinit var useCase: UnarchiveTeamUseCase

    private val team =
        Team(
            id = "team1",
            name = "Team A",
            coachName = "Coach",
            delegateName = "Delegate",
            teamType = TeamType.FOOTBALL_7,
            coachId = null,
            clubId = "club1",
            archived = true,
            archivedCoachId = "coach1",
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
        clubMemberRepository = mockk()
        getUserClubMembership = mockk()
        useCase = UnarchiveTeamUseCaseImpl(teamRepository, clubMemberRepository, getUserClubMembership)
        coEvery { teamRepository.getTeamById("team1") } returns team
        every { teamRepository.getTeamsByClub("club1") } returns flowOf(listOf(team))
        every { getUserClubMembership() } returns flowOf(president)
        coEvery { clubMemberRepository.getClubMemberByUserIdAndClub("coach1", "club1") } returns
            president.copy(userId = "coach1", roles = listOf(ClubRole.COACH.roleName))
    }

    @Test
    fun `the previous coach gets the team back`() = runTest {
        useCase("team1")

        coVerify(exactly = 1) { teamRepository.unarchiveTeam("team1", "coach1") }
    }

    @Test
    fun `a coach who left the club does not get the team back`() = runTest {
        coEvery { clubMemberRepository.getClubMemberByUserIdAndClub("coach1", "club1") } returns null

        useCase("team1")

        coVerify(exactly = 1) { teamRepository.unarchiveTeam("team1", null) }
    }

    @Test
    fun `a coach with another active team does not get this one back`() = runTest {
        val otherTeam = team.copy(id = "team2", coachId = "coach1", archived = false, archivedCoachId = null)
        every { teamRepository.getTeamsByClub("club1") } returns flowOf(listOf(team, otherTeam))

        useCase("team1")

        coVerify(exactly = 1) { teamRepository.unarchiveTeam("team1", null) }
    }

    @Test
    fun `a coach remembered by another archived team still gets this one back`() = runTest {
        every { teamRepository.getTeamsByClub("club1") } returns flowOf(listOf(team, team.copy(id = "team2")))

        useCase("team1")

        coVerify(exactly = 1) { teamRepository.unarchiveTeam("team1", "coach1") }
    }

    @Test
    fun `a team archived without coach comes back without one`() = runTest {
        coEvery { teamRepository.getTeamById("team1") } returns team.copy(archivedCoachId = null)

        useCase("team1")

        coVerify(exactly = 1) { teamRepository.unarchiveTeam("team1", null) }
    }

    @Test
    fun `only a president can unarchive`() = runTest {
        every { getUserClubMembership() } returns flowOf(president.copy(roles = listOf(ClubRole.COACH.roleName)))

        assertFailsWithoutWriting()
    }

    @Test
    fun `the president of another club cannot unarchive`() = runTest {
        every { getUserClubMembership() } returns flowOf(president.copy(clubId = "club2"))

        assertFailsWithoutWriting()
    }

    @Test
    fun `an active team cannot be unarchived`() = runTest {
        coEvery { teamRepository.getTeamById("team1") } returns team.copy(archived = false)

        assertFailsWithoutWriting()
    }

    @Test
    fun `the coach is not forgotten when their membership cannot be read`() = runTest {
        coEvery { clubMemberRepository.getClubMemberByUserIdAndClub("coach1", "club1") } throws
            IllegalStateException("offline")

        assertFailsWithoutWriting()
    }

    @Test
    fun `the team stays archived when the teams of the club cannot be read`() = runTest {
        every { teamRepository.getTeamsByClub("club1") } returns flowOf(emptyList())

        assertFailsWithoutWriting()
    }

    private suspend fun assertFailsWithoutWriting() {
        assertTrue(runCatching { useCase("team1") }.isFailure)
        coVerify(exactly = 0) { teamRepository.unarchiveTeam(any(), any()) }
    }
}
