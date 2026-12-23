package com.jesuslcorominas.teamflowmanager.usecase.repository

import com.jesuslcorominas.teamflowmanager.domain.model.FcmTokenEntry

interface FcmTokenRepository {
    suspend fun saveToken(
        userId: String,
        token: String,
        platform: String,
        topic: String?,
    )

    suspend fun deleteToken(
        userId: String,
        token: String,
    )

    suspend fun getTokenEntry(
        userId: String,
        token: String,
    ): FcmTokenEntry?

    /**
     * Releases [token] from any other user who registered it on this device
     * before, so only the signed-in user keeps receiving notifications on it.
     */
    suspend fun claimDeviceToken(token: String)
}
