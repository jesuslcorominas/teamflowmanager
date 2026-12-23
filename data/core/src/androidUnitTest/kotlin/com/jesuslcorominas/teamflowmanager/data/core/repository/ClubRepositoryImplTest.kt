package com.jesuslcorominas.teamflowmanager.data.core.repository

import com.jesuslcorominas.teamflowmanager.data.core.datasource.ClubDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.ClubJoinDataSource
import com.jesuslcorominas.teamflowmanager.domain.model.Club
import com.jesuslcorominas.teamflowmanager.domain.model.ClubJoin
import com.jesuslcorominas.teamflowmanager.domain.model.ClubNotFoundException
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ClubRepositoryImplTest {

    private lateinit var clubDataSource: ClubDataSource
    private lateinit var clubJoinDataSource: ClubJoinDataSource
    private lateinit var repository: ClubRepositoryImpl

    @Before
    fun setup() {
        clubDataSource = mockk(relaxed = true)
        clubJoinDataSource = mockk()
        repository = ClubRepositoryImpl(clubDataSource, clubJoinDataSource)
    }

    private fun createClub(
        id: String = "club-firestore-id",
        ownerId: String = "owner-123",
        name: String = "Test Club",
        invitationCode: String = "ABCD1234",
    ) = Club(
        id = id,
        ownerId = ownerId,
        name = name,
        invitationCode = invitationCode,
    )

    // --- createClubWithOwner ---

    @Test
    fun `givenClubDetails_whenCreateClubWithOwner_thenReturnsCreatedClub`() = runTest {
        val clubName = "My Club"
        val userId = "user-abc"
        val userName = "John Doe"
        val userEmail = "john@example.com"
        val expectedClub = createClub(name = clubName, ownerId = userId)
        coEvery {
            clubDataSource.createClubWithOwner(clubName, userId, userName, userEmail)
        } returns expectedClub

        val result = repository.createClubWithOwner(clubName, userId, userName, userEmail)

        assertEquals(expectedClub, result)
        coVerify { clubDataSource.createClubWithOwner(clubName, userId, userName, userEmail) }
    }

    // --- getClubById, regenerateInvitationCode, updateClub ---

    @Test
    fun `givenId_whenGetClubById_thenReturnsClubFromDataSource`() = runTest {
        val club = createClub()
        coEvery { clubDataSource.getClubById("club-firestore-id") } returns club

        assertEquals(club, repository.getClubById("club-firestore-id"))
    }

    @Test
    fun `givenId_whenRegenerateInvitationCode_thenReturnsNewCode`() = runTest {
        coEvery { clubDataSource.regenerateInvitationCode("club-firestore-id") } returns "NEWCODE1"

        assertEquals("NEWCODE1", repository.regenerateInvitationCode("club-firestore-id"))
    }

    @Test
    fun `givenChanges_whenUpdateClub_thenReturnsUpdatedClub`() = runTest {
        val updated = createClub(name = "Renamed")
        coEvery { clubDataSource.updateClub("club-firestore-id", "Renamed", "Field") } returns updated

        assertEquals(updated, repository.updateClub("club-firestore-id", "Renamed", "Field"))
    }

    // --- joinClubByInvitationCode ---

    @Test
    fun `givenCode_whenJoinClubByInvitationCode_thenDelegatesToJoinDataSource`() = runTest {
        val join = ClubJoin(clubId = "club-1", roles = listOf("Coach"), linkedTeamId = "team-1")
        coEvery { clubJoinDataSource.joinClub("ABCD1234") } returns join

        val result = repository.joinClubByInvitationCode("ABCD1234")

        assertEquals(join, result)
        coVerify(exactly = 1) { clubJoinDataSource.joinClub("ABCD1234") }
    }

    @Test
    fun `givenUnknownCode_whenJoinClubByInvitationCode_thenPropagatesNotFound`() = runTest {
        coEvery { clubJoinDataSource.joinClub("ZZZZ9999") } throws ClubNotFoundException("ZZZZ9999")

        val error = runCatching { repository.joinClubByInvitationCode("ZZZZ9999") }.exceptionOrNull()

        assertTrue(error is ClubNotFoundException)
    }
}
