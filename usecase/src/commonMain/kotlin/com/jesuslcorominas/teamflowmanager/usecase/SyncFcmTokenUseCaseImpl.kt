package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.usecase.SyncFcmTokenUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.FcmTokenProviderRepository
import com.jesuslcorominas.teamflowmanager.usecase.repository.FcmTokenRepository
import com.jesuslcorominas.teamflowmanager.usecase.repository.NotificationTopicRepository
import kotlinx.coroutines.CancellationException

class SyncFcmTokenUseCaseImpl(
    private val fcmTokenProviderRepository: FcmTokenProviderRepository,
    private val fcmTokenRepository: FcmTokenRepository,
    private val notificationTopicRepository: NotificationTopicRepository,
) : SyncFcmTokenUseCase {
    override suspend fun invoke(
        userId: String,
        platform: String,
        clubRemoteId: String?,
    ) {
        val token = fcmTokenProviderRepository.getToken()
        if (token.isEmpty()) return

        // Release this device from users who signed in on it before. Best effort: if the
        // server cannot be reached, the current user's token must still be saved.
        try {
            fcmTokenRepository.claimDeviceToken(token)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Retried on the next sync (splash, login or club change).
        }

        // Save current user token with their club topic
        val topic = clubRemoteId?.let { "club_$it" }
        fcmTokenRepository.saveToken(userId, token, platform, topic)

        // Subscribe to club topic if present
        if (clubRemoteId != null) {
            notificationTopicRepository.subscribeToClub(clubRemoteId)
        }
    }
}
