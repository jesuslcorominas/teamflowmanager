package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.Player
import com.jesuslcorominas.teamflowmanager.domain.model.PlayerNumberError
import com.jesuslcorominas.teamflowmanager.domain.model.Position
import com.jesuslcorominas.teamflowmanager.domain.usecase.ValidatePlayerNumberUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.PlayerRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class ValidatePlayerNumberUseCaseTest {

    private lateinit var playerRepository: PlayerRepository
    private lateinit var validatePlayerNumber: ValidatePlayerNumberUseCase

    private val teammate = makePlayer(id = "teammate", number = 7)

    @Before
    fun setup() {
        playerRepository = mockk()
        givenTeam(teammate)
        validatePlayerNumber = ValidatePlayerNumberUseCaseImpl(playerRepository)
    }

    @Test
    fun `zero is out of range`() = runTest {
        assertEquals(PlayerNumberError.OUT_OF_RANGE, validatePlayerNumber("", 0))
    }

    @Test
    fun `three digit number is out of range`() = runTest {
        assertEquals(PlayerNumberError.OUT_OF_RANGE, validatePlayerNumber("", 100))
    }

    @Test
    fun `range bounds are valid`() = runTest {
        assertNull(validatePlayerNumber("", 1))
        assertNull(validatePlayerNumber("", 99))
    }

    @Test
    fun `new player cannot take a teammate number`() = runTest {
        assertEquals(PlayerNumberError.ALREADY_TAKEN, validatePlayerNumber("", 7))
    }

    @Test
    fun `edited player cannot take a teammate number`() = runTest {
        givenTeam(teammate, makePlayer(id = "me", number = 10))

        assertEquals(PlayerNumberError.ALREADY_TAKEN, validatePlayerNumber("me", 7))
    }

    @Test
    fun `edited player can keep its own number`() = runTest {
        givenTeam(teammate, makePlayer(id = "me", number = 10))

        assertNull(validatePlayerNumber("me", 10))
    }

    @Test
    fun `edited player can move to a free number`() = runTest {
        givenTeam(teammate, makePlayer(id = "me", number = 10))

        assertNull(validatePlayerNumber("me", 12))
    }

    @Test
    fun `edited player missing from the team is checked like a new number`() = runTest {
        assertEquals(PlayerNumberError.ALREADY_TAKEN, validatePlayerNumber("me", 7))
        assertNull(validatePlayerNumber("me", 8))
    }

    @Test
    fun `edited player keeps a stored out of range number without error`() = runTest {
        givenTeam(teammate, makePlayer(id = "me", number = 100))

        assertNull(validatePlayerNumber("me", 100))
    }

    @Test
    fun `edited player keeps a stored duplicated number without error`() = runTest {
        givenTeam(teammate, makePlayer(id = "me", number = 7))

        assertNull(validatePlayerNumber("me", 7))
    }

    @Test
    fun `edited player changing a stored out of range number must pick a valid one`() = runTest {
        givenTeam(teammate, makePlayer(id = "me", number = 100))

        assertEquals(PlayerNumberError.OUT_OF_RANGE, validatePlayerNumber("me", 120))
    }

    @Test
    fun `a failed team read rejects the number instead of letting it through`() = runTest {
        coEvery { playerRepository.getTeamPlayersFromServer() } throws IllegalStateException("offline")

        assertEquals(PlayerNumberError.CHECK_FAILED, validatePlayerNumber("", 7))
    }

    @Test
    fun `a failed team read does not report a stored number as out of range`() = runTest {
        coEvery { playerRepository.getTeamPlayersFromServer() } throws IllegalStateException("offline")

        assertEquals(PlayerNumberError.CHECK_FAILED, validatePlayerNumber("me", 100))
    }

    private fun givenTeam(vararg players: Player) {
        coEvery { playerRepository.getTeamPlayersFromServer() } returns players.toList()
    }

    private fun makePlayer(
        id: String,
        number: Int,
    ) = Player(
        id = id,
        firstName = "John",
        lastName = "Doe",
        number = number,
        positions = listOf(Position.Forward),
        teamId = "team",
        isCaptain = false,
    )
}
