package com.jesuslcorominas.teamflowmanager.data.core.datasource

import com.jesuslcorominas.teamflowmanager.domain.model.Club

/**
 * Creates clubs and renews their invitation code through the `createClub` and
 * `regenerateInvitationCode` Cloud Functions, with the signed-in user's ID token.
 * The server picks the club id and the code.
 */
interface ClubFunctionsDataSource {
    /**
     * Creates a club owned by the signed-in user, who becomes its president.
     * @throws IllegalStateException no signed-in user or the function did not create it
     */
    suspend fun createClub(name: String): Club

    /**
     * Gives the club a new invitation code; the previous one stops working. Only the owner can.
     * @return The new code
     * @throws IllegalStateException no signed-in user or the function did not renew it
     */
    suspend fun regenerateInvitationCode(clubId: String): String
}
