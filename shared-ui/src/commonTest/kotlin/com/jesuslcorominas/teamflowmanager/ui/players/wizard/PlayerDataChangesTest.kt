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
        number: String = "",
        isCaptain: Boolean = false,
        imageUri: String? = null,
    ) = hasPendingPlayerDataChanges(
        firstName = firstName,
        lastName = lastName,
        number = number,
        isCaptain = isCaptain,
        initialFirstName = "",
        initialLastName = "",
        initialNumber = "",
        initialIsCaptain = false,
        imageUri = imageUri,
        initialImageUri = null,
    )

    private fun existingPlayer(
        firstName: String = "John",
        lastName: String = "Doe",
        number: String = "10",
        isCaptain: Boolean = false,
        imageUri: String? = "gs://bucket/john.jpg",
    ) = hasPendingPlayerDataChanges(
        firstName = firstName,
        lastName = lastName,
        number = number,
        isCaptain = isCaptain,
        initialFirstName = "John",
        initialLastName = "Doe",
        initialNumber = "10",
        initialIsCaptain = false,
        imageUri = imageUri,
        initialImageUri = "gs://bucket/john.jpg",
    )

    @Test
    fun `new player left empty is not a change`() {
        assertFalse(newPlayer())
    }

    @Test
    fun `new player with any field filled is a change`() {
        assertTrue(newPlayer(firstName = "Alice"))
        assertTrue(newPlayer(lastName = "Smith"))
        assertTrue(newPlayer(number = "7"))
        assertTrue(newPlayer(isCaptain = true))
        assertTrue(newPlayer(imageUri = "content://photo"))
    }

    @Test
    fun `existing player left as loaded is not a change`() {
        assertFalse(existingPlayer())
    }

    @Test
    fun `existing player with any field edited is a change`() {
        assertTrue(existingPlayer(firstName = "Johnny"))
        assertTrue(existingPlayer(lastName = "Roe"))
        assertTrue(existingPlayer(number = "11"))
        assertTrue(existingPlayer(isCaptain = true))
        assertTrue(existingPlayer(imageUri = null))
    }

    @Test
    fun `without image arguments only the text fields and captain count`() {
        val untouched =
            hasPendingPlayerDataChanges(
                firstName = "John",
                lastName = "Doe",
                number = "10",
                isCaptain = true,
                initialFirstName = "John",
                initialLastName = "Doe",
                initialNumber = "10",
                initialIsCaptain = true,
            )
        assertFalse(untouched)
    }
}
