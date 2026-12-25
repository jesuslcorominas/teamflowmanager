package com.jesuslcorominas.teamflowmanager.usecase.repository

import com.jesuslcorominas.teamflowmanager.domain.model.Club
import com.jesuslcorominas.teamflowmanager.domain.model.ClubJoin

interface ClubRepository {
    /**
     * Create a new club with the signed-in user as owner and president. The server picks
     * the club id and its invitation code.
     * @param clubName The name of the club to create
     * @return The created club with its invitation code
     */
    suspend fun createClub(clubName: String): Club

    /**
     * Join a club with its invitation code. The server checks the code, decides the role
     * and links the user's team without club, if any.
     * @param invitationCode The invitation code typed by the user
     * @return The club joined, the resulting roles and the linked team, if any
     */
    suspend fun joinClubByInvitationCode(invitationCode: String): ClubJoin

    suspend fun getClubById(id: String): Club?

    suspend fun regenerateInvitationCode(id: String): String

    suspend fun updateClub(
        id: String,
        name: String,
        homeGround: String?,
    ): Club
}
