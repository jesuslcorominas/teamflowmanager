package com.jesuslcorominas.teamflowmanager.domain.model

/**
 * The team has no pending invitation for the signed-in user's verified email. Typed so the UI
 * can show a translated message instead of the exception text.
 */
class CoachInvitationNotFoundException(
    teamId: String,
) : IllegalArgumentException("No coach invitation for team: $teamId")
