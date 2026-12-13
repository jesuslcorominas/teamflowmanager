package com.jesuslcorominas.teamflowmanager.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchDisplayOrderTest {

    // -------------------------------------------------------------------------
    // resolveDisplayOrder
    // -------------------------------------------------------------------------

    @Test
    fun `resolveDisplayOrder when home returns team on left and opponent on right`() {
        val result = resolveDisplayOrder(
            isHome = true,
            teamName = "Team",
            opponent = "Rival",
            goals = 2,
            opponentGoals = 1,
        )

        assertEquals(DisplayOrder(leftName = "Team", rightName = "Rival", leftGoals = 2, rightGoals = 1), result)
    }

    @Test
    fun `resolveDisplayOrder when away returns opponent on left and team on right`() {
        val result = resolveDisplayOrder(
            isHome = false,
            teamName = "Team",
            opponent = "Rival",
            goals = 2,
            opponentGoals = 1,
        )

        assertEquals(DisplayOrder(leftName = "Rival", rightName = "Team", leftGoals = 1, rightGoals = 2), result)
    }

    // -------------------------------------------------------------------------
    // computeIsHomeDefault — location matches homeGround (case and spaces)
    // -------------------------------------------------------------------------

    @Test
    fun `computeIsHomeDefault returns true when location matches homeGround exactly`() {
        assertTrue(computeIsHomeDefault("Campo Municipal", "Campo Municipal"))
    }

    @Test
    fun `computeIsHomeDefault returns true when location is lowercase`() {
        assertTrue(computeIsHomeDefault("campo municipal", "Campo Municipal"))
    }

    @Test
    fun `computeIsHomeDefault returns true when location is uppercase`() {
        assertTrue(computeIsHomeDefault("CAMPO MUNICIPAL", "Campo Municipal"))
    }

    @Test
    fun `computeIsHomeDefault returns true when location has leading and trailing spaces and collapsed internal spaces`() {
        assertTrue(computeIsHomeDefault("  Campo   Municipal ", "Campo Municipal"))
    }

    // -------------------------------------------------------------------------
    // computeIsHomeDefault — location does NOT match homeGround
    // -------------------------------------------------------------------------

    @Test
    fun `computeIsHomeDefault returns false when location is an abbreviation of homeGround`() {
        assertFalse(computeIsHomeDefault("C. Municipal", "Campo Municipal"))
    }

    @Test
    fun `computeIsHomeDefault returns false when location is a different venue`() {
        assertFalse(computeIsHomeDefault("Pabellón Norte", "Campo Municipal"))
    }

    // -------------------------------------------------------------------------
    // computeIsHomeDefault — homeGround null or blank
    // -------------------------------------------------------------------------

    @Test
    fun `computeIsHomeDefault returns true when homeGround is null regardless of location`() {
        assertTrue(computeIsHomeDefault("cualquier cosa", null))
    }

    @Test
    fun `computeIsHomeDefault returns true when homeGround is empty regardless of location`() {
        assertTrue(computeIsHomeDefault("cualquier cosa", ""))
    }

    @Test
    fun `computeIsHomeDefault returns true when homeGround is blank regardless of location`() {
        assertTrue(computeIsHomeDefault("cualquier cosa", "  "))
    }

    // -------------------------------------------------------------------------
    // computeIsHomeDefault — location not entered yet
    // -------------------------------------------------------------------------

    @Test
    fun `computeIsHomeDefault returns true when location is empty and homeGround is set`() {
        assertTrue(computeIsHomeDefault("", "Campo Municipal"))
    }

    @Test
    fun `computeIsHomeDefault returns true when location is blank and homeGround is set`() {
        assertTrue(computeIsHomeDefault("   ", "Campo Municipal"))
    }
}
