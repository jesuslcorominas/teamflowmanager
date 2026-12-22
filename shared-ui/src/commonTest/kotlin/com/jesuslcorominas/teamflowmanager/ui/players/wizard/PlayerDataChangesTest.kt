package com.jesuslcorominas.teamflowmanager.ui.players.wizard

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * "Cancel" on the first step of the player wizard warns only when the user changed something (#511),
 * both when creating a player and when editing one.
 */
class PlayerDataChangesTest {
    private fun newPlayer(
        firstName: String = "",
        lastName: String = "",
        jerseyName: String = "",
        number: String = "",
        isCaptain: Boolean = false,
    ) = hasPendingPlayerDataChanges(
        firstName = firstName,
        lastName = lastName,
        jerseyName = jerseyName,
        number = number,
        isCaptain = isCaptain,
        initialFirstName = "",
        initialLastName = "",
        initialJerseyName = "",
        initialNumber = "",
        initialIsCaptain = false,
    )

    private fun existingPlayer(
        firstName: String = "John",
        lastName: String = "Doe",
        jerseyName: String = "Jonny",
        number: String = "10",
        isCaptain: Boolean = false,
    ) = hasPendingPlayerDataChanges(
        firstName = firstName,
        lastName = lastName,
        jerseyName = jerseyName,
        number = number,
        isCaptain = isCaptain,
        initialFirstName = "John",
        initialLastName = "Doe",
        initialJerseyName = "Jonny",
        initialNumber = "10",
        initialIsCaptain = false,
    )

    @Test
    fun `new player left empty is not a change`() {
        assertFalse(newPlayer())
    }

    @Test
    fun `new player with any field filled is a change`() {
        assertTrue(newPlayer(firstName = "Alice"))
        assertTrue(newPlayer(lastName = "Smith"))
        assertTrue(newPlayer(jerseyName = "Ali"))
        assertTrue(newPlayer(number = "7"))
        assertTrue(newPlayer(isCaptain = true))
    }

    @Test
    fun `existing player left as loaded is not a change`() {
        assertFalse(existingPlayer())
    }

    @Test
    fun `existing player with any field edited is a change`() {
        assertTrue(existingPlayer(firstName = "Johnny"))
        assertTrue(existingPlayer(lastName = "Roe"))
        assertTrue(existingPlayer(jerseyName = "JD"))
        assertTrue(existingPlayer(number = "11"))
        assertTrue(existingPlayer(isCaptain = true))
    }
}
