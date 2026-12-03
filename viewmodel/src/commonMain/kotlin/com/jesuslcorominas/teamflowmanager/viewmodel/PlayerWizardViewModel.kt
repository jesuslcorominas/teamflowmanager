package com.jesuslcorominas.teamflowmanager.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jesuslcorominas.teamflowmanager.domain.analytics.AnalyticsEvent
import com.jesuslcorominas.teamflowmanager.domain.analytics.AnalyticsParam
import com.jesuslcorominas.teamflowmanager.domain.analytics.AnalyticsTracker
import com.jesuslcorominas.teamflowmanager.domain.analytics.CrashReporter
import com.jesuslcorominas.teamflowmanager.domain.config.FeatureFlags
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

class PlayerWizardViewModel(
    private val playerId: String,
    private val getPlayerByIdUseCase: GetPlayerByIdUseCase,
    private val addPlayerUseCase: AddPlayerUseCase,
    private val updatePlayerUseCase: UpdatePlayerUseCase,
    private val getCaptainPlayerUseCase: GetCaptainPlayerUseCase,
    private val updateScheduledMatchesCaptainUseCase: UpdateScheduledMatchesCaptainUseCase,
    private val setPlayerAsCaptainUseCase: SetPlayerAsCaptainUseCase,
    private val removePlayerAsCaptainUseCase: RemovePlayerAsCaptainUseCase,
    private val getScheduledMatchesUseCase: GetScheduledMatchesUseCase,
    private val validatePlayerNumberUseCase: ValidatePlayerNumberUseCase,
    private val analyticsTracker: AnalyticsTracker,
    private val crashReporter: CrashReporter,
    private val featureFlags: FeatureFlags,
) : ViewModel() {
    /** Whether the photo picker is offered in the wizard. Remotely switchable. */
    val isImageUploadEnabled: Boolean
        get() = featureFlags.isPlayerImageUploadEnabled

    private val _uiState = MutableStateFlow<PlayerWizardUiState>(PlayerWizardUiState.Loading)
    val uiState: StateFlow<PlayerWizardUiState> = _uiState.asStateFlow()

    private val _currentStep = MutableStateFlow(PlayerWizardStep.PLAYER_DATA)
    val currentStep: StateFlow<PlayerWizardStep> = _currentStep.asStateFlow()

    private val _captainConfirmationState = MutableStateFlow<CaptainConfirmationState>(CaptainConfirmationState.None)
    val captainConfirmationState: StateFlow<CaptainConfirmationState> = _captainConfirmationState.asStateFlow()

    private val _showExitDialog = MutableStateFlow(false)
    val showExitDialog: StateFlow<Boolean> = _showExitDialog.asStateFlow()

    /** Why the jersey number was rejected, shown on the player data step. */
    private val _numberError = MutableStateFlow<PlayerNumberError?>(null)
    val numberError: StateFlow<PlayerNumberError?> = _numberError.asStateFlow()

    /** True while «Next» is checking the number against the team; the button stays disabled. */
    private val _isValidatingNumber = MutableStateFlow(false)
    val isValidatingNumber: StateFlow<Boolean> = _isValidatingNumber.asStateFlow()

    /** True when saving failed for a reason other than the number. */
    private val _saveFailed = MutableStateFlow(false)
    val saveFailed: StateFlow<Boolean> = _saveFailed.asStateFlow()

    private var numberValidationJob: Job? = null

    // Player data being built/edited
    private var firstName: String = ""
    private var lastName: String = ""
    private var number: String = ""
    private var isCaptain: Boolean = false
    private var imageUri: String? = null
    private var selectedPositions: List<Position> = emptyList()

    // Original data for change detection
    private var originalFirstName: String = ""
    private var originalLastName: String = ""
    private var originalNumber: String = ""
    private var originalIsCaptain: Boolean = false
    private var originalImageUri: String? = null
    private var originalPositions: List<Position> = emptyList()

    init {
        if (playerId.isNotEmpty()) {
            initializeForEdit(playerId)
        } else {
            initializeForCreate()
        }
    }

    private fun initializeForEdit(playerId: String) {
        viewModelScope.launch {
            val player = getPlayerByIdUseCase.invoke(playerId)
            if (player != null) {
                firstName = player.firstName
                lastName = player.lastName
                number = player.number.toString()
                isCaptain = player.isCaptain
                imageUri = player.imageUri
                selectedPositions = player.positions

                // Store original values
                originalFirstName = player.firstName
                originalLastName = player.lastName
                originalNumber = player.number.toString()
                originalIsCaptain = player.isCaptain
                originalImageUri = player.imageUri
                originalPositions = player.positions

                _uiState.value = PlayerWizardUiState.Ready
            } else {
                _uiState.value = PlayerWizardUiState.Error("Player not found")
            }
        }
    }

    private fun initializeForCreate() {
        firstName = ""
        lastName = ""
        number = ""
        isCaptain = false
        imageUri = null
        selectedPositions = emptyList()

        // Store original values (empty for create)
        originalFirstName = ""
        originalLastName = ""
        originalNumber = ""
        originalIsCaptain = false
        originalImageUri = null
        originalPositions = emptyList()

        _uiState.value = PlayerWizardUiState.Ready
    }

    fun setPlayerData(
        firstName: String,
        lastName: String,
        number: String,
        isCaptain: Boolean,
        imageUri: String?,
    ) {
        this.firstName = firstName
        this.lastName = lastName
        this.number = number
        this.isCaptain = isCaptain
        this.imageUri = imageUri
    }

    fun setPositions(positions: List<Position>) {
        this.selectedPositions = positions
    }

    fun getFirstName() = firstName

    fun getLastName() = lastName

    fun getNumber() = number

    fun getIsCaptain() = isCaptain

    fun getImageUri() = imageUri

    fun getSelectedPositions() = selectedPositions

    fun isEditMode() = playerId.isNotEmpty()

    fun hasUnsavedChanges(): Boolean {
        return firstName != originalFirstName ||
            lastName != originalLastName ||
            number != originalNumber ||
            isCaptain != originalIsCaptain ||
            imageUri != originalImageUri ||
            selectedPositions != originalPositions
    }

    fun requestBack(onNavigateBack: () -> Unit) {
        requestBack(onNavigateBack, hasPendingStepChanges = false)
    }

    /**
     * Asks to leave the wizard, warning first when there are unsaved changes.
     *
     * [hasPendingStepChanges] covers edits the first step still keeps in its own state: they
     * only reach this ViewModel on "Next", so cancelling from that step reports them here (#511).
     */
    fun requestBack(
        onNavigateBack: () -> Unit,
        hasPendingStepChanges: Boolean,
    ) {
        if (hasPendingStepChanges || hasUnsavedChanges()) {
            _showExitDialog.value = true
        } else {
            onNavigateBack()
        }
    }

    fun dismissExitDialog() {
        _showExitDialog.value = false
    }

    fun discardChanges(onNavigateBack: () -> Unit) {
        _showExitDialog.value = false
        onNavigateBack()
    }

    fun resetStep() {
        _currentStep.value = PlayerWizardStep.PLAYER_DATA
        clearNumberError()
    }

    /**
     * Called when the number is edited. Also drops a check still in flight: its answer is about
     * the previous number, so it must neither show an error nor move to the next step.
     */
    fun clearNumberError() {
        numberValidationJob?.cancel()
        numberValidationJob = null
        _isValidatingNumber.value = false
        _numberError.value = null
    }

    fun goToNextStep() {
        if (_currentStep.value != PlayerWizardStep.PLAYER_DATA) return // Stay on last step
        if (_isValidatingNumber.value) return

        // The number is checked here so the error shows next to the field, before the
        // positions step. The use cases check it again when saving.
        _isValidatingNumber.value = true
        numberValidationJob =
            viewModelScope.launch {
                val parsedNumber = number.toIntOrNull()
                val error =
                    if (parsedNumber == null) {
                        PlayerNumberError.OUT_OF_RANGE
                    } else {
                        validatePlayerNumberUseCase(playerId, parsedNumber)
                    }
                _numberError.value = error
                _isValidatingNumber.value = false
                if (error == null) _currentStep.value = PlayerWizardStep.POSITIONS
            }
    }

    fun dismissSaveError() {
        _saveFailed.value = false
    }

    fun goToPreviousStep() {
        _currentStep.value =
            when (_currentStep.value) {
                PlayerWizardStep.PLAYER_DATA -> PlayerWizardStep.PLAYER_DATA // Stay on first step
                PlayerWizardStep.POSITIONS -> PlayerWizardStep.PLAYER_DATA
            }
    }

    fun savePlayer(onSuccess: () -> Unit) {
        viewModelScope.launch {
            val player =
                Player(
                    id = playerId,
                    firstName = firstName,
                    lastName = lastName,
                    number = number.toInt(),
                    positions = selectedPositions,
                    teamId = "", // resolved server-side on insert
                    isCaptain = isCaptain,
                    imageUri = imageUri,
                )

            val currentCaptain = getCaptainPlayerUseCase.invoke()

            if (player.isCaptain && currentCaptain != null && currentCaptain.id != player.id) {
                // Show confirmation to replace captain
                // Check if there are scheduled matches
                val scheduledMatches = getScheduledMatchesUseCase()
                if (scheduledMatches.isNotEmpty()) {
                    _captainConfirmationState.value =
                        CaptainConfirmationState.ConfirmReplaceWithMatches(
                            currentCaptain = currentCaptain,
                            newCaptain = player,
                            matchCount = scheduledMatches.size,
                        )
                } else {
                    _captainConfirmationState.value =
                        CaptainConfirmationState.ConfirmReplace(
                            currentCaptain = currentCaptain,
                            newCaptain = player,
                        )
                }
            } else if (!player.isCaptain && currentCaptain != null && currentCaptain.id == player.id) {
                // Player is being updated to no longer be captain
                val scheduledMatches = getScheduledMatchesUseCase()
                if (scheduledMatches.isNotEmpty()) {
                    _captainConfirmationState.value =
                        CaptainConfirmationState.ConfirmRemoveWithMatches(
                            player = player,
                            matchCount = scheduledMatches.size,
                        )
                } else {
                    _captainConfirmationState.value = CaptainConfirmationState.ConfirmRemove(player)
                }
            } else {
                // No confirmation needed, save directly
                if (savePlayerDirectly(player)) onSuccess()
            }
        }
    }

    fun confirmCaptainChange(
        keepInMatches: Boolean = false,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            val state = _captainConfirmationState.value
            _captainConfirmationState.value = CaptainConfirmationState.None
            // Scheduled matches only follow the captain once the player is really saved: a
            // rejected save must not leave them pointing at a captain that was never set.
            val saved =
                when (state) {
                    is CaptainConfirmationState.ConfirmReplace -> savePlayerDirectly(state.newCaptain)
                    is CaptainConfirmationState.ConfirmReplaceWithMatches ->
                        savePlayerDirectly(state.newCaptain).also { saved ->
                            if (saved && keepInMatches) {
                                updateScheduledMatchesCaptainUseCase.invoke(state.newCaptain.id)
                            }
                        }
                    is CaptainConfirmationState.ConfirmRemove -> savePlayerDirectly(state.player)
                    is CaptainConfirmationState.ConfirmRemoveWithMatches ->
                        savePlayerDirectly(state.player).also { saved ->
                            if (saved && !keepInMatches) {
                                updateScheduledMatchesCaptainUseCase.invoke(null)
                            }
                        }
                    else -> false
                }
            if (saved) onSuccess()
        }
    }

    fun cancelCaptainChange() {
        _captainConfirmationState.value = CaptainConfirmationState.None
    }

    /** Saves the player and its captain flag. Returns whether it was saved. */
    private suspend fun savePlayerDirectly(player: Player): Boolean {
        return try {
            val isNewPlayer = player.id.isEmpty()

            crashReporter.log(
                "Saving player via wizard: ${player.displayName}, isNew: $isNewPlayer",
            )

            if (isNewPlayer) {
                addPlayerUseCase.invoke(player)

                analyticsTracker.logEvent(
                    AnalyticsEvent.PLAYER_CREATED,
                    mapOf(
                        AnalyticsParam.PLAYER_NAME to player.displayName,
                        AnalyticsParam.PLAYER_NUMBER to player.number.toString(),
                        AnalyticsParam.WIZARD_TYPE to "player_wizard",
                    ),
                )
            } else {
                updatePlayerUseCase.invoke(player)

                analyticsTracker.logEvent(
                    AnalyticsEvent.PLAYER_UPDATED,
                    mapOf(
                        AnalyticsParam.PLAYER_ID to player.id.toString(),
                        AnalyticsParam.WIZARD_TYPE to "player_wizard",
                    ),
                )
            }

            // Update captain status
            if (player.isCaptain) {
                setPlayerAsCaptainUseCase(player.id)
            } else {
                val currentCaptain = getCaptainPlayerUseCase.invoke()
                if (currentCaptain?.id == player.id) {
                    removePlayerAsCaptainUseCase(player.id)
                }
            }

            analyticsTracker.logEvent(
                AnalyticsEvent.WIZARD_STEP_COMPLETED,
                mapOf(
                    AnalyticsParam.WIZARD_TYPE to "player_wizard",
                    AnalyticsParam.STEP_NUMBER to "final",
                ),
            )

            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: InvalidPlayerNumberException) {
            // A teammate took the number after the data step was validated.
            _numberError.value = e.error
            _currentStep.value = PlayerWizardStep.PLAYER_DATA
            false
        } catch (e: Exception) {
            crashReporter.recordException(e)
            crashReporter.log("Error saving player in wizard: ${e.message}")
            _saveFailed.value = true
            false
        }
    }

    companion object
}

sealed class PlayerWizardUiState {
    data object Loading : PlayerWizardUiState()

    data object Ready : PlayerWizardUiState()

    data class Error(val message: String) : PlayerWizardUiState()
}

enum class PlayerWizardStep {
    PLAYER_DATA,
    POSITIONS,
}
