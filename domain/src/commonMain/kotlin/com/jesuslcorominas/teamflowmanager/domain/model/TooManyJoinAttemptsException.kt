package com.jesuslcorominas.teamflowmanager.domain.model

/**
 * Too many unknown invitation codes were tried recently, so joining is blocked for a while.
 * Typed so the UI can show a translated message.
 */
class TooManyJoinAttemptsException : IllegalStateException("Too many attempts to join a club")
