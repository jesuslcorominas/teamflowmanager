package com.jesuslcorominas.teamflowmanager.usecase.repository

import com.jesuslcorominas.teamflowmanager.domain.model.NotificationRequest

interface FcmNotificationRepository {
    /** Asks the server to deliver [request]; the server resolves the recipient. */
    suspend fun send(request: NotificationRequest)
}
