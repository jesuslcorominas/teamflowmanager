package com.jesuslcorominas.teamflowmanager.ui.matches.wizard

/**
 * Whether the general data step holds edits the ViewModel has not seen yet.
 *
 * The step only hands its fields to the ViewModel on "Next", so "Cancel" asks this instead (#511).
 * A new match starts with a suggested date and time ([defaultDateMillis], [defaultTimeMillis]):
 * leaving them as suggested does not count as a change.
 */
internal fun hasPendingGeneralDataChanges(
    opponent: String,
    location: String,
    dateMillis: Long,
    timeMillis: Long?,
    numberOfPeriods: Int,
    isHome: Boolean,
    initialOpponent: String,
    initialLocation: String,
    initialDate: Long?,
    initialTime: Long?,
    initialNumberOfPeriods: Int,
    initialIsHome: Boolean,
    defaultDateMillis: Long,
    defaultTimeMillis: Long,
): Boolean =
    opponent != initialOpponent ||
        location != initialLocation ||
        dateMillis != (initialDate ?: defaultDateMillis) ||
        timeMillis != (initialTime ?: defaultTimeMillis) ||
        numberOfPeriods != initialNumberOfPeriods ||
        isHome != initialIsHome
