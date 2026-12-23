package com.jesuslcorominas.teamflowmanager.domain.model

/**
 * A push notification the app asks the server to send.
 *
 * It names the event and its context only. The server decides who receives it,
 * checks that the current user may notify that person and builds the text from
 * its own templates, so no recipient, device token or free text travels here.
 */
sealed class NotificationRequest {
    abstract val type: NotificationType

    /** The coach assigned to [teamId] is told about the assignment. */
    data class CoachAssigned(val teamId: String) : NotificationRequest() {
        override val type = NotificationType.ASSIGNED_AS_COACH
    }

    /** The owner of [clubId] is told that a new member waits for a team. */
    data class MemberWaiting(val clubId: String) : NotificationRequest() {
        override val type = NotificationType.USER_WAITING_FOR_ASSIGNMENT
    }

    data class MatchStart(val matchId: String) : NotificationRequest() {
        override val type = NotificationType.MATCH_START
    }

    data class MatchEnd(
        val matchId: String,
        val teamGoals: Int,
        val opponentGoals: Int,
    ) : NotificationRequest() {
        override val type = NotificationType.MATCH_END
    }

    data class Goal(
        val matchId: String,
        val teamGoals: Int,
        val opponentGoals: Int,
        val minuteOfPlay: String?,
        val isOpponentGoal: Boolean,
    ) : NotificationRequest() {
        override val type = NotificationType.GOAL
    }
}
