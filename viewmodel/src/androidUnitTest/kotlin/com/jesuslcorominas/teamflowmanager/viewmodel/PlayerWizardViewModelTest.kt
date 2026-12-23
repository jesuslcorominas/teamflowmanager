package com.jesuslcorominas.teamflowmanager.viewmodel

import com.jesuslcorominas.teamflowmanager.domain.analytics.AnalyticsEvent
import com.jesuslcorominas.teamflowmanager.domain.analytics.AnalyticsParam
import com.jesuslcorominas.teamflowmanager.domain.analytics.AnalyticsTracker
import com.jesuslcorominas.teamflowmanager.domain.analytics.CrashReporter
import com.jesuslcorominas.teamflowmanager.domain.model.Match
import com.jesuslcorominas.teamflowmanager.domain.model.InvalidPlayerNumberException
import com.jesuslcorominas.teamflowmanager.domain.model.Player
import com.jesuslcorominas.teamflowmanager.domain.model.PlayerNumberError
import com.jesuslcorominas.teamflowmanager.domain.model.Position
import com.jesuslcorominas.teamflowmanager.domain.usecase.AddPlayerUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetCaptainPlayerUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPlayerByIdUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetScheduledMatchesUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.RemovePlayerAsCaptainUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.SetPlayerAsCaptainUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.UpdatePlayerUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.UpdateScheduledMatchesCaptainUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.ValidatePlayerNumberUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerWizardViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var getPlayerByIdUseCase: GetPlayerByIdUseCase
    private lateinit var addPlayerUseCase: AddPlayerUseCase
    private lateinit var updatePlayerUseCase: UpdatePlayerUseCase
    private lateinit var getCaptainPlayerUseCase: GetCaptainPlayerUseCase
    private lateinit var updateScheduledMatchesCaptainUseCase: UpdateScheduledMatchesCaptainUseCase
    private lateinit var setPlayerAsCaptainUseCase: SetPlayerAsCaptainUseCase
    private lateinit var removePlayerAsCaptainUseCase: RemovePlayerAsCaptainUseCase
    private lateinit var getScheduledMatchesUseCase: GetScheduledMatchesUseCase
    private lateinit var validatePlayerNumberUseCase: ValidatePlayerNumberUseCase
    private lateinit var analyticsTracker: AnalyticsTracker
    private lateinit var crashReporter: CrashReporter

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        getPlayerByIdUseCase = mockk()
        addPlayerUseCase = mockk(relaxed = true)
        updatePlayerUseCase = mockk(relaxed = true)
        getCaptainPlayerUseCase = mockk()
        updateScheduledMatchesCaptainUseCase = mockk(relaxed = true)
        setPlayerAsCaptainUseCase = mockk(relaxed = true)
        removePlayerAsCaptainUseCase = mockk(relaxed = true)
        getScheduledMatchesUseCase = mockk()
        validatePlayerNumberUseCase = mockk()
        coEvery { validatePlayerNumberUseCase(any(), any()) } returns null
        analyticsTracker = mockk(relaxed = true)
        crashReporter = mockk(relaxed = true)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModelForCreate() = PlayerWizardViewModel(
        playerId = "",
        getPlayerByIdUseCase = getPlayerByIdUseCase,
        addPlayerUseCase = addPlayerUseCase,
        updatePlayerUseCase = updatePlayerUseCase,
        getCaptainPlayerUseCase = getCaptainPlayerUseCase,
        updateScheduledMatchesCaptainUseCase = updateScheduledMatchesCaptainUseCase,
        setPlayerAsCaptainUseCase = setPlayerAsCaptainUseCase,
        removePlayerAsCaptainUseCase = removePlayerAsCaptainUseCase,
        getScheduledMatchesUseCase = getScheduledMatchesUseCase,
        validatePlayerNumberUseCase = validatePlayerNumberUseCase,
        analyticsTracker = analyticsTracker,
        crashReporter = crashReporter,
    )

    private fun createViewModelForEdit(playerId: String) = PlayerWizardViewModel(
        playerId = playerId,
        getPlayerByIdUseCase = getPlayerByIdUseCase,
        addPlayerUseCase = addPlayerUseCase,
        updatePlayerUseCase = updatePlayerUseCase,
        getCaptainPlayerUseCase = getCaptainPlayerUseCase,
        updateScheduledMatchesCaptainUseCase = updateScheduledMatchesCaptainUseCase,
        setPlayerAsCaptainUseCase = setPlayerAsCaptainUseCase,
        removePlayerAsCaptainUseCase = removePlayerAsCaptainUseCase,
        getScheduledMatchesUseCase = getScheduledMatchesUseCase,
        validatePlayerNumberUseCase = validatePlayerNumberUseCase,
        analyticsTracker = analyticsTracker,
        crashReporter = crashReporter,
    )

    private fun makePlayer(
        id: String = "1",
        firstName: String = "John",
        lastName: String = "Doe",
        number: Int = 10,
        isCaptain: Boolean = false,
        jerseyName: String = "",
    ) = Player(
        id = id,
        firstName = firstName,
        lastName = lastName,
        number = number,
        positions = listOf(Position.Forward),
        teamId = "1",
        isCaptain = isCaptain,
        jerseyName = jerseyName,
    )

    // --- Initialization tests ---

    @Test
    fun `initial state should be Ready for new player (create mode)`() = runTest(testDispatcher) {
        // When
        val viewModel = createViewModelForCreate()
        advanceUntilIdle()

        // Then
        assertEquals(PlayerWizardUiState.Ready, viewModel.uiState.value)
        assertFalse(viewModel.isEditMode())
    }

    @Test
    fun `initial state should be Ready for existing player (edit mode)`() = runTest(testDispatcher) {
        // Given
        val player = makePlayer(id = "5")
        coEvery { getPlayerByIdUseCase.invoke("5") } returns player

        // When
        val viewModel = createViewModelForEdit("5")
        advanceUntilIdle()

        // Then
        assertEquals(PlayerWizardUiState.Ready, viewModel.uiState.value)
        assertTrue(viewModel.isEditMode())
        assertEquals("John", viewModel.getFirstName())
        assertEquals("Doe", viewModel.getLastName())
        assertEquals("10", viewModel.getNumber())
    }

    @Test
    fun `initial state should be Error when player not found`() = runTest(testDispatcher) {
        // Given
        coEvery { getPlayerByIdUseCase.invoke("99") } returns null

        // When
        val viewModel = createViewModelForEdit("99")
        advanceUntilIdle()

        // Then
        val state = viewModel.uiState.value
        assert(state is PlayerWizardUiState.Error)
        assertEquals("Player not found", (state as PlayerWizardUiState.Error).message)
    }

    // --- Player data management ---

    @Test
    fun `setPlayerData should update player data fields`() {
        // When
        val viewModel = createViewModelForCreate()
        viewModel.setPlayerData("Alice", "Smith", "Ali", "7", true)

        // Then
        assertEquals("Alice", viewModel.getFirstName())
        assertEquals("Smith", viewModel.getLastName())
        assertEquals("Ali", viewModel.getJerseyName())
        assertEquals("7", viewModel.getNumber())
        assertTrue(viewModel.getIsCaptain())
    }

    @Test
    fun `setPositions should update selected positions`() {
        // When
        val viewModel = createViewModelForCreate()
        val positions = listOf(Position.Goalkeeper, Position.Defender)
        viewModel.setPositions(positions)

        // Then
        assertEquals(positions, viewModel.getSelectedPositions())
    }

    // --- Shirt name ---

    @Test
    fun `the shirt name starts empty for a new player`() {
        assertEquals("", createViewModelForCreate().getJerseyName())
    }

    @Test
    fun `the stored shirt name is loaded when editing`() = runTest(testDispatcher) {
        coEvery { getPlayerByIdUseCase.invoke("5") } returns makePlayer(id = "5", jerseyName = "Jonny")

        val viewModel = createViewModelForEdit("5")
        advanceUntilIdle()

        assertEquals("Jonny", viewModel.getJerseyName())
        assertFalse(viewModel.hasUnsavedChanges())
    }

    @Test
    fun `a player without shirt name gets the first name and that is not a change`() = runTest(testDispatcher) {
        coEvery { getPlayerByIdUseCase.invoke("5") } returns makePlayer(id = "5")

        val viewModel = createViewModelForEdit("5")
        advanceUntilIdle()

        assertEquals("John", viewModel.getJerseyName())
        assertFalse(viewModel.hasUnsavedChanges())
    }

    @Test
    fun `changing only the shirt name is an unsaved change`() = runTest(testDispatcher) {
        coEvery { getPlayerByIdUseCase.invoke("5") } returns makePlayer(id = "5")
        val viewModel = createViewModelForEdit("5")
        advanceUntilIdle()

        viewModel.setPlayerData("John", "Doe", "Jonny", "10", false)

        assertTrue(viewModel.hasUnsavedChanges())
    }

    @Test
    fun `saving a player without shirt name untouched stores the suggested one`() = runTest(testDispatcher) {
        coEvery { getPlayerByIdUseCase.invoke("5") } returns makePlayer(id = "5")
        coEvery { getCaptainPlayerUseCase.invoke() } returns null
        val viewModel = createViewModelForEdit("5")
        advanceUntilIdle()

        viewModel.savePlayer { }
        advanceUntilIdle()

        coVerify(exactly = 1) { updatePlayerUseCase.invoke(match { it.jerseyName == "John" }) }
    }

    @Test
    fun `the shirt name of a new player is saved`() = runTest(testDispatcher) {
        coEvery { getCaptainPlayerUseCase.invoke() } returns null
        val viewModel = createViewModelForCreate()

        viewModel.setPlayerData("John", "Doe", "Jonny", "10", false)
        viewModel.savePlayer { }
        advanceUntilIdle()

        coVerify(exactly = 1) { addPlayerUseCase.invoke(match { it.jerseyName == "Jonny" }) }
    }

    // --- Change detection ---

    @Test
    fun `hasUnsavedChanges should return false initially for create mode`() {
        // When
        val viewModel = createViewModelForCreate()

        // Then
        assertFalse(viewModel.hasUnsavedChanges())
    }

    @Test
    fun `hasUnsavedChanges should return true when first name changes`() {
        // Given
        val viewModel = createViewModelForCreate()

        // When
        viewModel.setPlayerData("Alice", "", "Alice", "", false)

        // Then
        assertTrue(viewModel.hasUnsavedChanges())
    }

    // --- Navigation / dialog ---

    @Test
    fun `requestBack without changes should call onNavigateBack`() {
        // Given
        val viewModel = createViewModelForCreate()
        var navigatedBack = false

        // When
        viewModel.requestBack { navigatedBack = true }

        // Then
        assertTrue(navigatedBack)
        assertFalse(viewModel.showExitDialog.value)
    }

    @Test
    fun `requestBack with unsaved changes should show exit dialog`() {
        // Given
        val viewModel = createViewModelForCreate()
        viewModel.setPlayerData("Alice", "", "Alice", "", false)
        var navigatedBack = false

        // When
        viewModel.requestBack { navigatedBack = true }

        // Then
        assertFalse(navigatedBack)
        assertTrue(viewModel.showExitDialog.value)
    }

    @Test
    fun `requestBack with pending step changes shows exit dialog in create mode`() {
        // Given
        val viewModel = createViewModelForCreate()
        var navigatedBack = false

        // When
        viewModel.requestBack(onNavigateBack = { navigatedBack = true }, hasPendingStepChanges = true)

        // Then
        assertFalse(navigatedBack)
        assertTrue(viewModel.showExitDialog.value)
    }

    @Test
    fun `requestBack with pending step changes shows exit dialog in edit mode`() = runTest(testDispatcher) {
        // Given
        coEvery { getPlayerByIdUseCase.invoke("5") } returns makePlayer(id = "5")
        val viewModel = createViewModelForEdit("5")
        advanceUntilIdle()
        var navigatedBack = false

        // When
        viewModel.requestBack(onNavigateBack = { navigatedBack = true }, hasPendingStepChanges = true)

        // Then
        assertFalse(navigatedBack)
        assertTrue(viewModel.showExitDialog.value)
    }

    @Test
    fun `requestBack without pending step changes navigates back when nothing changed`() = runTest(testDispatcher) {
        // Given
        coEvery { getPlayerByIdUseCase.invoke("5") } returns makePlayer(id = "5")
        val viewModel = createViewModelForEdit("5")
        advanceUntilIdle()
        var navigatedBack = false

        // When
        viewModel.requestBack(onNavigateBack = { navigatedBack = true }, hasPendingStepChanges = false)

        // Then
        assertTrue(navigatedBack)
        assertFalse(viewModel.showExitDialog.value)
    }

    @Test
    fun `dismissExitDialog should hide the dialog`() {
        // Given
        val viewModel = createViewModelForCreate()
        viewModel.setPlayerData("Alice", "", "Alice", "", false)
        viewModel.requestBack { }

        // When
        viewModel.dismissExitDialog()

        // Then
        assertFalse(viewModel.showExitDialog.value)
    }

    @Test
    fun `discardChanges should hide dialog and navigate back`() {
        // Given
        val viewModel = createViewModelForCreate()
        viewModel.setPlayerData("Alice", "", "Alice", "", false)
        viewModel.requestBack { }
        var navigatedBack = false

        // When
        viewModel.discardChanges { navigatedBack = true }

        // Then
        assertTrue(navigatedBack)
        assertFalse(viewModel.showExitDialog.value)
    }

    // --- Step navigation ---

    @Test
    fun `goToNextStep should advance from PLAYER_DATA to POSITIONS`() = runTest(testDispatcher) {
        // Given
        val viewModel = createViewModelForCreate()
        viewModel.setPlayerData("John", "Doe", "John", "10", false)
        assertEquals(PlayerWizardStep.PLAYER_DATA, viewModel.currentStep.value)

        // When
        viewModel.goToNextStep()
        advanceUntilIdle()

        // Then
        assertEquals(PlayerWizardStep.POSITIONS, viewModel.currentStep.value)
        assertNull(viewModel.numberError.value)
        coVerify { validatePlayerNumberUseCase("", 10) }
    }

    @Test
    fun `goToNextStep should stay on PLAYER_DATA when the number is already taken`() = runTest(testDispatcher) {
        // Given
        coEvery { validatePlayerNumberUseCase("", 7) } returns PlayerNumberError.ALREADY_TAKEN
        val viewModel = createViewModelForCreate()
        viewModel.setPlayerData("John", "Doe", "John", "7", false)

        // When
        viewModel.goToNextStep()
        advanceUntilIdle()

        // Then
        assertEquals(PlayerWizardStep.PLAYER_DATA, viewModel.currentStep.value)
        assertEquals(PlayerNumberError.ALREADY_TAKEN, viewModel.numberError.value)
    }

    @Test
    fun `goToNextStep should stay on PLAYER_DATA when the number is out of range`() = runTest(testDispatcher) {
        // Given
        coEvery { validatePlayerNumberUseCase("", 0) } returns PlayerNumberError.OUT_OF_RANGE
        val viewModel = createViewModelForCreate()
        viewModel.setPlayerData("John", "Doe", "John", "00", false)

        // When
        viewModel.goToNextStep()
        advanceUntilIdle()

        // Then
        assertEquals(PlayerWizardStep.PLAYER_DATA, viewModel.currentStep.value)
        assertEquals(PlayerNumberError.OUT_OF_RANGE, viewModel.numberError.value)
    }

    @Test
    fun `goToNextStep should validate the number against the edited player`() = runTest(testDispatcher) {
        // Given
        coEvery { getPlayerByIdUseCase.invoke("5") } returns makePlayer(id = "5", number = 100)
        val viewModel = createViewModelForEdit("5")
        advanceUntilIdle()

        // When
        viewModel.goToNextStep()
        advanceUntilIdle()

        // Then
        coVerify { validatePlayerNumberUseCase("5", 100) }
        assertEquals(PlayerWizardStep.POSITIONS, viewModel.currentStep.value)
    }

    @Test
    fun `clearNumberError should remove the number error`() = runTest(testDispatcher) {
        // Given
        coEvery { validatePlayerNumberUseCase("", 7) } returns PlayerNumberError.ALREADY_TAKEN
        val viewModel = createViewModelForCreate()
        viewModel.setPlayerData("John", "Doe", "John", "7", false)
        viewModel.goToNextStep()
        advanceUntilIdle()

        // When
        viewModel.clearNumberError()

        // Then
        assertNull(viewModel.numberError.value)
    }

    @Test
    fun `goToNextStep should report the check in progress and ignore repeated taps`() = runTest(testDispatcher) {
        // Given
        val pending = CompletableDeferred<PlayerNumberError?>()
        coEvery { validatePlayerNumberUseCase("", 10) } coAnswers { pending.await() }
        val viewModel = createViewModelForCreate()
        viewModel.setPlayerData("John", "Doe", "John", "10", false)

        // When
        viewModel.goToNextStep()
        viewModel.goToNextStep()
        advanceUntilIdle()

        // Then
        assertTrue(viewModel.isValidatingNumber.value)
        assertEquals(PlayerWizardStep.PLAYER_DATA, viewModel.currentStep.value)

        // When
        pending.complete(null)
        advanceUntilIdle()

        // Then
        assertFalse(viewModel.isValidatingNumber.value)
        assertEquals(PlayerWizardStep.POSITIONS, viewModel.currentStep.value)
        coVerify(exactly = 1) { validatePlayerNumberUseCase("", 10) }
    }

    @Test
    fun `editing the number during the check drops the stale result`() = runTest(testDispatcher) {
        // Given
        val pending = CompletableDeferred<PlayerNumberError?>()
        coEvery { validatePlayerNumberUseCase("", 7) } coAnswers { pending.await() }
        val viewModel = createViewModelForCreate()
        viewModel.setPlayerData("John", "Doe", "John", "7", false)
        viewModel.goToNextStep()
        advanceUntilIdle()

        // When
        viewModel.clearNumberError()
        pending.complete(PlayerNumberError.ALREADY_TAKEN)
        advanceUntilIdle()

        // Then
        assertFalse(viewModel.isValidatingNumber.value)
        assertNull(viewModel.numberError.value)
        assertEquals(PlayerWizardStep.PLAYER_DATA, viewModel.currentStep.value)
    }

    @Test
    fun `goToPreviousStep should go back from POSITIONS to PLAYER_DATA`() = runTest(testDispatcher) {
        // Given
        val viewModel = createViewModelForCreate()
        viewModel.setPlayerData("John", "Doe", "John", "10", false)
        viewModel.goToNextStep()
        advanceUntilIdle()
        assertEquals(PlayerWizardStep.POSITIONS, viewModel.currentStep.value)

        // When
        viewModel.goToPreviousStep()

        // Then
        assertEquals(PlayerWizardStep.PLAYER_DATA, viewModel.currentStep.value)
    }

    @Test
    fun `goToPreviousStep should stay on PLAYER_DATA when already on first step`() {
        // Given
        val viewModel = createViewModelForCreate()
        assertEquals(PlayerWizardStep.PLAYER_DATA, viewModel.currentStep.value)

        // When
        viewModel.goToPreviousStep()

        // Then
        assertEquals(PlayerWizardStep.PLAYER_DATA, viewModel.currentStep.value)
    }

    // --- Save player ---

    @Test
    fun `savePlayer should add new player when no captain conflict`() = runTest(testDispatcher) {
        // Given
        coEvery { getCaptainPlayerUseCase.invoke() } returns null
        val viewModel = createViewModelForCreate()
        viewModel.setPlayerData("John", "Doe", "John", "10", false)
        viewModel.setPositions(listOf(Position.Forward))
        var saved = false

        // When
        viewModel.savePlayer { saved = true }
        advanceUntilIdle()

        // Then
        assertTrue(saved)
        coVerify { addPlayerUseCase.invoke(any()) }
    }

    @Test
    fun `savePlayer should return to PLAYER_DATA with the error when the number is rejected`() =
        runTest(testDispatcher) {
            // Given
            coEvery { getCaptainPlayerUseCase.invoke() } returns null
            coEvery { addPlayerUseCase.invoke(any()) } throws
                InvalidPlayerNumberException(PlayerNumberError.ALREADY_TAKEN)
            val viewModel = createViewModelForCreate()
            viewModel.setPlayerData("John", "Doe", "John", "7", false)
            viewModel.goToNextStep()
            advanceUntilIdle()
            var saved = false

            // When
            viewModel.savePlayer { saved = true }
            advanceUntilIdle()

            // Then
            assertFalse(saved)
            assertEquals(PlayerWizardStep.PLAYER_DATA, viewModel.currentStep.value)
            assertEquals(PlayerNumberError.ALREADY_TAKEN, viewModel.numberError.value)
        }

    @Test
    fun `savePlayer should show a save error instead of crashing when saving fails`() =
        runTest(testDispatcher) {
            // Given
            coEvery { getCaptainPlayerUseCase.invoke() } returns null
            coEvery { addPlayerUseCase.invoke(any()) } throws IllegalStateException("offline")
            val viewModel = createViewModelForCreate()
            viewModel.setPlayerData("John", "Doe", "John", "10", false)
            var saved = false

            // When
            viewModel.savePlayer { saved = true }
            advanceUntilIdle()

            // Then
            assertFalse(saved)
            assertTrue(viewModel.saveFailed.value)

            // When
            viewModel.dismissSaveError()

            // Then
            assertFalse(viewModel.saveFailed.value)
        }

    @Test
    fun `confirmCaptainChange should not move scheduled matches to a captain whose save was rejected`() =
        runTest(testDispatcher) {
            // Given
            val existingCaptain = makePlayer(id = "2", isCaptain = true)
            coEvery { getCaptainPlayerUseCase.invoke() } returns existingCaptain
            coEvery { getScheduledMatchesUseCase.invoke() } returns listOf(mockk<Match>())
            coEvery { addPlayerUseCase.invoke(any()) } throws
                InvalidPlayerNumberException(PlayerNumberError.ALREADY_TAKEN)
            val viewModel = createViewModelForCreate()
            viewModel.setPlayerData("Alice", "Smith", "Alice", "7", true)
            viewModel.savePlayer { }
            advanceUntilIdle()
            var saved = false

            // When
            viewModel.confirmCaptainChange(keepInMatches = true) { saved = true }
            advanceUntilIdle()

            // Then
            assertFalse(saved)
            coVerify(exactly = 0) { updateScheduledMatchesCaptainUseCase.invoke(any()) }
            coVerify(exactly = 0) { setPlayerAsCaptainUseCase.invoke(any()) }
            assertEquals(PlayerNumberError.ALREADY_TAKEN, viewModel.numberError.value)
            assertEquals(PlayerWizardStep.PLAYER_DATA, viewModel.currentStep.value)
        }

    @Test
    fun `confirmCaptainChange should move scheduled matches once the captain is saved`() =
        runTest(testDispatcher) {
            // Given
            val existingCaptain = makePlayer(id = "2", isCaptain = true)
            coEvery { getCaptainPlayerUseCase.invoke() } returns existingCaptain
            coEvery { getScheduledMatchesUseCase.invoke() } returns listOf(mockk<Match>())
            val viewModel = createViewModelForCreate()
            viewModel.setPlayerData("Alice", "Smith", "Alice", "7", true)
            viewModel.savePlayer { }
            advanceUntilIdle()
            var saved = false

            // When
            viewModel.confirmCaptainChange(keepInMatches = true) { saved = true }
            advanceUntilIdle()

            // Then
            assertTrue(saved)
            coVerify { updateScheduledMatchesCaptainUseCase.invoke("") }
        }

    @Test
    fun `savePlayer should update existing player when in edit mode`() = runTest(testDispatcher) {
        // Given
        val player = makePlayer(id = "5", firstName = "John")
        coEvery { getPlayerByIdUseCase.invoke("5") } returns player
        coEvery { getCaptainPlayerUseCase.invoke() } returns null
        val viewModel = createViewModelForEdit("5")
        advanceUntilIdle()
        var saved = false

        // When
        viewModel.savePlayer { saved = true }
        advanceUntilIdle()

        // Then
        assertTrue(saved)
        coVerify { updatePlayerUseCase.invoke(any()) }
    }

    @Test
    fun `savePlayer should show ConfirmReplace when setting new captain and one already exists`() =
        runTest(testDispatcher) {
            // Given
            val existingCaptain = makePlayer(id = "2", isCaptain = true)
            coEvery { getCaptainPlayerUseCase.invoke() } returns existingCaptain
            coEvery { getScheduledMatchesUseCase.invoke() } returns emptyList()
            val viewModel = createViewModelForCreate()
            viewModel.setPlayerData("Alice", "Smith", "Alice", "7", true)
            viewModel.setPositions(listOf(Position.Forward))

            // When
            viewModel.savePlayer { }
            advanceUntilIdle()

            // Then
            val state = viewModel.captainConfirmationState.value
            assert(state is CaptainConfirmationState.ConfirmReplace)
        }

    @Test
    fun `savePlayer should show ConfirmReplaceWithMatches when captain exists and matches scheduled`() =
        runTest(testDispatcher) {
            // Given
            val existingCaptain = makePlayer(id = "2", isCaptain = true)
            val scheduledMatch = mockk<Match>()
            coEvery { getCaptainPlayerUseCase.invoke() } returns existingCaptain
            coEvery { getScheduledMatchesUseCase.invoke() } returns listOf(scheduledMatch)
            val viewModel = createViewModelForCreate()
            viewModel.setPlayerData("Alice", "Smith", "Alice", "7", true)
            viewModel.setPositions(listOf(Position.Forward))

            // When
            viewModel.savePlayer { }
            advanceUntilIdle()

            // Then
            val state = viewModel.captainConfirmationState.value
            assert(state is CaptainConfirmationState.ConfirmReplaceWithMatches)
            assertEquals(1, (state as CaptainConfirmationState.ConfirmReplaceWithMatches).matchCount)
        }

    @Test
    fun `savePlayer should show ConfirmRemove when removing captain from player with no matches`() =
        runTest(testDispatcher) {
            // Given
            val player = makePlayer(id = "5", isCaptain = true)
            coEvery { getPlayerByIdUseCase.invoke("5") } returns player
            coEvery { getCaptainPlayerUseCase.invoke() } returns player
            coEvery { getScheduledMatchesUseCase.invoke() } returns emptyList()
            val viewModel = createViewModelForEdit("5")
            advanceUntilIdle()
            viewModel.setPlayerData("John", "Doe", "John", "10", false)

            // When
            viewModel.savePlayer { }
            advanceUntilIdle()

            // Then
            val state = viewModel.captainConfirmationState.value
            assert(state is CaptainConfirmationState.ConfirmRemove)
        }

    @Test
    fun `confirmCaptainChange for ConfirmReplace should save player directly`() =
        runTest(testDispatcher) {
            // Given
            val existingCaptain = makePlayer(id = "2", isCaptain = true)
            coEvery { getCaptainPlayerUseCase.invoke() } returns existingCaptain
            coEvery { getScheduledMatchesUseCase.invoke() } returns emptyList()
            val viewModel = createViewModelForCreate()
            viewModel.setPlayerData("Alice", "Smith", "Alice", "7", true)
            viewModel.setPositions(listOf(Position.Forward))
            viewModel.savePlayer { }
            advanceUntilIdle()
            var saved = false

            // When
            viewModel.confirmCaptainChange(keepInMatches = false) { saved = true }
            advanceUntilIdle()

            // Then
            assertTrue(saved)
            assertEquals(CaptainConfirmationState.None, viewModel.captainConfirmationState.value)
        }

    @Test
    fun `cancelCaptainChange should reset captainConfirmationState to None`() =
        runTest(testDispatcher) {
            // Given
            val existingCaptain = makePlayer(id = "2", isCaptain = true)
            coEvery { getCaptainPlayerUseCase.invoke() } returns existingCaptain
            coEvery { getScheduledMatchesUseCase.invoke() } returns emptyList()
            val viewModel = createViewModelForCreate()
            viewModel.setPlayerData("Alice", "Smith", "Alice", "7", true)
            viewModel.setPositions(listOf(Position.Forward))
            viewModel.savePlayer { }
            advanceUntilIdle()

            // When
            viewModel.cancelCaptainChange()

            // Then
            assertEquals(CaptainConfirmationState.None, viewModel.captainConfirmationState.value)
        }

    @Test
    fun `savePlayer should call setPlayerAsCaptainUseCase when player is captain`() =
        runTest(testDispatcher) {
            // Given
            coEvery { getCaptainPlayerUseCase.invoke() } returns null
            val viewModel = createViewModelForCreate()
            viewModel.setPlayerData("Alice", "Smith", "Alice", "7", true)
            viewModel.setPositions(listOf(Position.Forward))

            // When
            viewModel.savePlayer { }
            advanceUntilIdle()

            // Then
            coVerify { setPlayerAsCaptainUseCase.invoke(any()) }
        }

    @Test
    fun `savePlayer should call removePlayerAsCaptainUseCase when player was captain and is no longer`() =
        runTest(testDispatcher) {
            // Given - edit mode, player was captain, now setting isCaptain=false
            val player = makePlayer(id = "5", isCaptain = false)
            coEvery { getPlayerByIdUseCase.invoke("5") } returns player
            val captain = makePlayer(id = "5", isCaptain = true)
            coEvery { getCaptainPlayerUseCase.invoke() } returns captain
            val viewModel = createViewModelForEdit("5")
            advanceUntilIdle()
            // Player loaded with isCaptain=false, current captain is id=5
            // So player.id == captain.id, and !player.isCaptain — should call confirmRemove or directly remove

            // Since isCaptain=false and the loaded player.isCaptain is also false:
            // The ConfirmRemove flow only triggers when !player.isCaptain && currentCaptain.id == player.id
            // Since player.isCaptain is false (from loaded player data), this check applies
            coEvery { getScheduledMatchesUseCase.invoke() } returns emptyList()

            var saved = false
            viewModel.savePlayer { saved = true }
            advanceUntilIdle()

            // confirmRemove is shown
            viewModel.confirmCaptainChange(keepInMatches = false) { saved = true }
            advanceUntilIdle()

            assertTrue(saved)
            coVerify { removePlayerAsCaptainUseCase.invoke(any()) }
        }

    // --- Telemetry privacy ---

    @Test
    fun `saving a new player does not send the player names to analytics or crash logs`() =
        runTest(testDispatcher) {
            // Given
            coEvery { getCaptainPlayerUseCase.invoke() } returns null
            val viewModel = createViewModelForCreate()
            viewModel.setPlayerData("ZzSentinelFirst", "ZzSentinelLast", "ZzSentinelJersey", "10", false)
            viewModel.setPositions(listOf(Position.Forward))

            // When
            viewModel.savePlayer { }
            advanceUntilIdle()

            // Then
            verify {
                analyticsTracker.logEvent(
                    AnalyticsEvent.PLAYER_CREATED,
                    mapOf(
                        AnalyticsParam.PLAYER_NUMBER to "10",
                        AnalyticsParam.WIZARD_TYPE to "player_wizard",
                    ),
                )
            }
            TelemetryCapture.assertNoSentinelSent(analyticsTracker, crashReporter, *PLAYER_SENTINELS)
        }

    @Test
    fun `saving an edited player does not send the player names to analytics or crash logs`() =
        runTest(testDispatcher) {
            // Given
            val player =
                makePlayer(
                    id = "5",
                    firstName = "ZzSentinelFirst",
                    lastName = "ZzSentinelLast",
                    jerseyName = "ZzSentinelJersey",
                )
            coEvery { getPlayerByIdUseCase.invoke("5") } returns player
            coEvery { getCaptainPlayerUseCase.invoke() } returns null
            val viewModel = createViewModelForEdit("5")
            advanceUntilIdle()

            // When
            viewModel.savePlayer { }
            advanceUntilIdle()

            // Then
            verify { analyticsTracker.logEvent(AnalyticsEvent.PLAYER_UPDATED, any()) }
            TelemetryCapture.assertNoSentinelSent(analyticsTracker, crashReporter, *PLAYER_SENTINELS)
        }

    private companion object {
        val PLAYER_SENTINELS = arrayOf("ZzSentinelFirst", "ZzSentinelLast", "ZzSentinelJersey")
    }
}
