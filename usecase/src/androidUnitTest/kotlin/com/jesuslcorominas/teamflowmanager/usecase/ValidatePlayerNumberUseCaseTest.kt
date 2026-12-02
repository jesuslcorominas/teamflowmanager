package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.Player
import com.jesuslcorominas.teamflowmanager.domain.model.PlayerNumberError
import com.jesuslcorominas.teamflowmanager.domain.model.Position
import com.jesuslcorominas.teamflowmanager.domain.usecase.ValidatePlayerNumberUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.PlayerRepository
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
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
        every { playerRepository.getAllPlayers() } returns flowOf(listOf(teammate))
        coEvery { playerRepository.getPlayerById(any()) } returns null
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
        coEvery { playerRepository.getPlayerById("me") } returns makePlayer(id = "me", number = 10)

        assertEquals(PlayerNumberError.ALREADY_TAKEN, validatePlayerNumber("me", 7))
    }

    @Test
    fun `edited player can keep its own number`() = runTest {
        val me = makePlayer(id = "me", number = 10)
        every { playerRepository.getAllPlayers() } returns flowOf(listOf(teammate, me))
        coEvery { playerRepository.getPlayerById("me") } returns me

        assertNull(validatePlayerNumber("me", 10))
    }

    @Test
    fun `edited player keeps a stored out of range number without error`() = runTest {
        coEvery { playerRepository.getPlayerById("me") } returns makePlayer(id = "me", number = 100)

        assertNull(validatePlayerNumber("me", 100))
    }

    @Test
    fun `edited player keeps a stored duplicated number without error`() = runTest {
        val me = makePlayer(id = "me", number = 7)
        every { playerRepository.getAllPlayers() } returns flowOf(listOf(teammate, me))
        coEvery { playerRepository.getPlayerById("me") } returns me

        assertNull(validatePlayerNumber("me", 7))
    }

    @Test
    fun `edited player changing a stored out of range number must pick a valid one`() = runTest {
        coEvery { playerRepository.getPlayerById("me") } returns makePlayer(id = "me", number = 100)

        assertEquals(PlayerNumberError.OUT_OF_RANGE, validatePlayerNumber("me", 120))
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
