package com.jesuslcorominas.teamflowmanager.domain.model

/**
 * The team has no pending invitation for the signed-in user's verified email. Typed so callers
 * can tell it apart from a failed request.
 */
class CoachInvitationNotFoundException(
    teamId: String,
) : IllegalArgumentException("No coach invitation for team: $teamId")
