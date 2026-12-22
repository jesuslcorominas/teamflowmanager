package com.jesuslcorominas.teamflowmanager.domain.model

data class MatchResultsSummary(
    val wins: Int = 0,
    val draws: Int = 0,
    val losses: Int = 0,
) {
    val played: Int
        get() = wins + draws + losses
}
