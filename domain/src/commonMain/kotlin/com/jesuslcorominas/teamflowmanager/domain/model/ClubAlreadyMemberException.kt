package com.jesuslcorominas.teamflowmanager.domain.model

/**
 * The user already belongs to the club and joining again would change nothing.
 * Typed so the UI can show a translated message.
 */
class ClubAlreadyMemberException : IllegalStateException("User is already a member of this club")
