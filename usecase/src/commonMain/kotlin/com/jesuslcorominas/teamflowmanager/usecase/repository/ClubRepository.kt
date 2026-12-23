package com.jesuslcorominas.teamflowmanager.usecase.repository

import com.jesuslcorominas.teamflowmanager.domain.model.Club
import com.jesuslcorominas.teamflowmanager.domain.model.ClubJoin

interface ClubRepository {
    /**
     * Create a new club with the current user as owner and president.
     * @param clubName The name of the club to create
     * @return The created club with generated invitation code
     */
    suspend fun createClubWithOwner(
        clubName: String,
        currentUserId: String,
        currentUserName: String,
        currentUserEmail: String,
    ): Club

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
