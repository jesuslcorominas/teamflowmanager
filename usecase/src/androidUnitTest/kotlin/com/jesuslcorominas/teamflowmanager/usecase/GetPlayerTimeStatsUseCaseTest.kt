package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.DateRange
import com.jesuslcorominas.teamflowmanager.domain.model.Match
import com.jesuslcorominas.teamflowmanager.domain.model.MatchStatus
import com.jesuslcorominas.teamflowmanager.domain.model.PeriodType
import com.jesuslcorominas.teamflowmanager.domain.model.Player
import com.jesuslcorominas.teamflowmanager.domain.model.PlayerTimeHistory
import com.jesuslcorominas.teamflowmanager.domain.model.Position
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPlayerTimeStatsUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.MatchRepository
import com.jesuslcorominas.teamflowmanager.usecase.repository.PlayerRepository
import com.jesuslcorominas.teamflowmanager.usecase.repository.PlayerTimeHistoryRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class GetPlayerTimeStatsUseCaseTest {
    private lateinit var playerRepository: PlayerRepository
    private lateinit var matchRepository: MatchRepository
    private lateinit var playerTimeHistoryRepository: PlayerTimeHistoryRepository
    private lateinit var useCase: GetPlayerTimeStatsUseCase

    @Before
    fun setup() {
        playerRepository = mockk()
        matchRepository = mockk()
        playerTimeHistoryRepository = mockk()
        useCase = GetPlayerTimeStatsUseCaseImpl(playerRepository, playerTimeHistoryRepository, matchRepository)
    }

    @Test
    fun `invoke should return empty list when no players`() = runTest {
        every { playerRepository.getAllPlayers() } returns flowOf(emptyList())
        every { playerTimeHistoryRepository.getAllPlayerTimeHistory() } returns flowOf(emptyList())

        val result = useCase.invoke().first()

        assertTrue(result.isEmpty())
    }

    @Test
    fun `invoke should return correct time minutes and matches played per player`() = runTest {
        val player1 = createPlayer("1", 10)
        val player2 = createPlayer("2", 7)
        val history = listOf(
            PlayerTimeHistory(playerId = "1", matchId = "1", elapsedTimeMillis = 60000L, savedAtMillis = 0L),
            PlayerTimeHistory(playerId = "1", matchId = "2", elapsedTimeMillis = 120000L, savedAtMillis = 0L),
            PlayerTimeHistory(playerId = "2", matchId = "1", elapsedTimeMillis = 90000L, savedAtMillis = 0L),
        )
        every { playerRepository.getAllPlayers() } returns flowOf(listOf(player1, player2))
        every { playerTimeHistoryRepository.getAllPlayerTimeHistory() } returns flowOf(history)

        val result = useCase.invoke().first()

        assertEquals(2, result.size)
        // Sorted descending by total time: player1 (3 min) first
        val stats1 = result.find { it.player.id == "1" }!!
        assertEquals(3.0, stats1.totalTimeMinutes, 0.01) // (60000+120000)/60000
        assertEquals(2, stats1.matchesPlayed)

        val stats2 = result.find { it.player.id == "2" }!!
        assertEquals(1.5, stats2.totalTimeMinutes, 0.01) // 90000/60000
        assertEquals(1, stats2.matchesPlayed)
    }

    @Test
    fun `invoke should return zero stats for player with no history`() = runTest {
        val player = createPlayer("1", 10)
        every { playerRepository.getAllPlayers() } returns flowOf(listOf(player))
        every { playerTimeHistoryRepository.getAllPlayerTimeHistory() } returns flowOf(emptyList())

        val result = useCase.invoke().first()

        assertEquals(1, result.size)
        assertEquals(0.0, result[0].totalTimeMinutes, 0.01)
        assertEquals(0, result[0].matchesPlayed)
    }

    @Test
    fun `invoke should not query matches when range is unbounded`() = runTest {
        every { playerRepository.getAllPlayers() } returns flowOf(listOf(createPlayer("1", 10)))
        every { playerTimeHistoryRepository.getAllPlayerTimeHistory() } returns flowOf(listOf(createHistory("deleted")))

        val result = useCase.invoke(DateRange.ALL).first()

        assertEquals(1, result[0].matchesPlayed)
        verify(exactly = 0) { matchRepository.getAllMatches() }
        verify(exactly = 0) { matchRepository.getArchivedMatches() }
    }

    @Test
    fun `invoke should only add up matches played within the range`() = runTest {
        every { playerRepository.getAllPlayers() } returns flowOf(listOf(createPlayer("1", 10)))
        every { matchRepository.getAllMatches() } returns flowOf(
            listOf(
                createMatch("before", 999L),
                createMatch("first", 1000L),
                createMatch("last", 2000L),
                createMatch("after", 2001L),
                createMatch("undated", null),
            ),
        )
        every { matchRepository.getArchivedMatches() } returns flowOf(
            listOf(createMatch("archived", 1500L, archived = true), createMatch("archivedBefore", 500L, archived = true)),
        )
        every { playerTimeHistoryRepository.getAllPlayerTimeHistory() } returns flowOf(
            listOf("before", "first", "last", "after", "undated", "archived", "archivedBefore", "deleted").map { createHistory(it) },
        )

        val result = useCase.invoke(DateRange(1000L, 2000L)).first()

        assertEquals(3, result[0].matchesPlayed)
        assertEquals(3.0, result[0].totalTimeMinutes, 0.01)
    }

    @Test
    fun `invoke should use the match date instead of the saved date`() = runTest {
        every { playerRepository.getAllPlayers() } returns flowOf(listOf(createPlayer("1", 10)))
        every { matchRepository.getAllMatches() } returns flowOf(listOf(createMatch("inside", 1500L), createMatch("outside", 5000L)))
        every { matchRepository.getArchivedMatches() } returns flowOf(emptyList())
        every { playerTimeHistoryRepository.getAllPlayerTimeHistory() } returns flowOf(
            listOf(
                createHistory("inside", elapsedTimeMillis = 60000L, savedAtMillis = 5000L),
                createHistory("outside", elapsedTimeMillis = 120000L, savedAtMillis = 1500L),
            ),
        )

        val result = useCase.invoke(DateRange(1000L, 2000L)).first()

        assertEquals(1.0, result[0].totalTimeMinutes, 0.01)
    }

    @Test
    fun `invoke should keep players without time in the range`() = runTest {
        every { playerRepository.getAllPlayers() } returns flowOf(listOf(createPlayer("1", 10)))
        every { matchRepository.getAllMatches() } returns flowOf(emptyList())
        every { matchRepository.getArchivedMatches() } returns flowOf(emptyList())
        every { playerTimeHistoryRepository.getAllPlayerTimeHistory() } returns flowOf(listOf(createHistory("1")))

        val result = useCase.invoke(DateRange(1000L, 2000L)).first()

        assertEquals(1, result.size)
        assertEquals(0.0, result[0].totalTimeMinutes, 0.01)
    }

    private fun createHistory(
        matchId: String,
        elapsedTimeMillis: Long = 60000L,
        savedAtMillis: Long = 1500L,
    ) = PlayerTimeHistory(playerId = "1", matchId = matchId, elapsedTimeMillis = elapsedTimeMillis, savedAtMillis = savedAtMillis)

    private fun createPlayer(id: String, number: Int) = Player(
        id = id,
        firstName = "Player",
        lastName = "Test",
        number = number,
        positions = listOf(Position.Forward),
        teamId = "1",
        isCaptain = false,
    )

    private fun createMatch(id: String, dateTime: Long?, archived: Boolean = false) = Match(
        id = id,
        teamName = "Team A",
        opponent = "Opponent",
        location = "Stadium",
        dateTime = dateTime,
        periodType = PeriodType.HALF_TIME,
        status = MatchStatus.FINISHED,
        archived = archived,
    )
}
