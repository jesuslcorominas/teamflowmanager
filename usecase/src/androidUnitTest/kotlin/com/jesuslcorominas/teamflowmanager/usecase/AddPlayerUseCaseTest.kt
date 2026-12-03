package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.InvalidPlayerNumberException
import com.jesuslcorominas.teamflowmanager.domain.model.Player
import com.jesuslcorominas.teamflowmanager.domain.model.PlayerNumberError
import com.jesuslcorominas.teamflowmanager.domain.model.Position
import com.jesuslcorominas.teamflowmanager.domain.usecase.AddPlayerUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.ValidatePlayerNumberUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.PlayerRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class AddPlayerUseCaseTest {

    private lateinit var playerRepository: PlayerRepository
    private lateinit var validatePlayerNumber: ValidatePlayerNumberUseCase
    private lateinit var addPlayerUseCase: AddPlayerUseCase

    private val player = Player(
        id = "",
        firstName = "John",
        lastName = "Doe",
        number = 10,
        positions = listOf(Position.Forward),
        teamId = "1",
        isCaptain = false,
    )

    @Before
    fun setup() {
        playerRepository = mockk(relaxed = true)
        validatePlayerNumber = mockk()
        coEvery { validatePlayerNumber(any(), any()) } returns null
        addPlayerUseCase = AddPlayerUseCaseImpl(playerRepository, validatePlayerNumber)
    }

    @Test
    fun `invoke should add player to repository`() = runTest {
        // When
        addPlayerUseCase.invoke(player)

        // Then
        coVerify { validatePlayerNumber("", 10) }
        coVerify { playerRepository.addPlayer(player) }
    }

    @Test
    fun `invoke should reject an invalid number without saving`() = runTest {
        // Given
        coEvery { validatePlayerNumber("", 10) } returns PlayerNumberError.ALREADY_TAKEN

        // When
        val error = runCatching { addPlayerUseCase.invoke(player) }.exceptionOrNull()

        // Then
        assertEquals(PlayerNumberError.ALREADY_TAKEN, (error as InvalidPlayerNumberException).error)
        coVerify(exactly = 0) { playerRepository.addPlayer(any()) }
    }
}
