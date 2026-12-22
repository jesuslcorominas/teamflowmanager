package com.jesuslcorominas.teamflowmanager.ui.players.wizard

/**
 * Whether the player data step holds edits the ViewModel has not seen yet.
 *
 * The step only hands its fields to the ViewModel on "Next", so "Cancel" asks this instead (#511).
 */
internal fun hasPendingPlayerDataChanges(
    firstName: String,
    lastName: String,
    jerseyName: String,
    number: String,
    isCaptain: Boolean,
    initialFirstName: String,
    initialLastName: String,
    initialJerseyName: String,
    initialNumber: String,
    initialIsCaptain: Boolean,
): Boolean =
    firstName != initialFirstName ||
        lastName != initialLastName ||
        jerseyName != initialJerseyName ||
        number != initialNumber ||
        isCaptain != initialIsCaptain
