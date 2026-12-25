package com.jesuslcorominas.teamflowmanager.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jesuslcorominas.teamflowmanager.domain.analytics.AnalyticsEvent
import com.jesuslcorominas.teamflowmanager.domain.analytics.AnalyticsParam
import com.jesuslcorominas.teamflowmanager.domain.analytics.AnalyticsTracker
import com.jesuslcorominas.teamflowmanager.domain.analytics.CrashReporter
import com.jesuslcorominas.teamflowmanager.domain.model.Match
import com.jesuslcorominas.teamflowmanager.domain.model.MatchPeriodRules
import com.jesuslcorominas.teamflowmanager.domain.model.PeriodType
import com.jesuslcorominas.teamflowmanager.domain.model.Player
import com.jesuslcorominas.teamflowmanager.domain.model.Position
import com.jesuslcorominas.teamflowmanager.domain.model.SkeletonMatch
import com.jesuslcorominas.teamflowmanager.domain.model.TeamType
import com.jesuslcorominas.teamflowmanager.domain.model.computeIsHomeDefault
import com.jesuslcorominas.teamflowmanager.domain.usecase.CreateMatchUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetCaptainPlayerUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetClubByIdUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetDefaultCaptainUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetMatchByIdUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPlayersUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPreviousCaptainsUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetTeamUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.SaveDefaultCaptainUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.UpdateMatchUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlin.coroutines.cancellation.CancellationException

