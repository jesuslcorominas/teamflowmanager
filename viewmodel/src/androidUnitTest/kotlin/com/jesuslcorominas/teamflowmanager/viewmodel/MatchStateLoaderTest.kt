package com.jesuslcorominas.teamflowmanager.viewmodel

import com.jesuslcorominas.teamflowmanager.domain.model.Match
import com.jesuslcorominas.teamflowmanager.domain.model.MatchStatus
import com.jesuslcorominas.teamflowmanager.domain.model.PeriodType
import com.jesuslcorominas.teamflowmanager.domain.model.Player
import com.jesuslcorominas.teamflowmanager.domain.model.PlayerTime
import com.jesuslcorominas.teamflowmanager.domain.model.PlayerTimeStatus
import com.jesuslcorominas.teamflowmanager.domain.model.Position
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetAllPlayerTimesUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetMatchByIdUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetMatchSummaryUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetMatchTimelineUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPlayersByTeamUseCase
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MatchStateLoaderTest {
    private lateinit var getMatchById: GetMatchByIdUseCase
    private lateinit var getAllPlayerTimesUseCase: GetAllPlayerTimesUseCase
    private lateinit var getPlayersByTeamUseCase: GetPlayersByTeamUseCase
    private lateinit var getMatchTimelineUseCase: GetMatchTimelineUseCase
    private lateinit var getMatchSummaryUseCase: GetMatchSummaryUseCase
    private lateinit var loader: MatchStateLoader

    private val match =
        Match(
            id = MATCH_ID,
            teamId = "team",
            teamName = "My Team",
            opponent = "Rival FC",
            location = "Stadium",
            periodType = PeriodType.HALF_TIME,
            captainId = "1",
            squadCallUpIds = listOf("1", "2", "3"),
            status = MatchStatus.IN_PROGRESS,
            lastCompletedOperationId = CURRENT_OPERATION,
        )

    private val players =
        listOf("1", "2", "3").map { id ->
            Player(
                id = id,
                firstName = "Player",
                lastName = id,
                number = id.toInt(),
                positions = listOf(Position.Forward),
                teamId = "team",
                isCaptain = false,
            )
        }

    @Before
    fun setup() {
        getMatchById = mockk()
        getAllPlayerTimesUseCase = mockk()
        getPlayersByTeamUseCase = mockk()
        getMatchTimelineUseCase = mockk()
        getMatchSummaryUseCase = mockk(relaxed = true)
        loader =
            MatchStateLoader(
                getMatchById = getMatchById,
                getAllPlayerTimesUseCase = getAllPlayerTimesUseCase,
                getPlayersByTeamUseCase = getPlayersByTeamUseCase,
                getMatchTimelineUseCase = getMatchTimelineUseCase,
                getMatchSummaryUseCase = getMatchSummaryUseCase,
            )
        every { getMatchById(MATCH_ID) } returns flowOf(match)
        every { getPlayersByTeamUseCase(any()) } returns flowOf(players)
        every { getMatchTimelineUseCase(any()) } returns flowOf(null)
    }

    @Test
    fun `shows the unfiltered pitch when the operation filter would leave it empty`() =
        runTest {
            // Given: data written before the atomic fix, no on-pitch player carries the current id
            every { getAllPlayerTimesUseCase(MATCH_ID) } returns
                flowOf(
                    listOf(
                        playing("1", STALE_OPERATION),
                        playing("2", STALE_OPERATION),
                        PlayerTime(playerId = "3", status = PlayerTimeStatus.ON_BENCH, lastOperationId = STALE_OPERATION),
                    ),
                )

            // When
            val state = loadSuccess()

            // Then
            assertEquals(setOf("1", "2"), state.onPitchIds())
        }

    @Test
    fun `keeps filtering out stale players when the ids match`() =
        runTest {
            // Given: player 1 is up to date, player 2 is mid-operation with a stale id
            every { getAllPlayerTimesUseCase(MATCH_ID) } returns
                flowOf(
                    listOf(
                        playing("1", CURRENT_OPERATION),
                        playing("2", STALE_OPERATION),
                        PlayerTime(playerId = "3", status = PlayerTimeStatus.ON_BENCH, lastOperationId = STALE_OPERATION),
                    ),
                )

            // When
            val state = loadSuccess()

            // Then
            assertEquals(setOf("1"), state.onPitchIds())
        }

    private fun TestScope.loadSuccess(): MatchUiState.Success {
        val states = mutableListOf<MatchUiState>()
        // The clock flow never completes, so the loader collects until the test scope ends.
        backgroundScope.launch { loader.load(MATCH_ID, MutableStateFlow(NOW)) { states += it } }
        runCurrent()
        val state = states.last()
        assertTrue(state is MatchUiState.Success)
        return state as MatchUiState.Success
    }

    private fun MatchUiState.Success.onPitchIds(): Set<String> =
        playerTimes.filter { it.isRunning || it.isPaused }.map { it.player.id }.toSet()

    private fun playing(
        playerId: String,
        operationId: String,
    ) = PlayerTime(
        playerId = playerId,
        matchId = MATCH_ID,
        isRunning = true,
        lastStartTimeMillis = NOW,
        status = PlayerTimeStatus.PLAYING,
        lastOperationId = operationId,
    )

    private companion object {
        const val MATCH_ID = "match"
        const val CURRENT_OPERATION = "op-current"
        const val STALE_OPERATION = "op-stale"
        const val NOW = 1_000L
    }
}
