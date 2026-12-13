package com.jesuslcorominas.teamflowmanager.domain.usecase

sealed class MatchEventNotification {
    data class Start(
        val teamName: String,
        val opponent: String,
        val isHome: Boolean = true,
    ) : MatchEventNotification()

    data class End(
        val teamName: String,
        val opponent: String,
        val teamGoals: Int,
        val opponentGoals: Int,
        val isHome: Boolean = true,
    ) : MatchEventNotification()

    data class Goal(
        val teamName: String,
        val opponentName: String,
        val teamGoals: Int,
        val opponentGoals: Int,
        val minuteOfPlay: String?,
        val isOpponentGoal: Boolean,
        val isHome: Boolean = true,
    ) : MatchEventNotification()
}

interface NotifyPresidentMatchEventUseCase {
    suspend operator fun invoke(
        event: MatchEventNotification,
        matchId: String,
        teamRemoteId: String,
        clubRemoteId: String,
    )
}
