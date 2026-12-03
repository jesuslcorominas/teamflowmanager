package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.InvalidPlayerNumberException
import com.jesuslcorominas.teamflowmanager.domain.model.Player
import com.jesuslcorominas.teamflowmanager.domain.model.PlayerNumberError
import com.jesuslcorominas.teamflowmanager.domain.model.Position
import com.jesuslcorominas.teamflowmanager.domain.usecase.UpdatePlayerUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.ValidatePlayerNumberUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.PlayerRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class UpdatePlayerUseCaseTest {

    private lateinit var playerRepository: PlayerRepository
    private lateinit var validatePlayerNumber: ValidatePlayerNumberUseCase
    private lateinit var updatePlayerUseCase: UpdatePlayerUseCase

    @Before
    fun setup() {
        playerRepository = mockk()
        validatePlayerNumber = mockk()
        coEvery { validatePlayerNumber(any(), any()) } returns null
        updatePlayerUseCase = UpdatePlayerUseCaseImpl(playerRepository, validatePlayerNumber)
    }

    @Test
    fun `invoke should call repository updatePlayer`() = runTest {
        // Given
        val player = Player(
            id = "1",
            firstName = "John",
            lastName = "Doe",
            number = 10,
            positions = listOf(Position.Forward),
            teamId = "1",
            isCaptain = false,
        )
        coEvery { playerRepository.updatePlayer(player) } just runs

        // When
        updatePlayerUseCase.invoke(player)

        // Then
        coVerify { validatePlayerNumber("1", 10) }
        coVerify { playerRepository.updatePlayer(player) }
    }

    @Test
    fun `invoke should update player with multiple positions`() = runTest {
        // Given
        val player = Player(
            id = "2",
            firstName = "Jane",
            lastName = "Smith",
            number = 8,
            positions = listOf(Position.Midfielder, Position.Defender),
            teamId = "1",
            isCaptain = false,
        )
        coEvery { playerRepository.updatePlayer(player) } just runs

        // When
        updatePlayerUseCase.invoke(player)

        // Then
        coVerify { playerRepository.updatePlayer(player) }
    }

    @Test
    fun `invoke should reject an invalid number without saving`() = runTest {
        // Given
        val player = Player(
            id = "3",
            firstName = "Jane",
            lastName = "Smith",
            number = 7,
            positions = listOf(Position.Midfielder),
            teamId = "1",
            isCaptain = false,
        )
        coEvery { validatePlayerNumber("3", 7) } returns PlayerNumberError.ALREADY_TAKEN

        // When
        val error = runCatching { updatePlayerUseCase.invoke(player) }.exceptionOrNull()

        // Then
        assertEquals(PlayerNumberError.ALREADY_TAKEN, (error as InvalidPlayerNumberException).error)
        coVerify(exactly = 0) { playerRepository.updatePlayer(any()) }
    }
}
