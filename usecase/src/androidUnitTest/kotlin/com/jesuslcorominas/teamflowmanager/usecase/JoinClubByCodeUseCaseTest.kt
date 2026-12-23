package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.Club
import com.jesuslcorominas.teamflowmanager.domain.model.ClubAlreadyMemberException
import com.jesuslcorominas.teamflowmanager.domain.model.ClubJoin
import com.jesuslcorominas.teamflowmanager.domain.model.ClubMember
import com.jesuslcorominas.teamflowmanager.domain.model.ClubNotFoundException
import com.jesuslcorominas.teamflowmanager.domain.model.Team
import com.jesuslcorominas.teamflowmanager.domain.model.TeamType
import com.jesuslcorominas.teamflowmanager.domain.model.TooManyJoinAttemptsException
import com.jesuslcorominas.teamflowmanager.domain.model.User
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetCurrentUserUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.JoinClubByCodeUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.NotifyPresidentOnMemberWaitingUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.ClubRepository
import com.jesuslcorominas.teamflowmanager.usecase.repository.TeamRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class JoinClubByCodeUseCaseTest {
    private lateinit var clubRepository: ClubRepository
    private lateinit var teamRepository: TeamRepository
    private lateinit var getCurrentUser: GetCurrentUserUseCase
    private lateinit var notifyPresidentOnMemberWaiting: NotifyPresidentOnMemberWaitingUseCase
    private lateinit var useCase: JoinClubByCodeUseCase

    private val authenticatedUser = User(id = "user1", email = "alice@test.com", displayName = "Alice", photoUrl = null)
    private val club = Club(id = "club_fs_1", ownerId = "owner1", name = "Club A", invitationCode = "ABC123")
    private val linkedTeam =
        Team(id = "team_fs_1", name = "My Team", coachName = "Coach", delegateName = "Del", teamType = TeamType.FOOTBALL_7)

    private fun member(roles: List<String>) =
        ClubMember(
            id = "user1_club_fs_1",
            userId = "user1",
            name = "Alice",
            email = "alice@test.com",
            clubId = "club_fs_1",
            roles = roles,
        )

    @Before
    fun setup() {
        clubRepository = mockk()
        teamRepository = mockk()
        getCurrentUser = mockk()
        notifyPresidentOnMemberWaiting = mockk(relaxed = true)
        useCase = JoinClubByCodeUseCaseImpl(clubRepository, teamRepository, getCurrentUser, notifyPresidentOnMemberWaiting)
        coEvery { getCurrentUser() } returns flowOf(authenticatedUser)
        coEvery { clubRepository.getClubById("club_fs_1") } returns club
        coEvery { teamRepository.getTeamById("team_fs_1") } returns linkedTeam
    }

    private fun serverJoins(
        roles: List<String>,
        linkedTeamId: String?,
    ) {
        coEvery { clubRepository.joinClubByInvitationCode("ABC123") } returns ClubJoin("club_fs_1", roles, linkedTeamId)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `givenBlankInvitationCode_whenInvoke_thenThrowIllegalArgumentException`() =
        runTest {
            useCase.invoke("")
        }

    @Test(expected = IllegalStateException::class)
    fun `givenUnauthenticatedUser_whenInvoke_thenThrowIllegalStateException`() =
        runTest {
            coEvery { getCurrentUser() } returns flowOf(null)
            useCase.invoke("ABC123")
        }

    @Test
    fun `givenUserWithoutNameOrEmail_whenInvoke_thenFailsBeforeCallingServer`() =
        runTest {
            val incomplete =
                listOf(
                    authenticatedUser.copy(displayName = null),
                    authenticatedUser.copy(displayName = ""),
                    authenticatedUser.copy(email = null),
                    authenticatedUser.copy(email = ""),
                )
            for (user in incomplete) {
                coEvery { getCurrentUser() } returns flowOf(user)

                val error = runCatching { useCase.invoke("ABC123") }.exceptionOrNull()

                assertEquals(IllegalArgumentException::class, error?.let { it::class })
            }
            coVerify(exactly = 0) { clubRepository.joinClubByInvitationCode(any()) }
        }

    @Test
    fun `givenJoinAsStaff_whenInvoke_thenReturnsClubAndMemberAndNotifiesPresident`() =
        runTest {
            serverJoins(roles = listOf("Staff"), linkedTeamId = null)

            val result = useCase.invoke("ABC123")

            assertEquals(club, result.club)
            assertNull(result.orphanTeam)
            assertEquals(member(listOf("Staff")), result.clubMember)
            coVerify(exactly = 0) { teamRepository.getTeamById(any()) }
            coVerify {
                notifyPresidentOnMemberWaiting(
                    clubId = "club_fs_1",
                    presidentUserId = "owner1",
                    userName = "Alice",
                    userEmail = "alice@test.com",
                )
            }
        }

    @Test
    fun `givenJoinAsCoachWithLinkedTeam_whenInvoke_thenReturnsTeamAndDoesNotNotifyPresident`() =
        runTest {
            serverJoins(roles = listOf("Staff", "Coach"), linkedTeamId = "team_fs_1")

            val result = useCase.invoke("ABC123")

            assertEquals(linkedTeam, result.orphanTeam)
            assertEquals(member(listOf("Staff", "Coach")), result.clubMember)
            coVerify(exactly = 0) { notifyPresidentOnMemberWaiting(any(), any(), any(), any()) }
        }

    @Test
    fun `givenNotifyPresidentThrows_whenInvoke_thenJoinSucceeds`() =
        runTest {
            serverJoins(roles = listOf("Staff"), linkedTeamId = null)
            coEvery { notifyPresidentOnMemberWaiting(any(), any(), any(), any()) } throws RuntimeException("Notification failed")

            val result = useCase.invoke("ABC123")

            assertEquals(club, result.club)
            assertEquals(member(listOf("Staff")), result.clubMember)
        }

    @Test
    fun `givenServerRejects_whenInvoke_thenPropagatesTheTypedError`() =
        runTest {
            val errors = listOf(ClubNotFoundException("ABC123"), ClubAlreadyMemberException(), TooManyJoinAttemptsException())
            for (expected in errors) {
                coEvery { clubRepository.joinClubByInvitationCode("ABC123") } throws expected

                val error = runCatching { useCase.invoke("ABC123") }.exceptionOrNull()

                assertEquals(expected, error)
            }
            coVerify(exactly = 0) { clubRepository.getClubById(any()) }
        }

    @Test(expected = IllegalStateException::class)
    fun `givenJoinedClubCannotBeRead_whenInvoke_thenThrowIllegalStateException`() =
        runTest {
            serverJoins(roles = listOf("Staff"), linkedTeamId = null)
            coEvery { clubRepository.getClubById("club_fs_1") } returns null
            useCase.invoke("ABC123")
        }
}
