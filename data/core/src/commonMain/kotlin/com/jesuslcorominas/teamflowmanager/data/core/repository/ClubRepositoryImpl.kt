package com.jesuslcorominas.teamflowmanager.data.core.repository

import com.jesuslcorominas.teamflowmanager.data.core.datasource.ClubDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.ClubFunctionsDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.ClubJoinDataSource
import com.jesuslcorominas.teamflowmanager.domain.model.Club
import com.jesuslcorominas.teamflowmanager.domain.model.ClubJoin
import com.jesuslcorominas.teamflowmanager.usecase.repository.ClubRepository

internal class ClubRepositoryImpl(
    private val clubDataSource: ClubDataSource,
    private val clubJoinDataSource: ClubJoinDataSource,
    private val clubFunctionsDataSource: ClubFunctionsDataSource,
) : ClubRepository {
    override suspend fun createClub(clubName: String): Club = clubFunctionsDataSource.createClub(clubName)

    override suspend fun joinClubByInvitationCode(invitationCode: String): ClubJoin = clubJoinDataSource.joinClub(invitationCode)

    override suspend fun getClubById(id: String): Club? {
        return clubDataSource.getClubById(id)
    }

    override suspend fun regenerateInvitationCode(id: String): String = clubFunctionsDataSource.regenerateInvitationCode(id)

    override suspend fun updateClub(
        id: String,
        name: String,
        homeGround: String?,
    ): Club {
        return clubDataSource.updateClub(id, name, homeGround)
    }
}
