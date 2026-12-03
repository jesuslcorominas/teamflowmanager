package com.jesuslcorominas.teamflowmanager.ui.players.wizard

/**
 * Whether the player data step holds edits the ViewModel has not seen yet.
 *
 * The step only hands its fields to the ViewModel on "Next", so "Cancel" asks this instead (#511).
 * iOS has no photo picker yet, so it leaves both image arguments at their default.
 */
internal fun hasPendingPlayerDataChanges(
    firstName: String,
    lastName: String,
    number: String,
    isCaptain: Boolean,
    initialFirstName: String,
    initialLastName: String,
    initialNumber: String,
    initialIsCaptain: Boolean,
    imageUri: String? = null,
    initialImageUri: String? = null,
): Boolean =
    firstName != initialFirstName ||
        lastName != initialLastName ||
        number != initialNumber ||
        isCaptain != initialIsCaptain ||
        imageUri != initialImageUri
