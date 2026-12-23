package com.jesuslcorominas.teamflowmanager.data.core.repository

import com.jesuslcorominas.teamflowmanager.data.core.datasource.ClubDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.ClubJoinDataSource
import com.jesuslcorominas.teamflowmanager.domain.model.Club
import com.jesuslcorominas.teamflowmanager.domain.model.ClubJoin
import com.jesuslcorominas.teamflowmanager.usecase.repository.ClubRepository

internal class ClubRepositoryImpl(
    private val clubDataSource: ClubDataSource,
    private val clubJoinDataSource: ClubJoinDataSource,
) : ClubRepository {
    override suspend fun createClubWithOwner(
        clubName: String,
        currentUserId: String,
        currentUserName: String,
        currentUserEmail: String,
    ): Club {
        return clubDataSource.createClubWithOwner(clubName, currentUserId, currentUserName, currentUserEmail)
    }

    override suspend fun joinClubByInvitationCode(invitationCode: String): ClubJoin = clubJoinDataSource.joinClub(invitationCode)

    override suspend fun getClubById(id: String): Club? {
        return clubDataSource.getClubById(id)
    }

    override suspend fun regenerateInvitationCode(id: String): String = clubDataSource.regenerateInvitationCode(id)

    override suspend fun updateClub(
        id: String,
        name: String,
        homeGround: String?,
    ): Club {
        return clubDataSource.updateClub(id, name, homeGround)
    }
}
