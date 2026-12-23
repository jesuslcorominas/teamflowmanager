package com.jesuslcorominas.teamflowmanager.data.core.datasource

import com.jesuslcorominas.teamflowmanager.domain.model.NotificationRequest

/**
 * Calls the notification Cloud Functions with the signed-in user's ID token.
 * The server resolves recipients and device tokens; the app never sees them.
 */
interface NotificationFunctionsDataSource {
    /** Asks the server to deliver [request]. A rejected request is not an error for the caller. */
    suspend fun notify(request: NotificationRequest)

    /** Releases [token] from other users who registered it on this device. Throws when it fails. */
    suspend fun claimDeviceToken(token: String)
}
