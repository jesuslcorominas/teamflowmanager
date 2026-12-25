package com.jesuslcorominas.teamflowmanager.domain.model

/**
 * What the server reports after accepting the signed-in user's coach invitations.
 *
 * @property acceptedTeamIds Teams the user now coaches
 * @property skippedTeamIds Teams whose invitation was left for the club president to resolve
 *   (archived, moved to another club or already coached by someone else)
 */
data class CoachInvitationAcceptance(
    val acceptedTeamIds: List<String>,
    val skippedTeamIds: List<String>,
)
