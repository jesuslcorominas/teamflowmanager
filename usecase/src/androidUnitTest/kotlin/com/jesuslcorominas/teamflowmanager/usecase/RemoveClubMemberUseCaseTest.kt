package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.Team
import com.jesuslcorominas.teamflowmanager.domain.model.TeamType
import com.jesuslcorominas.teamflowmanager.usecase.repository.ClubMemberRepository
import com.jesuslcorominas.teamflowmanager.usecase.repository.TeamRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class RemoveClubMemberUseCaseTest {
    private lateinit var clubMemberRepository: ClubMemberRepository
    private lateinit var teamRepository: TeamRepository
    private lateinit var useCase: RemoveClubMemberUseCaseImpl

    @Before
    fun setup() {
        clubMemberRepository = mockk()
        teamRepository = mockk()
        coEvery { teamRepository.clearTeamCoach(any()) } just runs
        coEvery { clubMemberRepository.removeClubMember(any(), any()) } just runs
        useCase = RemoveClubMemberUseCaseImpl(clubMemberRepository, teamRepository)
    }

    private fun team(
        id: String,
        coachId: String?,
    ) = Team(
        id = id,
        name = "Team $id",
        coachName = "",
        delegateName = "",
        teamType = TeamType.FOOTBALL_7,
        coachId = coachId,
        clubId = "club-1",
    )

    @Test
    fun `removing a coach clears them from every team of the club they coach`() = runTest {
        every { teamRepository.getTeamsByClub("club-1") } returns
            flowOf(listOf(team("t1", "coach-1"), team("t2", "other"), team("t3", "coach-1")))

        useCase("coach-1", "club-1")

        coVerify(exactly = 1) { teamRepository.clearTeamCoach("t1") }
        coVerify(exactly = 1) { teamRepository.clearTeamCoach("t3") }
        coVerify(exactly = 0) { teamRepository.clearTeamCoach("t2") }
        coVerifyOrder {
            teamRepository.clearTeamCoach("t1")
            teamRepository.clearTeamCoach("t3")
            clubMemberRepository.removeClubMember("coach-1", "club-1")
        }
    }

    @Test
    fun `removing a member without teams only removes the membership`() = runTest {
        every { teamRepository.getTeamsByClub("club-1") } returns flowOf(listOf(team("t1", "other")))

        useCase("staff-1", "club-1")

        coVerify(exactly = 0) { teamRepository.clearTeamCoach(any()) }
        coVerify(exactly = 1) { clubMemberRepository.removeClubMember("staff-1", "club-1") }
    }
}
