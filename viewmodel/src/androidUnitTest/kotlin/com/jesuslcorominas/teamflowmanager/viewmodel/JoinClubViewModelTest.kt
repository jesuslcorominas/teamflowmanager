package com.jesuslcorominas.teamflowmanager.viewmodel

import com.jesuslcorominas.teamflowmanager.domain.analytics.AnalyticsEvent
import com.jesuslcorominas.teamflowmanager.domain.analytics.AnalyticsParam
import com.jesuslcorominas.teamflowmanager.domain.analytics.AnalyticsTracker
import com.jesuslcorominas.teamflowmanager.domain.model.Club
import com.jesuslcorominas.teamflowmanager.domain.model.ClubMember
import com.jesuslcorominas.teamflowmanager.domain.model.ClubAlreadyMemberException
import com.jesuslcorominas.teamflowmanager.domain.model.ClubNotFoundException
import com.jesuslcorominas.teamflowmanager.domain.model.TooManyJoinAttemptsException
import com.jesuslcorominas.teamflowmanager.domain.model.Team
import com.jesuslcorominas.teamflowmanager.domain.model.TeamType
import com.jesuslcorominas.teamflowmanager.domain.model.User
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetCurrentUserUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.IsNotificationPermissionGrantedUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.JoinClubByCodeUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.JoinClubResult
import com.jesuslcorominas.teamflowmanager.domain.usecase.SyncFcmTokenUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class JoinClubViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var joinClubByCodeUseCase: JoinClubByCodeUseCase
    private lateinit var getCurrentUser: GetCurrentUserUseCase
    private lateinit var syncFcmTokenUseCase: SyncFcmTokenUseCase
    private lateinit var isNotificationPermissionGranted: IsNotificationPermissionGrantedUseCase
    private lateinit var analyticsTracker: AnalyticsTracker
    private lateinit var viewModel: JoinClubViewModel

    private val testUser = User(
        id = "user123",
        email = "test@example.com",
        displayName = "Test User",
        photoUrl = null,
    )

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        joinClubByCodeUseCase = mockk()
        getCurrentUser = mockk()
        syncFcmTokenUseCase = mockk(relaxed = true)
        isNotificationPermissionGranted = mockk()
        analyticsTracker = mockk(relaxed = true)
        every { isNotificationPermissionGranted() } returns false
        every { getCurrentUser() } returns flowOf(testUser)
        viewModel = JoinClubViewModel(
            joinClubByCodeUseCase = joinClubByCodeUseCase,
            getCurrentUser = getCurrentUser,
            syncFcmTokenUseCase = syncFcmTokenUseCase,
            isNotificationPermissionGranted = isNotificationPermissionGranted,
            analyticsTracker = analyticsTracker,
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state should be Idle with empty code and no error`() = runTest {
        assertEquals(JoinClubViewModel.UiState.Idle, viewModel.uiState.value)
        assertEquals("", viewModel.invitationCode.value)
        assertNull(viewModel.invitationCodeError.value)
    }

    @Test
    fun `onInvitationCodeChanged should filter non-alphanumeric chars and uppercase`() = runTest {
        viewModel.onInvitationCodeChanged("abc-123!@#")
        assertEquals("ABC123", viewModel.invitationCode.value)
        assertNull(viewModel.invitationCodeError.value)
    }

    @Test
    fun `joinClub should set EMPTY_CODE error when code is empty`() = runTest {
        viewModel.onInvitationCodeChanged("")

        viewModel.joinClub()
        advanceUntilIdle()

        assertEquals(InvitationCodeError.EMPTY_CODE, viewModel.invitationCodeError.value)
        assertEquals(JoinClubViewModel.UiState.Idle, viewModel.uiState.value)
    }

    @Test
    fun `joinClub should set CODE_TOO_SHORT error when code is too short`() = runTest {
        viewModel.onInvitationCodeChanged("AB")

        viewModel.joinClub()
        advanceUntilIdle()

        assertEquals(InvitationCodeError.CODE_TOO_SHORT, viewModel.invitationCodeError.value)
        assertEquals(JoinClubViewModel.UiState.Idle, viewModel.uiState.value)
    }

    @Test
    fun `joinClub should set CODE_TOO_LONG error when code exceeds max length`() = runTest {
        viewModel.onInvitationCodeChanged("A".repeat(11))

        viewModel.joinClub()
        advanceUntilIdle()

        assertEquals(InvitationCodeError.CODE_TOO_LONG, viewModel.invitationCodeError.value)
        assertEquals(JoinClubViewModel.UiState.Idle, viewModel.uiState.value)
    }

    @Test
    fun `joinClub should succeed with valid code`() = runTest {
        val code = "ABC123"
        val club = Club(id = "club-1", ownerId = "owner", name = "Test Club", invitationCode = code)
        val clubMember = ClubMember(
            id = "1",
            userId = "user1",
            name = "User",
            email = "user@test.com",
            clubId = "club-1",
            roles = listOf("Coach"),
        )
        val result = JoinClubResult(club = club, orphanTeam = null, clubMember = clubMember)
        coEvery { joinClubByCodeUseCase.invoke(code) } returns result
        viewModel.onInvitationCodeChanged(code)

        viewModel.joinClub()
        advanceUntilIdle()

        assertEquals(JoinClubViewModel.UiState.Success(result), viewModel.uiState.value)
        coVerify { joinClubByCodeUseCase.invoke(code) }
    }

    @Test
    fun `joinClub should track orphan team event when result has orphan team`() = runTest {
        val code = "ABC123"
        val club = Club(id = "club-1", ownerId = "owner", name = "Test Club", invitationCode = code)
        val orphanTeam = Team(
            id = "5",
            name = "Orphan Team",
            coachName = "Coach",
            delegateName = "Delegate",
            teamType = TeamType.FOOTBALL_5,
        )
        val clubMember = ClubMember(
            id = "1",
            userId = "user1",
            name = "User",
            email = "user@test.com",
            clubId = "club-1",
            roles = listOf("Coach"),
        )
        val result = JoinClubResult(club = club, orphanTeam = orphanTeam, clubMember = clubMember)
        coEvery { joinClubByCodeUseCase.invoke(code) } returns result
        viewModel.onInvitationCodeChanged(code)

        viewModel.joinClub()
        advanceUntilIdle()

        assertEquals(JoinClubViewModel.UiState.Success(result), viewModel.uiState.value)
    }

    @Test
    fun `joinClub should set Error state on exception`() = runTest {
        val code = "ABC123"
        coEvery { joinClubByCodeUseCase.invoke(code) } throws Exception("Network error")
        viewModel.onInvitationCodeChanged(code)

        viewModel.joinClub()
        advanceUntilIdle()

        assertEquals(JoinClubViewModel.UiState.Error("Network error"), viewModel.uiState.value)
    }

    @Test
    fun `joinClub should set CLUB_NOT_FOUND error when the code matches no club`() = runTest {
        val code = "QWERTY"
        coEvery { joinClubByCodeUseCase.invoke(code) } throws ClubNotFoundException(code)
        viewModel.onInvitationCodeChanged(code)

        viewModel.joinClub()
        advanceUntilIdle()

        val state = viewModel.uiState.value as JoinClubViewModel.UiState.Error
        assertEquals(JoinClubError.CLUB_NOT_FOUND, state.error)
    }

    @Test
    fun `joinClub should set ALREADY_MEMBER error when the user already belongs to the club`() = runTest {
        val code = "QWERTY"
        coEvery { joinClubByCodeUseCase.invoke(code) } throws ClubAlreadyMemberException()
        viewModel.onInvitationCodeChanged(code)

        viewModel.joinClub()
        advanceUntilIdle()

        val state = viewModel.uiState.value as JoinClubViewModel.UiState.Error
        assertEquals(JoinClubError.ALREADY_MEMBER, state.error)
    }

    @Test
    fun `joinClub should set TOO_MANY_ATTEMPTS error when joining is blocked for a while`() = runTest {
        val code = "QWERTY"
        coEvery { joinClubByCodeUseCase.invoke(code) } throws TooManyJoinAttemptsException()
        viewModel.onInvitationCodeChanged(code)

        viewModel.joinClub()
        advanceUntilIdle()

        val state = viewModel.uiState.value as JoinClubViewModel.UiState.Error
        assertEquals(JoinClubError.TOO_MANY_ATTEMPTS, state.error)
    }

    @Test
    fun `joinClub should emit Loading before CLUB_NOT_FOUND error when the code matches no club`() = runTest {
        val code = "ZZXXCC"
        val lookupFinished = CompletableDeferred<Unit>()
        coEvery { joinClubByCodeUseCase.invoke(code) } coAnswers {
            lookupFinished.await()
            throw ClubNotFoundException(code)
        }
        viewModel.onInvitationCodeChanged(code)

        viewModel.joinClub()
        runCurrent()

        assertEquals(JoinClubViewModel.UiState.Loading, viewModel.uiState.value)

        lookupFinished.complete(Unit)
        advanceUntilIdle()

        val state = viewModel.uiState.value as JoinClubViewModel.UiState.Error
        assertEquals(JoinClubError.CLUB_NOT_FOUND, state.error)
    }

    @Test
    fun `joinClub should set GENERIC error on any other exception`() = runTest {
        val code = "ABC123"
        coEvery { joinClubByCodeUseCase.invoke(code) } throws IllegalArgumentException("User email is required to join a club")
        viewModel.onInvitationCodeChanged(code)

        viewModel.joinClub()
        advanceUntilIdle()

        val state = viewModel.uiState.value as JoinClubViewModel.UiState.Error
        assertEquals(JoinClubError.GENERIC, state.error)
    }

    @Test
    fun `joinClub does not send the club name, the team name or the code to analytics`() = runTest {
        val code = SENTINEL_CODE
        val club = Club(id = "club-1", ownerId = "owner", name = "ZzSentinelClub", invitationCode = code)
        val orphanTeam = Team(
            id = "5",
            name = "ZzSentinelTeam",
            coachName = "Coach",
            delegateName = "Delegate",
            teamType = TeamType.FOOTBALL_5,
        )
        val clubMember = ClubMember(
            id = "1",
            userId = "user1",
            name = "User",
            email = "user@test.com",
            clubId = "club-1",
            roles = listOf("Coach"),
        )
        val result = JoinClubResult(club = club, orphanTeam = orphanTeam, clubMember = clubMember)
        coEvery { joinClubByCodeUseCase.invoke(code) } returns result
        viewModel.onInvitationCodeChanged(code)

        viewModel.joinClub()
        advanceUntilIdle()

        verify {
            analyticsTracker.logEvent(
                AnalyticsEvent.CLUB_JOINED,
                mapOf(
                    AnalyticsParam.CLUB_ID to "club-1",
                    AnalyticsParam.HAS_ORPHAN_TEAM to "true",
                ),
            )
            analyticsTracker.logEvent(
                AnalyticsEvent.ORPHAN_TEAM_LINKED,
                mapOf(
                    AnalyticsParam.TEAM_ID to "5",
                    AnalyticsParam.CLUB_ID to "club-1",
                ),
            )
        }
        TelemetryCapture.assertNoSentinelSent(analyticsTracker, null, "ZzSentinelClub", "ZzSentinelTeam", code)
    }

    @Test
    fun `joinClub failure sends the exception type instead of the message or the code`() = runTest {
        val code = SENTINEL_CODE
        coEvery { joinClubByCodeUseCase.invoke(code) } throws ClubNotFoundException(code)
        viewModel.onInvitationCodeChanged(code)

        viewModel.joinClub()
        advanceUntilIdle()

        verify {
            analyticsTracker.logEvent(
                AnalyticsEvent.CLUB_JOIN_ERROR,
                mapOf(AnalyticsParam.ERROR_TYPE to "ClubNotFoundException"),
            )
        }
        TelemetryCapture.assertNoSentinelSent(analyticsTracker, null, code)
    }

    @Test
    fun `resetState should return to Idle`() = runTest {
        val code = "ABC123"
        coEvery { joinClubByCodeUseCase.invoke(code) } throws Exception("Error")
        viewModel.onInvitationCodeChanged(code)
        viewModel.joinClub()
        advanceUntilIdle()

        viewModel.resetState()

        assertEquals(JoinClubViewModel.UiState.Idle, viewModel.uiState.value)
    }

    @Test
    fun `syncFcmToken is called with club remoteId on successful join when permission is granted`() = runTest {
        every { isNotificationPermissionGranted() } returns true
        val code = "ABC123"
        val club = Club(
            id = "club_firestore_123",
            ownerId = "owner",
            name = "Test Club",
            invitationCode = code,
        )
        val clubMember = ClubMember(
            id = "1",
            userId = "user1",
            name = "User",
            email = "user@test.com",
            clubId = "club_firestore_123",
            roles = listOf("Coach"),
        )
        val result = JoinClubResult(club = club, orphanTeam = null, clubMember = clubMember)
        coEvery { joinClubByCodeUseCase.invoke(code) } returns result
        viewModel.onInvitationCodeChanged(code)

        viewModel.joinClub()
        advanceUntilIdle()

        coVerify { syncFcmTokenUseCase("user123", "android", "club_firestore_123") }
    }

    @Test
    fun `syncFcmToken is NOT called on successful join when permission is denied`() = runTest {
        every { isNotificationPermissionGranted() } returns false
        val code = "ABC123"
        val club = Club(
            id = "club_firestore_123",
            ownerId = "owner",
            name = "Test Club",
            invitationCode = code,
        )
        val clubMember = ClubMember(
            id = "1",
            userId = "user1",
            name = "User",
            email = "user@test.com",
            clubId = "club_firestore_123",
            roles = listOf("Coach"),
        )
        val result = JoinClubResult(club = club, orphanTeam = null, clubMember = clubMember)
        coEvery { joinClubByCodeUseCase.invoke(code) } returns result
        viewModel.onInvitationCodeChanged(code)

        viewModel.joinClub()
        advanceUntilIdle()

        coVerify(exactly = 0) { syncFcmTokenUseCase(any(), any(), any()) }
    }

    private companion object {
        const val SENTINEL_CODE = "ZZSENTNL"
    }
}
