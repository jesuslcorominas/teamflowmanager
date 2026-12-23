package com.jesuslcorominas.teamflowmanager.data.core.datasource

import com.jesuslcorominas.teamflowmanager.domain.model.ClubJoin

/**
 * Joins a club through the `joinClub` Cloud Function, which checks the invitation
 * code and writes the membership on the server with the signed-in user's ID token.
 */
interface ClubJoinDataSource {
    /**
     * @throws com.jesuslcorominas.teamflowmanager.domain.model.ClubNotFoundException no club has that code
     * @throws com.jesuslcorominas.teamflowmanager.domain.model.ClubAlreadyMemberException nothing to change
     * @throws com.jesuslcorominas.teamflowmanager.domain.model.TooManyJoinAttemptsException blocked for a while
     * @throws IllegalStateException any other failure
     */
    suspend fun joinClub(invitationCode: String): ClubJoin
}
