package com.jesuslcorominas.teamflowmanager.data.core.datasource

import com.jesuslcorominas.teamflowmanager.domain.model.Club

/**
 * Reads and edits club documents. Creating a club and renewing its invitation code go
 * through [ClubFunctionsDataSource].
 */
interface ClubDataSource {
    suspend fun getClubById(id: String): Club?

    suspend fun updateClub(
        id: String,
        name: String,
        homeGround: String?,
    ): Club
}
