package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.DateRange
import com.jesuslcorominas.teamflowmanager.domain.model.Match
import com.jesuslcorominas.teamflowmanager.domain.model.MatchResultsSummary
import com.jesuslcorominas.teamflowmanager.domain.model.MatchStatus
import com.jesuslcorominas.teamflowmanager.domain.model.PeriodType
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetMatchResultsSummaryUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.MatchRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class GetMatchResultsSummaryUseCaseTest {
    private lateinit var matchRepository: MatchRepository
    private lateinit var useCase: GetMatchResultsSummaryUseCase

    @Before
    fun setup() {
        matchRepository = mockk()
        useCase = GetMatchResultsSummaryUseCaseImpl(matchRepository)
    }

    @Test
    fun `wins, draws and losses are counted from the team side at home and away`() = runTest {
        givenMatches(
            active = listOf(
                match("1", goals = 3, opponentGoals = 1, isHome = true),
                match("2", goals = 2, opponentGoals = 0, isHome = false),
                match("3", goals = 1, opponentGoals = 0, isHome = false),
                match("4", goals = 0, opponentGoals = 0, isHome = true),
                match("5", goals = 2, opponentGoals = 2, isHome = false),
                match("6", goals = 0, opponentGoals = 4, isHome = false),
            ),
        )

        val summary = useCase().first()

        assertEquals(MatchResultsSummary(wins = 3, draws = 2, losses = 1), summary)
        assertEquals(6, summary.played)
    }

    @Test
    fun `only finished matches count`() = runTest {
        givenMatches(
            active = MatchStatus.entries.mapIndexed { index, status -> match("$index", goals = 1, status = status) },
        )

        assertEquals(MatchResultsSummary(wins = 1), useCase().first())
    }

    @Test
    fun `finished archived matches count and the rest of the archived do not`() = runTest {
        givenMatches(
            active = listOf(match("1", goals = 1)),
            archived = listOf(
                match("2", opponentGoals = 1, archived = true),
                match("3", opponentGoals = 1, archived = true, status = MatchStatus.SCHEDULED),
            ),
        )

        assertEquals(MatchResultsSummary(wins = 1, losses = 1), useCase().first())
    }

    @Test
    fun `a match present in both lists counts once`() = runTest {
        val match = match("1", goals = 1)
        givenMatches(active = listOf(match), archived = listOf(match.copy(archived = true)))

        assertEquals(MatchResultsSummary(wins = 1), useCase().first())
    }

    @Test
    fun `a bounded range includes both limits and leaves out undated matches`() = runTest {
        givenMatches(
            active = listOf(
                match("start", goals = 1, dateTime = RANGE.startMillis),
                match("before", opponentGoals = 1, dateTime = RANGE.startMillis!! - 1),
                match("undated", opponentGoals = 1, dateTime = null),
            ),
            archived = listOf(
                match("end", goals = 0, dateTime = RANGE.endMillis),
                match("after", opponentGoals = 1, dateTime = RANGE.endMillis!! + 1),
            ),
        )

        assertEquals(MatchResultsSummary(wins = 1, draws = 1), useCase(RANGE).first())
    }

    @Test
    fun `undated matches count without a range`() = runTest {
        givenMatches(active = listOf(match("1", goals = 1, dateTime = null)))

        assertEquals(MatchResultsSummary(wins = 1), useCase().first())
    }

    @Test
    fun `without matches the summary is zero`() = runTest {
        givenMatches()

        assertEquals(MatchResultsSummary(), useCase().first())
        assertEquals(0, useCase().first().played)
    }

    @Test
    fun `a failure reading the archived matches fails instead of giving a partial total`() = runTest {
        every { matchRepository.getAllMatches() } returns flowOf(listOf(match("1", goals = 1)))
        every { matchRepository.getArchivedMatches() } returns failingFlow()

        assertFailsWithoutEmitting(useCase())
    }

    @Test
    fun `a failure reading the active matches fails instead of giving a partial total`() = runTest {
        every { matchRepository.getAllMatches() } returns failingFlow()
        every { matchRepository.getArchivedMatches() } returns flowOf(listOf(match("1", goals = 1)))

        assertFailsWithoutEmitting(useCase())
    }

    private suspend fun assertFailsWithoutEmitting(summaries: Flow<MatchResultsSummary>) {
        var failure: Throwable? = null

        val emitted = summaries.catch { failure = it }.toList()

        assertTrue(emitted.isEmpty())
        assertEquals("matches unavailable", failure?.message)
    }

    private fun failingFlow(): Flow<List<Match>> = flow { throw IllegalStateException("matches unavailable") }

    private fun givenMatches(
        active: List<Match> = emptyList(),
        archived: List<Match> = emptyList(),
    ) {
        every { matchRepository.getAllMatches() } returns flowOf(active)
        every { matchRepository.getArchivedMatches() } returns flowOf(archived)
    }

    private fun match(
        id: String,
        goals: Int = 0,
        opponentGoals: Int = 0,
        isHome: Boolean = true,
        status: MatchStatus = MatchStatus.FINISHED,
        archived: Boolean = false,
        dateTime: Long? = 1_500L,
    ) = Match(
        id = id,
        teamName = "Team",
        opponent = "Opponent",
        location = "Stadium",
        dateTime = dateTime,
        periodType = PeriodType.HALF_TIME,
        status = status,
        archived = archived,
        goals = goals,
        opponentGoals = opponentGoals,
        isHome = isHome,
    )

    private companion object {
        val RANGE = DateRange(startMillis = 1_000L, endMillis = 2_000L)
    }
}
