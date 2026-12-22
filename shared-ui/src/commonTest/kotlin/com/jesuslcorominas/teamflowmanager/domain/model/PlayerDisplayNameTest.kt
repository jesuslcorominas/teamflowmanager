package com.jesuslcorominas.teamflowmanager.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals

class PlayerDisplayNameTest {
    private fun player(
        firstName: String,
        lastName: String,
        jerseyName: String = "",
    ) = Player(
        id = "1",
        firstName = firstName,
        lastName = lastName,
        number = 7,
        positions = emptyList(),
        teamId = "team",
        isCaptain = false,
        jerseyName = jerseyName,
    )

    @Test
    fun `shows the shirt name instead of the first name and surname`() {
        assertEquals("Tino", player("Martin", "Guerra", jerseyName = "Tino").displayName)
    }

    @Test
    fun `trims the shirt name`() {
        assertEquals("Tino", player("Martin", "Guerra", jerseyName = " Tino ").displayName)
    }

    @Test
    fun `falls back to the first name without the surname when there is no shirt name`() {
        assertEquals("Martin", player("Martin", "Guerra").displayName)
    }

    @Test
    fun `falls back to the first name when the shirt name is only whitespace`() {
        assertEquals("Martin", player("Martin", "Guerra", jerseyName = "   ").displayName)
    }

    @Test
    fun `falls back to the surname when the other names are blank`() {
        assertEquals("Guerra", player("", "Guerra").displayName)
    }

    @Test
    fun `is empty when every name is blank`() {
        assertEquals("", player("", "").displayName)
    }
}
