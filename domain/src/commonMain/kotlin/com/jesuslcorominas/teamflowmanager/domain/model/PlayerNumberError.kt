package com.jesuslcorominas.teamflowmanager.domain.model

/** Why a jersey number cannot be saved for a player. */
enum class PlayerNumberError {
    /** Outside [PlayerNumber.MIN]..[PlayerNumber.MAX]. */
    OUT_OF_RANGE,

    /** Another player of the same team already wears it. */
    ALREADY_TAKEN,

    /** The team could not be read, so the number could not be checked. Nothing is saved. */
    CHECK_FAILED,
}

object PlayerNumber {
    const val MIN = 1
    const val MAX = 99

    /** Digits the input field accepts, derived from [MAX]. */
    const val MAX_DIGITS = 2
}

/** Thrown when a player is saved with a jersey number that breaks the team rules. */
class InvalidPlayerNumberException(
    val error: PlayerNumberError,
) : IllegalArgumentException("Invalid player number: $error")
