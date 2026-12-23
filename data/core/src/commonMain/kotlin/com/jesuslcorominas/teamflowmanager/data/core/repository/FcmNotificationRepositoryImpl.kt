package com.jesuslcorominas.teamflowmanager.data.core.repository

import com.jesuslcorominas.teamflowmanager.data.core.datasource.NotificationFunctionsDataSource
import com.jesuslcorominas.teamflowmanager.domain.model.NotificationRequest
import com.jesuslcorominas.teamflowmanager.usecase.repository.FcmNotificationRepository

class FcmNotificationRepositoryImpl(
    private val notificationFunctionsDataSource: NotificationFunctionsDataSource,
) : FcmNotificationRepository {
    override suspend fun send(request: NotificationRequest) = notificationFunctionsDataSource.notify(request)
}
