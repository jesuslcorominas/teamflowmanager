package com.jesuslcorominas.teamflowmanager.data.core.datasource

import com.jesuslcorominas.teamflowmanager.domain.model.FcmTokenEntry

interface FcmDataSource {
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
}
