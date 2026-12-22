package com.jesuslcorominas.teamflowmanager.viewmodel

import com.jesuslcorominas.teamflowmanager.domain.model.Player
import com.jesuslcorominas.teamflowmanager.domain.model.Position
import com.jesuslcorominas.teamflowmanager.domain.analytics.AnalyticsEvent
import com.jesuslcorominas.teamflowmanager.domain.analytics.AnalyticsParam
import com.jesuslcorominas.teamflowmanager.domain.analytics.AnalyticsTracker
import com.jesuslcorominas.teamflowmanager.domain.analytics.CrashReporter
import com.jesuslcorominas.teamflowmanager.domain.usecase.AddPlayerUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.DeletePlayerUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetCaptainPlayerUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPlayersUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetScheduledMatchesUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.RemovePlayerAsCaptainUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.SetPlayerAsCaptainUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.UpdatePlayerUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.UpdateScheduledMatchesCaptainUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@ExperimentalCoroutinesApi
class PlayerViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var getPlayersUseCase: GetPlayersUseCase
    private lateinit var addPlayerUseCase: AddPlayerUseCase
    private lateinit var deletePlayerUseCase: DeletePlayerUseCase
    private lateinit var updatePlayerUseCase: UpdatePlayerUseCase
    private lateinit var getCaptainPlayerUseCase: GetCaptainPlayerUseCase
    private lateinit var updateScheduledMatchesCaptainUseCase: UpdateScheduledMatchesCaptainUseCase
    private lateinit var setPlayerAsCaptainUseCase: SetPlayerAsCaptainUseCase
    private lateinit var removePlayerAsCaptainUseCase: RemovePlayerAsCaptainUseCase
    private lateinit var getScheduledMatchesUseCase: GetScheduledMatchesUseCase
    private lateinit var analyticsTracker: AnalyticsTracker
    private lateinit var crashReporter: CrashReporter
    private lateinit var viewModel: PlayerViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        getPlayersUseCase = mockk()
        addPlayerUseCase = mockk(relaxed = true)
        deletePlayerUseCase = mockk()
        updatePlayerUseCase = mockk()
        getCaptainPlayerUseCase = mockk()
        updateScheduledMatchesCaptainUseCase = mockk(relaxed = true)
        setPlayerAsCaptainUseCase = mockk(relaxed = true)
        removePlayerAsCaptainUseCase = mockk(relaxed = true)
        getScheduledMatchesUseCase = mockk()
        analyticsTracker = mockk(relaxed = true)
        crashReporter = mockk(relaxed = true)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel() = PlayerViewModel(
        getPlayersUseCase = getPlayersUseCase,
        addPlayerUseCase = addPlayerUseCase,
        updatePlayerUseCase = updatePlayerUseCase,
        deletePlayerUseCase = deletePlayerUseCase,
        getCaptainPlayerUseCase = getCaptainPlayerUseCase,
        updateScheduledMatchesCaptainUseCase = updateScheduledMatchesCaptainUseCase,
        setPlayerAsCaptainUseCase = setPlayerAsCaptainUseCase,
        removePlayerAsCaptainUseCase = removePlayerAsCaptainUseCase,
        getScheduledMatchesUseCase = getScheduledMatchesUseCase,
        analyticsTracker = analyticsTracker,
        crashReporter = crashReporter,
    )

    @Test
    fun `initial state should be Loading`() {
        // Given
        every { getPlayersUseCase.invoke() } returns flowOf(emptyList())

        // When
        viewModel = createViewModel()

        // Then
        assertEquals(PlayerUiState.Loading, viewModel.uiState.value)
    }

    @Test
    fun `uiState should be Success when players are loaded`() = runTest(testDispatcher) {
        // Given
        val players = listOf(
            Player("1", "John", "Doe", 10, listOf(Position.Forward), teamId = "1", isCaptain = false),
            Player("2", "Jane", "Smith", 8, listOf(Position.Midfielder), teamId = "1", isCaptain = false),
        )
        every { getPlayersUseCase.invoke() } returns flowOf(players)

        // When
        viewModel = createViewModel()
        advanceUntilIdle()

        // Then
        val state = viewModel.uiState.value
        assertEquals(PlayerUiState.Success(players), state)
    }

    @Test
    fun `uiState should be Empty when no players exist`() = runTest(testDispatcher) {
        // Given
        every { getPlayersUseCase.invoke() } returns flowOf(emptyList())

        // When
        viewModel = createViewModel()
        advanceUntilIdle()

        // Then
        assertEquals(PlayerUiState.Empty, viewModel.uiState.value)
    }

    @Test
    fun `addPlayer should call addPlayerUseCase`() = runTest(testDispatcher) {
        // Given
        val player = Player(
            id = "",
            firstName = "John",
            lastName = "Doe",
            number = 2,
            positions = listOf(Position.Forward),
            teamId = "1",
            isCaptain = false,
        )
        every { getPlayersUseCase.invoke() } returns flowOf(emptyList())
        coEvery { getCaptainPlayerUseCase.invoke() } returns null
        viewModel = createViewModel()

        // When
        viewModel.addPlayer(player)
        advanceUntilIdle()

        // Then
        coVerify { addPlayerUseCase.invoke(player) }
    }

    @Test
    fun `showDeleteConfirmation should update deleteConfirmationState`() = runTest(testDispatcher) {
        // Given
        val player = Player("1", "John", "Doe", 10, listOf(Position.Forward), teamId = "1", isCaptain = false)
        every { getPlayersUseCase.invoke() } returns flowOf(emptyList())
        viewModel = createViewModel()

        // When
        viewModel.showDeleteConfirmation(player)

        // Then
        assertEquals(DeleteConfirmationState.Confirming(player), viewModel.deleteConfirmationState.value)
    }

    @Test
    fun `dismissDeleteConfirmation should reset deleteConfirmationState`() = runTest(testDispatcher) {
        // Given
        val player = Player("1", "John", "Doe", 10, listOf(Position.Forward), teamId = "1", isCaptain = false)
        every { getPlayersUseCase.invoke() } returns flowOf(emptyList())
        viewModel = createViewModel()
        viewModel.showDeleteConfirmation(player)

        // When
        viewModel.dismissDeleteConfirmation()

        // Then
        assertEquals(DeleteConfirmationState.None, viewModel.deleteConfirmationState.value)
    }

    @Test
    fun `deletePlayer should call deletePlayerUseCase and reset confirmation state`() = runTest(testDispatcher) {
        // Given
        val playerId = "1"
        every { getPlayersUseCase.invoke() } returns flowOf(emptyList())
        coEvery { deletePlayerUseCase(playerId) } just runs
        viewModel = createViewModel()

        // When
        viewModel.deletePlayer(playerId)
        advanceUntilIdle()

        // Then
        coVerify { deletePlayerUseCase.invoke(playerId) }
        assertEquals(DeleteConfirmationState.None, viewModel.deleteConfirmationState.value)
    }

    @Test
    fun `updatePlayer should call updatePlayerUseCase`() = runTest(testDispatcher) {
        // Given
        val player = Player(
            id = "1",
            firstName = "John",
            lastName = "Doe",
            number = 2,
            positions = listOf(Position.Forward),
            teamId = "1",
            isCaptain = false,
        )
        every { getPlayersUseCase.invoke() } returns flowOf(emptyList())
        coEvery { getCaptainPlayerUseCase.invoke() } returns null
        coEvery { updatePlayerUseCase.invoke(player) } just runs
        viewModel = createViewModel()
        advanceUntilIdle()

        // When
        viewModel.updatePlayer(player)
        advanceUntilIdle()

        // Then
        coVerify { updatePlayerUseCase.invoke(player) }
    }

    @Test
    fun `addPlayer should not send the player names to analytics or crash logs`() = runTest(testDispatcher) {
        // Given
        val player = sentinelPlayer(id = "")
        every { getPlayersUseCase.invoke() } returns flowOf(emptyList())
        coEvery { getCaptainPlayerUseCase.invoke() } returns null
        viewModel = createViewModel()

        // When
        viewModel.addPlayer(player)
        advanceUntilIdle()

        // Then
        verify {
            analyticsTracker.logEvent(
                AnalyticsEvent.PLAYER_CREATED,
                mapOf(
                    AnalyticsParam.PLAYER_NUMBER to "7",
                    AnalyticsParam.PLAYER_POSITION to Position.Forward.toString(),
                ),
            )
        }
        TelemetryCapture.assertNoSentinelSent(analyticsTracker, crashReporter, *PLAYER_SENTINELS)
    }

    @Test
    fun `updatePlayer should not send the player names to analytics or crash logs`() = runTest(testDispatcher) {
        // Given
        val player = sentinelPlayer(id = "1")
        every { getPlayersUseCase.invoke() } returns flowOf(emptyList())
        coEvery { getCaptainPlayerUseCase.invoke() } returns null
        coEvery { updatePlayerUseCase.invoke(player) } just runs
        viewModel = createViewModel()
        advanceUntilIdle()

        // When
        viewModel.updatePlayer(player)
        advanceUntilIdle()

        // Then
        verify { analyticsTracker.logEvent(AnalyticsEvent.PLAYER_UPDATED, any()) }
        TelemetryCapture.assertNoSentinelSent(analyticsTracker, crashReporter, *PLAYER_SENTINELS)
    }

    private fun sentinelPlayer(id: String) = Player(
        id = id,
        firstName = "ZzSentinelFirst",
        lastName = "ZzSentinelLast",
        number = 7,
        positions = listOf(Position.Forward),
        teamId = "1",
        isCaptain = false,
        jerseyName = "ZzSentinelJersey",
    )

    private companion object {
        val PLAYER_SENTINELS = arrayOf("ZzSentinelFirst", "ZzSentinelLast", "ZzSentinelJersey")
    }
}