class MatchCreationWizardViewModel(
    private val matchId: String,
    private val getPlayersUseCase: GetPlayersUseCase,
    private val getPreviousCaptainsUseCase: GetPreviousCaptainsUseCase,
    private val getDefaultCaptainUseCase: GetDefaultCaptainUseCase,
    private val saveDefaultCaptainUseCase: SaveDefaultCaptainUseCase,
    private val getCaptainPlayerUseCase: GetCaptainPlayerUseCase,
    private val getTeamUseCase: GetTeamUseCase,
    private val getClubByIdUseCase: GetClubByIdUseCase,
    private val createMatch: CreateMatchUseCase,
    private val getMatchByIdUseCase: GetMatchByIdUseCase,
    private val updateMatchUseCase: UpdateMatchUseCase,
    private val analyticsTracker: AnalyticsTracker,
    private val crashReporter: CrashReporter,
    private val timeZoneProvider: () -> TimeZone = { TimeZone.currentSystemDefault() },
) : ViewModel() {
    private val _uiState = MutableStateFlow<MatchCreationWizardUiState>(MatchCreationWizardUiState.Loading)
    val uiState: StateFlow<MatchCreationWizardUiState> = _uiState.asStateFlow()

    private val _currentStep = MutableStateFlow(WizardStep.GENERAL_DATA)
    val currentStep: StateFlow<WizardStep> = _currentStep.asStateFlow()

    private val _showExitDialog = MutableStateFlow(false)
    val showExitDialog: StateFlow<Boolean> = _showExitDialog.asStateFlow()

    // Match data being built
    private var opponent: String = ""
    private var location: String = ""
    private var date: Long? = null
    private var time: Long? = null
    private var numberOfPeriods: Int = 2
    private var squadCallUpIds: Set<String> = emptySet()
    private var captainId: String = ""
    private var startingLineupIds: Set<String> = emptySet()

    // Track original values for unsaved changes detection
    private var originalOpponent: String = ""
    private var originalLocation: String = ""
    private var originalDate: Long? = null
    private var originalTime: Long? = null
    private var originalNumberOfPeriods: Int = 2
    private var originalSquadCallUpIds: Set<String> = emptySet()
    private var originalCaptainId: String = ""
    private var originalStartingLineupIds: Set<String> = emptySet()
    private var originalIsHome: Boolean = true

    private var allPlayers: List<Player> = emptyList()
    private var activeMatchId: String = matchId
    private var isEditMode = matchId.isNotEmpty()
    private var teamType: TeamType = TeamType.FOOTBALL_5
    private val _homeGround = MutableStateFlow<String?>(null)
    val homeGround: StateFlow<String?> = _homeGround.asStateFlow()

    private val _isHome = MutableStateFlow(true)
    val isHome: StateFlow<Boolean> = _isHome.asStateFlow()

    // True once the user has explicitly chosen a value via setIsHome(); prevents auto-recalculation.
    private var isHomeManuallySet = false

    // Flag to track if match data is loaded for edit mode
    private var matchDataLoaded = false
    private var playersLoaded = false
    private var teamLoaded = false
    private var pendingMatchIdForEdit: String? = if (matchId.isNotEmpty()) matchId else null

    init {
        loadPlayers()
        loadTeam()

        // Load match data if in edit mode
        if (pendingMatchIdForEdit != null) {
            loadMatchForEdit(pendingMatchIdForEdit!!)
        }
    }

    /**
     * Resets all wizard state for the given matchId.
     *
     * Required on iOS because koinViewModel caches instances in the root
     * ViewModelStore (no NavBackStackEntry lifecycle). Without this reset,
     * navigating to "create new match" after editing/creating one would show
     * the previous match data.
     *
     * Call via LaunchedEffect(Unit) { wizardViewModel.resetForMatchId(matchId) }
     * in the screen composable.
     */
    fun resetForMatchId(newMatchId: String) {
        activeMatchId = newMatchId
        isEditMode = newMatchId.isNotEmpty()

        opponent = ""
        location = ""
        date = null
        time = null
        numberOfPeriods = 2
        squadCallUpIds = emptySet()
        captainId = ""
        startingLineupIds = emptySet()

        originalOpponent = ""
        originalLocation = ""
        originalDate = null
        originalTime = null
        originalNumberOfPeriods = 2
        originalSquadCallUpIds = emptySet()
        originalCaptainId = ""
        originalStartingLineupIds = emptySet()
        originalIsHome = true

        _currentStep.value = WizardStep.GENERAL_DATA
        _showExitDialog.value = false

        _isHome.value = true
        isHomeManuallySet = false

        matchDataLoaded = false
        playersLoaded = false
        teamLoaded = false
        _homeGround.value = null
        pendingMatchIdForEdit = if (newMatchId.isNotEmpty()) newMatchId else null

        _uiState.value = MatchCreationWizardUiState.Loading
        loadPlayers()
        loadTeam()
        if (pendingMatchIdForEdit != null) {
            loadMatchForEdit(pendingMatchIdForEdit!!)
        }
    }

    private fun loadTeam() {
        viewModelScope.launch {
            val team = getTeamUseCase.invoke().first()
            teamType = team?.teamType ?: TeamType.FOOTBALL_5
            team?.clubId?.let { clubId ->
                // A club that cannot be read is treated as no club: the wizard works without a home ground.
                _homeGround.value =
                    try {
                        getClubByIdUseCase.invoke(clubId)?.homeGround
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        crashReporter.recordException(e)
                        null
                    }
            }
            if (!isHomeManuallySet) {
                _isHome.value = computeIsHomeDefault(location, _homeGround.value)
            }
            teamLoaded = true
            applyPeriodRules()
            checkAndSetReady()
        }
    }

    /**
     * Forces the regulation number of periods for team types that do not allow choosing.
     * Also realigns the original value so normalizing a legacy match does not look like an
     * unsaved change to the user.
     */
    private fun applyPeriodRules() {
        if (!teamLoaded) return
        if (MatchPeriodRules.isPeriodTypeSelectable(teamType)) return

        val forced = MatchPeriodRules.defaultPeriodType(teamType).numberOfPeriods
        numberOfPeriods = forced
        originalNumberOfPeriods = forced
    }

    private fun loadMatchForEdit(matchId: String) {
        viewModelScope.launch {
            val match = getMatchByIdUseCase.invoke(matchId).firstOrNull()
            if (match != null) {
                initializeFromMatch(match)
            }
            matchDataLoaded = true
            applyPeriodRules()
            checkAndSetReady()
        }
    }

    private fun initializeFromMatch(match: Match) {
        opponent = match.opponent
        location = match.location
        val dateAndTime = match.dateTime?.let { MatchDateTimeConverter.split(it, timeZoneProvider()) }
        date = dateAndTime?.first
        time = dateAndTime?.second
        numberOfPeriods = match.periodType.numberOfPeriods
        squadCallUpIds = match.squadCallUpIds.toSet()
        captainId = match.captainId
        startingLineupIds = match.startingLineupIds.toSet()

        // In edit mode, load the saved value and treat it as manually chosen (no recalculation).
        _isHome.value = match.isHome
        isHomeManuallySet = true

        // Store original values for unsaved changes detection
        originalOpponent = opponent
        originalLocation = location
        originalDate = date
        originalTime = time
        originalNumberOfPeriods = numberOfPeriods
        originalSquadCallUpIds = squadCallUpIds
        originalCaptainId = captainId
        originalStartingLineupIds = startingLineupIds
        originalIsHome = match.isHome
    }

    private fun loadPlayers() {
        viewModelScope.launch {
            allPlayers = getPlayersUseCase.invoke().first()
            playersLoaded = true
            checkAndSetReady()
        }
    }

    /**
     * Check if all required data is loaded and set the Ready state.
     * In edit mode, we need both players AND match data.
     * In create mode, we only need players.
     */
    private fun checkAndSetReady() {
        if (!teamLoaded) return
        if (!playersLoaded) return

        // In edit mode, wait for match data too
        if (isEditMode && !matchDataLoaded) return

        _uiState.value = MatchCreationWizardUiState.Ready(allPlayers)
    }

    fun setGeneralData(
        opponent: String,
        location: String,
        date: Long?,
        time: Long?,
        numberOfPeriods: Int,
    ) {
        this.opponent = opponent
        this.location = location
        this.date = date
        this.time = time
        this.numberOfPeriods = numberOfPeriods
        if (!isHomeManuallySet) {
            _isHome.value = computeIsHomeDefault(location, _homeGround.value)
        }
    }

    fun setIsHome(value: Boolean) {
        _isHome.value = value
        isHomeManuallySet = true
    }

    fun getIsHome() = _isHome.value

    /** True when the value was loaded from a saved match (edit mode) or the user chose it manually. */
    fun isHomeLocked() = isHomeManuallySet

    fun setSquadCallUp(playerIds: Set<String>) {
        this.squadCallUpIds = playerIds

        // If captain is not in the squad anymore, clear captain selection
        if (captainId.isNotEmpty() && captainId !in playerIds) {
            captainId = ""
        }

        // Remove players from starting lineup if they're not in the squad anymore
        startingLineupIds = startingLineupIds.filter { it in playerIds }.toSet()
    }

    fun setCaptain(playerId: String) {
        this.captainId = playerId
    }

    fun setStartingLineup(playerIds: Set<String>) {
        this.startingLineupIds = playerIds
    }

    fun getOpponent() = opponent

    fun getLocation() = location

    fun getDate() = date

    fun getTime() = time

    fun getNumberOfPeriods() = numberOfPeriods

    fun getSquadCallUpIds() = squadCallUpIds

    fun getCaptainId() = captainId

    fun getStartingLineupIds() = startingLineupIds

    fun getTeamTypePlayerCount() = teamType.players

    fun isPeriodTypeSelectable() = MatchPeriodRules.isPeriodTypeSelectable(teamType)

    fun getPeriodDurationMinutes(): Int {
        val periodType = MatchPeriodRules.resolvePeriodType(teamType, PeriodType.fromNumberOfPeriods(numberOfPeriods))
        return (MatchPeriodRules.periodDuration(teamType, periodType) / 60_000L).toInt()
    }

    fun goToNextStep() {
        viewModelScope.launch {
            _currentStep.value =
                when (_currentStep.value) {
                    WizardStep.GENERAL_DATA -> WizardStep.SQUAD_CALLUP
                    WizardStep.SQUAD_CALLUP -> {
                        // Check if there's a fixed captain
                        val fixedCaptain = getCaptainPlayerUseCase.invoke()
                        if (fixedCaptain != null && fixedCaptain.id in squadCallUpIds) {
                            // Auto-select the fixed captain and skip to starting lineup
                            captainId = fixedCaptain.id
                            WizardStep.STARTING_LINEUP
                        } else {
                            WizardStep.CAPTAIN
                        }
                    }
                    WizardStep.CAPTAIN -> WizardStep.STARTING_LINEUP
                    WizardStep.STARTING_LINEUP -> WizardStep.STARTING_LINEUP // Final step
                }
        }
    }

    fun goToPreviousStep() {
        viewModelScope.launch {
            _currentStep.value =
                when (_currentStep.value) {
                    WizardStep.GENERAL_DATA -> WizardStep.GENERAL_DATA // First step
                    WizardStep.SQUAD_CALLUP -> WizardStep.GENERAL_DATA
                    WizardStep.CAPTAIN -> WizardStep.SQUAD_CALLUP
                    WizardStep.STARTING_LINEUP -> {
                        // Check if we have a fixed captain
                        val fixedCaptain = getCaptainPlayerUseCase.invoke()
                        if (fixedCaptain != null && captainId == fixedCaptain.id) {
                            // We skipped captain selection, go back to squad callup
                            WizardStep.SQUAD_CALLUP
                        } else {
                            WizardStep.CAPTAIN
                        }
                    }
                }
        }
    }

    fun hasGoalkeepersInSquad(): Boolean {
        val squadPlayers = allPlayers.filter { it.id in squadCallUpIds }
        return squadPlayers.any { player ->
            player.positions.any { it == Position.Goalkeeper }
        }
    }

    suspend fun checkIfShouldAskForDefaultCaptain(): Pair<Boolean, Player?> {
        // Get default captain
        val defaultCaptainId = getDefaultCaptainUseCase.invoke()
        if (defaultCaptainId != null) {
            // Already has a default captain, don't ask
            return Pair(false, null)
        }

        // Check if this captain was in the last 2 matches
        val previousCaptains = getPreviousCaptainsUseCase.invoke(2)
        val sameCaptainCount = previousCaptains.count { it == captainId }

        if (sameCaptainCount >= 2) {
            val captain = allPlayers.find { it.id == captainId }
            return Pair(true, captain)
        }

        return Pair(false, null)
    }

    fun setDefaultCaptain(playerId: String) {
        saveDefaultCaptainUseCase.invoke(playerId)
    }

    suspend fun loadDefaultCaptainIfExists() {
        val defaultCaptainId = getDefaultCaptainUseCase.invoke()
        if (defaultCaptainId != null && defaultCaptainId in squadCallUpIds) {
            captainId = defaultCaptainId
        }
    }

    fun buildMatch(): SkeletonMatch =
        SkeletonMatch(
            opponent = opponent,
            location = location,
            dateTime = buildDateTime(),
            numberOfPeriods = numberOfPeriods,
            captainId = captainId,
            squadCallUpIds = squadCallUpIds.toList(),
            startingLineupIds = startingLineupIds.toList(),
            isHome = _isHome.value,
        )

    fun createMatch(
        skeletonMatch: SkeletonMatch,
        onComplete: () -> Unit = {},
    ) {
        _uiState.value = MatchCreationWizardUiState.Saving
        viewModelScope.launch {
            try {
                crashReporter.log("Creating match via wizard")
                createMatch.invoke(skeletonMatch)

                analyticsTracker.logEvent(
                    AnalyticsEvent.MATCH_CREATED,
                    mapOf(
                        AnalyticsParam.WIZARD_TYPE to "match_wizard",
                        AnalyticsParam.MATCH_TYPE to "scheduled",
                    ),
                )

                analyticsTracker.logEvent(
                    AnalyticsEvent.WIZARD_STEP_COMPLETED,
                    mapOf(
                        AnalyticsParam.WIZARD_TYPE to "match_wizard",
                        AnalyticsParam.STEP_NUMBER to "final",
                    ),
                )

                // Call onComplete callback after successful creation
                onComplete()
            } catch (e: Exception) {
                crashReporter.recordException(e)
                crashReporter.log("Error creating match in wizard: ${e.message}")
                // On error, restore the Ready state and navigate back
                _uiState.value = MatchCreationWizardUiState.Ready(allPlayers)
                onComplete()
            }
        }
    }

    fun updateMatch(onComplete: () -> Unit = {}) {
        _uiState.value = MatchCreationWizardUiState.Saving
        viewModelScope.launch {
            try {
                activeMatchId.takeIf { it.isNotEmpty() }?.let { id ->
                    crashReporter.log("Updating match via wizard: $id")
                    val existingMatch = getMatchByIdUseCase.invoke(id).firstOrNull()
                    existingMatch?.let { match ->
                        val resolvedPeriodType =
                            MatchPeriodRules.resolvePeriodType(teamType, PeriodType.fromNumberOfPeriods(numberOfPeriods))
                        // Never rebuild the periods of a match that has already started: that would wipe the clock.
                        val matchHasStarted = match.periods.any { it.startTimeMillis > 0L }
                        val updatedPeriods =
                            if (matchHasStarted) {
                                match.periods
                            } else {
                                MatchPeriodRules.buildPeriods(teamType, resolvedPeriodType)
                            }

                        val updatedMatch =
                            match.copy(
                                opponent = opponent,
                                location = location,
                                dateTime = buildDateTime(),
                                periodType = resolvedPeriodType,
                                periods = updatedPeriods,
                                squadCallUpIds = squadCallUpIds.toList(),
                                captainId = captainId,
                                startingLineupIds = startingLineupIds.toList(),
                                isHome = _isHome.value,
                            )
                        updateMatchUseCase.invoke(updatedMatch)

                        analyticsTracker.logEvent(
                            AnalyticsEvent.MATCH_UPDATED,
                            mapOf(
                                AnalyticsParam.MATCH_ID to id,
                                AnalyticsParam.WIZARD_TYPE to "match_wizard",
                            ),
                        )
                    }
                }
                // Call onComplete callback after successful update
                onComplete()
            } catch (e: Exception) {
                crashReporter.recordException(e)
                crashReporter.log("Error updating match in wizard: ${e.message}")
                // On error, restore the Ready state and navigate back
                _uiState.value = MatchCreationWizardUiState.Ready(allPlayers)
                onComplete()
            }
        }
    }

    fun hasUnsavedChanges(): Boolean {
        // In edit mode, check if any field has been modified from original
        if (isEditMode) {
            return opponent != originalOpponent ||
                location != originalLocation ||
                date != originalDate ||
                time != originalTime ||
                numberOfPeriods != originalNumberOfPeriods ||
                squadCallUpIds != originalSquadCallUpIds ||
                captainId != originalCaptainId ||
                startingLineupIds != originalStartingLineupIds ||
                _isHome.value != originalIsHome
        }

        // In create mode, check if user has entered any data
        return opponent.isNotEmpty() ||
            location.isNotEmpty() ||
            date != null ||
            time != null ||
            squadCallUpIds.isNotEmpty() ||
            captainId.isNotEmpty() ||
            startingLineupIds.isNotEmpty() ||
            isHomeManuallySet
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

    fun isEditMode() = isEditMode

    private fun buildDateTime(): Long? = date?.let { MatchDateTimeConverter.toInstantMillis(it, time ?: 0L, timeZoneProvider()) }
}

sealed class MatchCreationWizardUiState {
    data object Loading : MatchCreationWizardUiState()

    data object Saving : MatchCreationWizardUiState()

    data class Ready(val players: List<Player>) : MatchCreationWizardUiState()
}

enum class WizardStep {
    GENERAL_DATA,
    SQUAD_CALLUP,
    CAPTAIN,
    STARTING_LINEUP,
}
