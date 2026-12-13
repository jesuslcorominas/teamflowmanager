package com.jesuslcorominas.teamflowmanager.domain.model

data class DisplayOrder(
    val leftName: String,
    val rightName: String,
    val leftGoals: Int,
    val rightGoals: Int,
)

/**
 * Returns the display order for a match scoreboard.
 * When [isHome] is true, the team is on the left (home side).
 * When [isHome] is false, the opponent is on the left (away team plays on the right).
 */
fun resolveDisplayOrder(
    isHome: Boolean,
    teamName: String,
    opponent: String,
    goals: Int,
    opponentGoals: Int,
): DisplayOrder =
    if (isHome) {
        DisplayOrder(
            leftName = teamName,
            rightName = opponent,
            leftGoals = goals,
            rightGoals = opponentGoals,
        )
    } else {
        DisplayOrder(
            leftName = opponent,
            rightName = teamName,
            leftGoals = opponentGoals,
            rightGoals = goals,
        )
    }

/**
 * Computes the default value of [isHome] by comparing [location] with [homeGround].
 *
 * Returns `true` (home) when:
 * - [location] is blank (not entered yet), or
 * - [homeGround] is null or blank, or
 * - [location] and [homeGround] match after normalizing: trim, collapse internal whitespace,
 *   and lowercase. Diacritics and abbreviations are NOT normalized.
 *
 * Returns `false` (away) when both are non-blank and do not match after normalization.
 */
fun computeIsHomeDefault(
    location: String,
    homeGround: String?,
): Boolean {
    if (location.isBlank() || homeGround.isNullOrBlank()) return true
    return normalize(location) == normalize(homeGround)
}

private fun normalize(value: String): String = value.trim().replace(Regex("\\s+"), " ").lowercase()
