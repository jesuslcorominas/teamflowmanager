package com.jesuslcorominas.teamflowmanager.ui.matches.wizard

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * "Cancel" on the first step of the match wizard warns only when the user changed something (#511).
 * A new match starts with a suggested date and time that the ViewModel does not know about, so
 * leaving them untouched must not count as a change.
 */
class GeneralDataChangesTest {
    private val defaultDate = 1_000_000L
    private val defaultTime = 36_000_000L

    private fun newMatch(
        opponent: String = "",
        location: String = "",
        dateMillis: Long = defaultDate,
        timeMillis: Long? = defaultTime,
        numberOfPeriods: Int = 2,
        isHome: Boolean = true,
    ) = hasPendingGeneralDataChanges(
        opponent = opponent,
        location = location,
        dateMillis = dateMillis,
        timeMillis = timeMillis,
        numberOfPeriods = numberOfPeriods,
        isHome = isHome,
        initialOpponent = "",
        initialLocation = "",
        initialDate = null,
        initialTime = null,
        initialNumberOfPeriods = 2,
        initialIsHome = true,
        defaultDateMillis = defaultDate,
        defaultTimeMillis = defaultTime,
    )

    private val savedDate = 2_000_000L
    private val savedTime = 54_000_000L

    private fun existingMatch(
        opponent: String = "Rival",
        location: String = "Campo",
        dateMillis: Long = savedDate,
        timeMillis: Long? = savedTime,
        numberOfPeriods: Int = 4,
        isHome: Boolean = false,
    ) = hasPendingGeneralDataChanges(
        opponent = opponent,
        location = location,
        dateMillis = dateMillis,
        timeMillis = timeMillis,
        numberOfPeriods = numberOfPeriods,
        isHome = isHome,
        initialOpponent = "Rival",
        initialLocation = "Campo",
        initialDate = savedDate,
        initialTime = savedTime,
        initialNumberOfPeriods = 4,
        initialIsHome = false,
        defaultDateMillis = defaultDate,
        defaultTimeMillis = defaultTime,
    )

    @Test
    fun `new match with the suggested date and time is not a change`() {
        assertFalse(newMatch())
    }

    @Test
    fun `new match with any field edited is a change`() {
        assertTrue(newMatch(opponent = "Rival"))
        assertTrue(newMatch(location = "Campo"))
        assertTrue(newMatch(dateMillis = defaultDate + 1))
        assertTrue(newMatch(timeMillis = defaultTime + 1))
        assertTrue(newMatch(numberOfPeriods = 4))
        assertTrue(newMatch(isHome = false))
    }

    @Test
    fun `existing match left as loaded is not a change`() {
        assertFalse(existingMatch())
    }

    @Test
    fun `existing match with any field edited is a change`() {
        assertTrue(existingMatch(opponent = "Otro"))
        assertTrue(existingMatch(location = "Otro campo"))
        assertTrue(existingMatch(dateMillis = savedDate + 1))
        assertTrue(existingMatch(timeMillis = savedTime + 1))
        assertTrue(existingMatch(numberOfPeriods = 2))
        assertTrue(existingMatch(isHome = true))
    }

    @Test
    fun `only changing the home selector counts as a pending change`() {
        // A new match whose only change is the selector flipped to Away
        assertTrue(newMatch(isHome = false))
        // An existing match (saved as away) flipped to Home
        assertTrue(existingMatch(isHome = true))
        // Selector unchanged: not a change
        assertFalse(newMatch(isHome = true))
        assertFalse(existingMatch(isHome = false))
    }

    @Test
    fun `existing match without date compares against the suggested date and time`() {
        val untouched =
            hasPendingGeneralDataChanges(
                opponent = "Rival",
                location = "Campo",
                dateMillis = defaultDate,
                timeMillis = defaultTime,
                numberOfPeriods = 2,
                isHome = true,
                initialOpponent = "Rival",
                initialLocation = "Campo",
                initialDate = null,
                initialTime = null,
                initialNumberOfPeriods = 2,
                initialIsHome = true,
                defaultDateMillis = defaultDate,
                defaultTimeMillis = defaultTime,
            )
        assertFalse(untouched)
    }
}
