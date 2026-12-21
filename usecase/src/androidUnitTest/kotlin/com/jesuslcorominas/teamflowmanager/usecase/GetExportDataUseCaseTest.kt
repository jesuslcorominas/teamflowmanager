package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.DateRange
import com.jesuslcorominas.teamflowmanager.domain.model.Goal
import com.jesuslcorominas.teamflowmanager.domain.model.Match
import com.jesuslcorominas.teamflowmanager.domain.model.MatchPeriod
import com.jesuslcorominas.teamflowmanager.domain.model.MatchStatus
import com.jesuslcorominas.teamflowmanager.domain.model.PeriodType
import com.jesuslcorominas.teamflowmanager.domain.model.Player
import com.jesuslcorominas.teamflowmanager.domain.model.PlayerTimeHistory
import com.jesuslcorominas.teamflowmanager.domain.model.Position
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetExportDataUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.GoalRepository
import com.jesuslcorominas.teamflowmanager.usecase.repository.MatchRepository
import com.jesuslcorominas.teamflowmanager.usecase.repository.PlayerRepository
import com.jesuslcorominas.teamflowmanager.usecase.repository.PlayerTimeHistoryRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class GetExportDataUseCaseTest {
    private lateinit var playerRepository: PlayerRepository
    private lateinit var matchRepository: MatchRepository
    private lateinit var playerTimeHistoryRepository: PlayerTimeHistoryRepository
    private lateinit var goalRepository: GoalRepository
    private lateinit var useCase: GetExportDataUseCase

    @Before
    fun setup() {
        playerRepository = mockk()
        matchRepository = mockk()
        playerTimeHistoryRepository = mockk()
        goalRepository = mockk()
        useCase = GetExportDataUseCaseImpl(playerRepository, matchRepository, playerTimeHistoryRepository, goalRepository)
    }

    @Test
    fun `invoke should return empty export data when no data`() = runTest {
        every { playerRepository.getAllPlayers() } returns flowOf(emptyList())
        every { matchRepository.getAllMatches() } returns flowOf(emptyList())
        every { playerTimeHistoryRepository.getAllPlayerTimeHistory() } returns flowOf(emptyList())
        every { goalRepository.getAllTeamGoals() } returns flowOf(emptyList())

        val result = useCase.invoke().first()

        assertTrue(result.playerStats.isEmpty())
        assertTrue(result.topScorers.isEmpty())
        assertTrue(result.matchResults.isEmpty())
    }

    @Test
    fun `invoke should calculate correct player stats from time history and goals`() = runTest {
        val player = createPlayer("1")
        val finishedMatch = createFinishedMatch("1")
        val timeHistory = listOf(
            PlayerTimeHistory(playerId = "1", matchId = "1", elapsedTimeMillis = 60000L, savedAtMillis = 0L),
            PlayerTimeHistory(playerId = "1", matchId = "2", elapsedTimeMillis = 120000L, savedAtMillis = 0L),
        )
        val goals = listOf(
            Goal(id = "1", matchId = "1", scorerId = "1", goalTimeMillis = 100L, matchElapsedTimeMillis = 100L, isOpponentGoal = false),
        )

        every { playerRepository.getAllPlayers() } returns flowOf(listOf(player))
        every { matchRepository.getAllMatches() } returns flowOf(listOf(finishedMatch))
        every { playerTimeHistoryRepository.getAllPlayerTimeHistory() } returns flowOf(timeHistory)
        every { goalRepository.getAllTeamGoals() } returns flowOf(goals)

        val result = useCase.invoke().first()

        assertEquals(1, result.playerStats.size)
        val stats = result.playerStats[0]
        assertEquals(3.0, stats.totalTimeMinutes, 0.01) // (60000+120000)/60000
        assertEquals(2, stats.matchesPlayed)
        assertEquals(1, stats.goalsScored)
    }

    @Test
    fun `invoke should only include finished matches in matchResults`() = runTest {
        val finishedMatch = createFinishedMatch("1")
        val scheduledMatch = Match(
            id = "2", teamName = "Team A", opponent = "Opp", location = "Stadium",
            periodType = PeriodType.HALF_TIME, captainId = "1", status = MatchStatus.SCHEDULED,
            dateTime = 2000L,
        )

        every { playerRepository.getAllPlayers() } returns flowOf(emptyList())
        every { matchRepository.getAllMatches() } returns flowOf(listOf(finishedMatch, scheduledMatch))
        every { playerTimeHistoryRepository.getAllPlayerTimeHistory() } returns flowOf(emptyList())
        every { goalRepository.getAllTeamGoals() } returns flowOf(emptyList())

        val result = useCase.invoke().first()

        assertEquals(1, result.matchResults.size) // Only FINISHED match
        assertEquals("1", result.matchResults[0].match.id)
    }

    @Test
    fun `invoke should include only players with goals in topScorers`() = runTest {
        val player1 = createPlayer("1")
        val player2 = createPlayer("2")
        val goals = listOf(
            Goal(id = "1", matchId = "1", scorerId = "1", goalTimeMillis = 100L, matchElapsedTimeMillis = 100L, isOpponentGoal = false),
        )

        every { playerRepository.getAllPlayers() } returns flowOf(listOf(player1, player2))
        every { matchRepository.getAllMatches() } returns flowOf(emptyList())
        every { playerTimeHistoryRepository.getAllPlayerTimeHistory() } returns flowOf(emptyList())
        every { goalRepository.getAllTeamGoals() } returns flowOf(goals)

        val result = useCase.invoke().first()

        // Only player1 scored goals, player2 should not be in topScorers
        assertEquals(1, result.topScorers.size)
        assertEquals("1", result.topScorers[0].player.id)
        assertEquals(1, result.topScorers[0].totalGoals)
    }

    @Test
    fun `givenMultiplePlayersWithDifferentTotalTimes_whenInvoke_thenPlayerStatsSortedByTotalTimeDescending`() = runTest {
        // Given
        val player1 = createPlayer("1")
        val player2 = createPlayer("2")
        val timeHistory = listOf(
            PlayerTimeHistory(playerId = "1", matchId = "1", elapsedTimeMillis = 60000L, savedAtMillis = 0L),  // 1 min
            PlayerTimeHistory(playerId = "2", matchId = "1", elapsedTimeMillis = 120000L, savedAtMillis = 0L), // 2 min
        )

        every { playerRepository.getAllPlayers() } returns flowOf(listOf(player1, player2))
        every { matchRepository.getAllMatches() } returns flowOf(emptyList())
        every { playerTimeHistoryRepository.getAllPlayerTimeHistory() } returns flowOf(timeHistory)
        every { goalRepository.getAllTeamGoals() } returns flowOf(emptyList())

        // When
        val result = useCase.invoke().first()

        // Then - player2 has more total time, should appear first
        assertEquals(2, result.playerStats.size)
        assertEquals("2", result.playerStats[0].player.id)
        assertEquals("1", result.playerStats[1].player.id)
    }

    @Test
    fun `givenMultipleFinishedMatchesWithDifferentDates_whenInvoke_thenMatchResultsSortedByDateAscending`() = runTest {
        // Given
        val match1 = createFinishedMatch("1").copy(dateTime = 3000L)
        val match2 = createFinishedMatch("2").copy(dateTime = 1000L)
        val match3 = createFinishedMatch("3").copy(dateTime = 2000L)

        every { playerRepository.getAllPlayers() } returns flowOf(emptyList())
        every { matchRepository.getAllMatches() } returns flowOf(listOf(match1, match2, match3))
        every { playerTimeHistoryRepository.getAllPlayerTimeHistory() } returns flowOf(emptyList())
        every { goalRepository.getAllTeamGoals() } returns flowOf(emptyList())

        // When
        val result = useCase.invoke().first()

        // Then - sorted by date ascending
        assertEquals(3, result.matchResults.size)
        assertEquals(1000L, result.matchResults[0].date)
        assertEquals(2000L, result.matchResults[1].date)
        assertEquals(3000L, result.matchResults[2].date)
    }

    @Test
    fun `givenMultipleScorersWithDifferentGoalCounts_whenInvoke_thenTopScorersSortedByGoalsDescending`() = runTest {
        // Given
        val player1 = createPlayer("1")
        val player2 = createPlayer("2")
        val goals = listOf(
            Goal(id = "1", matchId = "1", scorerId = "1", goalTimeMillis = 100L, matchElapsedTimeMillis = 100L, isOpponentGoal = false),
            Goal(id = "2", matchId = "1", scorerId = "2", goalTimeMillis = 200L, matchElapsedTimeMillis = 200L, isOpponentGoal = false),
            Goal(id = "3", matchId = "2", scorerId = "2", goalTimeMillis = 300L, matchElapsedTimeMillis = 300L, isOpponentGoal = false),
        )

        every { playerRepository.getAllPlayers() } returns flowOf(listOf(player1, player2))
        every { matchRepository.getAllMatches() } returns flowOf(emptyList())
        every { playerTimeHistoryRepository.getAllPlayerTimeHistory() } returns flowOf(emptyList())
        every { goalRepository.getAllTeamGoals() } returns flowOf(goals)

        // When
        val result = useCase.invoke().first()

        // Then - player2 has 2 goals, should appear first
        assertEquals(2, result.topScorers.size)
        assertEquals("2", result.topScorers[0].player.id)
        assertEquals(2, result.topScorers[0].totalGoals)
        assertEquals("1", result.topScorers[1].player.id)
        assertEquals(1, result.topScorers[1].totalGoals)
    }

    @Test
    fun `givenFinishedMatchWithNullDateTime_whenInvoke_thenMatchExcludedFromMatchResults`() = runTest {
        // Given
        val matchWithDateTime = createFinishedMatch("1")
        val matchWithoutDateTime = Match(
            id = "2", teamName = "Team A", opponent = "Opp", location = "Stadium",
            periodType = PeriodType.HALF_TIME, captainId = "1",
            status = MatchStatus.FINISHED, dateTime = null,
        )

        every { playerRepository.getAllPlayers() } returns flowOf(emptyList())
        every { matchRepository.getAllMatches() } returns flowOf(listOf(matchWithDateTime, matchWithoutDateTime))
        every { playerTimeHistoryRepository.getAllPlayerTimeHistory() } returns flowOf(emptyList())
        every { goalRepository.getAllTeamGoals() } returns flowOf(emptyList())

        // When
        val result = useCase.invoke().first()

        // Then - only the match with a dateTime is included
        assertEquals(1, result.matchResults.size)
        assertEquals("1", result.matchResults[0].match.id)
    }

    @Test
    fun `givenPlayerWithNoMatchHistory_whenInvoke_thenAverageTimeIsZeroAndMatchesPlayedIsZero`() = runTest {
        // Given
        val player = createPlayer("1")

        every { playerRepository.getAllPlayers() } returns flowOf(listOf(player))
        every { matchRepository.getAllMatches() } returns flowOf(emptyList())
        every { playerTimeHistoryRepository.getAllPlayerTimeHistory() } returns flowOf(emptyList())
        every { goalRepository.getAllTeamGoals() } returns flowOf(emptyList())

        // When
        val result = useCase.invoke().first()

        // Then
        assertEquals(1, result.playerStats.size)
        assertEquals(0, result.playerStats[0].matchesPlayed)
        assertEquals(0.0, result.playerStats[0].averageTimePerMatch, 0.001)
        assertEquals(0.0, result.playerStats[0].totalTimeMinutes, 0.001)
    }

    @Test
    fun `givenFinishedMatchWithIsHomeFalse_whenInvoke_thenMatchExportResultPreservesIsHomeAndGoalsWithoutInversion`() = runTest {
        // Given: an away match with teamGoals=2, opponentGoals=1
        val awayMatch = createFinishedMatch("away-1").copy(isHome = false, goals = 2, opponentGoals = 1)

        every { playerRepository.getAllPlayers() } returns flowOf(emptyList())
        every { matchRepository.getAllMatches() } returns flowOf(listOf(awayMatch))
        every { playerTimeHistoryRepository.getAllPlayerTimeHistory() } returns flowOf(emptyList())
        every { goalRepository.getAllTeamGoals() } returns flowOf(emptyList())

        // When
        val result = useCase.invoke().first()

        // Then: isHome is propagated as-is; teamGoals/opponentGoals are NOT inverted
        assertEquals(1, result.matchResults.size)
        val exportResult = result.matchResults[0]
        assertEquals(false, exportResult.match.isHome)
        assertEquals(2, exportResult.teamGoals)
        assertEquals(1, exportResult.opponentGoals)
    }

    @Test
    fun `invoke should limit every figure to the matches played within the range`() = runTest {
        // Given
        val inside = createFinishedMatch("inside").copy(dateTime = 1500L, squadCallUpIds = listOf("1"))
        val outside = createFinishedMatch("outside").copy(dateTime = 2001L, squadCallUpIds = listOf("1"))
        val undated = createFinishedMatch("undated").copy(dateTime = null, squadCallUpIds = listOf("1"))
        val archived = createFinishedMatch("archived").copy(dateTime = 1000L, archived = true)
        val matchIds = listOf("inside", "outside", "undated", "archived")
        every { playerRepository.getAllPlayers() } returns flowOf(listOf(createPlayer("1")))
        every { matchRepository.getAllMatches() } returns flowOf(listOf(inside, outside, undated))
        every { matchRepository.getArchivedMatches() } returns flowOf(listOf(archived))
        every { playerTimeHistoryRepository.getAllPlayerTimeHistory() } returns flowOf(
            matchIds.map { PlayerTimeHistory(playerId = "1", matchId = it, elapsedTimeMillis = 60000L, savedAtMillis = 0L) },
        )
        every { goalRepository.getAllTeamGoals() } returns flowOf(
            matchIds.map {
                Goal(id = it, matchId = it, scorerId = "1", goalTimeMillis = 0L, matchElapsedTimeMillis = 0L, isOpponentGoal = false)
            },
        )
        val range = DateRange(1000L, 2000L)

        // When
        val result = useCase.invoke(range).first()

        // Then
        val stats = result.playerStats.single()
        assertEquals(1, stats.matchesCalledUp)
        assertEquals(2, stats.matchesPlayed)
        assertEquals(2.0, stats.totalTimeMinutes, 0.01)
        assertEquals(1.0, stats.averageTimePerMatch, 0.01)
        assertEquals(2, stats.goalsScored)
        assertEquals(2, result.topScorers.single().totalGoals)
        assertEquals(listOf("inside"), result.matchResults.map { it.match.id })
        assertEquals(range, result.dateRange)
    }

    private fun createPlayer(id: String) = Player(
        id = id,
        firstName = "Player",
        lastName = id,
        number = id.toInt(),
        positions = listOf(Position.Forward),
        teamId = "1",
        isCaptain = false,
    )

    private fun createFinishedMatch(id: String) = Match(
        id = id,
        teamName = "Team A",
        opponent = "Opponent",
        location = "Stadium",
        periodType = PeriodType.HALF_TIME,
        captainId = "1",
        status = MatchStatus.FINISHED,
        dateTime = 1000L,
        goals = 2,
        opponentGoals = 1,
        periods = listOf(
            MatchPeriod(periodNumber = 1, periodDuration = 1500000L, startTimeMillis = 0L, endTimeMillis = 1500000L),
        ),
    )
}
